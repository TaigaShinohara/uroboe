package app.uroboe

import android.content.Context
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

data class StoreData(
    val memos: List<Memo> = emptyList(),
)

/**
 * 直前の操作を「元に戻す」ための通知状態。
 * Application スコープの MemoStore に保持することで、画面回転で Undo 機会が失われるのを防ぐ。
 */
data class UndoNotice(
    val id: Long,
    val text: String,
    val undoLabel: String? = null,
    val snapshot: Memo? = null,
    val restoresCompletedMemo: Boolean = false,
    /** 添付を外した操作。本文や忘却曲線は戻さず、外した添付だけ戻す。 */
    val restoresAttachments: Boolean = false,
    val restoresEmptyDraft: Boolean = false,
    /** v0.23.0：書いた直後の「いつかやるへ」の誘い。対象のメモID。 */
    val somedayOfferId: Long? = null,
)

/** Application スコープで MemoStore を共有し、画面回転時の再生成・不要I/Oを防ぐ。 */
object MemoStoreHolder {
    @Volatile
    private var instance: MemoStore? = null

    fun current(): MemoStore? = instance

    fun get(context: Context): MemoStore =
        instance ?: synchronized(this) {
            instance ?: MemoStore(context.applicationContext).also { instance = it }
        }
}

/**
 * 端末内ファイル保存（JSON）。
 * 自動消滅は廃止し、メモは明示的に削除・完了されるまで永続化する。
 * 旧バージョン（v0.3.x）の memos.json からの自動移行に対応する。
 */
class MemoStore(private val baseDir: File, private val appContext: Context? = null) {
    constructor(context: Context) : this(context.filesDir, context.applicationContext)

    private val file = File(baseDir, "memos.json")
    private val prevFile = File(baseDir, "memos.json.prev")
    private val tmpFile = File(baseDir, "memos.json.tmp")
    private val deletionFile = File(baseDir, "memos.json.deletion")
    private val recoveryFiles = listOf(file, prevFile, tmpFile)

    /** v0.9.0：添付ファイルの実体の置き場（filesDir/attachments）。 */
    val attachmentsDir = File(baseDir, "attachments")

    private var lastMemoId = 0L
    private var recoveryUncertain = false
    @Volatile private var wipeVersion = 0L

    private val _data = MutableStateFlow(StoreData())
    val data: StateFlow<StoreData> = _data

    private val _notice = MutableStateFlow<UndoNotice?>(null)
    val notice: StateFlow<UndoNotice?> = _notice

    private val _lastSaveFailed = MutableStateFlow(false)
    val lastSaveFailed: StateFlow<Boolean> = _lastSaveFailed

    /** v0.7.3：再会カードを「今日だけ閉じた」記録。古い版が読めるよう、最後に閉じたキーも残す。 */
    private var reunionDismissedKey: String? = null
    private var storedDismissedKeys: Set<String> = emptySet()

    private val _reunionDismissed = MutableStateFlow<String?>(null)
    val reunionDismissed: StateFlow<String?> = _reunionDismissed

    private val _dismissedKeys = MutableStateFlow<Set<String>>(emptySet())
    val dismissedKeys: StateFlow<Set<String>> = _dismissedKeys

    /** v0.20.0：「いつかやる？」の提案に最後に答えた日（yyyy-MM-dd）。1日1回までにする。 */
    private var somedayPromptDayValue: String? = null
    private val _somedayPromptDay = MutableStateFlow<String?>(null)
    val somedayPromptDay: StateFlow<String?> = _somedayPromptDay

    /** v0.10.1：自動カバーの全体オン/オフ（root に永続化）。 */
    private var coverEnabledFlag: Boolean = true

    private val _coverEnabled = MutableStateFlow(true)
    val coverEnabled: StateFlow<Boolean> = _coverEnabled

    @Synchronized
    fun setCoverEnabled(enabled: Boolean) {
        coverEnabledFlag = enabled
        _coverEnabled.value = enabled
        persist(allowAsync = true)
    }

    /** v0.10.1：メモのカバーを次のデザインへずらす。 */
    @Synchronized
    fun rerollCover(id: Long, now: Long = effectiveNow()) {
        update({ it.copy(coverSeed = it.coverSeed + 1, updatedAt = now) }, id, allowAsync = true)
    }

    private var maxSeen: Long = 0L
    private var noticeSeq: Long = 0L

    /** v0.7.2（S-3）：通知は単一枠ではなくスタックで保持し、前の操作の復元機会が差し替えで消えないようにする。 */
    private val noticeStack = ArrayDeque<UndoNotice>()

    /** v0.7.2（S-10）：parse できなかったメモ要素の原文。次回保存でもそのまま書き戻し、黙って消えないようにする。 */
    private var quarantinedRaw: List<String> = emptyList()

    /** v0.7.2（S-4）：入力中の保存を間引くための遅延保存（単一スレッド・デーモン）。 */
    private val saveExecutor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "uroboe-save").apply { isDaemon = true }
    }

    @Volatile
    private var pendingSave: ScheduledFuture<*>? = null

    init {
        baseDir.mkdirs()
        attachmentsDir.mkdirs()
        load()
        effectiveNow()
        // v0.9.0：どのメモからも参照されていない添付ファイルは起動時に掃除する。
        // 削除（やった等）の直後は「元に戻す」で戻せるようファイルを残し、掃除は次回起動に寄せる。
        sweepOrphanAttachments()
    }

    /** v0.9.0：添付の実ファイル。 */
    fun attachmentFile(attachment: Attachment): File = File(attachmentsDir, attachment.localName)

    private fun sweepOrphanAttachments() {
        if (recoveryUncertain) return
        val referenced = _data.value.memos.flatMap { it.attachments }.map { it.localName }.toMutableSet()
        val archives = baseDir.listFiles { f -> f.name.startsWith("memos.json.corrupt-") ||
            f.name.startsWith("memos.json.skipped-") }.orEmpty()
        for (candidate in recoveryFiles + deletionFile + archives) {
            if (!candidate.exists()) continue
            val parsed = parseFile(candidate) ?: return
            if (parsed.skipped > 0) return
            parsed.data.memos.flatMap { it.attachments }.mapTo(referenced) { it.localName }
        }
        attachmentsDir.listFiles()?.forEach { f ->
            if (f.isFile && f.name !in referenced) f.delete()
        }
    }

    fun newBlockId(): String = "b${UUID.randomUUID()}"

    /**
     * v0.9.0：添付を1件取り込む（ストリームを端末内へコピーし、メモに登録する）。
     * 上限（件数・サイズ）を超えたら null を返し、呼び出し側が知らせる。
     */
    fun importAttachment(
        memoId: Long,
        input: InputStream,
        fileName: String,
        mimeType: String,
        now: Long = effectiveNow(),
        playerBlockId: String? = null,
        isCancelled: () -> Boolean = { false },
    ): Attachment? {
        val memo = _data.value.memos.firstOrNull { it.id == memoId } ?: return null
        val replacingPlayer = playerBlockId != null &&
            memo.blocks.any { it.id == playerBlockId && !it.attachmentId.isNullOrBlank() }
        if (memo.attachments.size >= MemoLogic.MAX_ATTACHMENTS && !replacingPlayer) return null
        return importAttachmentInto(memo, input, fileName, mimeType, now, playerBlockId = playerBlockId, isCancelled = isCancelled)?.second
    }

    /** 新規下書きは、最初の添付を実際に保存できた時だけ一覧に追加する。 */
    fun importIntoDraft(
        body: String,
        input: InputStream,
        fileName: String,
        mimeType: String,
        now: Long = effectiveNow(),
        isCancelled: () -> Boolean = { false },
    ): Pair<Long, Attachment>? = importAttachmentInto(null, input, fileName, mimeType, now, body, isCancelled = isCancelled)

    private fun importAttachmentInto(
        memo: Memo?,
        input: InputStream,
        fileName: String,
        mimeType: String,
        now: Long,
        draftBody: String = "",
        playerBlockId: String? = null,
        isCancelled: () -> Boolean = { false },
    ): Pair<Long, Attachment>? {
        val generation = wipeVersion
        val safeName = fileName.ifBlank { "ファイル" }
        val ext = safeName.substringAfterLast('.', "").lowercase()
            .filter { it.isLetterOrDigit() }.take(10)
        val id = "a${UUID.randomUUID()}"
        val localName = if (ext.isNotEmpty()) "$id.$ext" else id
        val staging = File(baseDir, "$id.part")
        var size = 0L
        try {
            FileOutputStream(staging).use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    if (isCancelled()) return null
                    val read = input.read(buf)
                    if (read < 0) break
                    size += read
                    if (size > MemoLogic.MAX_ATTACHMENT_BYTES) return null
                    out.write(buf, 0, read)
                }
                out.flush()
                out.fd.sync()
            }
            val attachment = Attachment(id, safeName, mimeType.ifBlank { "application/octet-stream" }, size, now, localName)
            return synchronized(this) {
                if (isCancelled() || generation != wipeVersion) return@synchronized null
                val current = _data.value
                val destination = if (memo == null) {
                    newMemo(draftBody, null, null, now, emptyList())
                } else {
                    current.memos.firstOrNull { it.id == memo.id } ?: return@synchronized null
                }
                val previousPlayerId = playerBlockId?.let { blockId ->
                    destination.blocks.firstOrNull { it.id == blockId }?.attachmentId
                }
                val droppingPrevious = previousPlayerId != null &&
                    destination.blocks.none { it.id != playerBlockId && it.attachmentId == previousPlayerId }
                if (destination.attachments.size >= MemoLogic.MAX_ATTACHMENTS && !droppingPrevious) {
                    return@synchronized null
                }
                if (playerBlockId != null && (
                    (!attachment.isAudio && !attachment.isVideo) ||
                        destination.blocks.none { it.id == playerBlockId && it.type == BlockType.PLAYER }
                    )) return@synchronized null
                if (!finishPendingDeletion() || !staging.renameTo(attachmentFile(attachment))) return@synchronized null
                val kept = if (droppingPrevious) {
                    destination.attachments.filterNot { it.id == previousPlayerId }
                } else {
                    destination.attachments
                }
                val updated = destination.copy(
                    attachments = kept + attachment,
                    blocks = if (playerBlockId == null) destination.blocks else destination.blocks.map {
                        if (it.id == playerBlockId) it.copy(attachmentId = id) else it
                    },
                    updatedAt = now,
                )
                val next = current.copy(memos = if (memo == null) current.memos + updated else {
                    current.memos.map { if (it.id == memo.id) updated else it }
                })
                if (!save(next)) return@synchronized null
                _data.value = next
                destination.id to attachment
            }
        } catch (_: Exception) {
            return null
        } finally {
            staging.delete()
        }
    }

    /** 前世代のメモから参照されている間は、起動時の掃除でも実ファイルを残す。 */
    @Synchronized
    fun removeAttachment(memoId: Long, attachmentId: String): Boolean {
        val memo = _data.value.memos.firstOrNull { it.id == memoId } ?: return false
        if (memo.attachments.none { it.id == attachmentId }) return false
        val edited = memo.copy(
            attachments = memo.attachments.filterNot { it.id == attachmentId },
            blocks = memo.blocks.map { if (it.attachmentId == attachmentId) it.copy(attachmentId = null) else it },
        )
        val next = StoreData(_data.value.memos.map { if (it.id == memoId) edited else it })
        if (!save(next)) return false
        _data.value = next
        val removed = memo.copy(attachments = memo.attachments.filter { it.id == attachmentId })
        enqueueNotice("添付を外しました", "元に戻す", removed, restoresAttachments = true)
        return true
    }

    /** v0.9.0：ブロック一式を差し替える（編集はキー入力が続くため保存は間引く）。 */
    @Synchronized
    fun updateBlocks(id: Long, blocks: List<MemoBlock>, now: Long = effectiveNow()) {
        update({ it.copy(blocks = blocks, updatedAt = now) }, id, deferredSave = true)
    }

    /**
     * 端末時刻の逆行に備え、単調増加の現在時刻を返す。
     * v0.7.2（S-1）：実時刻がガード値より大きく（2時間超）遅れている場合は「時計が未来へ進められて
     * 戻された」とみなし、ガード値を実時刻へ引き戻す（リベース）。未来側にあるメモの時刻は
     * 実時刻へ丸め、通常のメモの経過はそのまま保つ。これをしないと前方ジャンプ1回で
     * 忘却曲線が恒常的に止まってしまう。
     */
    @Synchronized
    fun effectiveNow(rawNow: Long = System.currentTimeMillis()): Long {
        if (rawNow > maxSeen) {
            maxSeen = rawNow
        } else if (maxSeen - rawNow > CLOCK_REBASE_THRESHOLD_MS) {
            rebaseClock(rawNow)
        }
        return maxSeen
    }

    @Synchronized
    private fun advanceClockGuard(rawNow: Long) {
        if (rawNow > maxSeen) {
            maxSeen = rawNow
        }
    }

    /** S-1：ガード値を実時刻へ引き戻し、未来側のメモ時刻を実時刻へ丸める（相対的な経過は保たれる）。 */
    private fun rebaseClock(rawNow: Long) {
        fun clamp(t: Long): Long = minOf(t, rawNow)
        _data.value = _data.value.copy(
            memos = _data.value.memos.map { m ->
                m.copy(
                    createdAt = clamp(m.createdAt),
                    updatedAt = clamp(m.updatedAt),
                    lastReviewedAt = clamp(m.lastReviewedAt),
                    enteredActiveAt = clamp(m.enteredActiveAt),
                    willDoAt = m.willDoAt?.let { clamp(it) },
                    lowPriorityAt = m.lowPriorityAt?.let { clamp(it) },
                )
            }
        )
        maxSeen = rawNow
        save()
    }

    @Synchronized
    fun postNotice(text: String, undoLabel: String? = null, snapshot: Memo? = null) {
        enqueueNotice(text, undoLabel, snapshot)
    }

    /** 書いた直後に「いつかやる」へ誘う。無視してよく、ほかの通知が出たら引っ込む。 */
    @Synchronized
    fun postSomedayOffer(id: Long) {
        if (_lastSaveFailed.value || noticeStack.any { it.somedayOfferId == null }) return
        val memo = _data.value.memos.firstOrNull { it.id == id && it.lowPriority } ?: return
        enqueueNotice(MemoLogic.somedayOffer(memo), null, null, somedayOfferId = id)
    }

    private fun enqueueNotice(
        text: String,
        undoLabel: String?,
        snapshot: Memo?,
        restoresCompletedMemo: Boolean = false,
        restoresAttachments: Boolean = false,
        somedayOfferId: Long? = null,
    ) {
        noticeSeq++
        noticeStack.removeAll { it.somedayOfferId != null }
        // v0.7.2（R2-1）：同じメモへの新しい操作が出たら、そのメモの古い通知は破棄する。
        // 古いスナップショットの復元が、より新しい状態変更まで巻き戻してしまうのを防ぐ
        // （戻せるのは、そのメモについては直近の操作まで）。
        if (snapshot != null) {
            noticeStack.removeAll { it.snapshot?.id == snapshot.id }
        }
        noticeStack.addLast(
            UndoNotice(
                id = noticeSeq,
                text = text,
                undoLabel = undoLabel,
                snapshot = snapshot,
                restoresCompletedMemo = restoresCompletedMemo,
                restoresAttachments = restoresAttachments,
                somedayOfferId = somedayOfferId,
            )
        )
        // 古いものから落とす。片づけたメモの復元は、他の通知よりあとまで残す。
        var droppedCompleted = false
        while (noticeStack.size > MAX_NOTICES) {
            val expendable = noticeStack.indexOfFirst { !it.restoresCompletedMemo }
            if (expendable >= 0) {
                noticeStack.removeAt(expendable)
            } else {
                noticeStack.removeFirst()
                droppedCompleted = true
            }
        }
        if (droppedCompleted && noticeStack.isNotEmpty()) {
            val latest = noticeStack.removeLast()
            val note = "（これより前に片づけたメモは、もう戻せません）"
            val textWithNote = if (latest.text.contains(note)) latest.text else latest.text + note
            noticeStack.addLast(latest.copy(text = textWithNote))
        }
        publishNotice()
    }

    /** 所属・時期の変更は非同期。取り消しはすぐ受け付け、保存が済むまで成功を伝えない。 */
    private fun publishNotice() {
        val latest = noticeStack.lastOrNull()
        _notice.value = when {
            latest?.snapshot == null || latest.restoresAttachments || latest.restoresCompletedMemo -> latest
            _lastSaveFailed.value -> latest.copy(text = "この変更は未保存です")
            pendingSave != null -> latest.copy(text = "変更を保存中")
            else -> latest
        }
    }

    @Synchronized
    fun dismissNotice(id: Long? = null) {
        if (id == null) {
            if (noticeStack.isNotEmpty()) noticeStack.removeLast()
        } else {
            noticeStack.removeAll { it.id == id }
        }
        publishNotice()
    }

    @Synchronized
    fun undoLatestNotice(expectedId: Long? = null): Boolean {
        val current = noticeStack.lastOrNull() ?: return false
        if (expectedId != null && current.id != expectedId) return false
        val snap = current.snapshot ?: return false
        if (!restoreSnapshot(snap, current.restoresCompletedMemo || current.restoresEmptyDraft, current.restoresAttachments)) return false
        noticeStack.removeLast()
        publishNotice()
        return true
    }

    @Synchronized
    fun addMemo(
        body: String, question: String? = null, answer: String? = null,
        now: Long = effectiveNow(), blocks: List<MemoBlock> = emptyList(),
        typing: Boolean = false,
    ): Memo {
        advanceClockGuard(now)
        val memo = newMemo(body, question, answer, now, blocks)
        _data.value = _data.value.copy(memos = _data.value.memos + memo)
        // 最初のキー入力でも本文の続きと同じ保存経路を使う。離脱・停止時は必ず flush する。
        persist(deferredSave = typing)
        return memo
    }

    private fun newMemo(body: String, question: String?, answer: String?, now: Long, blocks: List<MemoBlock>): Memo {
        val nanoPart = (System.nanoTime() and Long.MAX_VALUE) % 1000
        val maxExisting = _data.value.memos.maxOfOrNull { it.id } ?: 0L
        lastMemoId = maxOf(now * 1000 + nanoPart, maxExisting + 1, lastMemoId + 1)
        return Memo(
            coverKey = 0,
            id = lastMemoId,
            body = body,
            question = question,
            answer = answer,
            createdAt = now,
            updatedAt = now,
            // v0.20.0：書いたメモは普通のメモ（新しい順）。「いつかやる」に入れたものだけが忘却曲線に乗る
            lowPriority = true,
            lowPriorityAt = now,
            reviewStage = 0,
            lastReviewedAt = now,
            enteredActiveAt = 0L,
            reunions = 0,
            blocks = blocks,
            createdLocalDate = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toString(),
        )
    }

    @Synchronized
    fun update(transform: (Memo) -> Memo, id: Long, deferredSave: Boolean = false, allowAsync: Boolean = false) {
        _data.value = _data.value.copy(
            memos = _data.value.memos.map { if (it.id == id) transform(it) else it }
        )
        persist(deferredSave, allowAsync)
    }

    /** 状態の変更は、画面のスレッドを止めない。本文の入力は従来どおり400ミリ秒にまとめる。 */
    private fun persist(deferredSave: Boolean = false, allowAsync: Boolean = false) {
        when {
            deferredSave -> scheduleSave(SAVE_DEBOUNCE_MS)
            allowAsync && isMainThread() -> scheduleSave(0L)
            else -> save()
        }
    }

    private fun isMainThread(): Boolean = runCatching {
        val looper = Looper.myLooper() ?: return false
        looper === Looper.getMainLooper()
    }.getOrDefault(false)

    @Synchronized
    fun editBody(id: Long, body: String, question: String?, answer: String?, now: Long = effectiveNow()) {
        advanceClockGuard(now)
        // v0.7.2（S-4）：本文入力はキー入力ごとに走るため、保存は間引いて裏でまとめる
        update({ it.copy(body = body, question = question, answer = answer, updatedAt = now) }, id, deferredSave = true)
    }

    /** S-4：遅延保存を予約する（連続入力では最後の1回だけが実行される）。 */
    private fun scheduleSave(delayMs: Long) {
        pendingSave?.cancel(false)
        pendingSave = saveExecutor.schedule(
            { synchronized(this) { save() } },
            delayMs,
            TimeUnit.MILLISECONDS,
        )
    }

    /** S-4：保留中の保存をその場で確定させる（画面離脱・アプリのバックグラウンド化で呼ぶ）。 */
    @Synchronized
    fun flushPendingSave() {
        if (pendingSave != null || deletionFile.exists()) save()
    }

    /** 最初の書き込みが失敗した場合は遅延タスクがない。現在の一覧を明示的に保存する。 */
    @Synchronized
    fun retrySave(): Boolean = !_lastSaveFailed.value || save()

    @Synchronized
    fun setLowPriority(id: Long, lowPriority: Boolean, now: Long = effectiveNow()) {
        advanceClockGuard(now)
        update(
            {
                if (lowPriority) MemoLogic.toNormalMemo(it, now)
                else MemoLogic.toSomedayBox(it, now)
            },
            id,
            allowAsync = true,
        )
    }

    @Synchronized
    fun deferToNextStage(id: Long, now: Long = effectiveNow()) {
        advanceClockGuard(now)
        update({ MemoLogic.deferToNextStage(it, now) }, id, allowAsync = true)
    }

    /**
     * v0.20.0：「いつかやる？」の提案に答える。[accept] なら「いつかやる」に入れる。
     * どちらでも、そのメモには二度聞かず、今日はもう聞かない。
     */
    @Synchronized
    fun answerSomedayPrompt(id: Long, accept: Boolean, now: Long = effectiveNow()) {
        advanceClockGuard(now)
        somedayPromptDayValue = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toString()
        _somedayPromptDay.value = somedayPromptDayValue
        update(
            {
                val answered = it.copy(somedayPromptDone = true)
                if (accept) MemoLogic.toSomedayBox(answered, now) else answered
            },
            id,
            allowAsync = true,
        )
    }

    /** 「そろそろやる」の固定だけを外す。忘却曲線の段階はそのまま。 */
    @Synchronized
    fun clearWillDo(id: Long, now: Long = effectiveNow()) {
        advanceClockGuard(now)
        update({ MemoLogic.clearWillDo(it, now) }, id, allowAsync = true)
    }

    /** v0.7.3：再会カードを今日だけ閉じる。閉じたものがあっても、次の再会は残す。 */
    @Synchronized
    fun dismissReunion(key: String) {
        storedDismissedKeys = storedDismissedKeys + key
        reunionDismissedKey = key
        _dismissedKeys.value = storedDismissedKeys
        _reunionDismissed.value = key
        persist(allowAsync = true)
    }

    /** 「そろそろやる」と決める（v0.4.3）。 */
    @Synchronized
    fun setWillDo(id: Long, now: Long = effectiveNow()) {
        advanceClockGuard(now)
        update({ MemoLogic.setWillDo(it, now) }, id, allowAsync = true)
    }

    @Synchronized
    fun deleteNow(id: Long): Boolean = deleteMemo(id, null)

    @Synchronized
    fun discardEmptyDraft(id: Long, clearBody: Boolean = false): Boolean {
        val memo = _data.value.memos.firstOrNull { it.id == id } ?: return true
        if (memo.attachments.isNotEmpty() || memo.blocks.isNotEmpty()) {
            if (clearBody) editBody(id, "", null, null)
            return false
        }
        if (!clearBody && memo.body.isNotBlank()) return false
        // 最後の添付を外した直後は、空の下書きを残さず、その添付だけを戻せるようにする。
        val undo = noticeStack.lastOrNull()?.takeIf { it.restoresAttachments && it.snapshot?.id == id }
        if (!deleteMemo(id, null)) return false
        if (undo != null) {
            val restored = memo.copy(body = "", attachments = requireNotNull(undo.snapshot).attachments)
            val retained = undo.copy(snapshot = restored, restoresEmptyDraft = true)
            noticeStack.addLast(retained)
            _notice.value = retained
        }
        return true
    }

    @Synchronized
    fun completeMemo(id: Long, noticeText: String): Boolean = deleteMemo(id, noticeText)

    private fun deleteMemo(id: Long, noticeText: String?): Boolean {
        val memo = _data.value.memos.firstOrNull { it.id == id } ?: return false
        val next = StoreData(_data.value.memos.filterNot { it.id == id })
        if (!commitDeletion(next, wipe = false)) return false
        noticeStack.removeAll { it.snapshot?.id == id || it.somedayOfferId == id }
        publishNotice()
        if (noticeText != null) enqueueNotice(noticeText, "元に戻す", memo, restoresCompletedMemo = true)
        return true
    }

    /**
     * 「元に戻す」用。
     * v0.7.2（S-2）：メモがまだ存在する場合は、状態フィールドだけを操作前に戻し、
     * 本文（body／question／answer）と更新時刻は現在の値（操作後に編集されていればその内容）を守る。
     * メモが消えている場合（「やった」の取り消し）はスナップショットをそのまま戻す。
     */
    @Synchronized
    fun restoreSnapshot(memo: Memo): Boolean = restoreSnapshot(memo, allowMissing = false, restoreAttachments = false)

    private fun restoreSnapshot(memo: Memo, allowMissing: Boolean, restoreAttachments: Boolean = false): Boolean {
        val current = _data.value.memos.firstOrNull { it.id == memo.id }
        val next = if (current != null && restoreAttachments) {
            val present = current.attachments.map { it.id }.toSet()
            val bringBack = memo.attachments.filter { it.id !in present && attachmentFile(it).isFile }
            if (bringBack.isEmpty() || current.attachments.size + bringBack.size > MemoLogic.MAX_ATTACHMENTS) return false
            val restoredIds = bringBack.map { it.id }.toSet()
            val merged = current.copy(
                attachments = current.attachments + bringBack,
                blocks = current.blocks.map { block ->
                    val previous = memo.blocks.firstOrNull { it.id == block.id }
                    val previousId = previous?.attachmentId
                    if (block.attachmentId == null && previousId != null && previousId in restoredIds) {
                        block.copy(attachmentId = previousId)
                    } else {
                        block
                    }
                },
            )
            _data.value.memos.map { if (it.id == memo.id) merged else it }
        } else if (current != null) {
            val merged = current.copy(
                lowPriority = memo.lowPriority,
                lowPriorityAt = memo.lowPriorityAt,
                reviewStage = memo.reviewStage,
                lastReviewedAt = memo.lastReviewedAt,
                enteredActiveAt = memo.enteredActiveAt,
                willDoAt = memo.willDoAt,
                reunions = memo.reunions,
                somedayPromptDone = memo.somedayPromptDone,
            )
            _data.value.memos.map { if (it.id == memo.id) merged else it }
        } else {
            if (!allowMissing) return false
            _data.value.memos + memo
        }
        val restored = StoreData(next)
        if (!save(restored)) return false
        _data.value = restored
        return true
    }

    @Synchronized
    fun deleteAll(): Boolean {
        if (!commitDeletion(StoreData(), wipe = true)) return false
        noticeStack.clear()
        _notice.value = null
        return true
    }

    // ---- 永続化 ----

    @Synchronized
    fun exportJson(): String = buildJson().toString()

    fun writeBackup(output: OutputStream, isCancelled: () -> Boolean = { false }) {
        val (metadata, attachments) = synchronized(this) {
            buildJson().toString() to _data.value.memos.flatMap { it.attachments }
        }
        BackupArchive.write(output, metadata, attachments.associate { it.localName to attachmentFile(it) }, isCancelled)
    }

    /** Merge a backup without replacing records already on this device. */
    fun restoreBackup(input: InputStream, isCancelled: () -> Boolean = { false }): Int {
        val generation = wipeVersion
        val staging = Files.createTempDirectory(baseDir.toPath(), "uroboe-restore-").toFile()
        try {
            lateinit var restoredData: StoreData
            val files = BackupArchive.read(input, staging, isCancelled) { metadata ->
                val parsed = requireNotNull(parseJson(JSONObject(metadata)))
                require(parsed.skipped == 0) { "The backup contains unreadable notes" }
                restoredData = parsed.data
                restoredData.memos.flatMap { it.attachments }.associate { it.localName to it.sizeBytes }
            }
            return synchronized(this) {
                if (isCancelled()) throw java.util.concurrent.CancellationException("restore cancelled")
                check(generation == wipeVersion) { "Data was erased while the backup was being read" }
                val current = _data.value
                val ids = current.memos.map { it.id }.toSet()
                val incoming = restoredData.memos.filterNot { it.id in ids }
                if (incoming.isEmpty()) return@synchronized 0
                check(finishPendingDeletion()) { "The previous save could not be completed" }
                val copied = mutableMapOf<String, String>()
                val clock = effectiveNow()
                val restored = incoming.map { memo ->
                    val copiedMemo = memo.copy(attachments = memo.attachments.map { attachment ->
                        val name = copied.getOrPut(attachment.localName) {
                            val ext = attachment.localName.substringAfterLast('.', "")
                            val suffix = if (ext.isEmpty()) "" else ".${ext.take(10)}"
                            val destination = "a${UUID.randomUUID()}$suffix"
                            check(files.getValue(attachment.localName).renameTo(File(attachmentsDir, destination)))
                            destination
                        }
                        attachment.copy(localName = name)
                    })
                    clampImportedTimestamps(copiedMemo, clock)
                }
                val next = StoreData(current.memos + restored)
                check(save(next)) { "The restored backup could not be saved" }
                _data.value = next
                restored.size
            }
        } finally {
            staging.deleteRecursively()
        }
    }

    private fun buildJson(snapshot: StoreData = _data.value, wipe: Boolean = false): JSONObject {
        val root = JSONObject()
        root.put("maxSeen", maxSeen)
        root.put("schemaVersion", 2)
        root.put("reunionDismissed", reunionDismissedKey.takeUnless { wipe } ?: JSONObject.NULL)
        val dismissedKeys = JSONArray()
        if (!wipe) storedDismissedKeys.forEach { dismissedKeys.put(it) }
        root.put("reunionDismissedKeys", dismissedKeys)
        root.put("coverEnabled", coverEnabledFlag)
        root.put("somedayPromptDay", somedayPromptDayValue.takeUnless { wipe } ?: JSONObject.NULL)
        val arr = JSONArray()
        for (m in snapshot.memos) {
            val o = JSONObject()
            o.put("id", m.id)
            o.put("body", m.body)
            o.put("question", m.question ?: JSONObject.NULL)
            o.put("answer", m.answer ?: JSONObject.NULL)
            o.put("createdAt", m.createdAt)
            o.put("updatedAt", m.updatedAt)
            o.put("lowPriority", m.lowPriority)
            o.put("lowPriorityAt", m.lowPriorityAt ?: JSONObject.NULL)
            o.put("reviewStage", m.reviewStage)
            o.put("lastReviewedAt", m.lastReviewedAt)
            o.put("enteredActiveAt", m.enteredActiveAt)
            o.put("willDoAt", m.willDoAt ?: JSONObject.NULL)
            o.put("reunions", m.reunions)
            // v0.9.0：添付（メタ情報のみ。実体は attachments フォルダ）とブロック
            val atts = JSONArray()
            for (a in m.attachments) {
                val ao = JSONObject()
                ao.put("id", a.id)
                ao.put("fileName", a.fileName)
                ao.put("mimeType", a.mimeType)
                ao.put("sizeBytes", a.sizeBytes)
                ao.put("addedAt", a.addedAt)
                ao.put("localName", a.localName)
                atts.put(ao)
            }
            o.put("attachments", atts)
            val blks = JSONArray()
            for (b in m.blocks) {
                blks.put(blockToJson(b))
            }
            o.put("blocks", blks)
            o.put("coverSeed", m.coverSeed)
            if (m.coverKey != null) o.put("coverKey", m.coverKey)
            if (m.createdLocalDate != null) o.put("createdLocalDate", m.createdLocalDate)
            if (m.somedayPromptDone) o.put("somedayPromptDone", true)
            arr.put(o)
        }
        // S-10：読み込めなかった要素は原文のまま書き戻し、保存のたびに消えていかないようにする
        for (raw in quarantinedRaw.takeUnless { wipe }.orEmpty()) {
            val restored = runCatching { JSONObject(raw) }.getOrNull()
            if (restored != null) arr.put(restored) else arr.put(raw)
        }
        root.put("memos", arr)
        return root
    }

    // ---- v0.9.0：ブロックの JSON 変換 ----

    private fun blockToJson(b: MemoBlock): JSONObject {
        val o = JSONObject()
        o.put("id", b.id)
        o.put("type", b.type.name)
        o.put("title", b.title)
        o.put("text", b.text)
        val items = JSONArray()
        for (item in b.items) {
            val io = JSONObject()
            io.put("text", item.text)
            io.put("checked", item.checked)
            items.put(io)
        }
        o.put("items", items)
        o.put("switchOn", b.switchOn)
        val tabs = JSONArray()
        for (tab in b.tabs) {
            val to = JSONObject()
            to.put("title", tab.title)
            to.put("text", tab.text)
            tabs.put(to)
        }
        o.put("tabs", tabs)
        o.put("selectedTab", b.selectedTab)
        o.put("count", b.count)
        o.put("selectedDate", b.selectedDate ?: JSONObject.NULL)
        val cells = JSONArray()
        for (row in b.cells) {
            val ro = JSONArray()
            for (cell in row) ro.put(cell)
            cells.put(ro)
        }
        o.put("cells", cells)
        o.put("attachmentId", b.attachmentId ?: JSONObject.NULL)
        // v0.15.0：進捗バー／星の評価／数値の記録
        o.put("progress", b.progress)
        o.put("rating", b.rating)
        o.put("unit", b.unit)
        val measures = JSONArray()
        for (v in b.measureValues) measures.put(v)
        o.put("measureValues", measures)
        return o
    }

    private fun blockFromJson(o: JSONObject): MemoBlock? {
        val type = runCatching { BlockType.valueOf(o.getString("type")) }.getOrNull() ?: return null
        val items = ArrayList<CheckItem>()
        o.optJSONArray("items")?.let { arr ->
            for (i in 0 until arr.length()) {
                val io = arr.optJSONObject(i) ?: continue
                items += CheckItem(io.optString("text", ""), io.optBoolean("checked", false))
            }
        }
        val tabs = ArrayList<TabItem>()
        o.optJSONArray("tabs")?.let { arr ->
            for (i in 0 until arr.length()) {
                val to = arr.optJSONObject(i) ?: continue
                tabs += TabItem(to.optString("title", ""), to.optString("text", ""))
            }
        }
        val cells = ArrayList<List<String>>()
        o.optJSONArray("cells")?.let { arr ->
            for (i in 0 until arr.length()) {
                val ro = arr.optJSONArray(i) ?: continue
                val row = ArrayList<String>()
                for (j in 0 until ro.length()) row += ro.optString(j, "")
                cells += row
            }
        }
        val measures = ArrayList<Double>()
        o.optJSONArray("measureValues")?.let { arr ->
            for (i in 0 until arr.length()) {
                if (!arr.isNull(i)) measures += arr.optDouble(i, 0.0)
            }
        }
        return MemoBlock(
            id = o.optString("id").ifBlank { return null },
            type = type,
            title = o.optString("title", ""),
            text = o.optString("text", ""),
            items = items,
            switchOn = o.optBoolean("switchOn", false),
            tabs = tabs,
            selectedTab = o.optInt("selectedTab", 0),
            count = o.optInt("count", 0),
            selectedDate = if (o.isNull("selectedDate")) null else o.optString("selectedDate").ifBlank { null },
            cells = cells,
            attachmentId = if (o.isNull("attachmentId")) null else o.optString("attachmentId").ifBlank { null },
            progress = o.optInt("progress", 0).coerceIn(0, 100),
            rating = o.optInt("rating", 0).coerceIn(0, 5),
            unit = o.optString("unit", ""),
            measureValues = measures.takeLast(50),
        )
    }

    private data class Parsed(
        val data: StoreData,
        val maxSeen: Long,
        val skipped: Int,
        val quarantined: List<String> = emptyList(),
        val reunionDismissed: String? = null,
        val dismissedKeys: Set<String> = emptySet(),
        val coverEnabled: Boolean = true,
        val somedayPromptDay: String? = null,
    )

    private fun parseFile(f: File): Parsed? {
        return runCatching { parseJson(JSONObject(f.readText())) }.getOrNull()
    }

    private fun parseJson(root: JSONObject): Parsed? {
        return try {
            val arr = root.optJSONArray("memos") ?: return null
            val memos = ArrayList<Memo>()
            var skipped = 0
            val quarantined = ArrayList<String>()
            for (i in 0 until arr.length()) {
                val o = runCatching { arr.getJSONObject(i) }.getOrNull()
                val parsed = o?.let {
                    runCatching {
                        val createdAt = it.getLong("createdAt")
                        val updatedAt = it.optLong("updatedAt", createdAt)
                        val hasNewSchema = it.has("lowPriority")
                        val legacyState = it.optString("state", "FLOWING")
                        val lowPriority = if (hasNewSchema) {
                            it.optBoolean("lowPriority", false)
                        } else {
                            legacyState == "AFTERGLOW" || legacyState == "MASTERED"
                        }
                        val lowPriorityAt = if (hasNewSchema) {
                            if (it.isNull("lowPriorityAt")) null else it.optLong("lowPriorityAt")
                        } else if (lowPriority) {
                            if (it.isNull("afterglowAt")) updatedAt else it.optLong("afterglowAt", updatedAt)
                        } else {
                            null
                        }
                        val maxStage = MemoLogic.FORGETTING_INTERVALS_MS.lastIndex
                        val reviewStage = if (hasNewSchema) {
                            it.optInt("reviewStage", 0).coerceIn(0, maxStage)
                        } else {
                            when (legacyState) {
                                "LEARNING" -> (it.optInt("stage", 0) + 1).coerceIn(0, maxStage)
                                else -> it.optInt("checkpointsDone", 0).coerceIn(0, maxStage)
                            }
                        }
                        val lastReviewedAt = if (hasNewSchema) {
                            it.optLong("lastReviewedAt", updatedAt)
                        } else {
                            updatedAt
                        }
                        val enteredActiveAt = if (hasNewSchema && it.has("enteredActiveAt")) {
                            it.optLong("enteredActiveAt", createdAt)
                        } else {
                            createdAt
                        }

                        val rawQuestion = if (it.isNull("question")) null else it.optString("question").ifBlank { null }
                        val rawAnswer = if (it.isNull("answer")) null else it.optString("answer").ifBlank { null }
                        val question = if (hasNewSchema) rawQuestion else rawQuestion?.takeIf { s -> s != "null" }
                        val answer = if (hasNewSchema) rawAnswer else rawAnswer?.takeIf { s -> s != "null" }

                        // v0.9.0：添付とブロック（旧データには無いので空でよい）
                        val attachments = ArrayList<Attachment>()
                        it.optJSONArray("attachments")?.let { aArr ->
                            for (ai in 0 until aArr.length()) {
                                val ao = aArr.optJSONObject(ai) ?: continue
                                val aid = ao.optString("id").ifBlank { continue }
                                val local = ao.optString("localName").ifBlank { continue }
                                require(isLocalAttachmentName(local))
                                attachments += Attachment(
                                    id = aid,
                                    fileName = ao.optString("fileName", "ファイル"),
                                    mimeType = ao.optString("mimeType", "application/octet-stream"),
                                    sizeBytes = ao.optLong("sizeBytes", 0L),
                                    addedAt = ao.optLong("addedAt", createdAt),
                                    localName = local,
                                )
                            }
                        }
                        val blocks = ArrayList<MemoBlock>()
                        it.optJSONArray("blocks")?.let { bArr ->
                            for (bi in 0 until bArr.length()) {
                                val bo = bArr.optJSONObject(bi) ?: continue
                                blockFromJson(bo)?.let { blocks += it }
                            }
                        }

                        Memo(
                            id = it.getLong("id"),
                            body = it.optString("body", ""),
                            question = question,
                            answer = answer,
                            createdAt = createdAt,
                            updatedAt = updatedAt,
                            lowPriority = lowPriority,
                            lowPriorityAt = lowPriorityAt,
                            reviewStage = reviewStage,
                            lastReviewedAt = lastReviewedAt,
                            enteredActiveAt = enteredActiveAt,
                            // v0.4.3：「そろそろやる」宣言時刻。旧データには無いので null。
                            willDoAt = if (it.isNull("willDoAt")) null else it.optLong("willDoAt").takeIf { v -> v > 0L },
                            reunions = it.optInt("reunions", 0).coerceAtLeast(0),
                            attachments = attachments,
                            blocks = blocks,
                            coverSeed = it.optInt("coverSeed", 0),
                            createdLocalDate = it.optString("createdLocalDate").ifBlank { null },
                            somedayPromptDone = it.optBoolean("somedayPromptDone", false),
                        ).let { m ->
                            m.copy(coverKey = if (it.has("coverKey")) it.getInt("coverKey") else m.title.hashCode())
                        }
                    }.getOrNull()
                }
                if (parsed != null) {
                    if (memos.any { it.id == parsed.id }) {
                        skipped++
                        o.toString().let { quarantined += it }
                    } else {
                        memos += parsed
                    }
                } else {
                    skipped++
                    // S-10：黙って捨てず、原文を隔離保持する（次回保存でも書き戻される）
                    runCatching { arr.get(i)?.toString() }.getOrNull()?.let { quarantined += it }
                }
            }
            val dismissed = LinkedHashSet<String>()
            root.optJSONArray("reunionDismissedKeys")?.let { keys ->
                for (index in 0 until keys.length()) {
                    val key = keys.optString(index)
                    if (key.isNotBlank()) dismissed += key
                }
            }
            val latestDismissed = if (root.isNull("reunionDismissed")) null
            else root.optString("reunionDismissed").ifBlank { null }
            if (latestDismissed != null) dismissed += latestDismissed
            Parsed(
                data = StoreData(memos = memos),
                maxSeen = root.optLong("maxSeen", 0L),
                skipped = skipped,
                quarantined = quarantined,
                reunionDismissed = latestDismissed ?: dismissed.lastOrNull(),
                dismissedKeys = dismissed,
                coverEnabled = root.optBoolean("coverEnabled", true),
                somedayPromptDay = if (root.isNull("somedayPromptDay")) null
                else root.optString("somedayPromptDay").ifBlank { null },
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun isBroken(parsed: Parsed?): Boolean =
        parsed == null || (parsed.data.memos.isEmpty() && parsed.skipped > 0)

    private fun load() {
        if (deletionFile.exists()) {
            // A committed deletion takes precedence over every pre-deletion recovery copy.
            val pending = parseFile(deletionFile)
            if (pending == null) {
                recoveryUncertain = true
                _lastSaveFailed.value = true
                postNotice("削除後のデータを読み込めませんでした。復旧用のファイルは残してあります")
                return
            }
            applyParsed(pending)
            _lastSaveFailed.value = !finishPendingDeletion()
            return
        }
        if (file.exists()) {
            // v0.7.2（L-2）：読み取り側のない memos.json.snapshot コピーは廃止した
            val parsed = parseFile(file)
            if (!isBroken(parsed)) {
                val ok = parsed!!
                if (ok.skipped > 0) {
                    runCatching {
                        file.copyTo(File(baseDir, "memos.json.skipped-${System.currentTimeMillis()}"), overwrite = false)
                    }
                }
                applyParsed(ok)
                // Older releases kept removed notes in the previous copy. With a readable
                // primary we can keep its set of notes authoritative before using recovery.
                val previous = parseFile(prevFile)
                if (ok.skipped == 0 && previous?.skipped == 0) {
                    val currentIds = ok.data.memos.mapTo(hashSetOf()) { it.id }
                    if (previous.data.memos.any { it.id !in currentIds }) {
                        commitDeletion(ok.data, wipe = false)
                    }
                }
                return
            }
            // 本体が破損していたら退避しておく
            recoveryUncertain = true
            runCatching {
                val backup = File(baseDir, "memos.json.corrupt-${System.currentTimeMillis()}")
                file.renameTo(backup)
            }
        }

        // 本体が不在または破損時は prevFile → tmpFile の順で自動復旧を試みる
        for (candidate in listOf(prevFile, tmpFile)) {
            if (!candidate.exists()) continue
            val recovered = parseFile(candidate)
            if (!isBroken(recovered)) {
                val ok = recovered!!
                _lastSaveFailed.value = !writeAtomically(file, File(baseDir, "memos.json.recover"), candidate.readBytesSafely())
                applyParsed(ok)
                if (ok.skipped == 0) postNotice("控えから読み込みました。最近の変更をご確認ください")
                return
            }
            recoveryUncertain = true
        }
        if (recoveryUncertain) postNotice("メモを読み込めませんでした。メニューからバックアップを復元できます")
    }

    private fun applyParsed(parsed: Parsed) {
        maxSeen = parsed.maxSeen
        lastMemoId = parsed.data.memos.maxOfOrNull { it.id } ?: 0L
        quarantinedRaw = parsed.quarantined
        reunionDismissedKey = parsed.reunionDismissed
        storedDismissedKeys = parsed.dismissedKeys
        _reunionDismissed.value = parsed.reunionDismissed
        _dismissedKeys.value = parsed.dismissedKeys
        coverEnabledFlag = parsed.coverEnabled
        _coverEnabled.value = parsed.coverEnabled
        somedayPromptDayValue = parsed.somedayPromptDay
        _somedayPromptDay.value = parsed.somedayPromptDay
        _data.value = parsed.data
        if (parsed.skipped > 0) {
            postNotice("一部のメモを読み込めませんでした（${parsed.skipped}件）。データは残してあります")
        }
    }

    private fun commitDeletion(next: StoreData, wipe: Boolean): Boolean {
        val payload = buildJson(next, wipe).put("purgeAfterDeletion", wipe).toString().toByteArray(Charsets.UTF_8)
        if (!finishPendingDeletion() || !writeAtomically(deletionFile, File(baseDir, "memos.json.deleting"), payload)) {
            _lastSaveFailed.value = true
            return false
        }
        pendingSave?.cancel(false)
        pendingSave = null
        _data.value = next
        if (wipe) {
            wipeVersion++
            quarantinedRaw = emptyList()
            reunionDismissedKey = null
            storedDismissedKeys = emptySet()
            _reunionDismissed.value = null
            _dismissedKeys.value = emptySet()
            somedayPromptDayValue = null
            _somedayPromptDay.value = null
            recoveryUncertain = false
        }
        _lastSaveFailed.value = !finishPendingDeletion()
        appContext?.let { runCatching { HomeWidget.refresh(it) } }
        return true
    }

    private fun finishPendingDeletion(): Boolean {
        if (!deletionFile.exists()) return true
        val pending = runCatching { JSONObject(deletionFile.readText()) }.getOrNull() ?: return false
        if (pending.optJSONArray("memos") == null) return false
        val wipe = pending.optBoolean("purgeAfterDeletion", false)
        pending.remove("purgeAfterDeletion")
        val payload = pending.toString().toByteArray(Charsets.UTF_8)
        if (!writeAtomically(file, tmpFile, payload)) return false
        if (!writeAtomically(prevFile, File(baseDir, "memos.json.prev.tmp"), payload)) return false
        if (wipe) {
            val archives = baseDir.listFiles { f ->
                f.name.startsWith("memos.json.corrupt-") ||
                    f.name.startsWith("memos.json.skipped-") ||
                    f.name in obsoleteRecoveryNames
            } ?: return false
            val attachments = attachmentsDir.listFiles() ?: return false
            for (obsolete in archives + attachments) {
                if (obsolete.exists() && !obsolete.delete()) return false
            }
        } else if (File(baseDir, "memos.json.alt").let { it.exists() && !it.delete() }) {
            return false
        }
        return deletionFile.delete()
    }

    private fun save(snapshot: StoreData = _data.value): Boolean {
        val saved = runCatching {
            if (!finishPendingDeletion()) return@runCatching false
            val payload = buildJson(snapshot).toString().toByteArray(Charsets.UTF_8)
            writeSynced(tmpFile, payload)
            if (file.exists()) {
                val previous = file.readBytesSafely()
                if (!writeAtomically(prevFile, File(baseDir, "memos.json.prev.tmp"), previous)) {
                    return@runCatching false
                }
            }
            tmpFile.renameTo(file)
        }.getOrDefault(false)
        if (saved) {
            pendingSave?.cancel(false)
            pendingSave = null
            appContext?.let { runCatching { HomeWidget.refresh(it) } }
        }
        _lastSaveFailed.value = !saved
        publishNotice()
        return saved
    }

    /** 端末の時計より2時間より先の時刻だけ、取り込み先の今に合わせる。少しのずれでは記念日を動かさない。 */
    private fun clampImportedTimestamps(memo: Memo, now: Long): Memo {
        fun clamp(value: Long): Long = if (value - now > CLOCK_REBASE_THRESHOLD_MS) now else value
        return memo.copy(
            createdAt = clamp(memo.createdAt),
            updatedAt = clamp(memo.updatedAt),
            lastReviewedAt = clamp(memo.lastReviewedAt),
            enteredActiveAt = clamp(memo.enteredActiveAt),
            willDoAt = memo.willDoAt?.let { clamp(it) },
            lowPriorityAt = memo.lowPriorityAt?.let { clamp(it) },
            attachments = memo.attachments.map { it.copy(addedAt = clamp(it.addedAt)) },
        )
    }

    private fun File.readBytesSafely(): ByteArray? = runCatching { readBytes() }.getOrNull()

    private fun writeAtomically(target: File, temporary: File, payload: ByteArray?): Boolean {
        if (payload == null) return false
        return runCatching {
            writeSynced(temporary, payload)
            temporary.renameTo(target)
        }.getOrDefault(false)
    }

    private fun writeSynced(destination: File, payload: ByteArray) {
        FileOutputStream(destination).use { stream ->
            stream.write(payload)
            stream.fd.sync()
        }
    }

    companion object {
        private val obsoleteRecoveryNames = setOf("memos.json.alt", "memos.json.snapshot", "memos.json.recover")

        internal fun isLocalAttachmentName(name: String): Boolean =
            name.length in 1..128 && name != "." && name != ".." &&
                name.all { it.isLetterOrDigit() || it == '.' || it == '-' || it == '_' }
        /** S-1：実時刻がガード値よりこの幅を超えて遅れていたら、時計が戻されたとみなして引き戻す。 */
        private const val CLOCK_REBASE_THRESHOLD_MS = 2L * 60 * 60 * 1000

        /** S-3：保持する通知（元に戻す機会）の上限。 */
        private const val MAX_NOTICES = 10

        /** S-4：入力中の保存をまとめる間隔。 */
        private const val SAVE_DEBOUNCE_MS = 400L
    }
}

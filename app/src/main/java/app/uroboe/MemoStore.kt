package app.uroboe

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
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
)

/** Application スコープで MemoStore を共有し、画面回転時の再生成・不要I/Oを防ぐ。 */
object MemoStoreHolder {
    @Volatile
    private var instance: MemoStore? = null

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
class MemoStore(private val baseDir: File) {
    constructor(context: Context) : this(context.filesDir)

    private val file = File(baseDir, "memos.json")
    private val prevFile = File(baseDir, "memos.json.prev")
    private val tmpFile = File(baseDir, "memos.json.tmp")

    /** v0.9.0：添付ファイルの実体の置き場（filesDir/attachments）。 */
    val attachmentsDir = File(baseDir, "attachments")

    private var attachmentSeq: Long = 0L

    private val _data = MutableStateFlow(StoreData())
    val data: StateFlow<StoreData> = _data

    private val _notice = MutableStateFlow<UndoNotice?>(null)
    val notice: StateFlow<UndoNotice?> = _notice

    private val _lastSaveFailed = MutableStateFlow(false)
    val lastSaveFailed: StateFlow<Boolean> = _lastSaveFailed

    /** v0.7.3：再会カードを「今日だけ閉じた」記録（MemoLogic.reunionDismissKey の文字列）。 */
    private var reunionDismissedKey: String? = null

    private val _reunionDismissed = MutableStateFlow<String?>(null)
    val reunionDismissed: StateFlow<String?> = _reunionDismissed

    /** v0.10.1：自動カバーの全体オン/オフ（root に永続化）。 */
    private var coverEnabledFlag: Boolean = true

    private val _coverEnabled = MutableStateFlow(true)
    val coverEnabled: StateFlow<Boolean> = _coverEnabled

    @Synchronized
    fun setCoverEnabled(enabled: Boolean) {
        coverEnabledFlag = enabled
        _coverEnabled.value = enabled
        save()
    }

    /** v0.10.1：メモのカバーを次のデザインへずらす。 */
    @Synchronized
    fun rerollCover(id: Long, now: Long = effectiveNow()) {
        update({ it.copy(coverSeed = it.coverSeed + 1, updatedAt = now) }, id)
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
        val referenced = _data.value.memos.flatMap { m -> m.attachments.map { it.localName } }.toSet()
        attachmentsDir.listFiles()?.forEach { f ->
            if (f.isFile && f.name !in referenced) runCatching { f.delete() }
        }
    }

    private fun newAttachmentId(): String {
        attachmentSeq++
        val raw = (System.nanoTime() and Long.MAX_VALUE) + attachmentSeq * 131L
        return "a" + raw.toString(36)
    }

    /** v0.9.0：ブロック等の新規ID。 */
    fun newBlockId(): String {
        attachmentSeq++
        val raw = (System.nanoTime() and Long.MAX_VALUE) + attachmentSeq * 977L
        return "b" + raw.toString(36)
    }

    /**
     * v0.9.0：添付を1件取り込む（ストリームを端末内へコピーし、メモに登録する）。
     * 上限（件数・サイズ）を超えたら null を返し、呼び出し側が知らせる。
     */
    @Synchronized
    fun importAttachment(
        memoId: Long,
        input: java.io.InputStream,
        fileName: String,
        mimeType: String,
        now: Long = effectiveNow(),
    ): Attachment? {
        val memo = _data.value.memos.firstOrNull { it.id == memoId } ?: return null
        if (memo.attachments.size >= MemoLogic.MAX_ATTACHMENTS) return null
        val safeName = fileName.ifBlank { "ファイル" }
        val ext = safeName.substringAfterLast('.', "").lowercase()
            .filter { it.isLetterOrDigit() }.take(10)
        val id = newAttachmentId()
        val localName = if (ext.isNotEmpty()) "$id.$ext" else id
        val target = File(attachmentsDir, localName)
        var size = 0L
        try {
            FileOutputStream(target).use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read < 0) break
                    size += read
                    if (size > MemoLogic.MAX_ATTACHMENT_BYTES) {
                        runCatching { target.delete() }
                        return null
                    }
                    out.write(buf, 0, read)
                }
                out.flush()
                runCatching { out.fd.sync() }
            }
        } catch (_: Exception) {
            runCatching { target.delete() }
            return null
        }
        val attachment = Attachment(
            id = id,
            fileName = safeName,
            mimeType = mimeType.ifBlank { "application/octet-stream" },
            sizeBytes = size,
            addedAt = now,
            localName = localName,
        )
        update({ it.copy(attachments = it.attachments + attachment, updatedAt = now) }, memoId)
        return attachment
    }

    /** v0.9.0：添付を外す（実ファイルもその場で消す。添付の取り外しに Undo は付けない）。 */
    @Synchronized
    fun removeAttachment(memoId: Long, attachmentId: String) {
        val memo = _data.value.memos.firstOrNull { it.id == memoId } ?: return
        val target = memo.attachments.firstOrNull { it.id == attachmentId } ?: return
        update(
            {
                it.copy(
                    attachments = it.attachments.filterNot { a -> a.id == attachmentId },
                    // プレイヤーが指していた添付が消えたら参照も外す
                    blocks = it.blocks.map { b ->
                        if (b.attachmentId == attachmentId) b.copy(attachmentId = null) else b
                    },
                )
            },
            memoId,
        )
        runCatching { attachmentFile(target).delete() }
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
        noticeSeq++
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
            )
        )
        // 古いものから落とす（保持は直近 MAX_NOTICES 件まで）
        while (noticeStack.size > MAX_NOTICES) {
            noticeStack.removeFirst()
        }
        _notice.value = noticeStack.lastOrNull()
    }

    @Synchronized
    fun dismissNotice(id: Long? = null) {
        if (id == null) {
            if (noticeStack.isNotEmpty()) noticeStack.removeLast()
        } else {
            noticeStack.removeAll { it.id == id }
        }
        _notice.value = noticeStack.lastOrNull()
    }

    @Synchronized
    fun undoLatestNotice(): Boolean {
        val current = noticeStack.lastOrNull() ?: return false
        val snap = current.snapshot ?: return false
        noticeStack.removeLast()
        _notice.value = noticeStack.lastOrNull()
        restoreSnapshot(snap)
        return true
    }

    @Synchronized
    fun addMemo(body: String, question: String? = null, answer: String? = null, now: Long = effectiveNow()): Memo {
        advanceClockGuard(now)
        val nanoPart = (System.nanoTime() and Long.MAX_VALUE) % 1000
        val maxExisting = _data.value.memos.maxOfOrNull { it.id } ?: 0L
        val memo = Memo(
            id = maxOf(now * 1000 + nanoPart, maxExisting + 1),
            body = body,
            question = question,
            answer = answer,
            createdAt = now,
            updatedAt = now,
            lowPriority = false,
            lowPriorityAt = null,
            reviewStage = 0,
            lastReviewedAt = now,
            enteredActiveAt = now,
            reunions = 0,
        )
        _data.value = _data.value.copy(memos = _data.value.memos + memo)
        save()
        return memo
    }

    @Synchronized
    fun update(transform: (Memo) -> Memo, id: Long, deferredSave: Boolean = false) {
        _data.value = _data.value.copy(
            memos = _data.value.memos.map { if (it.id == id) transform(it) else it }
        )
        if (deferredSave) scheduleSave() else save()
    }

    @Synchronized
    fun editBody(id: Long, body: String, question: String?, answer: String?, now: Long = effectiveNow()) {
        advanceClockGuard(now)
        // v0.7.2（S-4）：本文入力はキー入力ごとに走るため、保存は間引いて裏でまとめる
        update({ it.copy(body = body, question = question, answer = answer, updatedAt = now) }, id, deferredSave = true)
    }

    /** S-4：遅延保存を予約する（連続入力では最後の1回だけが実行される）。 */
    private fun scheduleSave() {
        pendingSave?.cancel(false)
        pendingSave = saveExecutor.schedule(
            { synchronized(this) { save() } },
            SAVE_DEBOUNCE_MS,
            TimeUnit.MILLISECONDS,
        )
    }

    /** S-4：保留中の保存をその場で確定させる（画面離脱・アプリのバックグラウンド化で呼ぶ）。 */
    fun flushPendingSave() {
        val pending = pendingSave ?: return
        pendingSave = null
        pending.cancel(false)
        synchronized(this) { save() }
    }

    @Synchronized
    fun setLowPriority(id: Long, lowPriority: Boolean, now: Long = effectiveNow()) {
        advanceClockGuard(now)
        update(
            {
                if (lowPriority) MemoLogic.moveToSomeday(it, now)
                else MemoLogic.moveToActive(it, now)
            },
            id,
        )
    }

    @Synchronized
    fun deferToNextStage(id: Long, now: Long = effectiveNow()) {
        advanceClockGuard(now)
        update({ MemoLogic.deferToNextStage(it, now) }, id)
    }

    /** v0.7.3：再会カードの「そろそろやろうに戻す」。忘却曲線の最初（ステージ0）から静かに再スタートする。 */
    @Synchronized
    fun restartCurve(id: Long, now: Long = effectiveNow()) {
        advanceClockGuard(now)
        update({ MemoLogic.moveToActive(it, now) }, id)
    }

    /** v0.7.3：再会カードを今日だけ閉じる。記録は日付入りのキーなので、翌日には自然に意味を失う。 */
    @Synchronized
    fun dismissReunion(key: String) {
        reunionDismissedKey = key
        _reunionDismissed.value = key
        save()
    }

    /** 「そろそろやる」と決める（v0.4.3）。 */
    @Synchronized
    fun setWillDo(id: Long, now: Long = effectiveNow()) {
        advanceClockGuard(now)
        update({ MemoLogic.setWillDo(it, now) }, id)
    }

    @Synchronized
    fun deleteNow(id: Long) {
        _data.value = _data.value.copy(memos = _data.value.memos.filterNot { it.id == id })
        save()
    }

    /**
     * 「元に戻す」用。
     * v0.7.2（S-2）：メモがまだ存在する場合は、状態フィールドだけを操作前に戻し、
     * 本文（body／question／answer）と更新時刻は現在の値（操作後に編集されていればその内容）を守る。
     * メモが消えている場合（「やった」の取り消し）はスナップショットをそのまま戻す。
     */
    @Synchronized
    fun restoreSnapshot(memo: Memo) {
        val current = _data.value.memos.firstOrNull { it.id == memo.id }
        val next = if (current != null) {
            val merged = memo.copy(
                body = current.body,
                question = current.question,
                answer = current.answer,
                // v0.9.0：添付とブロックも本文と同じく現在の値を守る
                attachments = current.attachments,
                blocks = current.blocks,
                updatedAt = current.updatedAt,
            )
            _data.value.memos.map { if (it.id == memo.id) merged else it }
        } else {
            _data.value.memos + memo
        }
        _data.value = _data.value.copy(memos = next)
        save()
    }

    @Synchronized
    fun deleteAll() {
        _data.value = StoreData()
        noticeStack.clear()
        _notice.value = null
        quarantinedRaw = emptyList()
        reunionDismissedKey = null
        _reunionDismissed.value = null
        // v0.9.0：全消しは Undo 対象外なので、添付の実ファイルもその場で消す
        attachmentsDir.listFiles()?.forEach { f -> runCatching { f.delete() } }
        save()
    }

    // ---- 永続化 ----

    fun exportJson(): String = buildJson().toString()

    private fun buildJson(): JSONObject {
        val root = JSONObject()
        root.put("maxSeen", maxSeen)
        root.put("schemaVersion", 2)
        root.put("reunionDismissed", reunionDismissedKey ?: JSONObject.NULL)
        root.put("coverEnabled", coverEnabledFlag)
        val arr = JSONArray()
        for (m in _data.value.memos) {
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
            arr.put(o)
        }
        // S-10：読み込めなかった要素は原文のまま書き戻し、保存のたびに消えていかないようにする
        for (raw in quarantinedRaw) {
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
        )
    }

    private data class Parsed(
        val data: StoreData,
        val maxSeen: Long,
        val skipped: Int,
        val quarantined: List<String> = emptyList(),
        val reunionDismissed: String? = null,
        val coverEnabled: Boolean = true,
    )

    private fun parseFile(f: File): Parsed? {
        return try {
            val root = JSONObject(f.readText())
            if (root.has("memos") && root.optJSONArray("memos") == null) return null
            val arr = root.optJSONArray("memos") ?: JSONArray()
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
                        )
                    }.getOrNull()
                }
                if (parsed != null) {
                    memos += parsed
                } else {
                    skipped++
                    // S-10：黙って捨てず、原文を隔離保持する（次回保存でも書き戻される）
                    runCatching { arr.get(i)?.toString() }.getOrNull()?.let { quarantined += it }
                }
            }
            Parsed(
                data = StoreData(memos = memos.distinctBy { it.id }),
                maxSeen = root.optLong("maxSeen", 0L),
                skipped = skipped,
                quarantined = quarantined,
                reunionDismissed = if (root.isNull("reunionDismissed")) null
                else root.optString("reunionDismissed").ifBlank { null },
                coverEnabled = root.optBoolean("coverEnabled", true),
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun isBroken(parsed: Parsed?): Boolean =
        parsed == null || (parsed.data.memos.isEmpty() && parsed.skipped > 0)

    private fun load() {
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
                maxSeen = ok.maxSeen
                quarantinedRaw = ok.quarantined
                reunionDismissedKey = ok.reunionDismissed
                _reunionDismissed.value = ok.reunionDismissed
                coverEnabledFlag = ok.coverEnabled
                _coverEnabled.value = ok.coverEnabled
                _data.value = ok.data
                if (ok.skipped > 0) {
                    // S-10：黙って消えたことにせず、起動直後に知らせる（データ自体は隔離保持される）
                    postNotice("一部のメモを読み込めませんでした（${ok.skipped}件）。データは残してあります")
                }
                return
            }
            // 本体が破損していたら退避しておく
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
                runCatching { candidate.copyTo(file, overwrite = true) }
                maxSeen = ok.maxSeen
                quarantinedRaw = ok.quarantined
                reunionDismissedKey = ok.reunionDismissed
                _reunionDismissed.value = ok.reunionDismissed
                coverEnabledFlag = ok.coverEnabled
                _coverEnabled.value = ok.coverEnabled
                _data.value = ok.data
                if (ok.skipped > 0) {
                    postNotice("一部のメモを読み込めませんでした（${ok.skipped}件）。データは残してあります")
                }
                return
            }
        }
        _data.value = StoreData()
    }

    /**
     * memos.json が不在になる瞬間を作らない安全な保存：
     * 1) tmpFile に書き出して fsync
     * 2) 既存 file を消さずに prevFile へコピー
     * 3) tmpFile を file へアトミック置換
     */
    private fun save(): Boolean {
        // 同期保存が走ったら、保留中の遅延保存は不要になる
        pendingSave?.cancel(false)
        pendingSave = null
        return try {
            val payload = buildJson().toString().toByteArray(Charsets.UTF_8)
            FileOutputStream(tmpFile).use { fos ->
                fos.write(payload)
                fos.flush()
                runCatching { fos.fd.sync() }
            }
            if (file.exists()) {
                runCatching { file.copyTo(prevFile, overwrite = true) }
            }
            // v0.4.2（B-3修正）：予備経路でも file を直接上書きしない。
            // 別名ファイルへ書き出してから rename で置換し、途中中断で本体が壊れる窓を作らない。
            val replaced = tmpFile.renameTo(file) || runCatching {
                val altFile = File(baseDir, "memos.json.alt")
                FileOutputStream(altFile).use { fos ->
                    fos.write(payload)
                    fos.flush()
                    runCatching { fos.fd.sync() }
                }
                val ok = altFile.renameTo(file)
                if (!ok) runCatching { altFile.delete() }
                ok
            }.getOrDefault(false)
            // v0.7.2（S-9）：置換に失敗したときは tmp を残す（次回起動の復旧材料になる）
            if (replaced && tmpFile.exists()) {
                runCatching { tmpFile.delete() }
            }
            _lastSaveFailed.value = !replaced
            replaced
        } catch (_: Exception) {
            _lastSaveFailed.value = true
            false
        }
    }

    companion object {
        /** S-1：実時刻がガード値よりこの幅を超えて遅れていたら、時計が戻されたとみなして引き戻す。 */
        private const val CLOCK_REBASE_THRESHOLD_MS = 2L * 60 * 60 * 1000

        /** S-3：保持する通知（元に戻す機会）の上限。 */
        private const val MAX_NOTICES = 10

        /** S-4：入力中の保存をまとめる間隔。 */
        private const val SAVE_DEBOUNCE_MS = 400L
    }
}

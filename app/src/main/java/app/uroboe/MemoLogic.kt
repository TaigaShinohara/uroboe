package app.uroboe

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 1メモの本文（質問・答えも同じ）の最大文字数。v0.19.0：1000→3000（長めに書いて止まらないように）。 */
const val MAX_BODY_CHARS = 3000

/** 上限の何字手前から残り字数を出すか。 */
const val MAX_BODY_CHARS_WARN = MAX_BODY_CHARS - 100

/** v0.9.0：メモへの添付ファイル。実体は端末内の attachments フォルダにコピーして保持する。 */
data class Attachment(
    /** 添付ごとの一意ID（英数字のみ）。実ファイル名の元になる。 */
    val id: String,
    /** 元の表示名（例: 写真.jpg、領収書.pdf）。 */
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val addedAt: Long,
    /** 端末内に保存したファイル名（attachments フォルダ内）。 */
    val localName: String,
) {
    val isImage: Boolean get() = mimeType.startsWith("image/")
    val isAudio: Boolean get() = mimeType.startsWith("audio/")
    val isVideo: Boolean get() = mimeType.startsWith("video/")
    val isMedia: Boolean get() = isAudio || isVideo
}

/** v0.9.0：メモの中で使える部品（ブロック）の種類。 */
enum class BlockType { CHECK, TOGGLE, TABS, CARD, COUNTER, CALENDAR, CELLS, PLAYER, PROGRESS, RATING, MEASURE }

data class CheckItem(val text: String, val checked: Boolean = false)

data class TabItem(val title: String, val text: String = "")

/**
 * v0.9.0：メモ内ブロック。種類ごとに使うフィールドだけが意味を持つ（他は既定値）。
 * 状態（チェック・スイッチ・数字・選択タブ・選択日・セル内容）はメモと一緒に保存される。
 */
data class MemoBlock(
    val id: String,
    val type: BlockType,
    /** ラベル／見出し（トグル・カウンター・カード・プレイヤー等）。 */
    val title: String = "",
    /** 本文（カード・トグルの補足など）。 */
    val text: String = "",
    /** CHECK：項目リスト。 */
    val items: List<CheckItem> = emptyList(),
    /** TOGGLE：ON/OFF。 */
    val switchOn: Boolean = false,
    /** TABS：タブ一覧と選択中。 */
    val tabs: List<TabItem> = emptyList(),
    val selectedTab: Int = 0,
    /** COUNTER：現在の数。 */
    val count: Int = 0,
    /** CALENDAR：選んだ日（yyyy-MM-dd）。未選択は null。 */
    val selectedDate: String? = null,
    /** CELLS：表（行×列の文字列）。 */
    val cells: List<List<String>> = emptyList(),
    /** PLAYER：再生する添付のID。 */
    val attachmentId: String? = null,
    /** PROGRESS：進み具合（0〜100）。v0.15.0。 */
    val progress: Int = 0,
    /** RATING：星の評価（0=未評価、1〜5）。v0.15.0。 */
    val rating: Int = 0,
    /** MEASURE：単位（kg・歩・円など）。v0.15.0。 */
    val unit: String = "",
    /** MEASURE：記録した数値の履歴（古い順、最新が末尾）。v0.15.0。 */
    val measureValues: List<Double> = emptyList(),
) {
    /** ホームのカードに出す短い要約（例: ☑ 2/5）。 */
    val summary: String
        get() = when (type) {
            BlockType.CHECK -> {
                val done = items.count { it.checked }
                "☑ $done/${items.size}"
            }
            BlockType.TOGGLE -> if (switchOn) "オン" else "オフ"
            BlockType.TABS -> "見出し ${tabs.size}"
            BlockType.CARD -> "カード"
            BlockType.COUNTER -> "カウンター $count"
            BlockType.CALENDAR -> selectedDate?.let { "📅 " + it.replace("-", "/") } ?: "カレンダー"
            BlockType.CELLS -> "表 ${cells.size}×${cells.maxOfOrNull { it.size } ?: 0}"
            BlockType.PLAYER -> "▶ 音声・動画"
            BlockType.PROGRESS -> "進捗 $progress%"
            BlockType.RATING -> if (rating > 0) "★ $rating" else "評価 まだ"
            BlockType.MEASURE -> measureValues.lastOrNull()?.let {
                MemoLogic.formatMeasure(it) + if (unit.isNotBlank()) " $unit" else ""
            } ?: "数値の記録"
        }
}

/**
 * メモのデータモデル。
 * v0.20.0：書いたメモは「普通のメモ」（lowPriority = true・新しい順）として並ぶ。
 * 「いつかやる」に入れたメモ（lowPriority = false）だけが忘却曲線に乗り、
 * 忘れかけた頃に上部の「そろそろやろう」へ浮かぶ。
 * フィールド名は旧版（上段＝忘却曲線／下段＝自動浮上なし）のまま使い、保存形式は変えない。
 */
data class Memo(
    val id: Long,
    val body: String,
    val question: String? = null,
    val answer: String? = null,
    val createdAt: Long,
    val updatedAt: Long = createdAt,
    /** true のとき「普通のメモ」（忘却曲線に乗らない）。false のとき「いつかやる」。 */
    val lowPriority: Boolean = false,
    /** 普通のメモになった時刻（書いた時刻、または戻した時刻）。普通のメモの並び順に使う。 */
    val lowPriorityAt: Long? = null,
    /** 忘却曲線の現在ステージ（0..6：1時間→1日→3日→7日→14日→30日→60日）。 */
    val reviewStage: Int = 0,
    /** 最後に「まだやらない」（または作成／上段復帰）した時刻（epoch ms）。 */
    val lastReviewedAt: Long = createdAt,
    /** 新規作成または上段復帰で上段に入った時刻。直後15分の最上部維持に使う（0以下で無効）。 */
    val enteredActiveAt: Long = createdAt,
    /** 「そろそろやる」と決めた時刻（v0.4.3）。設定中は上段の最上部に固定される。 */
    val willDoAt: Long? = null,
    /** 節目を越えて「まだやらない」を送った累計回数。 */
    val reunions: Int = 0,
    /** v0.9.0：添付ファイル（写真・その他）。 */
    val attachments: List<Attachment> = emptyList(),
    /** v0.9.0：メモ内ブロック。 */
    val blocks: List<MemoBlock> = emptyList(),
    /** v0.10.1：自動カバーのデザインずらし（［別のデザインにする］で +1 される）。 */
    val coverSeed: Int = 0,
    /**
     * v0.20.1：自動カバーの色・模様を決める固定の鍵。新しいメモは 0（題名に依存しない）。
     * 鍵が無かった旧データは、読み込み時の題名のハッシュを入れて見た目を引き継ぐ。
     * null は「題名から毎回計算する」旧挙動。
     */
    val coverKey: Int? = null,
    /**
     * 書いた日の暦（yyyy-MM-dd）。端末のタイムゾーンが変わっても節目の日がずれないように、
     * 作成時のローカル日付を残す。古いメモには無く、そのときは作成時刻を今のタイムゾーンで読む。
     */
    val createdLocalDate: String? = null,
    /** v0.20.0：「いつかやる？」の提案に一度答えたか（同じメモには二度聞かない）。 */
    val somedayPromptDone: Boolean = false,
) {
    /** v0.20.0：「いつかやる」に入っている（忘却曲線に乗っている）か。 */
    val isSomeday: Boolean get() = !lowPriority
    val isQuiz: Boolean get() = !question.isNullOrBlank() || !answer.isNullOrBlank()
    /** 一覧で見せる題名（質問か本文の最初の空でない行）。本文が空なら添付名→ブロック名の順で補う。 */
    val title: String
        get() {
            val fromText = (if (isQuiz) question.orEmpty() else body)
                .lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
            if (fromText.isNotEmpty()) return fromText
            if (isQuiz) return "クイズメモ"
            attachments.firstOrNull()?.let { return it.fileName }
            blocks.firstOrNull()?.let { b ->
                return b.title.ifBlank { MemoLogic.blockTypeLabel(b.type) }
            }
            return ""
        }
    /** 表示本文（クイズ形式なら答え、通常は本文）。 */
    val displayBody: String get() = if (isQuiz) (answer ?: "") else body
}

/**
 * 純粋ロジック（Android非依存・単体テスト対象）。
 * 時刻はすべて epoch ミリ秒で受け取る。
 */
object MemoLogic {
    const val MINUTE_MS = 60_000L
    const val HOUR_MS = 3_600_000L
    const val DAY_MS = 86_400_000L

    /** 新規作成・上段復帰直後に最上部へ留める猶予時間（15分）。 */
    const val FRESH_WINDOW_MS = 15 * MINUTE_MS

    /**
     * Tier 1（節目到達済み）ソート時の忘却度比率の上限。
     * 2.0（インターバルの2倍以上放置）で頭打ちにし、それ以上は最後に確認してからの
     * 経過が長い（lastReviewedAt が古い）メモを優先することで、短周期メモが長期メモを
     * 押し下げ続ける歪みを防ぐ。
     */
    const val MAX_SORT_RATIO = 2.0

    /**
     * v0.20.0：上部「そろそろやろう」に浮かべる、忘れかけた「いつかやる」メモの最大件数。
     * 普通のメモアプリとしての一覧を押し下げないよう、宣言中（そろそろやる）以外はここまでにする。
     */
    const val MAX_SURFACED = 3

    /** v0.20.0：普通のメモがこの期間そのままなら「いつかやる？」と1件だけ聞く。 */
    const val SOMEDAY_PROMPT_AFTER_MS = 7 * DAY_MS

    /** v0.9.0：添付の上限（1メモあたり件数／1ファイルのバイト数）。 */
    const val MAX_ATTACHMENTS = 10
    const val MAX_ATTACHMENT_BYTES = 25L * 1024 * 1024

    /** v0.9.0：種類ごとの新規ブロックの初期形。 */
    fun newBlock(type: BlockType, id: String): MemoBlock = when (type) {
        BlockType.CHECK -> MemoBlock(id, type, items = listOf(CheckItem(""), CheckItem("")))
        BlockType.TOGGLE -> MemoBlock(id, type, title = "")
        BlockType.TABS -> MemoBlock(id, type, tabs = listOf(TabItem("タブ1"), TabItem("タブ2")))
        BlockType.CARD -> MemoBlock(id, type)
        BlockType.COUNTER -> MemoBlock(id, type)
        BlockType.CALENDAR -> MemoBlock(id, type)
        BlockType.CELLS -> MemoBlock(id, type, cells = listOf(listOf("", ""), listOf("", "")))
        BlockType.PLAYER -> MemoBlock(id, type)
        BlockType.PROGRESS -> MemoBlock(id, type)
        BlockType.RATING -> MemoBlock(id, type)
        BlockType.MEASURE -> MemoBlock(id, type)
    }

    /** v0.15.0：数値の表示（70.0→「70」、68.5→「68.5」、小数第2位まで）。 */
    fun formatMeasure(v: Double): String {
        val scaled = kotlin.math.round(v * 100) / 100
        return if (scaled == kotlin.math.floor(scaled) && kotlin.math.abs(scaled) < 1e15) {
            scaled.toLong().toString()
        } else {
            scaled.toString()
        }
    }

    /** ブロック種の表示名。 */
    fun blockTypeLabel(type: BlockType): String = when (type) {
        BlockType.CHECK -> "チェックボックス"
        BlockType.TOGGLE -> "オン／オフ"
        BlockType.TABS -> "見出しで分ける"
        BlockType.CARD -> "カード"
        BlockType.COUNTER -> "カウンター"
        BlockType.CALENDAR -> "カレンダー"
        BlockType.CELLS -> "表"
        BlockType.PLAYER -> "音声・動画"
        BlockType.PROGRESS -> "進捗バー"
        BlockType.RATING -> "星の評価"
        BlockType.MEASURE -> "数値の記録"
    }

    /** 忘却曲線に沿った再浮上インターバル（1時間・1日・3日・7日・14日・30日・60日）。 */
    val FORGETTING_INTERVALS_MS = listOf(
        HOUR_MS,
        DAY_MS,
        3 * DAY_MS,
        7 * DAY_MS,
        14 * DAY_MS,
        30 * DAY_MS,
        60 * DAY_MS,
    )

    /**
     * v0.23.0：「いつかやる」に入れたメモが最初に戻ってくる段階（3日）。
     * まだ覚えているうちに「忘れかけた頃」と言って出さないよう、1時間・1日の段階は新しく使わない。
     * それより前の段階にいる既存のメモは、今の予定のまま1度浮かび、次からこの段階以降に乗る。
     */
    const val FIRST_SOMEDAY_STAGE = 2

    fun currentIntervalMs(memo: Memo): Long =
        FORGETTING_INTERVALS_MS[memo.reviewStage.coerceIn(0, FORGETTING_INTERVALS_MS.lastIndex)]

    /**
     * 忘却度比率（t / S）。エビングハウス保持率 R = exp(-t/S) と単調に対応し、
     * 値が大きいほど忘れかけている。1.0 以上で次の節目へ到達。
     */
    fun forgettingRatio(memo: Memo, now: Long): Double {
        val elapsed = (now - memo.lastReviewedAt).coerceAtLeast(0L).toDouble()
        return elapsed / currentIntervalMs(memo).toDouble()
    }

    /**
     * v0.19.0：検索。空白で区切った語がすべて含まれるメモに合う（大文字小文字・全角半角の英数は区別しない）。
     * 対象は 本文・質問・答え・添付のファイル名・ブロックの文字（見出し・本文・チェック項目・タブ・表のセル）。
     * 検索は「探す」ための小さな入口で、並び順や浮上には一切影響しない（分類・タグは作らない方針のまま）。
     */
    fun matchesQuery(memo: Memo, query: String): Boolean = SearchQuery(query).matches(memo)

    private val whitespace = Regex("\\s+")
    private fun normalizeForSearch(text: String): String =
        java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFKC)
            .lowercase().replace(whitespace, " ").trim()

    /** 検索語の正規化は一度だけ。抜粋は画面に入る候補の分だけ作る。 */
    internal class SearchQuery(query: String) {
        private val tokens = normalizeForSearch(query).split(' ').filter { it.isNotEmpty() }

        private fun fields(memo: Memo): Sequence<String> = sequence {
            yield(memo.body)
            memo.question?.let { yield(it) }
            memo.attachments.forEach { yield(it.fileName) }
            memo.blocks.forEach { block ->
                yield(block.title)
                yield(block.text)
                block.items.forEach { yield(it.text) }
                block.tabs.forEach { yield(it.title); yield(it.text) }
                block.cells.forEach { yieldAll(it) }
            }
        }

        fun matches(memo: Memo): Boolean {
            if (tokens.isEmpty()) return true
            val body = if (memo.blocks.isEmpty() && memo.attachments.isEmpty() && !memo.isQuiz) memo.body
                else fields(memo).plus(memo.answer.orEmpty()).joinToString(" ")
            val text = normalizeForSearch(body)
            return tokens.all(text::contains)
        }

        fun excerpt(memo: Memo): String? {
            if (tokens.isEmpty()) return null
            val title = normalizeForSearch(memo.title)
            val needle = tokens.firstOrNull { it !in title.take(20) } ?: return null
            for (field in fields(memo)) {
                if (field.isBlank()) continue
                for (line in field.lineSequence()) {
                    val trimmed = line.trim()
                    val index = normalizeForSearch(trimmed).indexOf(needle)
                    if (index < 0) continue
                    // 正規化で幅や文字数が変わっても原文を表示する。
                    val position = trimmed.indexOf(needle, ignoreCase = true)
                    if (position < 0 && index > 20) return "「$needle」に一致"
                    val start = (position - 12).coerceAtLeast(0)
                    return if (start == 0) trimmed else "…" + trimmed.drop(start)
                }
            }
            // 答えは詳細で明示的に開くまで、読み上げにも載せない。
            return if (memo.isQuiz) "答えに一致" else null
        }
    }

    /** 忘却曲線の節目に到達し、「忘れかけ」として上へ浮かぶべき状態か。 */
    fun isDueForReview(memo: Memo, now: Long): Boolean =
        !memo.lowPriority && forgettingRatio(memo, now) >= 1.0

    /** 作成・上段復帰直後の猶予時間内か（明示的な「まだやらない」後は false）。 */
    fun isFresh(memo: Memo, now: Long): Boolean {
        if (memo.lowPriority || memo.reviewStage > FIRST_SOMEDAY_STAGE || memo.enteredActiveAt <= 0L) return false
        if (memo.lastReviewedAt != memo.enteredActiveAt) return false
        val elapsed = (now - memo.enteredActiveAt).coerceAtLeast(0L)
        return elapsed < FRESH_WINDOW_MS
    }

    /**
     * 上段（「そろそろやろう」）の並び順：
     * 1. 作成・復帰直後（15分以内・未送り）：すぐ確認できるよう最上部（新しい順）
     * 2. 忘却曲線の節目に到達済み（forgettingRatio >= 1.0）：
     *    上限2.0で頭打ちした忘却度比率の降順、同率時は lastReviewedAt が古い順
     * 3. 次の節目待ち：節目に近い順（forgettingRatio 降順）
     */
    fun sortActiveByForgettingCurve(memos: List<Memo>, now: Long): List<Memo> =
        memos.filter { !it.lowPriority }
            .sortedWith { a, b ->
                val tierA = tierOf(a, now)
                val tierB = tierOf(b, now)
                if (tierA != tierB) return@sortedWith tierA.compareTo(tierB)
                when (tierA) {
                    -1 -> {
                        // 「そろそろやる」宣言中：決めた順ではなく新しい宣言を上に
                        val c = (b.willDoAt ?: 0L).compareTo(a.willDoAt ?: 0L)
                        if (c != 0) c else b.id.compareTo(a.id)
                    }
                    0 -> {
                        val c = b.enteredActiveAt.compareTo(a.enteredActiveAt)
                        if (c != 0) c else b.id.compareTo(a.id)
                    }
                    1 -> {
                        val ratioA = forgettingRatio(a, now).coerceAtMost(MAX_SORT_RATIO)
                        val ratioB = forgettingRatio(b, now).coerceAtMost(MAX_SORT_RATIO)
                        val c = ratioB.compareTo(ratioA)
                        if (c != 0) c else {
                            val r = a.lastReviewedAt.compareTo(b.lastReviewedAt)
                            if (r != 0) r else a.createdAt.compareTo(b.createdAt)
                        }
                    }
                    else -> {
                        val c = forgettingRatio(b, now).compareTo(forgettingRatio(a, now))
                        if (c != 0) c else b.createdAt.compareTo(a.createdAt)
                    }
                }
            }

    private fun tierOf(memo: Memo, now: Long): Int = when {
        memo.willDoAt != null && !memo.lowPriority -> -1
        isFresh(memo, now) -> 0
        isDueForReview(memo, now) -> 1
        else -> 2
    }

    /** 「そろそろやる」と決める（v0.4.3）。上段の最上部に固定される。 */
    fun setWillDo(memo: Memo, now: Long): Memo {
        if (memo.lowPriority) return memo
        return memo.copy(willDoAt = now, updatedAt = now)
    }

    /**
     * 詳細画面に出す「寝かせ具合」の一言（v0.4.3）。
     * 普通のメモでは null（忘却曲線に乗っていないので出さない）。
     */
    fun dueStatusLabel(memo: Memo, now: Long): String? {
        if (memo.lowPriority) return null
        if (memo.willDoAt != null) return "「そろそろやる」に決めたメモ"
        val interval = currentIntervalMs(memo)
        val elapsed = (now - memo.lastReviewedAt).coerceAtLeast(0L)
        return when {
            elapsed >= interval -> "忘れかけています"
            else -> {
                val remain = interval - elapsed
                when {
                    remain < HOUR_MS -> "もうすぐ浮かびます"
                    remain < DAY_MS -> "あと${ceilDiv(remain, HOUR_MS)}時間で浮かびます"
                    else -> "あと${ceilDiv(remain, DAY_MS)}日で浮かびます"
                }
            }
        }
    }

    private fun ceilDiv(value: Long, unit: Long): Long = (value + unit - 1) / unit

    /** 普通のメモの並び順：新しい順（書いた時刻、または普通のメモに戻した時刻）。 */
    fun sortNormal(memos: List<Memo>): List<Memo> =
        memos.filter { it.lowPriority }
            .sortedWith(
                compareByDescending<Memo> { it.lowPriorityAt ?: it.updatedAt }
                    .thenByDescending { it.id }
            )

    /**
     * 明示的な「まだやらない」操作（長押しメニューまたは詳細画面の［まだやらない］）。
     * 閲覧・編集だけでは呼ばれない。
     * - 節目到達済みなら次のインターバルへ進み、reunions を加算する。
     * - 節目未到達なら現在ステージのまま計測起点を now に更新し、Fresh 猶予は解除する。
     */
    fun deferToNextStage(memo: Memo, now: Long): Memo {
        if (memo.lowPriority) return memo
        return if (forgettingRatio(memo, now) >= 1.0) {
            memo.copy(
                reviewStage = (memo.reviewStage + 1).coerceIn(FIRST_SOMEDAY_STAGE, FORGETTING_INTERVALS_MS.lastIndex),
                lastReviewedAt = now,
                enteredActiveAt = 0L,
                willDoAt = null,
                reunions = memo.reunions + 1,
                updatedAt = now,
            )
        } else {
            memo.copy(
                reviewStage = memo.reviewStage.coerceAtLeast(FIRST_SOMEDAY_STAGE),
                lastReviewedAt = now,
                enteredActiveAt = 0L,
                willDoAt = null,
                updatedAt = now,
            )
        }
    }

    /** 「いつかやる」から普通のメモへ戻す。忘却曲線から外れ、普通のメモの先頭に並ぶ。 */
    fun toNormalMemo(memo: Memo, now: Long): Memo =
        memo.copy(
            lowPriority = true,
            lowPriorityAt = now,
            willDoAt = null,
            updatedAt = now,
        )

    /** 「そろそろやる」の固定だけを外す。忘却曲線の段階と起点は動かさない。 */
    fun clearWillDo(memo: Memo, now: Long): Memo = memo.copy(willDoAt = null, updatedAt = now)

    // ---- 操作の結果として返す言葉。入口（カード・長押し・詳細・提案）によらず、ここの文面を使う ----

    /** 「まだやらない」の結果。次に戻ってくる時期を返す。渡した時刻だけで次の間隔を決める。 */
    fun deferResultLabel(memo: Memo, now: Long): String =
        "わかりました。${intervalShortLabel(currentIntervalMs(deferToNextStage(memo, now)))}後に、また浮かびます"

    /** 「いつかやるへ」の結果。戻ってくる時期を返す。 */
    val somedayResultLabel: String
        get() = "預かりました。${intervalShortLabel(FORGETTING_INTERVALS_MS[FIRST_SOMEDAY_STAGE])}後に浮かびます"

    const val WILL_DO_RESULT = "「そろそろやる」に決めました"
    const val CLEAR_WILL_DO_RESULT = "上から外しました"
    const val NORMAL_RESULT = "普通のメモに戻しました"
    fun somedayOffer(memo: Memo): String {
        val title = memo.title.let { if (it.length <= 14) it else it.take(14).trimEnd { c -> c.isHighSurrogate() } + "…" }
        return "「$title」を3日後にまた見ますか？"
    }

    /** 「やった」の結果。いつの自分の「いつか」が終わったのかを返す。 */
    fun completeResultLabel(memo: Memo, now: Long): String {
        val days = (now - memo.createdAt) / DAY_MS
        return if (memo.isSomeday && days >= 1) "おつかれさま。${days}日前の「いつか」ができました"
        else "おつかれさま。ひとつ片づきました"
    }

    fun intervalShortLabel(ms: Long): String = when {
        ms < HOUR_MS -> "${(ms / MINUTE_MS).coerceAtLeast(1)}分"
        ms < DAY_MS -> "${ms / HOUR_MS}時間"
        else -> "${ms / DAY_MS}日"
    }

    /** 「いつかやる」に入れる（普通のメモから／再会から）。宣言は外し、最初の段階から数え直す。 */
    fun toSomedayBox(memo: Memo, now: Long): Memo =
        memo.copy(
            lowPriority = false,
            lowPriorityAt = null,
            reviewStage = FIRST_SOMEDAY_STAGE,
            lastReviewedAt = now,
            enteredActiveAt = now,
            willDoAt = null,
            somedayPromptDone = true,
            updatedAt = now,
        )

    /**
     * v0.20.0：上部「そろそろやろう」に浮かべるメモ（忘却曲線順）。
     * 「そろそろやる」宣言中はすべて、忘れかけ（節目到達）は [MAX_SURFACED] 件まで。
     * 入れた直後（15分）のメモは浮かべず、「いつかやる」の先頭に置く。
     */
    fun surfacedSomeday(sortedSomeday: List<Memo>, now: Long): List<Memo> {
        val declared = sortedSomeday.filter { it.willDoAt != null }
        val due = sortedSomeday
            .filter { it.willDoAt == null && !isFresh(it, now) && isDueForReview(it, now) }
            .take(MAX_SURFACED)
        return declared + due
    }

    /**
     * v0.20.0：「いつかやる？」と聞く普通のメモを1件選ぶ（無ければ null）。
     * - 普通のメモになってから、そして最後に手を入れてから [SOMEDAY_PROMPT_AFTER_MS] 以上たったもの
     * - 一度答えたメモには二度聞かない。1日に答えるのは1回まで（[answeredToday] なら出さない）
     * - 候補が複数なら、いちばん新しいもの（まだ気持ちが残っていそうなもの）
     */
    fun somedayPromptCandidate(memos: List<Memo>, now: Long, answeredToday: Boolean): Memo? {
        if (answeredToday) return null
        return memos
            .asSequence()
            .filter { it.lowPriority && !it.somedayPromptDone }
            .filter { now - (it.lowPriorityAt ?: it.createdAt) >= SOMEDAY_PROMPT_AFTER_MS }
            .filter { now - it.updatedAt >= SOMEDAY_PROMPT_AFTER_MS }
            .maxWithOrNull(compareBy<Memo> { it.lowPriorityAt ?: it.createdAt }.thenBy { it.id })
    }

    /** v0.23.0：戻ってきたメモに添える、いつの自分が書いたか。 */
    fun writtenLabel(memo: Memo, now: Long): String {
        val elapsed = elapsedLabel(memo.createdAt, now)
        return if (elapsed == "たった今") "たった今書いた" else "${elapsed}に書いた"
    }

    /** v0.20.0：普通のメモのカードに出す経過（◯日前に書いた／◯日前に戻した）。 */
    fun normalElapsedLabel(memo: Memo, now: Long): String {
        val at = memo.lowPriorityAt
        val (from, verb) = if (at != null && at - memo.createdAt > MINUTE_MS) at to "戻した" else memo.createdAt to "書いた"
        val elapsed = elapsedLabel(from, now)
        return if (elapsed == "たった今") "たった今$verb" else "${elapsed}に$verb"
    }

    // ---- v0.7.3：「きょうの再会」（暦が供給する、もう1つの開く理由） ----

    /** 再会の節目の種類。優先順位は YEAR > HALF_YEAR > DAYS_100。 */
    enum class ReunionKind { DAYS_100, HALF_YEAR, YEAR }

    /**
     * 今日が節目に当たるメモ1件分の再会情報。
     * [message] は責めず、「戻ってきた」を祝う側に倒した一言（共通思想③）。
     */
    data class Reunion(
        val memo: Memo,
        val kind: ReunionKind,
        val years: Int = 0,
    ) {
        val message: String
            get() = when (kind) {
                ReunionKind.DAYS_100 -> "100日前のきみが書いたメモだよ。おかえり。"
                ReunionKind.HALF_YEAR -> "半年前のきみが書いたメモだよ。おかえり。"
                ReunionKind.YEAR ->
                    if (years <= 1) "1年前の今日、きみが書いたメモだよ。おかえり。"
                    else "${years}年前の今日、きみが書いたメモだよ。おかえり。"
            }
    }

    /**
     * 今日、暦の節目（書いてから100日／半年／○年目の同じ日）を迎えたメモを最大1件選ぶ。
     * - 対象は「いつかやる」のメモだけ。普通のメモ（旧・自動浮上なしの下段）は対象にしない。
     * - 節目が重なったら強い節目を優先し、同種なら古いメモを優先する。
     * - 節目は「その日だけ」当たる。翌日には自然に消え、残って責めることはしない（共通思想③④）。
     */
    fun reunionOfToday(
        memos: List<Memo>,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        dismissed: Set<String> = emptySet(),
    ): Reunion? {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        var best: Reunion? = null
        for (memo in memos) {
            if (memo.lowPriority || memo.willDoAt != null) continue
            if (reunionDismissKey(memo, now, zone) in dismissed) continue
            val created = writtenLocalDate(memo, zone)
            val years = today.year - created.year
            val candidate = when {
                years >= 1 && created.plusYears(years.toLong()) == today ->
                    Reunion(memo, ReunionKind.YEAR, years)
                created.plusMonths(6) == today ->
                    Reunion(memo, ReunionKind.HALF_YEAR)
                created.plusDays(100) == today ->
                    Reunion(memo, ReunionKind.DAYS_100)
                else -> null
            } ?: continue
            val current = best
            if (current == null || isStrongerReunion(candidate, current)) {
                best = candidate
            }
        }
        return best
    }

    private fun reunionRank(reunion: Reunion): Int = when (reunion.kind) {
        ReunionKind.YEAR -> 3
        ReunionKind.HALF_YEAR -> 2
        ReunionKind.DAYS_100 -> 1
    }

    private fun isStrongerReunion(candidate: Reunion, current: Reunion): Boolean {
        val rankC = reunionRank(candidate)
        val rankK = reunionRank(current)
        if (rankC != rankK) return rankC > rankK
        if (candidate.years != current.years) return candidate.years > current.years
        return candidate.memo.createdAt < current.memo.createdAt
    }

    /** 書いた日。保存してある暦があればそれを使い、無ければ作成時刻を今のタイムゾーンで読む。 */
    fun writtenLocalDate(memo: Memo, zone: ZoneId): LocalDate {
        val stored = memo.createdLocalDate
        if (!stored.isNullOrBlank()) {
            runCatching { LocalDate.parse(stored) }.getOrNull()?.let { return it }
        }
        return Instant.ofEpochMilli(memo.createdAt).atZone(zone).toLocalDate()
    }

    /** 「とじる」の記録キー（メモID＋日付）。日付が変わればキーが変わり、過去の閉じ方は残らない。 */
    fun reunionDismissKey(memo: Memo, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return "${memo.id}@$today"
    }

    fun elapsedLabel(fromMs: Long, now: Long): String {
        val diff = (now - fromMs).coerceAtLeast(0L)
        return when {
            diff < MINUTE_MS -> "たった今"
            diff < HOUR_MS -> "${diff / MINUTE_MS}分前"
            diff < DAY_MS -> "${diff / HOUR_MS}時間前"
            else -> "${diff / DAY_MS}日前"
        }
    }
}

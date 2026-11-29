package app.uroboe

/** 画面検証用の固定データ。時刻は NOW を基準に相対で作る（実行日に依存しない）。 */
object TestFixtures {
    /** 固定の「現在」: 2027-01-15T00:00:00Z 相当の任意の固定点 */
    const val NOW: Long = 1_800_000_000_000L

    private const val HOUR = 3_600_000L
    private const val DAY = 24 * HOUR

    fun willDoMemo() = Memo(
        id = 1L,
        body = "Devinの契約をどうするか決める",
        createdAt = NOW - 2 * DAY,
        lastReviewedAt = NOW - 2 * DAY,
        enteredActiveAt = NOW - 2 * DAY,
        reviewStage = 1,
        willDoAt = NOW - HOUR,
    )

    fun dueMemo() = Memo(
        id = 2L,
        body = "確定申告の領収書をまとめる",
        createdAt = NOW - 2 * DAY,
        lastReviewedAt = NOW - 2 * DAY,
        enteredActiveAt = NOW - 2 * DAY,
        reviewStage = 0,
    )

    fun freshMemo() = Memo(
        id = 3L,
        body = "新しいメモのかたちを考える",
        createdAt = NOW - 5 * 60_000L,
        lastReviewedAt = NOW - 5 * 60_000L,
        enteredActiveAt = NOW - 5 * 60_000L,
        reviewStage = 0,
    )

    fun waitingMemo() = Memo(
        id = 4L,
        body = "読みかけの本の続きを読む\n第3章から。付箋のところ。\n感想をメモして、\n来週また読み返す。",
        createdAt = NOW - 3 * HOUR,
        lastReviewedAt = NOW - 3 * HOUR,
        enteredActiveAt = NOW - 3 * HOUR,
        reviewStage = 2,
    )

    fun somedayMemo() = Memo(
        id = 5L,
        body = "いつか行きたい温泉リストを作る\n草津と別府は外せない。\n雪の季節に行きたい。",
        createdAt = NOW - 10 * DAY,
        lastReviewedAt = NOW - 10 * DAY,
        lowPriority = true,
        lowPriorityAt = NOW - DAY,
    )

    /** v0.7.3：ちょうど100日前（NOW 基準）に書かれたメモ。再会カードの節目に当たる。 */
    fun reunionMemo() = Memo(
        id = 6L,
        body = "確定申告の控えを机の引き出しにしまう",
        createdAt = NOW - 100 * DAY,
        lastReviewedAt = NOW - 10 * DAY,
        enteredActiveAt = NOW - 100 * DAY,
        reviewStage = 3,
    )

    /** v0.9.0：写真添付＋ブロック（チェック／カウンター）つきメモ。 */
    fun attachmentMemo() = Memo(
        id = 7L,
        body = "旅行の持ち物を確認する",
        createdAt = NOW - 3 * HOUR,
        lastReviewedAt = NOW - 3 * HOUR,
        enteredActiveAt = NOW - 3 * HOUR,
        reviewStage = 2,
        attachments = listOf(
            Attachment("ax1", "パスポート.jpg", "image/jpeg", 2048L, NOW - 3 * HOUR, "ax1.jpg"),
            Attachment("ax2", "旅程.pdf", "application/pdf", 4096L, NOW - 3 * HOUR, "ax2.pdf"),
        ),
        blocks = listOf(
            MemoBlock("bb1", BlockType.CHECK, items = listOf(CheckItem("充電器", true), CheckItem("薬", false))),
            MemoBlock("bb2", BlockType.COUNTER, title = "両替", count = 3),
        ),
    )

    /** v0.9.0：ファイルだけの添付メモ（チップ表示の確認用）。 */
    fun fileOnlyMemo() = Memo(
        id = 8L,
        body = "契約書を確認する",
        createdAt = NOW - 5 * HOUR,
        lastReviewedAt = NOW - 5 * HOUR,
        enteredActiveAt = NOW - 5 * HOUR,
        reviewStage = 2,
        attachments = listOf(
            Attachment("ax3", "契約書.pdf", "application/pdf", 8192L, NOW - 5 * HOUR, "ax3.pdf"),
        ),
    )

    fun sampleMemos() = listOf(willDoMemo(), dueMemo(), freshMemo(), waitingMemo(), somedayMemo())
}

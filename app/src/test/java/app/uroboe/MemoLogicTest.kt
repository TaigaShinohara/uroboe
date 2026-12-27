package app.uroboe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class MemoLogicTest {
    private val t0 = 1_700_000_000_000L
    private val min = MemoLogic.MINUTE_MS
    private val hour = MemoLogic.HOUR_MS
    private val day = MemoLogic.DAY_MS

    private fun memo(
        id: Long = 1L,
        body: String = "テストメモ",
        createdAt: Long = t0,
        lowPriority: Boolean = false,
        lowPriorityAt: Long? = null,
        reviewStage: Int = 0,
        lastReviewedAt: Long = createdAt,
        enteredActiveAt: Long = createdAt,
        reunions: Int = 0,
    ) = Memo(
        id = id,
        body = body,
        createdAt = createdAt,
        updatedAt = createdAt,
        lowPriority = lowPriority,
        lowPriorityAt = lowPriorityAt,
        reviewStage = reviewStage,
        lastReviewedAt = lastReviewedAt,
        enteredActiveAt = enteredActiveAt,
        reunions = reunions,
    )

    @Test
    fun freshMemoStaysAtTopThenBecomesDueAtOneHour() {
        val fresh = memo(id = 1L, createdAt = t0 + 50 * min)
        val waiting = memo(id = 2L, createdAt = t0, reviewStage = 1, lastReviewedAt = t0 + 10 * min)
        val due = memo(id = 3L, createdAt = t0 - 2 * hour, lastReviewedAt = t0 - 2 * hour)
        val now = t0 + 55 * min // fresh is 5m old (< 15m), due is ~3h old (>= 1h), waiting is 45m/24h

        val sorted = MemoLogic.sortActiveByForgettingCurve(listOf(waiting, due, fresh), now)
        assertEquals(listOf(1L, 3L, 2L), sorted.map { it.id })
    }

    @Test
    fun dueMemosSortWithRatioCapSoLongNeglectedMemosSurface() {
        // stage 0 (1h): 1d elapsed -> ratio 24.0 capped to 2.0, lastReviewedAt = t0 - 1d
        val shortNeglected = memo(id = 1L, createdAt = t0 - day, reviewStage = 0)
        // stage 5 (30d): 60d elapsed -> ratio 2.0 capped to 2.0, lastReviewedAt = t0 - 60d
        val longNeglected = memo(id = 2L, createdAt = t0 - 60 * day, reviewStage = 5)
        // stage 1 (1d): 36h elapsed -> ratio 1.5 (< 2.0)
        val moderateDue = memo(id = 3L, createdAt = t0 - 36 * hour, reviewStage = 1)

        val sorted = MemoLogic.sortActiveByForgettingCurve(
            listOf(moderateDue, shortNeglected, longNeglected),
            t0,
        )
        // 同じ cap 2.0 同士では長く放置された stage 5 が最上位、次が stage 0、次が ratio 1.5
        assertEquals(listOf(2L, 1L, 3L), sorted.map { it.id })
    }

    @Test
    fun waitingMemosSortClosestToNextMilestoneFirst() {
        val closer = memo(id = 1L, createdAt = t0 - 20 * hour, reviewStage = 1)
        val newer = memo(id = 2L, createdAt = t0 - 2 * hour, reviewStage = 1)

        val sorted = MemoLogic.sortActiveByForgettingCurve(listOf(newer, closer), t0)
        assertEquals(listOf(1L, 2L), sorted.map { it.id })
    }

    @Test
    fun lowPriorityMemosExcludedFromActiveAndSortedInSomeday() {
        val active = memo(id = 1L, createdAt = t0)
        val lowOld = memo(id = 2L, createdAt = t0, lowPriority = true, lowPriorityAt = t0 + hour)
        val lowNew = memo(id = 3L, createdAt = t0, lowPriority = true, lowPriorityAt = t0 + 2 * hour)

        assertEquals(listOf(1L), MemoLogic.sortActiveByForgettingCurve(listOf(active, lowOld, lowNew), t0 + 3 * hour).map { it.id })
        assertEquals(listOf(3L, 2L), MemoLogic.sortNormal(listOf(active, lowOld, lowNew)).map { it.id })
    }

    @Test
    fun deferToNextStageAdvancesOnlyAtMilestoneAndClearsFreshWithoutReentry() {
        var m = memo(createdAt = t0)
        assertTrue(MemoLogic.isFresh(m, t0 + 5 * min))

        // 30分後（未到達）に明示的に「またあとで」を押すと、最初の段階（3日）で起点更新し Fresh へは戻らない
        m = MemoLogic.deferToNextStage(m, t0 + 30 * min)
        assertEquals(MemoLogic.FIRST_SOMEDAY_STAGE, m.reviewStage)
        assertEquals(t0 + 30 * min, m.lastReviewedAt)
        assertEquals(0, m.reunions)
        assertFalse(MemoLogic.isFresh(m, t0 + 31 * min))

        // 3日経過後に「またあとで」を押すと次（7日）へ進む
        val intervals = listOf(3 * day, 7 * day, 14 * day, 30 * day)
        var cursor = t0 + 30 * min
        for ((idx, interval) in intervals.withIndex()) {
            cursor += interval
            m = MemoLogic.deferToNextStage(m, cursor)
            assertEquals(MemoLogic.FIRST_SOMEDAY_STAGE + idx + 1, m.reviewStage)
            assertEquals(idx + 1, m.reunions)
        }
        // 最大ステージ（60日）を超えない
        cursor += 60 * day
        m = MemoLogic.deferToNextStage(m, cursor)
        assertEquals(MemoLogic.FORGETTING_INTERVALS_MS.lastIndex, m.reviewStage)
    }

    @Test
    fun moveToSomedayAndBackToActiveRestoresFresh() {
        val m = memo(createdAt = t0, reviewStage = 3, enteredActiveAt = 0L)
        val someday = MemoLogic.toNormalMemo(m, t0 + day)
        assertTrue(someday.lowPriority)
        assertEquals(t0 + day, someday.lowPriorityAt)

        val restored = MemoLogic.toSomedayBox(someday, t0 + 2 * day)
        assertFalse(restored.lowPriority)
        assertNull(restored.lowPriorityAt)
        assertEquals(MemoLogic.FIRST_SOMEDAY_STAGE, restored.reviewStage)
        assertEquals(t0 + 2 * day, restored.lastReviewedAt)
        assertEquals(t0 + 2 * day, restored.enteredActiveAt)
        assertTrue(MemoLogic.isFresh(restored, t0 + 2 * day))
    }

    @Test
    fun titleSkipsLeadingBlankLines() {
        val m = memo().copy(body = "\n\n一行目が題名\n二行目")
        assertEquals("一行目が題名", m.title)
    }

    // ---- v0.7.3：きょうの再会 ----

    private fun atNoon(date: LocalDate): Long =
        date.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    @Test
    fun reunionHits100DaysMilestone() {
        val created = LocalDate.of(2023, 8, 6)
        val today = LocalDate.of(2023, 11, 14) // ちょうど100日後
        val m = memo(id = 1L, createdAt = atNoon(created))
        val reunion = MemoLogic.reunionOfToday(listOf(m), atNoon(today), ZoneOffset.UTC)
        assertEquals(MemoLogic.ReunionKind.DAYS_100, reunion?.kind)
        assertEquals("100日前のきみが書いたメモだよ。おかえり。", reunion?.message)
    }

    @Test
    fun reunionHitsHalfYearAndYearAnniversaries() {
        val today = LocalDate.of(2023, 11, 14)
        val half = memo(id = 1L, createdAt = atNoon(LocalDate.of(2023, 5, 14)))
        assertEquals(
            MemoLogic.ReunionKind.HALF_YEAR,
            MemoLogic.reunionOfToday(listOf(half), atNoon(today), ZoneOffset.UTC)?.kind,
        )
        val oneYear = memo(id = 2L, createdAt = atNoon(LocalDate.of(2022, 11, 14)))
        val r1 = MemoLogic.reunionOfToday(listOf(oneYear), atNoon(today), ZoneOffset.UTC)
        assertEquals(MemoLogic.ReunionKind.YEAR, r1?.kind)
        assertEquals(1, r1?.years)
        val twoYears = memo(id = 3L, createdAt = atNoon(LocalDate.of(2021, 11, 14)))
        val r2 = MemoLogic.reunionOfToday(listOf(twoYears), atNoon(today), ZoneOffset.UTC)
        assertEquals(2, r2?.years)
        assertEquals("2年前の今日、きみが書いたメモだよ。おかえり。", r2?.message)
    }

    @Test
    fun reunionPrefersStrongerMilestoneThenOlderMemo() {
        val today = LocalDate.of(2023, 11, 14)
        val hundredDays = memo(id = 1L, createdAt = atNoon(LocalDate.of(2023, 8, 6)))
        val oneYear = memo(id = 2L, createdAt = atNoon(LocalDate.of(2022, 11, 14)))
        val picked = MemoLogic.reunionOfToday(listOf(hundredDays, oneYear), atNoon(today), ZoneOffset.UTC)
        assertEquals(2L, picked?.memo?.id)

        // 同種（100日）が2件なら、古いメモを優先する
        val older = memo(id = 3L, createdAt = atNoon(LocalDate.of(2023, 8, 6)).minus(3_600_000L))
        val picked2 = MemoLogic.reunionOfToday(listOf(hundredDays, older), atNoon(today), ZoneOffset.UTC)
        assertEquals(3L, picked2?.memo?.id)
    }

    @Test
    fun reunionSkipsSomedayAndNonMilestoneDays() {
        val today = LocalDate.of(2023, 11, 14)
        val someday = memo(
            id = 1L,
            createdAt = atNoon(LocalDate.of(2023, 8, 6)),
            lowPriority = true,
            lowPriorityAt = atNoon(LocalDate.of(2023, 9, 1)),
        )
        // 下段（自動浮上なし）は節目でも対象にしない
        assertNull(MemoLogic.reunionOfToday(listOf(someday), atNoon(today), ZoneOffset.UTC))
        // 節目の前日・翌日は当たらない（その日だけ届く）
        val m = memo(id = 2L, createdAt = atNoon(LocalDate.of(2023, 8, 6)))
        assertNull(MemoLogic.reunionOfToday(listOf(m), atNoon(today.minusDays(1)), ZoneOffset.UTC))
        assertNull(MemoLogic.reunionOfToday(listOf(m), atNoon(today.plusDays(1)), ZoneOffset.UTC))
    }

    @Test
    fun reunionDismissKeyEmbedsMemoAndDate() {
        val m = memo(id = 9L, createdAt = t0)
        val keyToday = MemoLogic.reunionDismissKey(m, atNoon(LocalDate.of(2023, 11, 14)), ZoneOffset.UTC)
        val keyTomorrow = MemoLogic.reunionDismissKey(m, atNoon(LocalDate.of(2023, 11, 15)), ZoneOffset.UTC)
        assertEquals("9@2023-11-14", keyToday)
        assertTrue(keyToday != keyTomorrow)
    }

    @Test
    fun moveToActiveClearsWillDoPin() {
        val pinned = memo(createdAt = t0, reviewStage = 4, enteredActiveAt = 0L).copy(willDoAt = t0 + hour)
        val restarted = MemoLogic.toSomedayBox(pinned, t0 + 2 * day)
        assertNull(restarted.willDoAt)
        assertEquals(MemoLogic.FIRST_SOMEDAY_STAGE, restarted.reviewStage)
        assertEquals(t0 + 2 * day, restarted.lastReviewedAt)
        assertTrue(MemoLogic.isFresh(restarted, t0 + 2 * day))
    }

    @Test
    fun clearWillDoKeepsTheForgettingClock() {
        val pinned = memo(createdAt = t0, reviewStage = 2, lastReviewedAt = t0 + hour).copy(willDoAt = t0 + 2 * hour)
        val cleared = MemoLogic.clearWillDo(pinned, t0 + 3 * hour)
        assertNull(cleared.willDoAt)
        assertEquals(2, cleared.reviewStage)
        assertEquals(t0 + hour, cleared.lastReviewedAt)
    }

    @Test
    fun reunionSkipsDismissedMemoAndKeepsTheNextOne() {
        val today = LocalDate.of(2024, 6, 1)
        val now = atNoon(today)
        val yearMemo = memo(id = 1L, createdAt = atNoon(LocalDate.of(2023, 6, 1)))
        val halfMemo = memo(id = 2L, createdAt = atNoon(LocalDate.of(2023, 12, 1)))
        val best = MemoLogic.reunionOfToday(listOf(halfMemo, yearMemo), now, ZoneOffset.UTC)
        assertEquals(1L, best?.memo?.id)
        val key = MemoLogic.reunionDismissKey(yearMemo, now, ZoneOffset.UTC)
        val next = MemoLogic.reunionOfToday(
            listOf(halfMemo, yearMemo), now, ZoneOffset.UTC, dismissed = setOf(key),
        )
        assertEquals(2L, next?.memo?.id)
        assertEquals(MemoLogic.ReunionKind.HALF_YEAR, next?.kind)
    }

    @Test
    fun leapDayAnniversaryFallsOnFebruary28() {
        val memo = memo(id = 3L, createdAt = atNoon(LocalDate.of(2024, 2, 29)))
            .copy(createdLocalDate = "2024-02-29")
        val feb28 = MemoLogic.reunionOfToday(
            listOf(memo), atNoon(LocalDate.of(2025, 2, 28)), ZoneOffset.UTC,
        )
        val mar1 = MemoLogic.reunionOfToday(
            listOf(memo), atNoon(LocalDate.of(2025, 3, 1)), ZoneOffset.UTC,
        )
        assertEquals(MemoLogic.ReunionKind.YEAR, feb28?.kind)
        assertNull(mar1)
    }

    @Test
    fun storedLocalDateDoesNotMoveWhenZoneChanges() {
        val memo = memo(id = 4L, createdAt = atNoon(LocalDate.of(2024, 8, 5)))
            .copy(createdLocalDate = "2024-08-06")
        val tokyoMorning = java.time.ZonedDateTime.of(
            2025, 8, 6, 0, 30, 0, 0, java.time.ZoneId.of("Asia/Tokyo"),
        ).toInstant().toEpochMilli()
        val reunion = MemoLogic.reunionOfToday(
            listOf(memo), tokyoMorning, java.time.ZoneId.of("Asia/Tokyo"),
        )
        assertEquals(MemoLogic.ReunionKind.YEAR, reunion?.kind)
        // 同じ瞬間でも UTC ではまだ 8月5日。書いた日（8月6日）は動かさない。
        assertNull(MemoLogic.reunionOfToday(listOf(memo), tokyoMorning, ZoneOffset.UTC))
        val utcAnniversary = atNoon(LocalDate.of(2025, 8, 6))
        assertEquals(
            MemoLogic.ReunionKind.YEAR,
            MemoLogic.reunionOfToday(listOf(memo), utcAnniversary, ZoneOffset.UTC)?.kind,
        )
    }

    @Test
    fun deferResultLabelUsesTheSameClockForHomeAndDetail() {
        val waiting = memo(createdAt = t0, reviewStage = 2, lastReviewedAt = t0)
        assertEquals("わかりました。3日後に、また浮かびます", MemoLogic.deferResultLabel(waiting, t0 + 30 * min))
        assertEquals("わかりました。7日後に、また浮かびます", MemoLogic.deferResultLabel(waiting, t0 + 3 * day))
        val pinned = waiting.copy(willDoAt = t0 + min)
        assertEquals("わかりました。7日後に、また浮かびます", MemoLogic.deferResultLabel(pinned, t0 + 3 * day))
        // 1時間・1日の段階にいる既存のメモも、次は3日以上あける
        val old = memo(createdAt = t0, reviewStage = 0, lastReviewedAt = t0)
        assertEquals("わかりました。3日後に、また浮かびます", MemoLogic.deferResultLabel(old, t0 + 2 * hour))
    }

    @Test
    fun newSomedayMemoStaysAwayUntilItIsAlmostForgotten() {
        val boxed = MemoLogic.toSomedayBox(memo(lowPriority = true, lowPriorityAt = t0), t0)
        assertFalse(MemoLogic.isDueForReview(boxed, t0 + 2 * day))
        assertTrue(MemoLogic.isDueForReview(boxed, t0 + 3 * day))
        assertEquals("あと3日で浮かびます", MemoLogic.dueStatusLabel(boxed, t0 + min))
        assertEquals("あと2時間で浮かびます", MemoLogic.dueStatusLabel(boxed, t0 + 3 * day - 2 * hour))
        assertEquals("もうすぐ浮かびます", MemoLogic.dueStatusLabel(boxed, t0 + 3 * day - min))
    }

    @Test
    fun completingNamesTheDayItWasWritten() {
        val someday = memo(createdAt = t0)
        assertEquals("おつかれさま。12日前の「いつか」ができました", MemoLogic.completeResultLabel(someday, t0 + 12 * day))
        assertEquals("おつかれさま。ひとつ片づきました", MemoLogic.completeResultLabel(someday, t0 + hour))
        val normal = memo(createdAt = t0, lowPriority = true, lowPriorityAt = t0)
        assertEquals("おつかれさま。ひとつ片づきました", MemoLogic.completeResultLabel(normal, t0 + 12 * day))
    }

    @Test
    fun elapsedLabelFormatsGradually() {
        assertEquals("たった今", MemoLogic.elapsedLabel(t0, t0 + 30_000L))
        assertEquals("12分前", MemoLogic.elapsedLabel(t0, t0 + 12 * min))
        assertEquals("3時間前", MemoLogic.elapsedLabel(t0, t0 + 3 * hour))
        assertEquals("5日前", MemoLogic.elapsedLabel(t0, t0 + 5 * day))
    }

    @Test
    fun widgetHeadlineUsesMemoTitleFallbacks() {
        assertEquals("メモは、ここに静かにおいておけます", HomeWidget.headlineFor(emptyList(), t0))

        val quiz = memo(body = "").copy(question = "英単語の意味は？", answer = "答え")
        assertEquals("英単語の意味は？", HomeWidget.headlineFor(listOf(quiz), t0))

        val attachmentOnly = memo(body = "").copy(
            attachments = listOf(Attachment("a1", "領収書.pdf", "application/pdf", 128L, t0, "a1.pdf")),
        )
        assertEquals("領収書.pdf", HomeWidget.headlineFor(listOf(attachmentOnly), t0))

        val blockOnly = memo(body = "").copy(
            blocks = listOf(MemoBlock("b1", BlockType.COUNTER, title = "水やり回数")),
        )
        assertEquals("水やり回数", HomeWidget.headlineFor(listOf(blockOnly), t0))
    }

    @Test
    fun newBlocksV0150DefaultsLabelsAndFormat() {
        // v0.15.0：新ブロック3種の初期値・表示名・数値フォーマット
        val progress = MemoLogic.newBlock(BlockType.PROGRESS, "p1")
        assertEquals(0, progress.progress)
        assertEquals("進捗バー", MemoLogic.blockTypeLabel(BlockType.PROGRESS))
        assertEquals("進捗 0%", progress.summary)

        val rating = MemoLogic.newBlock(BlockType.RATING, "r1")
        assertEquals(0, rating.rating)
        assertEquals("星の評価", MemoLogic.blockTypeLabel(BlockType.RATING))
        assertEquals("評価 まだ", rating.summary)
        assertEquals("★ 5", rating.copy(rating = 5).summary)

        val measure = MemoLogic.newBlock(BlockType.MEASURE, "m1")
        assertEquals("", measure.unit)
        assertTrue(measure.measureValues.isEmpty())
        assertEquals("数値の記録", MemoLogic.blockTypeLabel(BlockType.MEASURE))
        assertEquals("数値の記録", measure.summary)

        assertEquals("70", MemoLogic.formatMeasure(70.0))
        assertEquals("68.5", MemoLogic.formatMeasure(68.5))
        assertEquals("0.25", MemoLogic.formatMeasure(0.25))
        assertEquals("-3.75", MemoLogic.formatMeasure(-3.75))
    }

    // ---- v0.20.0：普通のメモ／いつかやる ----

    @Test
    fun surfacedSomedayKeepsDeclaredAndCapsDueAtThree() {
        val now = t0 + 10 * day
        val declared = memo(id = 1L, createdAt = t0).copy(willDoAt = t0 + day)
        val dues = (2L..6L).map { memo(id = it, createdAt = t0 + it * hour) }
        val waiting = memo(id = 7L, createdAt = now - 2 * hour, reviewStage = 1)
        val fresh = memo(id = 8L, createdAt = now - 5 * min)
        val normal = memo(id = 9L, createdAt = t0, lowPriority = true, lowPriorityAt = t0)
        val sorted = MemoLogic.sortActiveByForgettingCurve(dues + listOf(declared, waiting, fresh, normal), now)

        val surfaced = MemoLogic.surfacedSomeday(sorted, now)

        assertEquals(1L, surfaced.first().id)
        assertEquals(1 + MemoLogic.MAX_SURFACED, surfaced.size)
        assertTrue(surfaced.drop(1).all { MemoLogic.isDueForReview(it, now) })
        // 入れた直後・次の節目待ち・普通のメモは浮かばない
        assertFalse(surfaced.any { it.id in setOf(7L, 8L, 9L) })
    }

    @Test
    fun somedayPromptAsksOnlyAboutAWeekOldUntouchedNormalMemo() {
        val now = t0 + 30 * day
        val fresh = memo(id = 1L, createdAt = now - 2 * day, lowPriority = true, lowPriorityAt = now - 2 * day)
        val old = memo(id = 2L, createdAt = now - 20 * day, lowPriority = true, lowPriorityAt = now - 20 * day)
        val newerOld = memo(id = 3L, createdAt = now - 8 * day, lowPriority = true, lowPriorityAt = now - 8 * day)
        val answered = newerOld.copy(id = 4L, lowPriorityAt = now - 7 * day - hour, somedayPromptDone = true)
        val edited = old.copy(id = 5L, updatedAt = now - day)
        val someday = memo(id = 6L, createdAt = now - 20 * day)

        val all = listOf(fresh, old, newerOld, answered, edited, someday)
        assertEquals(3L, MemoLogic.somedayPromptCandidate(all, now, answeredToday = false)?.id)
        assertNull(MemoLogic.somedayPromptCandidate(all, now, answeredToday = true))
        assertNull(MemoLogic.somedayPromptCandidate(listOf(fresh, edited, someday), now, answeredToday = false))
    }

    @Test
    fun movingToSomedayBoxMarksPromptAnswered() {
        val normal = memo(id = 1L, lowPriority = true, lowPriorityAt = t0)
        val boxed = MemoLogic.toSomedayBox(normal, t0 + day)
        assertTrue(boxed.isSomeday)
        assertTrue(boxed.somedayPromptDone)
        assertTrue(MemoLogic.isFresh(boxed, t0 + day + min))
        val back = MemoLogic.toNormalMemo(boxed, t0 + 2 * day)
        assertFalse(back.isSomeday)
        assertNull(MemoLogic.dueStatusLabel(back, t0 + 3 * day))
    }

    @Test
    fun normalElapsedLabelNamesItsStartingPoint() {
        val written = memo(createdAt = t0, lowPriority = true, lowPriorityAt = t0)
        assertEquals("3日前に書いた", MemoLogic.normalElapsedLabel(written, t0 + 3 * day))
        val returned = written.copy(lowPriorityAt = t0 + day)
        assertEquals("2日前に戻した", MemoLogic.normalElapsedLabel(returned, t0 + 3 * day))
    }
}

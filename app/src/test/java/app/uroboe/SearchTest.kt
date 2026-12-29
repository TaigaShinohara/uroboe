package app.uroboe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    private val t0 = 1_700_000_000_000L
    private fun memo(body: String, vararg blocks: MemoBlock) =
        Memo(id = 1L, body = body, createdAt = t0, blocks = blocks.toList())

    @Test
    fun 本文に含まれる語で見つかる() {
        assertTrue(MemoLogic.matchesQuery(memo("確定申告の領収書をまとめる"), "領収書"))
        assertFalse(MemoLogic.matchesQuery(memo("確定申告の領収書をまとめる"), "契約"))
    }

    @Test
    fun 空白で区切った語はすべて含まれるときだけ合う() {
        val m = memo("確定申告の領収書をまとめる")
        assertTrue(MemoLogic.matchesQuery(m, "申告 領収書"))
        assertTrue(MemoLogic.matchesQuery(m, "申告　領収書"))
        assertFalse(MemoLogic.matchesQuery(m, "申告 契約"))
    }

    @Test
    fun 大文字小文字と全角半角は区別しない() {
        val m = memo("Devin の契約")
        assertTrue(MemoLogic.matchesQuery(m, "devin"))
        assertTrue(MemoLogic.matchesQuery(m, "ＤＥＶＩＮ"))
    }

    @Test
    fun 空の検索語はすべてに合う() {
        assertTrue(MemoLogic.matchesQuery(memo("何か"), ""))
        assertTrue(MemoLogic.matchesQuery(memo("何か"), "   "))
    }

    @Test
    fun ブロックの文字も探せる() {
        val block = MemoBlock(id = "b1", type = BlockType.CHECK, title = "買い物", items = listOf(CheckItem("牛乳")))
        val m = memo("メモ", block)
        assertTrue(MemoLogic.matchesQuery(m, "牛乳"))
        assertTrue(MemoLogic.matchesQuery(m, "買い物"))
        assertEquals(false, MemoLogic.matchesQuery(m, "卵"))
    }

    @Test
    fun relevantLineOrBlockIsVisibleButAnswersStayConcealed() {
        val query = MemoLogic.SearchQuery("買い物 牛乳")
        val checklist = memo("買い物", MemoBlock("c", BlockType.CHECK, items = listOf(CheckItem("低脂肪牛乳"))))
        assertTrue(query.matches(checklist))
        assertEquals("低脂肪牛乳", query.excerpt(checklist))
        assertEquals("低脂肪牛乳", query.excerpt(memo("買い物\nパン\n低脂肪牛乳")))
        val quiz = memo("").copy(question = "買い物", answer = "牛乳")
        assertTrue(query.matches(quiz))
        assertEquals("答えに一致", query.excerpt(quiz))
    }

    @Test
    fun declaredMemoNeedsNoSecondDecisionOnItsAnniversary() {
        val day = MemoLogic.DAY_MS
        val note = memo("約束").copy(willDoAt = t0 + day)
        assertEquals(null, MemoLogic.reunionOfToday(listOf(note), t0 + 100 * day, java.time.ZoneOffset.UTC))
    }
}

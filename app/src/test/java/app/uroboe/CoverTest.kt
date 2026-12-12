package app.uroboe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.10.0：自動カバーの決定論と差別化の検証。 */
class CoverTest {

    @Test
    fun sameMemoAlwaysGetsSameCover() {
        val a = CoverLogic.specFor(42L, "旅行の持ち物を確認する")
        val b = CoverLogic.specFor(42L, "旅行の持ち物を確認する")
        assertEquals(a, b)
    }

    @Test
    fun coversVaryAcrossMemos() {
        val titles = listOf(
            "旅行の持ち物を確認する", "パスポートの更新", "ギターの練習", "買い物リスト",
            "読みたい本メモ", "病院の予約をする", "確定申告の準備", "車検の見積もり",
            "誕生日プレゼントを買う", "会議の資料を作る", "歯医者に電話", "家賃の振込",
            "写真を整理する", "英語の勉強", "ランニング再開", "冷蔵庫の掃除",
            "保険の見直し", "友達に返信", "植木に水やり", "チケットを取る",
        )
        val specs = titles.mapIndexed { i, t -> CoverLogic.specFor((i + 1).toLong(), t) }
        val distinctColors = specs.map { it.colorIndex }.distinct().size
        val distinctPatterns = specs.map { it.pattern }.distinct().size
        val distinctSpecs = specs.distinct().size
        assertTrue("色のバラけが不足: $distinctColors", distinctColors >= 8)
        assertTrue("模様のバラけが不足: $distinctPatterns", distinctPatterns >= 6)
        assertTrue("組み合わせのバラけが不足: $distinctSpecs", distinctSpecs >= 18)
    }

    @Test
    fun sameTitleDifferentIdStillDiffers() {
        val specs = (1L..12L).map { CoverLogic.specFor(it, "買い物リスト") }.distinct()
        assertTrue("同じ題名でもIDでずれるべき: ${specs.size}", specs.size >= 4)
    }

    @Test
    fun rerollChangesDesign() {
        // v0.10.1：［別のデザインにする］（coverSeed を進める）とデザインが変わること
        val specs = (0..7).map { CoverLogic.specFor(42L, "洗濯機の掃除", it) }
        val distinct = specs.map { Triple(it.colorIndex, it.pattern, it.scaleVariant) }.distinct()
        assertTrue("ずらすと複数のデザインに変わる", distinct.size >= 3)
    }

    @Test
    fun coverKeyKeepsDesignWhileTitleGrows() {
        // v0.20.1：書き始めの1文字と保存後の全文で、色と模様が変わらない
        val first = CoverLogic.specFor(42L, "歯", 0, coverKey = 0)
        val full = CoverLogic.specFor(42L, "歯医者の予約を入れる", 0, coverKey = 0)
        assertEquals(first, full)
    }

    @Test
    fun legacyKeyKeepsOldDesign() {
        val title = "洗濯機の掃除"
        assertEquals(
            CoverLogic.specFor(42L, title, 2),
            CoverLogic.specFor(42L, title, 2, coverKey = title.hashCode()),
        )
    }

    @Test
    fun glyphIsFirstLetterOrDigit() {
        assertEquals("旅", CoverLogic.specFor(1L, "旅行の持ち物").glyph)
        assertEquals("3", CoverLogic.specFor(1L, "3月の予定").glyph)
        // 先頭が絵文字や空白でも、最初の文字・数字を拾う
        assertEquals("買", CoverLogic.specFor(1L, "🛒 買い物").glyph)
        assertEquals("✎", CoverLogic.specFor(1L, "").glyph)
        assertEquals("✎", CoverLogic.specFor(1L, "！！！").glyph)
    }
}

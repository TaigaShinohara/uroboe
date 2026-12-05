package app.uroboe

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v0.17.0：ボタン方針（docs/ART_DIRECTION.md「ボタン」）の再発防止。
 * 枠だけのボタン（OutlinedButton）と、背景が透けるボタン地（面の色に alpha を掛けた背景）を禁じる。
 * 写真の上のバッジ（Ink の半透明）は対象外。
 */
class ButtonPolicyTest {
    private val srcDir = File("src/main/java/app/uroboe").takeIf { it.exists() }
        ?: File("app/src/main/java/app/uroboe")

    private fun sources() = srcDir.listFiles { f -> f.extension == "kt" }!!.toList()

    @Test
    fun noOutlinedButtons() {
        val offenders = sources().filter { it.readText().contains("OutlinedButton") }.map { it.name }
        assertTrue("枠だけのボタンは使わない。UroboeButton を使う: $offenders", offenders.isEmpty())
    }

    @Test
    fun noTranslucentButtonBackgrounds() {
        val rx = Regex("""\.background\(\s*(?:if[^)]*\)\s*)?Palette\.(?:Paper|CardWhite|SomedayCard|Accent|AccentBg|Line)\.copy\(alpha""")
        val offenders = sources().filter { rx.containsMatchIn(it.readText()) }.map { it.name }
        assertTrue("背景が透けるボタン地は使わない: $offenders", offenders.isEmpty())
    }
}

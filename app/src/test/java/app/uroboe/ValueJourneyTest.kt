package app.uroboe

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * うろぼえの体験を、実際のアプリ画面で最初から最後まで通す。
 * 書く → 預ける → 忘れる → 戻ってくる → まだやらない → また戻ってくる → やる → 手放す。
 * 採点基準は docs/VALUE_SCORE.md。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-420dpi")
class ValueJourneyTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val dir by lazy {
        File(composeRule.activity.cacheDir, "journey-${System.nanoTime()}").apply { mkdirs() }
    }
    private val store by lazy { mutableStateOf(newStore()) }

    private fun newStore() = MemoStore(dir, composeRule.activity.applicationContext)

    private fun start() {
        composeRule.activity.getSharedPreferences("uroboe_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        composeRule.setContent {
            UroboeTheme(dynamicColor = false) { key(store.value) { UroboeApp(store.value) } }
        }
    }

    /** 保存した時刻をすべて過去へずらし、開き直す。その日数だけ放っておいたのと同じ状態になる。 */
    private fun leaveAlone(days: Double) = composeRule.runOnIdle {
        store.value.flushPendingSave()
        val shift = (days * MemoLogic.DAY_MS).toLong()
        val file = File(dir, "memos.json")
        file.writeText(Regex("(?<!\\d)1\\d{12}(?!\\d)").replace(file.readText()) { (it.value.toLong() - shift).toString() })
        store.value = newStore()
    }

    private fun see(text: String) = composeRule.onNodeWithText(text).assertIsDisplayed()
    private fun tap(text: String) = composeRule.onNodeWithText(text).performClick()
    private fun absent(text: String) = composeRule.onNodeWithText(text).assertDoesNotExist()

    /** 見直し用。SHOTS に保存先を渡したときだけ画像を残す。 */
    private fun shot(name: String) {
        composeRule.waitForIdle()
        val out = System.getenv("SHOTS") ?: return
        composeRule.activity.window.decorView.captureRoboImage(file = File(out, "$name.png"))
    }

    @Test
    fun aSomedayComesBackAndIsLetGo() {
        start()
        see("忘れても、だいじょうぶ")
        shot("01_first")
        tap("メモを書く")
        composeRule.onNode(hasSetTextAction()).performTextInput("ギターの弦を張り替える")
        composeRule.onNodeWithContentDescription("完了、一覧に戻る").performClick()

        see("「ギターの弦を張り替える」を3日後にまた見ますか？")
        shot("02_written")
        tap("いつかやるへ")
        see("預かりました。3日後に浮かびます")
        see("あと3日で浮かびます")
        absent("浮かんだ日は、夕方にお知らせしますか？")
        shot("03_entrusted")
        composeRule.runOnIdle { store.value.dismissNotice() }
        see("浮かんだ日は、夕方にお知らせしますか？")
        tap("いらない")
        absent("浮かんだ日は、夕方にお知らせしますか？")

        leaveAlone(1.0)
        absent("そろそろやろう")
        shot("04_day1")

        leaveAlone(2.1)
        see("そろそろやろう")
        see("3日前に書いた")
        shot("05_day3")
        tap("まだやらない")
        see("わかりました。7日後に、また浮かびます")
        absent("そろそろやろう")
        shot("06_deferred")

        leaveAlone(7.1)
        see("10日前に書いた")
        tap("そろそろやる")
        see(MemoLogic.WILL_DO_RESULT)
        shot("07_declared")

        tap("やった")
        see("おつかれさま。10日前の「いつか」ができました")
        see("ぜんぶ手放しました")
        shot("08_done")

        tap("元に戻す")
        see("ギターの弦を張り替える")
        assertEquals(1, store.value.data.value.memos.size)
    }
}

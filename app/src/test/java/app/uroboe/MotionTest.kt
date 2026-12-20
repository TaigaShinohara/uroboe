package app.uroboe

import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class MotionTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun valueSlidesUpAndCanReverseBeforeSettling() {
        val count = mutableStateOf(1)
        rule.setContent { ChangingValue(count.value) { Text(it.toString()) } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { count.value = 2 }
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(80)
        val outgoing = rule.onNodeWithText("1").fetchSemanticsNode().positionInRoot.y
        val incoming = rule.onNodeWithText("2").fetchSemanticsNode().positionInRoot.y
        assertTrue("old=$outgoing new=$incoming", outgoing < 0f && incoming > 0f)
        rule.runOnIdle { count.value = 1 }
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(400)
        rule.onNodeWithText("2").assertDoesNotExist()
        rule.onNodeWithText("1").assertIsDisplayed()
    }

    @Test
    fun reducedMotionDoesNotKeepAnOutgoingValue() {
        val count = mutableStateOf(1)
        rule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                ChangingValue(count.value) { Text(it.toString()) }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { count.value = 2 }
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(48)
        rule.onNodeWithText("1").assertDoesNotExist()
        rule.onNodeWithText("2").assertIsDisplayed()
    }

    @Test
    fun themeObservesMotionSettingWhileOpen() {
        val resolver = rule.activity.contentResolver
        val setting = Settings.Global.ANIMATOR_DURATION_SCALE
        val previous = Settings.Global.getString(resolver, setting)
        try {
            Settings.Global.putFloat(resolver, setting, 1f)
            rule.setContent {
                UroboeTheme { Text(if (rememberReduceMotion()) "off" else "on") }
            }
            rule.onNodeWithText("on").assertIsDisplayed()
            Settings.Global.putFloat(resolver, setting, 0f)
            rule.onNodeWithText("off").assertIsDisplayed()
            Settings.Global.putFloat(resolver, setting, 1f)
            rule.onNodeWithText("on").assertIsDisplayed()
        } finally {
            Settings.Global.putString(resolver, setting, previous)
        }
    }
}

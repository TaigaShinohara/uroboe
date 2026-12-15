package app.uroboe

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReminderTest {
    private val today = LocalDate.of(2027, 1, 15)
    private val now = TestFixtures.NOW

    @Test
    fun 忘れかけがある日は通知する() {
        assertTrue(Reminder.shouldNotify(listOf(TestFixtures.dueMemo()), now, today, null))
    }

    @Test
    fun 忘れかけが無い日は通知しない() {
        assertFalse(Reminder.shouldNotify(listOf(TestFixtures.freshMemo()), now, today, null))
        assertFalse(Reminder.shouldNotify(emptyList(), now, today, null))
    }

    @Test
    fun スイッチの次の一手は状態で決まる() {
        assertTrue(Reminder.toggleStep(currentlyOn = true, needsRuntimePermission = true) == Reminder.ToggleStep.TurnOff)
        assertTrue(Reminder.toggleStep(currentlyOn = false, needsRuntimePermission = true) == Reminder.ToggleStep.NeedPermission)
        assertTrue(Reminder.toggleStep(currentlyOn = false, needsRuntimePermission = false) == Reminder.ToggleStep.TurnOn)
    }

    @Test
    fun 同じ日には2回出さない() {
        assertFalse(Reminder.shouldNotify(listOf(TestFixtures.dueMemo()), now, today, today.toString()))
        assertTrue(Reminder.shouldNotify(listOf(TestFixtures.dueMemo()), now, today, today.minusDays(1).toString()))
    }
}

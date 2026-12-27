package app.uroboe

import android.app.NotificationManager
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReminderDeliveryTest {
    @Test
    fun disabledNotificationsDoNotConsumeTodaysReminder() {
        val context = RuntimeEnvironment.getApplication()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val store = MemoStoreHolder.get(context)
        val fourDaysAgo = store.effectiveNow() - 4 * 86_400_000L
        val memo = store.addMemo("非公開の題名", now = fourDaysAgo)
        store.setLowPriority(memo.id, false, fourDaysAgo)
        Reminder.setEnabled(context, true)
        shadowOf(manager).setNotificationsEnabled(false)
        Reminder.fire(context)
        assertEquals(0, manager.activeNotifications.size)

        shadowOf(manager).setNotificationsEnabled(true)
        Reminder.fire(context)
        val notification = manager.activeNotifications.single().notification
        assertFalse(notification.extras.toString().contains(memo.body))
        manager.cancelAll()
        Reminder.fire(context)
        assertEquals(0, manager.activeNotifications.size)
        Reminder.setEnabled(context, false)
    }
}

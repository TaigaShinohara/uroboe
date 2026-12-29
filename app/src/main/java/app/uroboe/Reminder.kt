package app.uroboe

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * v0.19.0：穏やかなローカル通知（本人の指示で追加）。
 * 約束：オフが初期値／1日1回まで／新しく浮かんだメモがある日だけ（同じメモでは繰り返さない）／題名や件数は出さない（ロック画面で見えても困らない）／
 * 責める文面にしない／通信しない。時刻は毎日おおよそ19時（電池に優しい非正確アラーム。許可は不要）。
 */
object Reminder {
    private const val PREFS = "uroboe_prefs"
    private const val KEY_ENABLED = "reminder_enabled"
    private const val KEY_LAST_DATE = "reminder_last_date"
    private const val KEY_LAST_AT = "reminder_last_at"
    private const val CHANNEL_ID = "reminder"
    private const val NOTIFICATION_ID = 1
    private const val ACTION_FIRE = "app.uroboe.action.REMINDER"
    private const val HOUR = 19

    /**
     * 「夕方のお知らせ」のスイッチを押した次の一手。
     * オン中なら切る。オフで、まだ通知の許可が要るなら許可を尋ねる。それ以外はオンにする。
     */
    enum class ToggleStep { TurnOff, TurnOn, NeedPermission }

    fun toggleStep(currentlyOn: Boolean, needsRuntimePermission: Boolean): ToggleStep = when {
        currentlyOn -> ToggleStep.TurnOff
        needsRuntimePermission -> ToggleStep.NeedPermission
        else -> ToggleStep.TurnOn
    }

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)

    internal fun canDeliver(context: Context): Boolean {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    internal fun settingsIntent(context: Context): Intent {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelBlocked = manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE
        return Intent(if (channelBlocked) android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
            else android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
            if (channelBlocked) putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, CHANNEL_ID)
        }
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) schedule(context) else cancel(context)
    }

    private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** 次の19時から毎日。同じ PendingIntent なので何度呼んでも1本だけ。 */
    fun schedule(context: Context) {
        if (!isEnabled(context)) return
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val zone = ZoneId.systemDefault()
        var next = LocalDateTime.now(zone).withHour(HOUR).withMinute(0).withSecond(0).withNano(0)
        if (!next.isAfter(LocalDateTime.now(zone))) next = next.plusDays(1)
        val triggerAt = next.atZone(zone).toInstant().toEpochMilli()
        alarm.setInexactRepeating(AlarmManager.RTC, triggerAt, AlarmManager.INTERVAL_DAY, pendingIntent(context))
    }

    fun cancel(context: Context) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.cancel(pendingIntent(context))
    }

    /**
     * 今日まだ出していなくて、前回のお知らせのあとに新しく浮かんだメモがあるときだけ true。
     * 放っておいたメモのことで毎日呼ばない。自分で「そろそろやる」と決めたメモでも呼ばない。
     */
    internal fun shouldNotify(
        memos: List<Memo>, now: Long, today: LocalDate, lastNotified: String?, lastNotifiedAt: Long = 0L,
    ): Boolean {
        if (lastNotified == today.toString()) return false
        return memos.any {
            it.willDoAt == null && MemoLogic.isDueForReview(it, now) &&
                it.lastReviewedAt + MemoLogic.currentIntervalMs(it) > lastNotifiedAt
        }
    }

    internal fun fire(context: Context) {
        if (!isEnabled(context)) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val store = MemoStoreHolder.get(context)
        val today = LocalDate.now()
        val now = store.effectiveNow()
        // 時計が戻されたときは、未来の記録に止められないようにする
        val lastAt = prefs.getLong(KEY_LAST_AT, 0L).takeIf { it <= now } ?: 0L
        if (!shouldNotify(store.data.value.memos, now, today, prefs.getString(KEY_LAST_DATE, null), lastAt)) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!canDeliver(context)) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "そろそろやろうのお知らせ", NotificationManager.IMPORTANCE_LOW).apply {
                description = "新しく浮かんだメモがある日の夕方に、1日1回まで静かにお知らせします"
            },
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = android.app.Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_uroboe)
            .setContentTitle("うろぼえ")
            .setContentText("そろそろやろう、が浮かんでいます。")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
        prefs.edit().putString(KEY_LAST_DATE, today.toString()).putLong(KEY_LAST_AT, now).apply()
    }
}

/** アラームの発火と、再起動後のアラーム再設定を受ける。 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> Reminder.schedule(context)
            else -> runCatching { Reminder.fire(context) }
        }
    }
}

package vn.hethong.app

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import vn.hethong.core.GameState
import vn.hethong.core.Moment
import vn.hethong.core.Reminder
import vn.hethong.core.reminders

/**
 * Nhắc giờ. Lúc nào cũng chỉ đặt một báo thức, cho lời nhắc kế tiếp. Báo thức reo thì đọc lại trạng thái,
 * hiện những lời nhắc vừa tới giờ rồi đặt cái sau. Việc nào làm rồi thì lời nhắc tự mất.
 */
object Bell {
    private const val CHANNEL = "nhac-gio"
    private const val NOTE = 1
    private const val MINUTE = 60_000L

    /** Máy tắt hoặc ngủ quá lâu thì bỏ lời nhắc cũ, không dồn một loạt. */
    private const val FRESH = 40 * MINUTE
    private const val AHEAD = 4 * 24 * 60 * MINUTE

    /** Gọi sau mỗi lần lưu, khi báo thức reo, khi khởi động máy, khi đổi giờ. */
    @Synchronized
    fun tick(context: Context, state: GameState?, now: Long = System.currentTimeMillis()) {
        val notes = context.getSystemService(NotificationManager::class.java)
        val memory = context.getSharedPreferences("nhac-gio", Context.MODE_PRIVATE)
        val last = memory.getLong("lan-truoc", now)
        memory.edit().putLong("lan-truoc", now).apply()
        if (state != null) {
            val day = Moment(now).let { now - it.minute * MINUTE }.let { it - it % MINUTE }
            val alive = state.reminders(day - 1, now).map { it.slot }.toSet()
            notes.activeNotifications.filter { it.tag != null && it.tag !in alive }.forEach { notes.cancel(it.tag, NOTE) }
            due(state, last, now).forEach { show(context, notes, it) }
        }
        plan(context, state?.reminders(now, now + AHEAD)?.firstOrNull())
    }

    /** Lời nhắc vừa tới giờ kể từ lần trước, mỗi việc chỉ lấy lời mới nhất. */
    internal fun due(state: GameState, last: Long, now: Long): List<Reminder> {
        val from = last.coerceIn(now - FRESH, now)
        return state.reminders(from, now).groupBy { it.slot }.map { (_, list) -> list.last() }
    }

    private fun plan(context: Context, next: Reminder?) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val ring = PendingIntent.getBroadcast(
            context, 0, Intent(context, BellReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (next == null) {
            alarms.cancel(ring)
            return
        }
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        try {
            if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.atMs, ring)
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.atMs, ring)
        } catch (_: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.atMs, ring)
        }
    }

    private fun show(context: Context, notes: NotificationManager, r: Reminder) {
        channel(notes)
        val open = PendingIntent.getActivity(
            context, r.slot.hashCode(),
            Intent(context, MainActivity::class.java).putExtra(MainActivity.SLOT, r.slot).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val note = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_mark)
            .setColor(0xFFC9A35B.toInt())
            .setContentTitle(r.title)
            .setContentText(r.text)
            .setStyle(Notification.BigTextStyle().bigText(r.text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setShowWhen(true)
            .setWhen(r.atMs)
            .setCategory(Notification.CATEGORY_REMINDER)
            .build()
        notes.notify(r.slot, NOTE, note)
    }

    fun channel(notes: NotificationManager) {
        if (notes.getNotificationChannel(CHANNEL) != null) return
        notes.createNotificationChannel(
            NotificationChannel(CHANNEL, "Nhắc giờ", NotificationManager.IMPORTANCE_HIGH).apply { description = "Bữa ăn, giờ học, vận động, tổng kết, hạn hình phạt" },
        )
    }

    fun allowed(context: Context): Boolean {
        val notes = context.getSystemService(NotificationManager::class.java)
        return notes.areNotificationsEnabled() && notes.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }
}

/** Báo thức reo, máy vừa khởi động, app vừa cập nhật, hoặc giờ hệ thống bị đổi. */
class BellReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as HeThongApp
        val wait = goAsync()
        app.background.execute {
            try {
                Bell.tick(app, app.vault.load())
            } finally {
                wait.finish()
            }
        }
    }
}

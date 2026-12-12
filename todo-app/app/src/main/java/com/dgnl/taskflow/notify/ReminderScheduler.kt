package com.dgnl.taskflow.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.dgnl.taskflow.data.Board
import com.dgnl.taskflow.data.ReminderPlan
import com.dgnl.taskflow.data.nextMidnightMillis
import com.dgnl.taskflow.data.planReminder
import com.dgnl.taskflow.widget.WidgetUpdater
import java.time.ZoneId

/**
 * Dat bao thuc (AlarmManager) cho:
 *  - tung viec co bat nhac nho (moi viec mot bao thuc, lan nhac gan nhat);
 *  - moc 0h moi dem, de dat lai cac danh sach lap lai moi ngay va doi tien ich lich sang ngay moi.
 *
 * Moi lan du lieu thay doi, [sync] tinh lai toan bo va chi dat lai nhung bao thuc doi gio.
 * Lan dong bo dau tien sau khi app khoi dong se dat lai tat ca (vi khoi dong lai may
 * hoac buoc dung app se xoa het bao thuc cu).
 */
class ReminderScheduler(context: Context) {

    private val context = context.applicationContext
    private val alarmManager: AlarmManager? = this.context.getSystemService(AlarmManager::class.java)
    private val prefs = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Volatile
    private var fullSyncDone = false

    @Synchronized
    fun sync(
        boards: List<Board>,
        force: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val zone = ZoneId.systemDefault()
        val resetAll = force || !fullSyncDone
        val scheduled = readMap(KEY_SCHEDULED)
        val fired = readMap(KEY_FIRED)
        val desired = HashMap<String, Long>()

        for (board in boards) {
            for (task in board.tasks) {
                val plan = planReminder(task, board.repeatDaily, nowMillis, zone, fired[task.id]) ?: continue
                desired[task.id] = plan.triggerAt
                if (resetAll || scheduled[task.id] != plan.triggerAt) {
                    setAlarm(
                        at = maxOf(plan.triggerAt, nowMillis + 1_000),
                        operation = reminderPendingIntent(task.id, board.id, plan)
                    )
                }
            }
        }
        for (taskId in scheduled.keys) {
            if (taskId !in desired) cancelReminder(taskId)
        }
        writeMap(KEY_SCHEDULED, desired)

        // Don cac muc "da nhac" cua nhung viec da bi xoa.
        val existing = HashSet<String>()
        boards.forEach { b -> b.tasks.forEach { existing.add(it.id) } }
        val prunedFired = fired.filterKeys { it in existing }
        if (prunedFired.size != fired.size) writeMap(KEY_FIRED, prunedFired)

        // Bao thuc 0h: dat lai danh sach lap lai moi ngay, va doi tien ich lich sang ngay moi.
        val midnightNeeded = boards.any { it.repeatDaily } || runCatching { WidgetUpdater.hasWidgets(context) }.getOrDefault(false)
        scheduleMidnight(midnightNeeded, nowMillis, zone, resetAll)
        fullSyncDone = true
    }

    /** Lan nhac gan nhat da hien cho viec nay (de khong nhac trung). */
    fun lastFired(taskId: String): Long? = readMap(KEY_FIRED)[taskId]

    @Synchronized
    fun markFired(taskId: String, trigger: Long) {
        val fired = readMap(KEY_FIRED).toMutableMap()
        fired[taskId] = trigger
        writeMap(KEY_FIRED, fired)
    }

    /** May co cho phep bao thuc dung gio khong (Android 12+ co the bi tat trong cai dat). */
    fun canScheduleExact(): Boolean {
        val am = alarmManager ?: return false
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
    }

    // ------------------------------------------------------------------

    private fun scheduleMidnight(needed: Boolean, nowMillis: Long, zone: ZoneId, resetAll: Boolean) {
        if (!needed) {
            if (prefs.contains(KEY_MIDNIGHT)) {
                midnightPendingIntent(PendingIntent.FLAG_NO_CREATE)?.let { pi ->
                    alarmManager?.cancel(pi)
                    pi.cancel()
                }
                prefs.edit().remove(KEY_MIDNIGHT).apply()
            }
            return
        }
        val at = nextMidnightMillis(nowMillis, zone)
        if (resetAll || prefs.getLong(KEY_MIDNIGHT, 0L) != at) {
            midnightPendingIntent(PendingIntent.FLAG_UPDATE_CURRENT)?.let { setAlarm(at, it) }
            prefs.edit().putLong(KEY_MIDNIGHT, at).apply()
        }
    }

    private fun setAlarm(at: Long, operation: PendingIntent) {
        val am = alarmManager ?: return
        try {
            if (canScheduleExact()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
            }
        } catch (e: SecurityException) {
            runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation) }
        }
    }

    private fun cancelReminder(taskId: String) {
        val pi = PendingIntent.getBroadcast(
            context,
            0,
            reminderIntent(taskId),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager?.cancel(pi)
        pi.cancel()
    }

    private fun reminderIntent(taskId: String): Intent =
        Intent(context, AlarmReceiver::class.java)
            .setAction(AlarmReceiver.ACTION_REMIND)
            .setData(Uri.parse("taskflow://reminder/" + Uri.encode(taskId)))

    private fun reminderPendingIntent(taskId: String, boardId: String, plan: ReminderPlan): PendingIntent {
        val intent = reminderIntent(taskId)
            .putExtra(AlarmReceiver.EXTRA_TASK_ID, taskId)
            .putExtra(AlarmReceiver.EXTRA_BOARD_ID, boardId)
            .putExtra(AlarmReceiver.EXTRA_TRIGGER, plan.triggerAt)
        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun midnightPendingIntent(flag: Int): PendingIntent? {
        val intent = Intent(context, AlarmReceiver::class.java)
            .setAction(AlarmReceiver.ACTION_MIDNIGHT)
            .setData(Uri.parse("taskflow://midnight"))
        return PendingIntent.getBroadcast(context, 0, intent, flag or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun readMap(key: String): Map<String, Long> {
        val raw = prefs.getStringSet(key, null) ?: return emptyMap()
        val map = HashMap<String, Long>(raw.size)
        raw.forEach { entry ->
            val cut = entry.lastIndexOf('|')
            if (cut > 0) entry.substring(cut + 1).toLongOrNull()?.let { map[entry.substring(0, cut)] = it }
        }
        return map
    }

    private fun writeMap(key: String, map: Map<String, Long>) {
        prefs.edit().putStringSet(key, map.entries.mapTo(HashSet()) { "${it.key}|${it.value}" }).apply()
    }

    private companion object {
        const val PREFS = "reminders"
        const val KEY_SCHEDULED = "scheduled"
        const val KEY_FIRED = "fired"
        const val KEY_MIDNIGHT = "midnight"
    }
}

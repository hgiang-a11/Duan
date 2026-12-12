package com.dgnl.taskflow.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import com.dgnl.taskflow.MainActivity
import com.dgnl.taskflow.R
import com.dgnl.taskflow.data.Board
import com.dgnl.taskflow.data.ReminderPlan
import com.dgnl.taskflow.data.Task
import com.dgnl.taskflow.data.epochDayAt
import com.dgnl.taskflow.data.formatDurationVi
import com.dgnl.taskflow.data.formatMinuteOfDay
import com.dgnl.taskflow.data.timeRangeText
import com.dgnl.taskflow.data.triggerMillis
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToLong

/** Tao kenh thong bao va hien thong bao nhac viec. */
object Notifications {

    const val CHANNEL_REMINDERS = "reminders"

    /** Mau cua cac danh sach (giong bang mau trong giao dien), dung to mau bieu tuong thong bao. */
    private val ACCENTS = intArrayOf(
        0xFF4C8DFF.toInt(), 0xFF8B5CF6.toInt(), 0xFF2ECC8F.toInt(), 0xFFF5A524.toInt(),
        0xFFFF5470.toInt(), 0xFF22C1DC.toInt(), 0xFFE2E8F0.toInt()
    )

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_REMINDERS) != null) return
        val channel = NotificationChannel(
            CHANNEL_REMINDERS,
            "Nhắc việc",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Thông báo trước giờ bắt đầu của công việc"
            enableVibration(true)
        }
        nm.createNotificationChannel(channel)
    }

    /** App co dang duoc phep hien thong bao khong. */
    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        return nm.areNotificationsEnabled()
    }

    fun notificationId(taskId: String): Int = taskId.hashCode()

    fun cancel(context: Context, taskId: String) {
        context.getSystemService(NotificationManager::class.java)?.cancel(notificationId(taskId))
    }

    fun showReminder(
        context: Context,
        board: Board,
        task: Task,
        plan: ReminderPlan,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        if (!canPost(context)) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val zone = ZoneId.systemDefault()
        val start = task.startMinute ?: return
        val startAt = triggerMillis(plan.occurrenceDay, start, 0, zone)
        val minutesLeft = ((startAt - nowMillis) / 60_000.0).roundToLong()
        val today = epochDayAt(nowMillis, zone)
        val dayWord = when (plan.occurrenceDay - today) {
            0L -> "hôm nay"
            1L -> "ngày mai"
            else -> "ngày " + LocalDate.ofEpochDay(plan.occurrenceDay).format(DateTimeFormatter.ofPattern("dd/MM"))
        }
        val lead = when {
            minutesLeft >= 1 -> "Bắt đầu sau ${formatDurationVi(minutesLeft)} (${formatMinuteOfDay(start)} $dayWord)"
            minutesLeft >= -1 -> "Đến giờ rồi: ${formatMinuteOfDay(start)}"
            else -> "Đã bắt đầu lúc ${formatMinuteOfDay(start)}"
        }
        val range = task.timeRangeText().orEmpty()
        val shortText = "$range · ${board.name}"
        val bigText = buildString {
            append(lead)
            append("\nDanh sách: ").append(board.name)
            if (task.note.isNotBlank()) append("\n").append(task.note.trim().take(300))
        }

        val openIntent = Intent(context, MainActivity::class.java)
            .setAction(MainActivity.ACTION_OPEN_TASK)
            .setData(Uri.parse("taskflow://task/" + Uri.encode(task.id)))
            .putExtra(MainActivity.EXTRA_BOARD_ID, board.id)
            .putExtra(MainActivity.EXTRA_TASK_ID, task.id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val openPending = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(context, AlarmReceiver::class.java)
            .setAction(AlarmReceiver.ACTION_MARK_DONE)
            .setData(Uri.parse("taskflow://done/" + Uri.encode(task.id)))
            .putExtra(AlarmReceiver.EXTRA_TASK_ID, task.id)
            .putExtra(AlarmReceiver.EXTRA_BOARD_ID, board.id)
        val donePending = PendingIntent.getBroadcast(
            context,
            0,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = Notification.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setColor(ACCENTS[board.accent.mod(ACCENTS.size)])
            .setContentTitle(task.title.ifBlank { "(Chưa đặt tên)" })
            .setContentText(shortText)
            .setStyle(Notification.BigTextStyle().bigText(bigText))
            .setSubText(lead.substringBefore(" (")) // dong nho ben canh ten app
            .setCategory(Notification.CATEGORY_REMINDER)
            .setWhen(startAt)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, R.drawable.ic_stat_done),
                    "Đã xong",
                    donePending
                ).build()
            )
            .build()
        runCatching { nm.notify(notificationId(task.id), notification) }
    }
}

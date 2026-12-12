package com.dgnl.taskflow.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dgnl.taskflow.TaskFlowApp
import com.dgnl.taskflow.data.TaskStatus
import com.dgnl.taskflow.data.planReminder
import com.dgnl.taskflow.widget.WidgetUpdater
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.time.ZoneId

/**
 * Nhan cac bao thuc cua app:
 *  - [ACTION_REMIND]: den luc nhac mot viec -> hien thong bao.
 *  - [ACTION_MARK_DONE]: bam "Da xong" tren thong bao.
 *  - [ACTION_MIDNIGHT]: 0h -> dat lai cac danh sach lap lai moi ngay, doi tien ich sang ngay moi.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? TaskFlowApp ?: return
        val pending = goAsync()
        app.appScope.launch {
            try {
                withTimeout(9_000) { handle(app, intent) }
            } catch (_: Throwable) {
                // Khong de loi lam dung app; lan dong bo sau se sua lai bao thuc.
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun handle(app: TaskFlowApp, intent: Intent) {
        val repository = app.repository
        repository.awaitLoaded()
        repository.runDailyResets()

        when (intent.action) {
            ACTION_REMIND -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
                val trigger = intent.getLongExtra(EXTRA_TRIGGER, 0L)
                val found = repository.findTask(taskId)
                if (found != null) {
                    val (board, task) = found
                    val now = System.currentTimeMillis()
                    val plan = planReminder(
                        task,
                        board.repeatDaily,
                        now,
                        ZoneId.systemDefault(),
                        app.reminders.lastFired(taskId)
                    )
                    // Chi nhac neu viec van con dung lich nay (chua bi sua gio, chua xong, chua nhac).
                    if (plan != null && plan.triggerAt == trigger) {
                        Notifications.showReminder(app, board, task, plan, now)
                        app.reminders.markFired(taskId, trigger)
                    }
                }
            }

            ACTION_MARK_DONE -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
                repository.findTask(taskId)?.let { (board, task) ->
                    if (task.status != TaskStatus.DONE) {
                        repository.setStatus(board.id, task.id, TaskStatus.DONE)
                    }
                }
                Notifications.cancel(app, taskId)
            }

            ACTION_MIDNIGHT -> Unit // da dat lai o tren
        }

        repository.flushNow()
        app.reminders.sync(repository.state.value.boards)
        // Sang ngay moi: tien ich lich doi "hôm nay" va quay ve tuan hien tai.
        if (intent.action == ACTION_MIDNIGHT) runCatching { WidgetUpdater.onNewDay(app) }
    }

    companion object {
        const val ACTION_REMIND = "com.dgnl.taskflow.action.REMIND"
        const val ACTION_MARK_DONE = "com.dgnl.taskflow.action.MARK_DONE"
        const val ACTION_MIDNIGHT = "com.dgnl.taskflow.action.MIDNIGHT"
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_BOARD_ID = "board_id"
        const val EXTRA_TRIGGER = "trigger"
    }
}

/**
 * Sau khi khoi dong lai may, cap nhat app, hoac doi gio / mui gio:
 * he thong da xoa (hoac lech) bao thuc nen phai dat lai tat ca.
 */
class SystemEventReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> Unit
            else -> return
        }
        val app = context.applicationContext as? TaskFlowApp ?: return
        val pending = goAsync()
        app.appScope.launch {
            try {
                withTimeout(9_000) {
                    val repository = app.repository
                    repository.awaitLoaded()
                    if (repository.runDailyResets()) repository.flushNow()
                    app.reminders.sync(repository.state.value.boards, force = true)
                    runCatching { WidgetUpdater.refreshAll(app) }
                }
            } catch (_: Throwable) {
            } finally {
                pending.finish()
            }
        }
    }
}

package com.dgnl.taskflow.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StrikethroughSpan
import com.dgnl.taskflow.MainActivity
import com.dgnl.taskflow.TaskFlowApp
import com.dgnl.taskflow.data.Board
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate

/** Mau dung trong tien ich (giong khung lich trong app). */
internal object WidgetColors {
    const val TEXT_HI = 0xFFF1F4F9.toInt()
    const val TEXT_MID = 0xFFA4AEBF.toInt()
    const val TEXT_LOW = 0xFF6C7788.toInt()
    const val TEXT_BLOCK = 0xFFC9D4E6.toInt()
    const val TIME_BLUE = 0xFFB9D3FF.toInt()
    const val TODAY_TEXT = 0xFF2ECC8F.toInt()
    const val SUNDAY = 0xFFFF8E8E.toInt()
    const val DEADLINE_TEXT = 0xFFFF9AA8.toInt()
    const val CONFLICT = 0xFFF2C94C.toInt()
    const val GRID = 0xFF0C0F15.toInt()
    const val ITEM = 0xFF161B25.toInt()
    const val DAY_HEADER = 0xFF1C56B0.toInt()
    const val TODAY_BG = 0xFF1F9D57.toInt()
    const val DEADLINE_BG = 0xFF3A1A24.toInt()
}

/** Doc du lieu cho tien ich (chay tren luong nen cua he thong, duoc phep cho). */
internal object WidgetData {

    fun today(): Long = LocalDate.now().toEpochDay()

    fun boards(context: Context): List<Board> {
        val app = context.applicationContext as? TaskFlowApp ?: return emptyList()
        val repository = app.repository
        if (!repository.state.value.loaded) {
            // App vua duoc mo de phuc vu tien ich: cho doc xong file du lieu (toi da vai giay).
            runBlocking { withTimeoutOrNull(5_000) { repository.awaitLoaded() } }
        }
        return repository.state.value.boards
    }
}

/** Cac "lenh" ma tien ich gui ve app khi bam vao. */
internal object WidgetIntents {

    /**
     * Mau chung cho cac dong trong danh sach cua tien ich: mo app; tung dong dien them
     * hanh dong cu the (mo mot viec, mo lich o mot ngay). Phai "MUTABLE" de dien them duoc.
     */
    fun listTemplate(context: Context, kind: String, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .setData(Uri.parse("taskflow://widget/$kind/$appWidgetId/item"))
        var flags = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags = flags or PendingIntent.FLAG_MUTABLE
        return PendingIntent.getActivity(context, appWidgetId, intent, flags)
    }

    /** Mo man hinh lich cua app o tuan chua ngay [day]. */
    fun openCalendar(context: Context, kind: String, appWidgetId: Int, day: Long): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(MainActivity.ACTION_OPEN_CALENDAR)
            .putExtra(MainActivity.EXTRA_DAY, day)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .setData(Uri.parse("taskflow://widget/$kind/$appWidgetId/calendar"))
        return PendingIntent.getActivity(
            context,
            appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Phan dien them cho mot dong/o: mo mot viec. */
    fun openTaskFill(boardId: String?, taskId: String?): Intent =
        Intent()
            .setAction(MainActivity.ACTION_OPEN_TASK)
            .putExtra(MainActivity.EXTRA_BOARD_ID, boardId)
            .putExtra(MainActivity.EXTRA_TASK_ID, taskId)

    /** Phan dien them cho mot dong/o: mo lich o ngay [day]. */
    fun openCalendarFill(day: Long): Intent =
        Intent()
            .setAction(MainActivity.ACTION_OPEN_CALENDAR)
            .putExtra(MainActivity.EXTRA_DAY, day)

    /** Gui lenh ve chinh tien ich (vi du nut doi tuan). */
    fun broadcast(context: Context, receiver: Class<out BroadcastReceiver>, action: String, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, receiver)
            .setAction(action)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            .setData(Uri.parse("taskflow://widget/$appWidgetId/$action"))
        return PendingIntent.getBroadcast(
            context,
            appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

internal fun struck(text: CharSequence): CharSequence =
    SpannableString(text).apply { setSpan(StrikethroughSpan(), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }

/** Cap nhat cac tien ich man hinh chinh. */
object WidgetUpdater {

    private val PROVIDERS = listOf(AgendaWidgetProvider::class.java, WeekWidgetProvider::class.java)

    /** Ve lai moi tien ich dang dat tren man hinh chinh (khi du lieu doi, sang ngay moi, doi gio...). */
    fun refreshAll(context: Context) {
        val app = context.applicationContext
        val manager = AppWidgetManager.getInstance(app) ?: return
        idsOf(app, manager, AgendaWidgetProvider::class.java).takeIf { it.isNotEmpty() }?.let {
            AgendaWidgetProvider.update(app, manager, it)
        }
        idsOf(app, manager, WeekWidgetProvider::class.java).takeIf { it.isNotEmpty() }?.let {
            WeekWidgetProvider.update(app, manager, it)
        }
    }

    /** Sang ngay moi: dua tien ich lich tuan ve tuan hien tai roi ve lai tat ca. */
    fun onNewDay(context: Context) {
        WeekWidgetProvider.resetWeeks(context)
        refreshAll(context)
    }

    /** Co tien ich nao dang dat tren man hinh chinh khong (de biet co can bao thuc 0h). */
    fun hasWidgets(context: Context): Boolean {
        val app = context.applicationContext
        val manager = AppWidgetManager.getInstance(app) ?: return false
        return PROVIDERS.any { idsOf(app, manager, it).isNotEmpty() }
    }

    internal fun idsOf(context: Context, manager: AppWidgetManager, provider: Class<out AppWidgetProvider>): IntArray =
        runCatching { manager.getAppWidgetIds(ComponentName(context, provider)) }.getOrNull() ?: IntArray(0)

    /**
     * Dat lai bao thuc (trong do co bao thuc 0h de tien ich doi sang ngay moi) sau khi
     * them/bo tien ich. Chay nen trong luc [receiver] dang xu ly.
     */
    internal fun syncAlarms(context: Context, receiver: BroadcastReceiver) {
        val app = context.applicationContext as? TaskFlowApp ?: return
        val pending = runCatching { receiver.goAsync() }.getOrNull()
        app.appScope.launch {
            try {
                withTimeout(8_000) {
                    app.repository.awaitLoaded()
                    app.reminders.sync(app.repository.state.value.boards)
                }
            } catch (_: Throwable) {
                // Lan dong bo sau se sua lai.
            } finally {
                pending?.finish()
            }
        }
    }
}

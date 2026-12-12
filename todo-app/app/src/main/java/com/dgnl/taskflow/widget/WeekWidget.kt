package com.dgnl.taskflow.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.dgnl.taskflow.R
import com.dgnl.taskflow.data.accentArgb
import com.dgnl.taskflow.data.accentIndex
import com.dgnl.taskflow.data.blendArgb
import com.dgnl.taskflow.ui.calendar.VN_WEEKDAYS_SHORT
import com.dgnl.taskflow.ui.calendar.dayMonthText
import com.dgnl.taskflow.ui.calendar.weekShortLabel
import com.dgnl.taskflow.ui.calendar.weekStartOf
import com.dgnl.taskflow.ui.calendar.weekdayIndex

/**
 * Tien ich 4x2 "Lịch tuần": luoi thoi khoa bieu cua mot tuan (7 cot ngay x cac hang gio),
 * luot len/xuong de xem them gio. Nut ‹ › doi tuan, "Hôm nay" quay ve tuan hien tai.
 */
class WeekWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_PREV, ACTION_NEXT, ACTION_THIS_WEEK -> {
                val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                val manager = AppWidgetManager.getInstance(context) ?: return
                if (id !in WidgetUpdater.idsOf(context, manager, WeekWidgetProvider::class.java)) return
                val offset = when (intent.action) {
                    ACTION_PREV -> offsetOf(context, id) - 1
                    ACTION_NEXT -> offsetOf(context, id) + 1
                    else -> 0
                }
                setOffset(context, id, offset.coerceIn(-MAX_OFFSET, MAX_OFFSET))
                update(context, manager, intArrayOf(id))
            }

            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        update(context, appWidgetManager, appWidgetIds)
        WidgetUpdater.syncAlarms(context, this)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val edit = prefs(context).edit()
        appWidgetIds.forEach { edit.remove(keyOf(it)) }
        edit.apply()
    }

    override fun onDisabled(context: Context) {
        WidgetUpdater.syncAlarms(context, this)
    }

    companion object {
        const val ACTION_PREV = "com.dgnl.taskflow.widget.WEEK_PREV"
        const val ACTION_NEXT = "com.dgnl.taskflow.widget.WEEK_NEXT"
        const val ACTION_THIS_WEEK = "com.dgnl.taskflow.widget.WEEK_THIS"

        private const val PREFS = "widgets"
        private const val MAX_OFFSET = 520

        private val DAY_IDS = intArrayOf(
            R.id.week_d0, R.id.week_d1, R.id.week_d2, R.id.week_d3,
            R.id.week_d4, R.id.week_d5, R.id.week_d6
        )

        fun update(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
            val today = WidgetData.today()
            appWidgetIds.forEach { id ->
                runCatching { manager.updateAppWidget(id, views(context, id, today)) }
            }
            runCatching { manager.notifyAppWidgetViewDataChanged(appWidgetIds, R.id.week_list) }
        }

        /** Thu Hai cua tuan dang hien tren tien ich [appWidgetId]. */
        fun weekStartFor(context: Context, appWidgetId: Int, today: Long): Long =
            weekStartOf(today) + 7L * offsetOf(context, appWidgetId)

        /** Dua moi tien ich lich tuan ve tuan hien tai (goi khi sang ngay moi). */
        fun resetWeeks(context: Context) {
            val prefs = prefs(context)
            if (prefs.all.isNotEmpty()) prefs.edit().clear().apply()
        }

        private fun prefs(context: Context) =
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        private fun keyOf(appWidgetId: Int) = "week_offset_$appWidgetId"

        private fun offsetOf(context: Context, appWidgetId: Int): Int =
            prefs(context).getInt(keyOf(appWidgetId), 0)

        private fun setOffset(context: Context, appWidgetId: Int, offset: Int) {
            prefs(context).edit().putInt(keyOf(appWidgetId), offset).apply()
        }

        private fun views(context: Context, appWidgetId: Int, today: Long): RemoteViews {
            val offset = offsetOf(context, appWidgetId)
            val weekStart = weekStartOf(today) + 7L * offset
            val views = RemoteViews(context.packageName, R.layout.widget_week)

            views.setTextViewText(R.id.week_title, weekShortLabel(weekStart))
            views.setViewVisibility(R.id.week_today, if (offset != 0) View.VISIBLE else View.GONE)
            DAY_IDS.forEachIndexed { i, viewId ->
                val day = weekStart + i
                views.setTextViewText(viewId, dayHeaderText(day))
                views.setInt(
                    viewId,
                    "setBackgroundColor",
                    if (day == today) WidgetColors.TODAY_BG else WidgetColors.DAY_HEADER
                )
            }

            val service = Intent(context, WeekWidgetService::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            service.data = Uri.parse(service.toUri(Intent.URI_INTENT_SCHEME))
            @Suppress("DEPRECATION")
            views.setRemoteAdapter(R.id.week_list, service)
            views.setPendingIntentTemplate(R.id.week_list, WidgetIntents.listTemplate(context, "week", appWidgetId))

            val provider = WeekWidgetProvider::class.java
            views.setOnClickPendingIntent(R.id.week_prev, WidgetIntents.broadcast(context, provider, ACTION_PREV, appWidgetId))
            views.setOnClickPendingIntent(R.id.week_next, WidgetIntents.broadcast(context, provider, ACTION_NEXT, appWidgetId))
            views.setOnClickPendingIntent(R.id.week_today, WidgetIntents.broadcast(context, provider, ACTION_THIS_WEEK, appWidgetId))
            views.setOnClickPendingIntent(
                R.id.week_title,
                WidgetIntents.openCalendar(context, "week", appWidgetId, if (offset == 0) today else weekStart)
            )
            return views
        }

        /** "T2" (dam) xuong dong "07/12" (nho hon); Chu nhat chu do. */
        private fun dayHeaderText(day: Long): CharSequence {
            val index = weekdayIndex(day)
            val name = VN_WEEKDAYS_SHORT[index]
            val text = SpannableStringBuilder(name).append('\n').append(dayMonthText(day))
            text.setSpan(StyleSpan(Typeface.BOLD), 0, name.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            text.setSpan(RelativeSizeSpan(0.9f), name.length + 1, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (index == 6) {
                text.setSpan(ForegroundColorSpan(WidgetColors.SUNDAY), 0, name.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            return text
        }
    }
}

/** Cung cap tung hang gio cho luoi cua tien ich "Lịch tuần". */
class WeekWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        WeekFactory(
            applicationContext,
            intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        )
}

private class WeekFactory(
    private val context: Context,
    private val appWidgetId: Int
) : RemoteViewsService.RemoteViewsFactory {

    @Volatile
    private var grid: WeekGrid? = null

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        val today = WidgetData.today()
        val weekStart = WeekWidgetProvider.weekStartFor(context, appWidgetId, today)
        grid = buildWeekGrid(WidgetData.boards(context), weekStart, today)
    }

    override fun onDestroy() {
        grid = null
    }

    override fun getCount(): Int = grid?.rows?.size ?: 0

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_week_row)
        val current = grid
        val row = current?.rows?.getOrNull(position)
        views.setTextViewText(R.id.row_label, row?.label.orEmpty())
        views.setTextColor(R.id.row_label, if (row != null && row.hour == null) WidgetColors.DEADLINE_TEXT else WidgetColors.TIME_BLUE)
        CELL_IDS.forEachIndexed { i, viewId ->
            val cell = row?.cells?.getOrNull(i)
            bindCell(views, viewId, cell, current != null && i == current.todayIndex)
        }
        return views
    }

    /** Dat lai DAY DU noi dung, mau nen va lenh bam cho mot o (o cu co the duoc dung lai). */
    private fun bindCell(views: RemoteViews, viewId: Int, cell: WeekCell?, today: Boolean) {
        when (cell?.kind) {
            null, CellKind.EMPTY -> {
                views.setTextViewText(viewId, "")
                views.setInt(
                    viewId,
                    "setBackgroundResource",
                    if (today) R.drawable.widget_cell_today else R.drawable.widget_cell_empty
                )
                if (cell != null) views.setOnClickFillInIntent(viewId, WidgetIntents.openCalendarFill(cell.day))
            }

            CellKind.START -> {
                views.setInt(viewId, "setBackgroundResource", START_BACKGROUNDS[accentIndex(cell.accent)])
                views.setTextViewText(viewId, withMore(cell, cell.text))
                views.setTextColor(viewId, if (cell.done) WidgetColors.TEXT_LOW else WidgetColors.TEXT_HI)
                views.setOnClickFillInIntent(viewId, WidgetIntents.openTaskFill(cell.boardId, cell.taskId))
            }

            CellKind.CONTINUE -> {
                views.setInt(viewId, "setBackgroundColor", blockColor(cell.accent))
                views.setTextViewText(viewId, if (cell.done && cell.text.isNotEmpty()) struck(cell.text) else cell.text)
                views.setTextColor(viewId, if (cell.done) WidgetColors.TEXT_LOW else WidgetColors.TEXT_BLOCK)
                views.setOnClickFillInIntent(viewId, WidgetIntents.openTaskFill(cell.boardId, cell.taskId))
            }

            CellKind.DEADLINE -> {
                views.setInt(viewId, "setBackgroundColor", WidgetColors.DEADLINE_BG)
                views.setTextViewText(viewId, withMore(cell, cell.text))
                views.setTextColor(viewId, if (cell.done) WidgetColors.TEXT_LOW else WidgetColors.TEXT_HI)
                views.setOnClickFillInIntent(viewId, WidgetIntents.openTaskFill(cell.boardId, cell.taskId))
            }
        }
    }

    /** Ten viec, gach ngang neu da xong; them "+1" (mau xanh nhat) neu cung gio con viec khac bat dau. */
    private fun withMore(cell: WeekCell, text: String): CharSequence {
        val body: CharSequence = if (cell.done) struck(text) else text
        if (cell.more <= 0) return body
        val prefix = "+${cell.more} "
        return SpannableStringBuilder(prefix).append(body).apply {
            setSpan(ForegroundColorSpan(WidgetColors.TIME_BLUE), 0, prefix.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(StyleSpan(Typeface.BOLD), 0, prefix.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = position.toLong()

    override fun hasStableIds(): Boolean = false

    private companion object {
        val CELL_IDS = intArrayOf(
            R.id.cell_0, R.id.cell_1, R.id.cell_2, R.id.cell_3,
            R.id.cell_4, R.id.cell_5, R.id.cell_6
        )

        /** Nen o dau tien cua viec (vach mau o tren), theo tung mau nhan. */
        val START_BACKGROUNDS = intArrayOf(
            R.drawable.widget_cell_start_0, R.drawable.widget_cell_start_1, R.drawable.widget_cell_start_2,
            R.drawable.widget_cell_start_3, R.drawable.widget_cell_start_4, R.drawable.widget_cell_start_5,
            R.drawable.widget_cell_start_6
        )

        /** Mau nen cac o tiep theo cua viec: phai trung voi phan nen trong widget_cell_start_N. */
        fun blockColor(accent: Int): Int = blendArgb(accentArgb(accent), WidgetColors.GRID, 0.30f)
    }
}

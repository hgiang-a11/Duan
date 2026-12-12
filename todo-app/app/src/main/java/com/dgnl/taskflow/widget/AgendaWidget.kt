package com.dgnl.taskflow.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.dgnl.taskflow.R
import com.dgnl.taskflow.data.accentArgb
import com.dgnl.taskflow.data.blendArgb
import com.dgnl.taskflow.ui.calendar.VN_WEEKDAYS_SHORT
import com.dgnl.taskflow.ui.calendar.dayMonthText
import com.dgnl.taskflow.ui.calendar.weekdayIndex

/**
 * Tien ich 2x2 "Lịch sắp tới": danh sach viec cua hom nay va cac ngay sau,
 * luot xuong de xem tiep. Bam vao mot viec de mo viec do, bam ten ngay de mo lich.
 */
class AgendaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        update(context, appWidgetManager, appWidgetIds)
        WidgetUpdater.syncAlarms(context, this)
    }

    override fun onDisabled(context: Context) {
        WidgetUpdater.syncAlarms(context, this)
    }

    companion object {
        fun update(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
            val today = WidgetData.today()
            appWidgetIds.forEach { id ->
                runCatching { manager.updateAppWidget(id, views(context, id, today)) }
            }
            runCatching { manager.notifyAppWidgetViewDataChanged(appWidgetIds, R.id.agenda_list) }
        }

        private fun views(context: Context, appWidgetId: Int, today: Long): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_agenda)
            views.setTextViewText(R.id.agenda_date, "${VN_WEEKDAYS_SHORT[weekdayIndex(today)]} ${dayMonthText(today)}")

            val service = Intent(context, AgendaWidgetService::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            // Moi tien ich mot dia chi rieng, de he thong khong dung chung danh sach giua cac tien ich.
            service.data = Uri.parse(service.toUri(Intent.URI_INTENT_SCHEME))
            @Suppress("DEPRECATION")
            views.setRemoteAdapter(R.id.agenda_list, service)
            views.setPendingIntentTemplate(R.id.agenda_list, WidgetIntents.listTemplate(context, "agenda", appWidgetId))
            views.setOnClickPendingIntent(
                R.id.agenda_header,
                WidgetIntents.openCalendar(context, "agenda", appWidgetId, today)
            )
            return views
        }
    }
}

/** Cung cap tung dong cho danh sach cua tien ich "Lịch sắp tới". */
class AgendaWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = AgendaFactory(applicationContext)
}

private class AgendaFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {

    @Volatile
    private var rows: List<AgendaRow> = emptyList()

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        rows = buildAgenda(WidgetData.boards(context), WidgetData.today())
    }

    override fun onDestroy() {
        rows = emptyList()
    }

    override fun getCount(): Int = rows.size

    override fun getViewAt(position: Int): RemoteViews {
        // Moi dong deu dat lai DAY DU noi dung va mau: he thong co the dung lai o cu cua dong khac.
        return when (val row = rows.getOrNull(position)) {
            is AgendaRow.DayHeader -> RemoteViews(context.packageName, R.layout.widget_agenda_day).apply {
                setTextViewText(R.id.day_label, row.label)
                setTextColor(
                    R.id.day_label,
                    when {
                        row.isToday -> WidgetColors.TODAY_TEXT
                        row.isSunday -> WidgetColors.SUNDAY
                        else -> WidgetColors.TIME_BLUE
                    }
                )
                setTextViewText(R.id.day_count, if (row.count > 0) "${row.count} việc" else "")
                setOnClickFillInIntent(R.id.day_row, WidgetIntents.openCalendarFill(row.day))
            }

            is AgendaRow.Item -> RemoteViews(context.packageName, R.layout.widget_agenda_item).apply {
                val accent = accentArgb(row.accent)
                setInt(
                    R.id.item_bar,
                    "setBackgroundColor",
                    if (row.done) blendArgb(accent, WidgetColors.ITEM, 0.35f) else accent
                )
                setTextViewText(R.id.item_title, if (row.done) struck(row.title) else row.title)
                setTextColor(R.id.item_title, if (row.done) WidgetColors.TEXT_LOW else WidgetColors.TEXT_HI)
                setTextViewText(R.id.item_meta, "${row.time} · ${row.boardName}")
                setTextColor(
                    R.id.item_meta,
                    when {
                        row.done -> WidgetColors.TEXT_LOW
                        row.deadline -> WidgetColors.DEADLINE_TEXT
                        else -> WidgetColors.TEXT_MID
                    }
                )
                setOnClickFillInIntent(R.id.item_row, WidgetIntents.openTaskFill(row.boardId, row.taskId))
            }

            is AgendaRow.Empty -> RemoteViews(context.packageName, R.layout.widget_agenda_empty).apply {
                setTextViewText(R.id.empty_text, row.text)
                setOnClickFillInIntent(R.id.empty_text, WidgetIntents.openCalendarFill(row.day))
            }

            null -> RemoteViews(context.packageName, R.layout.widget_agenda_empty).apply {
                setTextViewText(R.id.empty_text, "")
            }
        }
    }

    override fun getLoadingView(): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_agenda_empty).apply {
            setTextViewText(R.id.empty_text, "Đang tải…")
        }

    override fun getViewTypeCount(): Int = 3

    override fun getItemId(position: Int): Long = position.toLong()

    override fun hasStableIds(): Boolean = false
}

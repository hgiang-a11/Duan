package com.dgnl.taskflow.widget

import com.dgnl.taskflow.data.Board
import com.dgnl.taskflow.data.Task
import com.dgnl.taskflow.data.TaskStatus
import com.dgnl.taskflow.ui.calendar.CalendarItem
import com.dgnl.taskflow.ui.calendar.HourWindow
import com.dgnl.taskflow.ui.calendar.VN_WEEKDAYS_SHORT
import com.dgnl.taskflow.ui.calendar.compactTimeRange
import com.dgnl.taskflow.ui.calendar.dayMonthText
import com.dgnl.taskflow.ui.calendar.deadlinesForDay
import com.dgnl.taskflow.ui.calendar.itemsForDay
import com.dgnl.taskflow.ui.calendar.visibleHourWindow
import com.dgnl.taskflow.ui.calendar.weekdayIndex

/*
 * Phan tinh toan cua hai tien ich man hinh chinh (khong dung Android) de de kiem thu:
 *  - tien ich 2x2: danh sach lich theo tung ngay, luot xuong de xem cac ngay sau;
 *  - tien ich 4x2: luoi lich tuan (7 cot ngay x cac hang gio), luot len/xuong de xem.
 */

private const val UNTITLED = "(Chưa đặt tên)"

/** Viec da xong vao ngay [day] chua. Danh sach lap lai: chi hom nay mang trang thai that. */
fun isDoneOn(task: Task, repeating: Boolean, day: Long, today: Long): Boolean =
    task.status == TaskStatus.DONE && (!repeating || day == today)

// ---------------------------------------------------------------------------
// Tien ich 2x2: danh sach lich theo ngay
// ---------------------------------------------------------------------------

/** So ngay hien trong tien ich danh sach (tinh ca hom nay). */
const val AGENDA_DAYS = 30

/** Mot dong cua tien ich danh sach. */
sealed interface AgendaRow {
    val day: Long

    /** Dong ten ngay, vi du "Hôm nay · T7 12/12". */
    data class DayHeader(
        override val day: Long,
        val label: String,
        val isToday: Boolean,
        val isSunday: Boolean,
        /** So viec trong ngay. */
        val count: Int
    ) : AgendaRow

    /** Mot viec trong ngay. */
    data class Item(
        override val day: Long,
        val boardId: String,
        val taskId: String,
        val title: String,
        /** "7:00–9:30", "7:00" hoac "Hạn chót". */
        val time: String,
        val boardName: String,
        val accent: Int,
        val done: Boolean,
        /** Viec khong co gio, den han dung ngay nay. */
        val deadline: Boolean
    ) : AgendaRow

    /** Hom nay khong co viec nao. */
    data class Empty(override val day: Long, val text: String) : AgendaRow
}

/** "Hôm nay · T7 12/12", "Ngày mai · CN 13/12", "T2 14/12". */
fun agendaDayLabel(day: Long, today: Long): String {
    val date = "${VN_WEEKDAYS_SHORT[weekdayIndex(day)]} ${dayMonthText(day)}"
    return when (day - today) {
        0L -> "Hôm nay · $date"
        1L -> "Ngày mai · $date"
        else -> date
    }
}

/**
 * Danh sach lich tu hom nay den [days] ngay sau: moi ngay co viec gom mot dong ten ngay,
 * cac viec den han (khong co gio) roi den cac viec co gio theo thu tu gio.
 * Ngay khong co viec thi bo qua, rieng hom nay luon hien (kem dong "Không có lịch nào").
 */
fun buildAgenda(boards: List<Board>, today: Long, days: Int = AGENDA_DAYS): List<AgendaRow> {
    val rows = ArrayList<AgendaRow>()
    for (offset in 0 until days) {
        val day = today + offset
        val deadlines = deadlinesForDay(boards, day)
        val timed = itemsForDay(boards, day)
        val count = deadlines.size + timed.size
        if (count == 0 && day != today) continue

        rows.add(
            AgendaRow.DayHeader(
                day = day,
                label = agendaDayLabel(day, today),
                isToday = day == today,
                isSunday = weekdayIndex(day) == 6,
                count = count
            )
        )
        if (count == 0) {
            rows.add(AgendaRow.Empty(day, "Không có lịch nào"))
            continue
        }
        deadlines.forEach { (board, task) ->
            rows.add(
                AgendaRow.Item(
                    day = day,
                    boardId = board.id,
                    taskId = task.id,
                    title = task.title.ifBlank { UNTITLED },
                    time = "Hạn chót",
                    boardName = board.name,
                    accent = board.accent,
                    done = isDoneOn(task, board.repeatDaily, day, today),
                    deadline = true
                )
            )
        }
        timed.forEach { item ->
            rows.add(
                AgendaRow.Item(
                    day = day,
                    boardId = item.board.id,
                    taskId = item.task.id,
                    title = item.task.title.ifBlank { UNTITLED },
                    time = compactTimeRange(item.start, item.task.endMinute?.takeIf { it > item.start }),
                    boardName = item.board.name,
                    accent = item.board.accent,
                    done = isDoneOn(item.task, item.repeating, day, today),
                    deadline = false
                )
            )
        }
    }
    return rows
}

// ---------------------------------------------------------------------------
// Tien ich 4x2: luoi lich tuan
// ---------------------------------------------------------------------------

enum class CellKind {
    /** O trong. */
    EMPTY,

    /** Hang dau tien cua mot viec: hien ten viec. */
    START,

    /** Cac hang tiep theo cua viec dang dien ra: hien gio, roi ghi chu (phong hoc...). */
    CONTINUE,

    /** O cua hang "Hạn": viec den han trong ngay. */
    DEADLINE
}

data class WeekCell(
    val day: Long,
    val kind: CellKind,
    val text: String = "",
    val accent: Int = 0,
    val boardId: String? = null,
    val taskId: String? = null,
    val done: Boolean = false,
    /** So viec khac cung bat dau trong gio nay ma o hep khong hien ten (hien them "+1"...). */
    val more: Int = 0
)

data class WeekRow(
    /** Gio cua hang; null la hang "Hạn". */
    val hour: Int?,
    val label: String,
    val cells: List<WeekCell>
)

data class WeekGrid(
    val weekStart: Long,
    val days: List<Long>,
    /** Cot cua hom nay (0..6), hoac -1 neu tuan nay khong chua hom nay. */
    val todayIndex: Int,
    val window: HourWindow,
    val rows: List<WeekRow>
)

/**
 * Lap luoi lich cho tuan bat dau tu [weekStart] (thu Hai): moi hang la mot gio trong khung gio
 * can hien (giong man hinh lich trong app), them hang "Hạn" o tren neu tuan co viec den han.
 */
fun buildWeekGrid(boards: List<Board>, weekStart: Long, today: Long): WeekGrid {
    val days = (0 until 7).map { weekStart + it }
    val itemsByDay = days.map { itemsForDay(boards, it) }
    val deadlinesByDay = days.map { deadlinesForDay(boards, it) }
    val window = visibleHourWindow(itemsByDay)
    val rows = ArrayList<WeekRow>()

    if (deadlinesByDay.any { it.isNotEmpty() }) {
        val cells = days.mapIndexed { i, day ->
            val list = deadlinesByDay[i]
            if (list.isEmpty()) {
                WeekCell(day, CellKind.EMPTY)
            } else {
                val (board, task) = list.first()
                WeekCell(
                    day = day,
                    kind = CellKind.DEADLINE,
                    text = task.title.ifBlank { UNTITLED },
                    accent = board.accent,
                    boardId = board.id,
                    taskId = task.id,
                    done = isDoneOn(task, board.repeatDaily, day, today),
                    more = list.size - 1
                )
            }
        }
        rows.add(WeekRow(null, "Hạn", cells))
    }

    for (hour in window.first until window.last) {
        val from = hour * 60
        val cells = days.mapIndexed { i, day -> cellAt(day, itemsByDay[i], from, from + 60, today) }
        rows.add(WeekRow(hour, "${hour}h", cells))
    }
    return WeekGrid(weekStart, days, days.indexOf(today), window, rows)
}

/** Noi dung o cua ngay [day] trong khoang [from, to) phut. */
private fun cellAt(day: Long, items: List<CalendarItem>, from: Int, to: Int, today: Long): WeekCell {
    val overlapping = items.filter { it.start < to && it.end > from }
    if (overlapping.isEmpty()) return WeekCell(day, CellKind.EMPTY)

    // Uu tien viec bat dau trong gio nay (de khong bi che boi viec dang dien ra tu truoc).
    // "+1" chi dem cac viec cung bat dau trong gio nay: viec dang dien ra tu truoc da hien o hang tren.
    val startingHere = overlapping.filter { it.start >= from }
    val starting = startingHere.firstOrNull()
    if (starting != null) {
        return WeekCell(
            day = day,
            kind = CellKind.START,
            text = starting.task.title.ifBlank { UNTITLED },
            accent = starting.board.accent,
            boardId = starting.board.id,
            taskId = starting.task.id,
            done = isDoneOn(starting.task, starting.repeating, day, today),
            more = startingHere.size - 1
        )
    }

    val main = overlapping.first()
    val text = when (from / 60 - main.start / 60) {
        1 -> compactTimeRange(main.start, main.task.endMinute?.takeIf { it > main.start })
        2 -> noteSnippet(main.task.note)
        else -> ""
    }
    return WeekCell(
        day = day,
        kind = CellKind.CONTINUE,
        text = text,
        accent = main.board.accent,
        boardId = main.board.id,
        taskId = main.task.id,
        done = isDoneOn(main.task, main.repeating, day, today)
    )
}

/**
 * Mot doan ngan cua ghi chu de hien trong o lich hep: uu tien doan co chu "Phòng"
 * (thoi khoa bieu thuong ghi "Mã: … · Nhóm: … · Phòng: 2A08"), neu khong thi lay doan dau.
 */
fun noteSnippet(note: String): String {
    val parts = note.split('·', '|', ',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() }
    return parts.firstOrNull { it.contains("phòng", ignoreCase = true) } ?: parts.firstOrNull().orEmpty()
}

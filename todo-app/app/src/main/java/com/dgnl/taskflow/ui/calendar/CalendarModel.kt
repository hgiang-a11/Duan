package com.dgnl.taskflow.ui.calendar

import com.dgnl.taskflow.data.Board
import com.dgnl.taskflow.data.Task
import com.dgnl.taskflow.data.displayEndMinute
import com.dgnl.taskflow.data.occursOn
import java.time.DayOfWeek
import java.time.LocalDate

/*
 * Phan tinh toan cua man hinh lich (khong dung Compose) de de kiem thu.
 */

/** Mot viec co gio hien tren lich vao mot ngay cu the. */
data class CalendarItem(
    val board: Board,
    val task: Task,
    val day: Long,
    val start: Int,
    val end: Int
) {
    /** Viec cua danh sach lap lai: chi ngay hom nay moi mang dung trang thai that. */
    val repeating: Boolean get() = board.repeatDaily
}

/** Vi tri da sap xep cua mot viec trong cot ngay: cot thu [column] tren tong [columns] cot. */
data class PlacedItem(
    val item: CalendarItem,
    val column: Int,
    val columns: Int,
    /** Trung gio voi mot viec khac trong cung ngay. */
    val conflict: Boolean
)

/** Thu hai cua tuan chua ngay [day]. */
fun weekStartOf(day: Long): Long {
    val date = LocalDate.ofEpochDay(day)
    return date.with(DayOfWeek.MONDAY).toEpochDay().let { monday ->
        if (monday > day) monday - 7 else monday
    }
}

/** Cac viec co gio dien ra vao ngay [day], theo thu tu gio bat dau. */
fun itemsForDay(boards: List<Board>, day: Long): List<CalendarItem> {
    val result = ArrayList<CalendarItem>()
    boards.forEach { board ->
        board.tasks.forEach { task ->
            if (task.occursOn(day, board.repeatDaily)) {
                val start = task.startMinute ?: return@forEach
                val end = task.displayEndMinute() ?: return@forEach
                result.add(CalendarItem(board, task, day, start, end))
            }
        }
    }
    result.sortWith(compareBy<CalendarItem>({ it.start }, { -it.end }, { it.task.title }))
    return result
}

/** Viec khong co gio nhung den han dung ngay [day] (hien o hang "Hạn"). */
fun deadlinesForDay(boards: List<Board>, day: Long): List<Pair<Board, Task>> {
    val result = ArrayList<Pair<Board, Task>>()
    boards.forEach { board ->
        board.tasks.forEach { task ->
            if (task.startMinute == null && task.dueDate == day) result.add(board to task)
        }
    }
    return result
}

/**
 * Xep cac viec trong mot ngay thanh cac cot khong de len nhau (giong lich Google).
 * [minVisualMinutes]: viec ngan hon van duoc ve toi thieu chung nay phut cho de doc,
 * nen khi xep cot cung tinh theo do dai da ve.
 */
fun layoutDay(items: List<CalendarItem>, minVisualMinutes: Int = 30): List<PlacedItem> {
    if (items.isEmpty()) return emptyList()
    val sorted = items.sortedWith(compareBy<CalendarItem>({ it.start }, { -it.end }))
    fun visualEnd(item: CalendarItem): Int = maxOf(item.end, item.start + minVisualMinutes)

    val placed = ArrayList<PlacedItem>(sorted.size)
    var cluster = ArrayList<Pair<CalendarItem, Int>>()
    val columnEnds = ArrayList<Int>()
    var clusterEnd = Int.MIN_VALUE

    fun flush() {
        val columns = columnEnds.size.coerceAtLeast(1)
        cluster.forEach { (item, column) ->
            val conflict = cluster.any { (other, _) ->
                other !== item && item.start < other.end && other.start < item.end
            }
            placed.add(PlacedItem(item, column, columns, conflict))
        }
        cluster = ArrayList()
        columnEnds.clear()
    }

    sorted.forEach { item ->
        if (cluster.isNotEmpty() && item.start >= clusterEnd) flush()
        var column = columnEnds.indexOfFirst { it <= item.start }
        if (column < 0) {
            column = columnEnds.size
            columnEnds.add(visualEnd(item))
        } else {
            columnEnds[column] = visualEnd(item)
        }
        cluster.add(item to column)
        clusterEnd = if (cluster.size == 1) visualEnd(item) else maxOf(clusterEnd, visualEnd(item))
    }
    flush()
    return placed
}

/** 6 tuan (42 o) hien trong lich thang chua ngay [anyDayInMonth], bat dau tu thu hai. */
fun monthGrid(anyDayInMonth: Long): List<Long> {
    val first = LocalDate.ofEpochDay(anyDayInMonth).withDayOfMonth(1).toEpochDay()
    val start = weekStartOf(first)
    return (0 until 42).map { start + it }
}

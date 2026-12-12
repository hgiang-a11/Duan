package com.dgnl.taskflow.ui.calendar

import com.dgnl.taskflow.data.Board
import com.dgnl.taskflow.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class CalendarModelTest {

    private val monday = LocalDate.of(2026, 3, 2).toEpochDay()

    @Test
    fun weekStartsOnMonday() {
        for (offset in 0..6) {
            assertEquals(monday, weekStartOf(monday + offset))
        }
        assertEquals(monday + 7, weekStartOf(monday + 7))
    }

    @Test
    fun monthGridHas42DaysFromMonday() {
        val grid = monthGrid(LocalDate.of(2026, 2, 15).toEpochDay())
        assertEquals(42, grid.size)
        assertEquals(DayOfWeek.MONDAY, LocalDate.ofEpochDay(grid.first()).dayOfWeek)
        assertTrue(LocalDate.of(2026, 2, 1).toEpochDay() in grid)
        assertTrue(LocalDate.of(2026, 2, 28).toEpochDay() in grid)
    }

    @Test
    fun itemsForDayIncludesDailyBoardsAndSortsByTime() {
        val daily = Board(
            name = "Buổi sáng",
            repeatDaily = true,
            tasks = listOf(Task(title = "Thể dục", startDate = monday - 3, startMinute = 6 * 60, endMinute = 6 * 60 + 30))
        )
        val school = Board(
            name = "Lịch học",
            tasks = listOf(
                Task(title = "Toán", startDate = monday, startMinute = 9 * 60),
                Task(title = "Văn", startDate = monday + 1, startMinute = 7 * 60),
                Task(title = "Không giờ", startDate = monday, dueDate = monday)
            )
        )
        val items = itemsForDay(listOf(school, daily), monday)
        assertEquals(listOf("Thể dục", "Toán"), items.map { it.task.title })
        assertTrue(items.first().repeating)
        assertEquals(10 * 60, items[1].end) // khong co gio ket thuc -> mac dinh 60 phut

        val deadlines = deadlinesForDay(listOf(school), monday)
        assertEquals(listOf("Không giờ"), deadlines.map { it.second.title })
    }

    @Test
    fun overlappingItemsShareColumnsAndAreMarked() {
        val board = Board(name = "B")
        fun item(title: String, start: Int, end: Int) =
            CalendarItem(board, Task(title = title, startDate = monday), monday, start, end)

        val a = item("A", 7 * 60, 9 * 60)
        val b = item("B", 8 * 60, 10 * 60)
        val c = item("C", 9 * 60, 9 * 60 + 30) // bat dau khi A ket thuc: dung lai cot cua A
        val d = item("D", 13 * 60, 14 * 60)    // cum rieng

        val placed = layoutDay(listOf(d, c, b, a)).associateBy { it.item.task.title }
        assertEquals(0, placed.getValue("A").column)
        assertEquals(1, placed.getValue("B").column)
        assertEquals(0, placed.getValue("C").column)
        assertEquals(2, placed.getValue("A").columns)
        assertTrue(placed.getValue("A").conflict)
        assertTrue(placed.getValue("B").conflict)
        assertTrue(placed.getValue("C").conflict) // C trung gio voi B
        assertEquals(1, placed.getValue("D").columns)
        assertFalse(placed.getValue("D").conflict)
    }

    @Test
    fun touchingItemsAreNotConflicts() {
        val board = Board(name = "B")
        val first = CalendarItem(board, Task(title = "1", startDate = monday), monday, 60, 120)
        val second = CalendarItem(board, Task(title = "2", startDate = monday), monday, 120, 180)
        val placed = layoutDay(listOf(first, second))
        assertTrue(placed.none { it.conflict })
    }

    @Test
    fun weekLabelsLikeTheTimetable() {
        val week = LocalDate.of(2026, 12, 7).toEpochDay()
        assertEquals(50, weekNumberOf(week))
        assertEquals("Tuần 50 [từ ngày 07/12/2026 đến ngày 13/12/2026]", weekSelectorLabel(week))
        assertEquals("Tuần 50 · 07/12 – 13/12", weekShortLabel(week))
        // Tuan vat qua nam moi.
        val newYear = LocalDate.of(2026, 12, 28).toEpochDay()
        assertEquals("Tuần 53 [từ ngày 28/12/2026 đến ngày 03/01/2027]", weekSelectorLabel(newYear))
    }

    @Test
    fun compactTimesAndHourWindow() {
        assertEquals("7:00–9:30", compactTimeRange(7 * 60, 9 * 60 + 30))
        assertEquals("7:00", compactTimeRange(7 * 60, null))
        assertEquals("13:05", compactTimeRange(13 * 60 + 5, 13 * 60))

        assertEquals(HourWindow(6, 22), visibleHourWindow(emptyList()))
        val board = Board(name = "B")
        val early = CalendarItem(board, Task(title = "Sớm"), monday, 5 * 60 + 30, 6 * 60)
        val late = CalendarItem(board, Task(title = "Khuya"), monday, 23 * 60, 24 * 60)
        val window = visibleHourWindow(listOf(listOf(early), listOf(late)))
        assertEquals(HourWindow(5, 24), window)
        assertEquals(19, window.hours)
        assertEquals(5 * 60, window.startMinute)
    }
}

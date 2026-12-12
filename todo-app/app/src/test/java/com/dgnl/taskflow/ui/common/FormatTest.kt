package com.dgnl.taskflow.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class FormatTest {

    private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).toEpochDay()

    @Test
    fun dayWithWeekday_relativeWords() {
        val today = day(2026, 12, 12)
        assertEquals("Hôm nay", formatDayWithWeekday(today, today))
        assertEquals("Ngày mai", formatDayWithWeekday(today + 1, today))
        assertEquals("Hôm qua", formatDayWithWeekday(today - 1, today))
    }

    @Test
    fun dayWithWeekday_weekdayAndDate() {
        val today = day(2026, 12, 12) // thu Bay
        assertEquals("T2 07/12", formatDayWithWeekday(day(2026, 12, 7), today))
        assertEquals("T6 04/12", formatDayWithWeekday(day(2026, 12, 4), today))
        assertEquals("CN 20/12", formatDayWithWeekday(day(2026, 12, 20), today))
        assertEquals("T7 02/01", formatDayWithWeekday(day(2027, 1, 2), today))
    }
}

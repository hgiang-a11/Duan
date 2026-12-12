package com.dgnl.taskflow.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ScheduleTest {

    private val zone: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")
    private val monday: LocalDate = LocalDate.of(2026, 3, 2)
    private val day = monday.toEpochDay()

    private fun at(date: LocalDate, hour: Int, minute: Int): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun formatsAndParsesTimes() {
        assertEquals("07:05", formatMinuteOfDay(425))
        assertEquals("23:59", formatMinuteOfDay(5000))
        assertEquals(425, parseMinuteOfDay("7:05"))
        assertEquals(425, parseMinuteOfDay("07h05"))
        assertEquals(420, parseMinuteOfDay("7h"))
        assertNull(parseMinuteOfDay("24:00"))
        assertNull(parseMinuteOfDay("7:61"))
        assertNull(parseMinuteOfDay("abc"))
    }

    @Test
    fun timeRangeAndDisplayEnd() {
        val task = Task(title = "Học", startMinute = 420, endMinute = 570)
        assertEquals("07:00 – 09:30", task.timeRangeText())
        assertEquals(570, task.displayEndMinute())
        val noEnd = Task(title = "Chạy", startMinute = 23 * 60 + 30)
        assertEquals("23:30", noEnd.timeRangeText())
        assertEquals(MINUTES_PER_DAY, noEnd.displayEndMinute())
        assertNull(Task(title = "Không giờ").timeRangeText())
    }

    @Test
    fun occursOnHandlesDailyRange() {
        val task = Task(title = "Tập", startDate = day, dueDate = day + 2, startMinute = 360)
        assertTrue(task.occursOn(day, repeatDaily = false))
        assertTrue(!task.occursOn(day + 1, repeatDaily = false))
        assertTrue(task.occursOn(day + 2, repeatDaily = true))
        assertTrue(!task.occursOn(day + 3, repeatDaily = true))
        assertTrue(!task.occursOn(day - 1, repeatDaily = true))
        assertTrue(!Task(title = "x", startDate = day).occursOn(day, repeatDaily = false))
    }

    @Test
    fun planReminderForOneOffTask() {
        val task = Task(title = "Họp", startDate = day, startMinute = 9 * 60, remindBefore = 15)
        val expected = at(monday, 8, 45)
        assertEquals(ReminderPlan(expected, day), planReminder(task, false, at(monday, 8, 0), zone))
        // Bao thuc den tre 10 phut van con nhac.
        assertEquals(expected, planReminder(task, false, at(monday, 8, 55), zone)?.triggerAt)
        // Da nhac roi thi khong nhac lai.
        assertNull(planReminder(task, false, at(monday, 8, 55), zone, lastFiredTrigger = expected))
        // Tre qua lau thi bo.
        assertNull(planReminder(task, false, at(monday, 11, 0), zone))
        // Viec da xong thi khong nhac.
        assertNull(planReminder(task.copy(status = TaskStatus.DONE), false, at(monday, 8, 0), zone))
        // Khong dat nhac.
        assertNull(planReminder(task.copy(remindBefore = null), false, at(monday, 8, 0), zone))
    }

    @Test
    fun planReminderForDailyTask() {
        val task = Task(title = "Thể dục", startDate = day, dueDate = day + 1, startMinute = 6 * 60, remindBefore = 5)
        // Truoc gio hom nay -> nhac hom nay.
        assertEquals(ReminderPlan(at(monday, 5, 55), day), planReminder(task, true, at(monday, 5, 0), zone))
        // Da qua gio (va da nhac) -> nhac ngay mai.
        val fired = at(monday, 5, 55)
        assertEquals(
            ReminderPlan(at(monday.plusDays(1), 5, 55), day + 1),
            planReminder(task, true, at(monday, 7, 0), zone, lastFiredTrigger = fired)
        )
        // Hom nay da xong -> bo lan hom nay, nhac ngay mai.
        assertEquals(
            day + 1,
            planReminder(task.copy(status = TaskStatus.DONE), true, at(monday, 5, 0), zone)?.occurrenceDay
        )
        // Qua ngay lap cuoi cung -> het nhac.
        assertNull(planReminder(task, true, at(monday.plusDays(2), 5, 0), zone))
        // Chua toi ngay bat dau -> nhac vao ngay bat dau.
        val later = task.copy(startDate = day + 5, dueDate = null)
        assertEquals(day + 5, planReminder(later, true, at(monday, 5, 0), zone)?.occurrenceDay)
    }

    @Test
    fun nextMidnightIsStartOfTomorrow() {
        assertEquals(at(monday.plusDays(1), 0, 0), nextMidnightMillis(at(monday, 23, 59), zone))
        assertEquals(at(monday.plusDays(1), 0, 0), nextMidnightMillis(at(monday, 0, 0), zone))
    }

    @Test
    fun dailyBoardsResetAtNewDay() {
        val done = Task(title = "Uống nước", status = TaskStatus.DONE, completedAt = 5L)
        val doing = Task(title = "Đọc sách", status = TaskStatus.DOING)
        val daily = Board(name = "Buổi sáng", tasks = listOf(done, doing), repeatDaily = true, lastResetDay = day - 1)
        val normal = Board(name = "Việc khác", tasks = listOf(done))
        val now = at(monday, 0, 0)

        val result = resetDailyBoards(listOf(daily, normal), day, now)
        val reset = result[0]
        assertEquals(day, reset.lastResetDay)
        assertTrue(reset.tasks.all { it.status == TaskStatus.TODO && it.completedAt == null })
        assertEquals(now, reset.tasks[0].updatedAt)
        // Danh sach thuong khong bi dung toi.
        assertSame(normal, result[1])

        // Cung ngay thi khong doi gi (tra ve dung doi tuong cu).
        assertSame(result, resetDailyBoards(result, day, now))

        // Dong ho bi chinh lui: chi sua ngay, giu nguyen tien do.
        val future = daily.copy(lastResetDay = day + 3)
        val fixed = resetDailyBoards(listOf(future), day, now).single()
        assertEquals(day, fixed.lastResetDay)
        assertEquals(TaskStatus.DONE, fixed.tasks[0].status)
    }

    @Test
    fun normalizedTimesDropsInvalidValues() {
        val bad = Task(title = "x", startMinute = 600, endMinute = 500, remindBefore = 20_000)
        val fixed = bad.normalizedTimes()
        assertEquals(600, fixed.startMinute)
        assertNull(fixed.endMinute)
        assertNull(fixed.remindBefore)

        val noStart = Task(title = "y", endMinute = 700, remindBefore = 5).normalizedTimes()
        assertNull(noStart.endMinute)
        assertNull(noStart.remindBefore)

        val good = Task(title = "z", startMinute = 60, endMinute = 120, remindBefore = 0)
        assertSame(good, good.normalizedTimes())
    }

    @Test
    fun labelsInVietnamese() {
        assertEquals("Đúng giờ", reminderLeadLabel(0))
        assertEquals("Trước 15 phút", reminderLeadLabel(15))
        assertEquals("Trước 2 giờ", reminderLeadLabel(120))
        assertEquals("Trước 1 ngày", reminderLeadLabel(1440))
        assertEquals("1 giờ 30 phút", formatDurationVi(90))
        assertEquals("45 phút", formatDurationVi(45))
        assertNotNull(REMINDER_OPTIONS.firstOrNull { it == 0 })
    }
}

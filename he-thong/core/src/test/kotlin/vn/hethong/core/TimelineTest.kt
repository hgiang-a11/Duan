package vn.hethong.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineTest {
    private fun ms(date: String, time: String) = Moment.at(date, time).epochMs
    private fun GameState.titles(from: Pair<String, String>, to: Pair<String, String>) =
        reminders(ms(from.first, from.second), ms(to.first, to.second)).map { clockText(Moment(it.atMs).minute) + " " + it.title }

    @Test
    fun `lịch thứ 2 đúng thứ tự như mục 5`() {
        val lines = cycleTwo().timeline(LocalDate.parse("2026-11-30")).map { "${it.timeText} ${it.title}" }
        assertEquals("5:15 Dậy", lines.first())
        assertEquals("22:45 Ngủ", lines.last())
        val wanted = listOf("6:00–7:00 Ăn sáng", "11:00 Ăn trưa", "11:30–12:30 Học chính Triết", "12:30 Phụ 1", "18:00–19:00 Ăn tối", "19:00–21:00 Phụ 2", "21:40–22:10 Vận động", "22:15 Tổng kết cuối ngày")
        assertEquals(wanted, lines.filter { it in wanted })
    }

    @Test
    fun `thứ 5 có thể dục ở trường thì không ghi thêm dòng vận động`() {
        val day = cycleTwo().timeline(LocalDate.parse("2026-12-03"))
        assertTrue(day.none { it.title == "Vận động" })
        assertTrue(day.any { it.title == "Giáo dục thể chất" })
    }

    @Test
    fun `môn phụ ghi rõ là từ ngày 8`() {
        val s = cycleTwo()
        fun side(date: String) = s.timeline(LocalDate.parse(date)).first { it.title == "Môn phụ" }.detail
        assertEquals("có từ Ngày 8", side("2026-11-28"))
        assertEquals("Lập trình hoặc Đồ họa, 30 phút", side("2026-12-05"))
    }

    @Test
    fun `lời nhắc một ngày chưa làm gì`() {
        val list = cycleTwo().titles("2026-11-30" to "00:00", "2026-11-30" to "23:59")
        assertEquals("05:15 Ngày 3, Thứ 2", list.first())
        assertTrue("06:00 Ăn sáng" in list)
        assertTrue("11:00 Ăn trưa" in list)
        assertTrue("11:30 Học Triết 45 phút" in list)
        assertTrue("21:40 Tập buổi Đẩy" in list)
        assertTrue("22:15 Tổng kết cuối ngày" in list)
        assertEquals("23:20 Còn 40 phút để tổng kết", list.last())
    }

    @Test
    fun `việc xong rồi thì không nhắc nữa`() {
        val play = Play(cycleTwo())
        play.at("2026-11-28", "06:30") { openDay() }
        play.at("2026-11-28", "06:35") { checkMeal(Meal.SANG, 450, "bánh mì", true) }
        val list = play.state.titles("2026-11-28" to "06:36", "2026-11-28" to "23:59")
        assertTrue(list.none { "ăn sáng" in it.lowercase() })
        assertTrue(list.any { it == "11:00 Ăn trưa" })
        assertTrue(list.none { it.startsWith("07:00 Ngày") })
        play.at("2026-11-28", "09:00") { startStudy(StudyRequest(SessionKind.HOC, Subject.TRIET)) }
        val busy = play.state.titles("2026-11-28" to "09:01", "2026-11-28" to "23:59")
        assertFalse("09:45 Chưa bắt đầu học" in busy)
        assertTrue("09:30 Đủ 30 phút" in busy)
    }

    @Test
    fun `tắt nhắc giờ thì không có lời nhắc nào, ngày đã tổng kết cũng vậy`() {
        val s = cycleTwo()
        assertTrue(s.copy(options = s.options.copy(notifications = false)).titles("2026-11-30" to "00:00", "2026-11-30" to "23:59").isEmpty())
        val play = Play(s)
        play.perfectDay("2026-11-28")
        assertTrue(play.state.titles("2026-11-28" to "22:10", "2026-11-28" to "23:59").isEmpty())
        assertTrue(play.state.titles("2026-11-28" to "22:10", "2026-11-29" to "08:00").any { it == "07:00 Ngày 2, Chủ nhật" })
    }

    @Test
    fun `lịch tháng đúng mặt từng ngày, tạm dừng vẫn đếm ngày`() {
        val play = Play(cycleTwo())
        play.perfectDay("2026-11-28")
        play.perfectDay("2026-11-29", "21:35")
        play.at("2026-12-03", "08:00") { answerGap(played = false) }
        val s = play.state
        val today = LocalDate.parse("2026-12-03")
        fun face(iso: String) = s.face(LocalDate.parse(iso), today)
        assertEquals(DayFace.BEFORE, face("2026-11-27"))
        assertEquals(listOf(DayFace.PERFECT, DayFace.PERFECT), listOf(face("2026-11-28"), face("2026-11-29")))
        assertEquals(List(3) { DayFace.PAUSED }, listOf("2026-11-30", "2026-12-01", "2026-12-02").map(::face))
        assertEquals(DayFace.TODAY, face("2026-12-03"))
        assertEquals(DayFace.FUTURE, face("2026-12-04"))
        // Ngày 6 trên lịch, nhưng mới là ngày chơi thứ 3 nên mức ăn vẫn ở tuần 1.
        assertEquals(6, s.dayNumber(today))
        assertEquals(1, s.cycle.weekOf(today))
    }
}

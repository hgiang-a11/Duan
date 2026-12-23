package vn.hethong.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ô "Bây giờ": lúc nào thì mời làm việc gì. */
class NextTest {
    private val monday = "2026-11-30"
    private val tuesday = "2026-12-01"

    private fun day(date: String, open: String = "05:20"): Play {
        val play = Play(cycleTwo())
        generateSequence(java.time.LocalDate.parse("2026-11-28")) { it.plusDays(1) }.takeWhile { it.toString() < date }.forEach { play.perfectDay(it.toString()) }
        play.at(date, open) { openDay() }
        return play
    }

    private fun Play.next(date: String, time: String) = state.nextUps(Moment.at(date, time))

    @Test
    fun `trong khung bữa ăn thì mời ăn, hết khung thì mời việc đang tới giờ`() {
        val play = day(monday)
        assertEquals(MissionId.AN_SANG, play.next(monday, "06:10").first().mission)
        assertEquals(NextUp.State.LIVE, play.next(monday, "06:10").first().state)
        play.at(monday, "06:30") { checkMeal(Meal.SANG, 450, "xôi", true) }
        // 9:00 chưa có gì tới giờ: việc gần nhất là vận động 10:40.
        val nine = play.next(monday, "09:00").first()
        assertEquals(MissionId.VAN_DONG, nine.mission)
        assertEquals(NextUp.State.SOON, nine.state)
        assertTrue(nine.detail, "còn 1 giờ 25 phút" in nine.detail)
        // 11:40 vừa trưa vừa giờ học: học hết hạn đúng giờ sớm hơn hoặc bằng bữa trưa thì vẫn thấy cả hai.
        val noon = play.next(monday, "11:40").filter { it.state == NextUp.State.LIVE }.map { it.mission }
        assertTrue("$noon", MissionId.AN_TRUA in noon && MissionId.HOC in noon)
    }

    @Test
    fun `bữa chính bị lỡ được nhắc trước khi mời tổng kết`() {
        val play = day(monday)
        play.at(monday, "06:30") { checkMeal(Meal.SANG, 450, "xôi", true) }
        play.at(monday, "10:45") { checkMove(MoveKind.NHE, "đi bộ", 15) }
        play.at(monday, "18:20") { checkMeal(Meal.TOI, 550, "cơm", true) }
        val night = play.next(monday, "21:45")
        assertEquals(MissionId.AN_TRUA, night.first().mission)
        assertEquals(NextUp.State.LATE, night.first().state)
        assertEquals(MissionId.HOC, night[1].mission)
        assertTrue(night.indexOfFirst { it.mission == MissionId.CUOI_NGAY } > 1)
    }

    @Test
    fun `xong hết việc thì mời tổng kết, tổng kết xong thì hết việc`() {
        val play = Play(cycleTwo())
        play.perfectDay("2026-11-28", closeAt = "21:00")
        assertTrue(play.next("2026-11-28", "21:30").isEmpty())
        val next = day(tuesday)
        Meal.entries.forEach { m -> next.at(tuesday, clockText(next.state.plan.slot(m).start + 5)) { checkMeal(m, rec.mealTarget(m), "đủ", true) } }
        next.at(tuesday, "13:30") { startStudy(StudyRequest(SessionKind.HOC, Subject.TOAN)) }
        next.at(tuesday, "14:20") { s.studySession()!!.exercises.forEachIndexed { i, e -> answer(SessionKind.HOC, i, e.answers.first()) }; finishStudy() }
        // Học xong thì mời Tiếng Anh ngay.
        assertEquals(MissionId.TIENG_ANH, next.next(tuesday, "14:21").first { it.state == NextUp.State.LIVE }.mission)
        next.at(tuesday, "14:25") { checkEnglish(newPhoto()) }
        next.at(tuesday, "14:50") { checkMove(MoveKind.NHE, "đi bộ", 15) }
        assertEquals(MissionId.CUOI_NGAY, next.next(tuesday, "21:30").first().mission)
        // Chưa đến giờ mở tổng kết thì chỉ báo sắp tới.
        assertEquals(NextUp.State.SOON, next.next(tuesday, "20:30").first().state)
    }

    @Test
    fun `hình phạt đến hạn được nhắc, hình phạt thể lực không mời sau 22 giờ 30`() {
        val play = day(monday)
        play.state = play.state.copy(
            penalties = listOf(Penalty(1, card = 1, drawn = "2026-11-29", due = monday), Penalty(2, card = 7, drawn = "2026-11-29", due = monday)),
        )
        fun cards(time: String) = play.next(monday, time).mapNotNull { (it.go as? Go.PenaltyInfo)?.id }
        assertEquals(listOf(1, 2), cards("15:00"))
        assertEquals(listOf(2), cards("22:40"))
    }

    @Test
    fun `ngày ốm chỉ nhắc ăn và tổng kết`() {
        val play = day(monday)
        play.at(monday, "08:00") { reportSick("sốt") }
        val left = play.next(monday, "12:00").map { it.mission }
        assertFalse("$left", MissionId.HOC in left || MissionId.VAN_DONG in left || MissionId.TIENG_ANH in left)
        assertTrue(MissionId.AN_TRUA in left && MissionId.CUOI_NGAY in left)
    }

    @Test
    fun `cách viết khoảng thời gian`() {
        assertEquals("0 phút", durationText(0))
        assertEquals("45 phút", durationText(45))
        assertEquals("2 giờ", durationText(120))
        assertEquals("2 giờ 15 phút", durationText(135))
    }
}

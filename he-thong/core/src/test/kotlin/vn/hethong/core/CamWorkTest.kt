package vn.hethong.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bảng số, lịch theo thứ, và luật tự xác nhận khi camera đếm đủ. */
class CamWorkTest {
    private val pushUps = CamJob.Train(CamDrill.HIT_DAT)
    private val squats = CamJob.Train(CamDrill.SQUAT)

    /** Ngày 1 là Thứ 2, 30/11/2026. */
    private fun monday() = GameState.fresh(LocalDate.parse("2026-11-30"))

    /** Đếm [times] cái, mỗi cái cách nhau 3 giây kể từ [time]. */
    private fun Play.count(job: CamJob, date: String, time: String, times: Int): CamStep {
        val start = Moment.at(date, time).epochMs
        return (0 until times).map { i -> Game(state, Moment(start + i * 3000L)).run { val step = countRep(job); state = s; step } }.last()
    }

    @Test
    fun `bang so dung nhu nguoi choi dat`() {
        assertEquals(listOf(SetGoal(2, 5), SetGoal(3, 8), SetGoal(3, 12)), CamDrill.HIT_DAT.goals)
        assertEquals(listOf(SetGoal(2, 10), SetGoal(3, 12), SetGoal(4, 15)), CamDrill.SQUAT.goals)
        assertEquals(listOf(160, 90, 160), CamDrill.HIT_DAT.run { listOf(open, deep, straight) })
        assertEquals(listOf(160, 100, null), CamDrill.SQUAT.run { listOf(open, deep, straight) })
        assertEquals(60 to 90, CamPlan.REST.first to CamPlan.REST.last)
        fun week(stage: Stage) = CamPlan.WEEK.getValue(stage).entries.sortedBy { it.key }.joinToString(" ") { "${it.key.shortVietnamese()} ${it.value.label}" }
        assertEquals("T2 Đẩy T4 Chân T6 Bụng", week(Stage.DAU))
        assertEquals("T2 Đẩy T3 Chân T5 Bụng T6 Đẩy T7 Chân", week(Stage.GIUA))
        assertEquals("T2 Đẩy T3 Chân T4 Bụng T5 Đẩy T6 Chân T7 Bụng", week(Stage.SAU))
    }

    @Test
    fun `dung thu thi dung bai, tuan dem tu ngay 1 cua he thong`() {
        val s = cycleTwo()
        assertEquals(CamDrill.HIT_DAT, s.camDrill(LocalDate.parse("2026-12-28")))
        assertEquals(CamDrill.SQUAT, s.camDrill(LocalDate.parse("2026-12-30")))
        assertEquals(Routine.BUNG to null, s.routine(LocalDate.parse("2027-01-01")) to s.camDrill(LocalDate.parse("2027-01-01")))
        listOf("2026-12-29", "2026-12-31", "2027-01-02", "2027-01-03").forEach { assertEquals(null, s.routine(LocalDate.parse(it))) }
        // Ngày 1 là Thứ 7, 28/11: tuần 1 hết ở Thứ 6 tuần sau.
        assertEquals(listOf(1, 1, 2, 5), listOf("2026-11-28", "2026-12-04", "2026-12-05", "2026-12-28").map { s.cycle.weekOf(LocalDate.parse(it)) })
        assertEquals(SetGoal(2, 5), s.camGoal(pushUps))
    }

    @Test
    fun `du hiep va so cai thi tu xac nhan van dong`() {
        val p = Play(monday())
        val d = "2026-11-30"
        p.at(d, "05:20") { openDay() }
        assertTrue(p.at(d, "10:41") { startCamera(pushUps) }.accepted)
        assertEquals(CamStep.Rep, p.count(pushUps, d, "10:41", 4))
        assertEquals(CamStep.SetDone, p.count(pushUps, d, "10:42", 1))
        assertEquals(0, p.state.xp)
        assertEquals(Mark.TODO, p.state.missions(LocalDate.parse(d)).first { it.id == MissionId.VAN_DONG }.mark)
        val step = p.count(pushUps, d, "10:44", 5) as CamStep.AllDone
        assertEquals("Vận động: ĐẠT", step.reply.title)
        assertEquals(listOf("Hít đất 2×5, camera đếm", "+25 XP · Thể lực +1"), step.reply.lines)
        assertEquals(25, p.state.xp)
        assertEquals("hít đất 2×5, camera đếm", p.record(d).moves.single().text)
        assertEquals(Mark.DONE, p.state.missions(LocalDate.parse(d)).first { it.id == MissionId.VAN_DONG }.mark)
        assertTrue(p.state.log.last().shown.startsWith("vận động · hít đất 2×5, camera đếm · đạt"))
        // Đếm dư không cộng gì thêm, mở lại thì được báo là đã đủ.
        assertEquals(CamStep.Rep, p.count(pushUps, d, "10:46", 3))
        assertEquals(listOf(5, 5), p.state.camTally(pushUps, LocalDate.parse(d)).reps)
        assertEquals(Tone.INFO, p.at(d, "10:47") { startCamera(pushUps) }.tone)
        // Làm thêm bài thứ hai: XP giữ nguyên, Thể lực thêm 1 vì buổi tập có 2 bài.
        p.count(squats, d, "10:50", 10)
        assertTrue(p.count(squats, d, "10:53", 10) is CamStep.AllDone)
        assertEquals(25 to 2, p.state.xp to p.state.stats.strength)
        // Mức tập của lịch cũ không bị đụng tới.
        assertEquals(Training(), p.state.training)
    }

    @Test
    fun `thoat giua chung thi giu trong ngay, sang ngay thi lam lai`() {
        val p = Play(monday())
        p.count(pushUps, "2026-11-30", "10:41", 8)
        p.state = StateCodec.decode(StateCodec.encode(p.state))
        val goal = p.state.camGoal(pushUps)!!
        val tally = p.state.camTally(pushUps, LocalDate.parse("2026-11-30"))
        assertEquals(listOf(5, 3), tally.reps)
        assertEquals(2 to 3, tally.setNumber(goal) to tally.inSet(goal))
        assertTrue(p.count(pushUps, "2026-11-30", "15:00", 2) is CamStep.AllDone)
        assertEquals(CamTally(), p.state.camTally(pushUps, LocalDate.parse("2026-12-01")))
    }

    @Test
    fun `nghi 60 den 90 giay giua hai hiep`() {
        val p = Play(monday())
        val d = "2026-11-30"
        val goal = p.state.camGoal(pushUps)!!
        p.count(pushUps, d, "10:41", 5)
        val tally = p.state.camTally(pushUps, LocalDate.parse(d))
        val done = Moment.at(d, "10:41:12").epochMs
        assertEquals(done, tally.restFrom)
        assertEquals(60_000L, tally.restLeft(goal, Moment(done)))
        assertEquals(15_000L, tally.restLeft(goal, Moment(done + 45_000)))
        assertEquals(0L to 61_000L, Moment(done + 61_000).let { tally.restLeft(goal, it) to tally.rested(goal, it) })
        assertEquals(null, tally.rested(goal, Moment(done + 91_000)))
        assertEquals(2 to 0, tally.setNumber(goal) to tally.inSet(goal))
    }

    @Test
    fun `giua hai hiep la nghi, roi vao hiep, roi qua lau`() {
        val d = "2026-11-30"
        val p = Play(monday())
        val goal = SetGoal(2, 5)
        fun pause(seconds: Int) = p.state.camTally(pushUps, LocalDate.parse(d)).pause(goal, Moment(Moment.at(d, "10:41:12").epochMs + seconds * 1000L))
        assertEquals(CamPause.NONE, pause(0))
        p.count(pushUps, d, "10:41", 4)
        assertEquals(CamPause.NONE, pause(-3))
        p.count(pushUps, d, "10:41:12", 1)
        assertEquals(listOf(CamPause.REST, CamPause.REST, CamPause.GO, CamPause.GO, CamPause.LATE), listOf(0, 59, 60, 90, 91).map(::pause))
        // Vào hiệp mới hoặc đã đủ bài thì hết nghỉ.
        p.count(pushUps, d, "10:42:30", 1)
        assertEquals(CamPause.NONE, pause(80))
        p.count(pushUps, d, "10:42:33", 4)
        assertEquals(CamPause.NONE, pause(95))
    }

    @Test
    fun `om, khong khoe, qua gio thi khong mo va khong dem`() {
        val d = "2026-11-30"
        val p = Play(monday())
        assertEquals("Sau 22:30 không tập thể lực nữa.", p.at(d, "22:31") { startCamera(CamJob.Trial(CamDrill.SQUAT)) }.lines.single())
        p.count(squats, d, "22:00", 3)
        assertTrue(p.count(squats, d, "22:31", 1) is CamStep.Stopped)
        assertEquals(listOf(3), p.state.camTally(squats, LocalDate.parse(d)).reps)
        p.at(d, "15:00") { reportUnwell() }
        assertEquals(Tone.WARN, p.at(d, "15:01") { startCamera(squats) }.tone)
        assertEquals(CamStep.Stopped("Đang chóng mặt hoặc đau khớp. Hôm nay nghỉ tập."), p.count(squats, d, "15:02", 1))
        p.at(d, "15:03") { recover() }
        assertTrue(p.at(d, "15:04") { startCamera(squats) }.accepted)
        p.at(d, "15:05") { reportSick("sốt") }
        assertEquals("Đang ốm. Hôm nay nghỉ tập.", p.at(d, "15:06") { startCamera(squats) }.lines.single())
        // Ngày đã tổng kết thì không ghi thêm việc.
        val q = Play(monday())
        q.at(d, "05:20") { openDay() }
        q.at(d, "21:00") { closeDay(today, NightAnswers()) }
        assertEquals("Hôm nay đã tổng kết", q.at(d, "21:30") { startCamera(squats) }.title)
    }

    @Test
    fun `hinh phat hit dat va squat dem bang camera`() {
        val d = LocalDate.parse("2026-11-30")
        val p = Play(monday().copy(penalties = listOf(Penalty(1, 1, times = 2, drawn = "2026-11-29", due = "$d"), Penalty(2, 2, drawn = "2026-11-29", due = "$d"), Penalty(3, 3, drawn = "2026-11-29", due = "$d"))))
        assertEquals(listOf(CamDrill.HIT_DAT, CamDrill.SQUAT, null), p.state.penalties.map { it.camDrill })
        val first = CamJob.Fine(1, CamDrill.HIT_DAT)
        val second = CamJob.Fine(2, CamDrill.SQUAT)
        assertEquals(SetGoal(2, 10) to SetGoal(1, 15), p.state.camGoal(first) to p.state.camGoal(second))
        assertTrue(p.at("$d", "16:00") { startCamera(first) }.accepted)
        assertEquals(CamStep.SetDone, p.count(first, "$d", "16:00", 10))
        // Đếm cho hình phạt không lẫn sang bài của nhiệm vụ Vận động.
        assertEquals(CamTally(), p.state.camTally(pushUps, d))
        assertEquals("Xong hình phạt 1", (p.count(first, "$d", "16:05", 10) as CamStep.AllDone).reply.title)
        assertEquals(listOf(PenaltyStatus.DONE, PenaltyStatus.WAITING, PenaltyStatus.WAITING), p.state.penalties.map { it.status })
        assertEquals(Tone.INFO, p.at("$d", "16:10") { startCamera(first) }.tone)
        assertTrue(p.count(second, "$d", "16:20", 15) is CamStep.AllDone)
        assertEquals(emptyList<MoveLog>(), p.record("$d").moves)
    }

    @Test
    fun `dem thu khong luu gi`() {
        val p = Play(monday())
        val before = p.state
        assertEquals(CamStep.Rep, p.count(CamJob.Trial(CamDrill.HIT_DAT), "2026-11-30", "10:00", 30))
        assertEquals(before, p.state)
    }
}

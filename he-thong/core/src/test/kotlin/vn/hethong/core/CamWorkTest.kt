package vn.hethong.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bảng số, và luật tự xác nhận khi camera đếm đủ. */
class CamWorkTest {
    private val raises = CamJob.Train(CamDrill.BAY_VAI)
    private val pushUps = CamJob.Train(CamDrill.HIT_DAT)
    private val squats = CamJob.Train(CamDrill.SQUAT)
    private val lunges = CamJob.Train(CamDrill.LUNGE)

    /** Ngày 1 là Thứ 2, 30/11/2026: buổi Đẩy. */
    private fun monday() = GameState.fresh(LocalDate.parse("2026-11-30"))
    private fun GameState.move(date: String) = missions(LocalDate.parse(date)).first { it.id == MissionId.VAN_DONG && it.carried == null }

    @Test
    fun `bang so dung nhu nguoi choi dat`() {
        fun goals(drill: CamDrill) = drill.goals.joinToString(" | ") { it?.short ?: "chưa" }
        assertEquals("2×10 | 3×12 | 3×15", goals(CamDrill.BAY_VAI))
        assertEquals("2×5 | 3×8 | 3×12", goals(CamDrill.HIT_DAT))
        assertEquals("2×5 | 3×8 | 3×10", goals(CamDrill.HIT_RONG))
        assertEquals("chưa | 2×5 | 3×8", goals(CamDrill.HIT_HEP))
        assertEquals("chưa | chưa | 3×6", goals(CamDrill.HIT_MONG))
        assertEquals("2×10 | 3×12 | 4×15", goals(CamDrill.SQUAT))
        assertEquals("2×6 mỗi chân | 3×8 mỗi chân | 3×12 mỗi chân", goals(CamDrill.LUNGE))
        assertEquals("2×8 | 3×12 | 3×15", goals(CamDrill.GAP_BUNG))
        assertEquals("2×6 | 3×8 | 3×12", goals(CamDrill.NANG_CHAN))
        assertEquals("2×20 giây | 3×30 giây | 3×45 giây", goals(CamDrill.PLANK))
        assertEquals("30/80 160/90 160/90 160/90 160/100 160/100 160/100 120/80 160/110 165/165", CamDrill.entries.joinToString(" ") { "${it.open}/${it.deep}" })
        assertEquals(listOf(0..100, 60..110), listOf(CamDrill.BAY_VAI.keep, CamDrill.HIT_MONG.keep))
        assertEquals(1.6f to 1f, CamDrill.HIT_RONG.grip!!.start to CamDrill.HIT_HEP.grip!!.endInclusive)
        assertEquals(60 to 90, CamPlan.REST.first to CamPlan.REST.last)
        fun week(stage: Stage) = CamPlan.WEEK.getValue(stage).entries.sortedBy { it.key }.joinToString(" ") { "${it.key.shortVietnamese()} ${it.value.label}" }
        assertEquals("T2 Đẩy T4 Chân T6 Bụng", week(Stage.DAU))
        assertEquals("T2 Đẩy T3 Chân T5 Bụng T6 Đẩy T7 Chân", week(Stage.GIUA))
        assertEquals("T2 Đẩy T3 Chân T4 Bụng T5 Đẩy T6 Chân T7 Bụng", week(Stage.SAU))
        fun drills(stage: Stage) = Routine.entries.joinToString(" | ") { r -> r.drills(stage).joinToString(", ") { it.label } }
        assertEquals("Bay vai ngang, Hít đất thường, Hít đất rộng tay | Squat, Lunge | Gập bụng, Nằm nâng chân, Plank", drills(Stage.DAU))
        assertEquals("Bay vai ngang, Hít đất thường, Hít đất rộng tay, Hít đất hẹp tay | Squat, Lunge | Gập bụng, Nằm nâng chân, Plank", drills(Stage.GIUA))
        assertEquals("Bay vai ngang, Hít đất thường, Hít đất rộng tay, Hít đất hẹp tay, Hít đất chổng mông | Squat, Lunge | Gập bụng, Nằm nâng chân, Plank", drills(Stage.SAU))
        // Hít đất quay chính diện, máy dựng sát sàn.
        assertEquals(Aim.SAN_TRUOC, CamDrill.HIT_DAT.aim)
    }

    @Test
    fun `du moi bai cua buoi thi tu xac nhan van dong`() {
        val p = Play(monday())
        val d = "2026-11-30"
        p.at(d, "05:20") { openDay() }
        assertEquals(listOf(Mark.TODO, "21:40, buổi Đẩy, 3 bài"), p.state.move(d).let { listOf(it.mark, it.detail) })
        assertTrue(p.at(d, "21:41") { startCamera(raises) }.accepted)
        assertEquals(CamStep.Rep, p.count(raises, d, "21:41", 9))
        assertEquals(CamStep.SetDone, p.count(raises, d, "21:42", 1))
        // Xong một bài thì chỉ sang bài kế, chưa đạt.
        assertEquals(CamStep.DrillDone(null, CamDrill.HIT_DAT), p.count(raises, d, "21:44", 10))
        assertEquals(CamStep.DrillDone(null, CamDrill.HIT_RONG), p.count(pushUps, d, "21:48", 10))
        assertEquals(listOf(Mark.TODO, "buổi Đẩy: xong 2/3 bài", 0), p.state.move(d).let { listOf(it.mark, it.detail, p.state.xp) })
        val step = p.count(CamJob.Train(CamDrill.HIT_RONG), d, "21:52", 10) as CamStep.DrillDone
        assertEquals("Vận động: ĐẠT", step.reply!!.title)
        assertEquals(listOf("Buổi Đẩy 3 bài, camera đếm", "+25 XP · Thể lực +3"), step.reply!!.lines)
        assertEquals(null, step.next)
        assertEquals(25 to 3, p.state.xp to p.state.stats.strength)
        assertEquals(listOf(Mark.DONE, "buổi Đẩy 3 bài, camera đếm"), p.state.move(d).let { listOf(it.mark, it.detail) })
        assertTrue(p.record(d).train!!.done)
        assertTrue(p.state.log.last().shown, p.state.log.last().shown.startsWith("vận động · buổi Đẩy 3 bài, camera đếm · đạt"))
        // Đếm dư không cộng gì thêm, mở lại thì được báo là đã đủ.
        assertEquals(CamStep.Rep, p.count(pushUps, d, "21:56", 3))
        assertEquals(listOf(5, 5), p.state.camTally(pushUps, LocalDate.parse(d)).reps)
        assertEquals(Tone.INFO, p.at(d, "21:57") { startCamera(pushUps) }.tone)
        assertEquals("Hôm nay đã xong buổi Đẩy", p.at(d, "21:58") { checkMove(MoveKind.NHE, "đi bộ", 15) }.title)
    }

    @Test
    fun `ngay co buoi thi khong ghi tay duoc, ngay trong thi ghi tay hoac dem mot bai deu dat`() {
        val p = Play(monday())
        val d = "2026-11-30"
        p.at(d, "05:20") { openDay() }
        MoveKind.entries.forEach { kind -> assertEquals("Hôm nay có buổi Đẩy", p.at(d, "17:50") { checkMove(kind, "khiêng đồ", 60, 4) }.title) }
        assertEquals(Mark.TODO to 0, p.state.move(d).mark to p.state.xp)
        p.at(d, "22:16") { closeDay(today, NightAnswers(Meal.entries.associateWith { MealAnswer(true, 700, "cơm") }, true, "ôn")) }
        assertTrue(p.state.lastReport!!.faults.any { it.text == "thiếu vận động" })
        // Thứ 3 trống: đi bộ là đạt.
        val q = Play(GameState.fresh(LocalDate.parse("2026-12-01")))
        q.at("2026-12-01", "05:20") { openDay() }
        assertTrue(q.at("2026-12-01", "14:45") { checkMove(MoveKind.NHE, "đi bộ", 15) }.accepted)
        assertEquals(15, q.state.xp)
        // Chưa muốn đi bộ thì đếm một bài bất kỳ.
        val r = Play(GameState.fresh(LocalDate.parse("2026-12-01")))
        val step = r.count(squats, "2026-12-01", "14:45", 20) as CamStep.DrillDone
        assertEquals(listOf("Squat 2×10, camera đếm", "+25 XP · Thể lực +1"), step.reply!!.lines)
        assertTrue(r.count(lunges, "2026-12-01", "14:50", 24) is CamStep.DrillDone)
        assertEquals(25 to 2, r.state.xp to r.state.stats.strength)
        // Bài chưa tới giai đoạn thì chỉ đếm thử.
        val early = CamJob.Train(CamDrill.HIT_HEP)
        assertEquals("Hít đất hẹp tay chưa tới giai đoạn", r.at("2026-12-01", "15:00") { startCamera(early) }.title)
        assertTrue(r.at("2026-12-01", "15:00") { startCamera(CamJob.Trial(CamDrill.HIT_HEP)) }.accepted)
    }

    @Test
    fun `lunge dem du so cai cho tung chan`() {
        val d = "2026-12-01"
        val p = Play(GameState.fresh(LocalDate.parse(d)))
        val goal = p.state.camGoal(lunges)!!
        fun step(times: Int, leg: Leg?) = (0 until times).map { p.at(d, "15:00") { countRep(lunges, leg) } }.last()
        fun legs() = p.state.camTally(lunges, LocalDate.parse(d)).legs(goal)
        step(6, Leg.TRAI)
        assertEquals(6 to 0, legs())
        // Chân trái đủ 6 rồi: cái thứ 7 không tính, phải đổi chân.
        assertEquals(CamStep.Swap, step(1, Leg.TRAI))
        assertEquals(6 to 0, legs())
        assertEquals(CamStep.Rep, step(5, Leg.PHAI))
        assertEquals(CamStep.SetDone, step(1, Leg.PHAI))
        assertEquals(0 to 0, legs())
        // Không nhìn ra chân nào thì cộng cho chân đang ít hơn.
        step(3, null)
        assertEquals(2 to 1, legs())
        step(3, null)
        assertEquals(3 to 3, legs())
        assertTrue(step(6, null) is CamStep.DrillDone)
        assertEquals(listOf(12, 12), p.state.camTally(lunges, LocalDate.parse(d)).reps)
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
        assertTrue(p.count(pushUps, "2026-11-30", "15:00", 2) is CamStep.DrillDone)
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
        q.at(d, "21:20") { closeDay(today, NightAnswers()) }
        assertEquals("Hôm nay đã tổng kết", q.at(d, "21:30") { startCamera(squats) }.title)
    }

    @Test
    fun `hinh phat the luc chi camera dem moi xong`() {
        val d = LocalDate.parse("2026-11-30")
        val drawn = listOf(Penalty(1, 1, times = 2, drawn = "2026-11-29", due = "$d"), Penalty(2, 2, drawn = "2026-11-29", due = "$d"), Penalty(3, 3, drawn = "2026-11-29", due = "$d"), Penalty(4, 7, drawn = "2026-11-29", due = "$d"))
        val p = Play(monday().copy(penalties = drawn))
        assertEquals(listOf(CamDrill.HIT_DAT, CamDrill.SQUAT, CamDrill.PLANK, null), p.state.penalties.map { it.camDrill })
        val (first, second, third) = listOf(CamJob.Fine(1, CamDrill.HIT_DAT), CamJob.Fine(2, CamDrill.SQUAT), CamJob.Fine(3, CamDrill.PLANK))
        assertEquals(listOf(SetGoal(2, 10), SetGoal(1, 15), SetGoal(3, 30, Count.GIAY)), listOf(first, second, third).map { p.state.camGoal(it) })
        // Xác nhận tay thì không nhận.
        assertEquals("Camera đếm đủ mới xong", p.at("$d", "15:00") { finishPenalty(1) }.title)
        assertTrue(p.at("$d", "16:00") { startCamera(first) }.accepted)
        assertEquals(CamStep.SetDone, p.count(first, "$d", "16:00", 10))
        // Đếm cho hình phạt không lẫn sang bài của nhiệm vụ Vận động.
        assertEquals(CamTally(), p.state.camTally(pushUps, d))
        assertEquals("Xong hình phạt 1", (p.count(first, "$d", "16:05", 10) as CamStep.DrillDone).reply!!.title)
        assertEquals(listOf(PenaltyStatus.DONE, PenaltyStatus.WAITING, PenaltyStatus.WAITING, PenaltyStatus.WAITING), p.state.penalties.map { it.status })
        assertEquals(Tone.INFO, p.at("$d", "16:10") { startCamera(first) }.tone)
        assertTrue(p.count(second, "$d", "16:20", 15) is CamStep.DrillDone)
        assertTrue(p.count(third, "$d", "16:30", 90) is CamStep.DrillDone)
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

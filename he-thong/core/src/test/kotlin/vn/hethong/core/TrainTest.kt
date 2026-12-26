package vn.hethong.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lịch tập theo thứ, dời buổi khi ốm đau, Thẻ hoãn, lên giai đoạn, dữ liệu cũ. */
class TrainTest {
    private fun day(iso: String) = LocalDate.parse(iso)
    private fun GameState.name(iso: String) = trainOf(day(iso))?.text
    private fun GameState.move(iso: String) = missions(day(iso)).first { it.id == MissionId.VAN_DONG && it.carried == null }
    private fun Play.eat(date: String) = Meal.entries.forEach { m -> at(date, clockText(state.plan.slot(m).start + 5)) { checkMeal(m, rec.mealTarget(m), "đủ", true) } }

    /** Ngày 1 là Thứ 2. */
    private fun monday() = GameState.fresh(day("2026-11-30"))

    /** Chơi [days] ngày từ [from]. Ngày nào thuộc [lazy] thì bỏ buổi tập, việc khác vẫn đủ. */
    private fun Play.live(from: String, days: Int, lazy: Set<String> = emptySet()) = repeat(days) {
        val date = day(from).plusDays(it.toLong()).toString()
        perfectDay(date, train = date !in lazy)
        state = state.copy(penalties = emptyList(), zone = null)
    }

    @Test
    fun `dung thu thi dung buoi, tuan dem tu ngay 1 cua he thong`() {
        val s = cycleTwo()
        assertEquals(
            listOf(null, null, "buổi Đẩy", null, "buổi Chân", null, "buổi Bụng", null, null, "buổi Đẩy"),
            (0L..9L).map { s.name(day("2026-11-28").plusDays(it).toString()) },
        )
        // Ngày 1 là Thứ 7, 28/11: tuần 1 hết ở Thứ 6 tuần sau, tuần 5 bắt đầu Thứ 7, 26/12.
        assertEquals(listOf(1, 1, 2, 4, 5), listOf("2026-11-28", "2026-12-04", "2026-12-05", "2026-12-25", "2026-12-26").map { s.cycle.weekOf(day(it)) })
    }

    @Test
    fun `gio tap cua tung thu, Thu Hai tap toi muon thi tong ket cho`() {
        val s = monday()
        assertEquals(hm(21, 40) to hm(22, 10), s.moveSlot(day("2026-11-30")).let { it.start to it.end })
        assertEquals(s.plan.day(day("2026-12-01")).move, s.moveSlot(day("2026-12-01")))
        assertEquals(listOf(hm(22, 15), hm(22)), listOf("2026-11-30", "2026-12-02").map { s.nightAt(day(it)) })
        // Tự đặt giờ thì theo giờ đó, nhưng không quá 22:30.
        fun own(start: Int, end: Int) = s.copy(plan = s.plan.copy(days = s.plan.days + (1 to s.plan.day(day("2026-11-30")).copy(train = Slot(start, end)))))
        assertEquals(Slot(hm(19), hm(19, 40)), own(hm(19), hm(19, 40)).moveSlot(day("2026-11-30")))
        assertEquals(Slot(hm(22, 20), hm(22, 30)), own(hm(23), hm(23, 40)).moveSlot(day("2026-11-30")))
        val p = Play(s)
        p.at("2026-11-30", "05:20") { openDay() }
        fun next(time: String) = p.state.nextUps(Moment.at("2026-11-30", time)).filter { it.mission == MissionId.VAN_DONG || it.mission == MissionId.CUOI_NGAY }.map { "${it.title} ${it.state} ${it.detail}" }
        // Chưa tới giờ tập thì mục tổng kết đứng sau, chưa mời.
        assertEquals(listOf("Tập buổi Đẩy SOON 21:40–22:10, còn 5 phút · còn 3 bài", "Tổng kết cuối ngày SOON 22:15, còn 55 phút"), next("21:20"))
        assertEquals("Tập buổi Đẩy LIVE Đúng giờ đến 22:30 · còn 3 bài", next("21:30").first())
        // Quá 22:30 thì không mời tập nữa.
        assertEquals(listOf(2, 1), listOf(next("22:30").size, next("22:31").size))
        // Báo đau thì buổi tập dời đi, giờ tổng kết về như thường.
        p.at("2026-11-30", "21:00") { reportUnwell() }
        assertEquals(hm(22), p.state.nightAt(day("2026-11-30")))
        // Buổi sáng qua giờ thì cả ngày vẫn tập được.
        val w = Play(GameState.fresh(day("2026-12-02")))
        w.at("2026-12-02", "05:20") { openDay() }
        val late = w.state.nextUps(Moment.at("2026-12-02", "15:00")).first { it.mission == MissionId.VAN_DONG }
        assertEquals("Đã qua khung 10:00–10:40, vẫn tập được đến 22:30 · còn 2 bài", late.detail)
    }

    @Test
    fun `om thi buoi tap doi sang ngay trong ke tiep, khong tinh loi`() {
        val p = Play(monday())
        val d = "2026-11-30"
        p.at(d, "05:20") { openDay() }
        assertTrue("Buổi Đẩy dời sang ngày trống kế tiếp, không tính lỗi." in p.at(d, "07:00") { reportSick("sốt") }.lines)
        assertEquals(listOf(Mark.SKIPPED, "nghỉ ốm, buổi Đẩy dời sang ngày trống kế tiếp"), p.state.move(d).let { listOf(it.mark, it.detail) })
        // Xem trước: Thứ 3 trống nên nhận buổi dời, Thứ 4 vẫn là buổi Chân.
        assertEquals(listOf("buổi Đẩy dời từ 30/11", "buổi Chân", null), listOf("2026-12-01", "2026-12-02", "2026-12-03").map { p.state.name(it) })
        p.eat(d)
        p.at(d, "21:50") { closeDay(today) }
        assertEquals(emptyList<Fault>(), p.state.lastReport!!.faults)
        // Thứ 3 vẫn ốm: chờ tiếp tới Thứ 5, vì Thứ 4 đã có buổi Chân.
        p.at("2026-12-01", "05:20") { openDay() }
        assertEquals("14:30, buổi Đẩy dời từ 30/11, 3 bài", p.state.move("2026-12-01").detail)
        p.at("2026-12-01", "06:00") { reportSick("sốt") }
        assertEquals(listOf("buổi Chân", "buổi Đẩy dời từ 30/11", "buổi Bụng", null), listOf("2026-12-02", "2026-12-03", "2026-12-04", "2026-12-05").map { p.state.name(it) })
        p.eat("2026-12-01")
        p.at("2026-12-01", "21:50") { closeDay(today) }
        p.perfectDay("2026-12-02")
        p.perfectDay("2026-12-03")
        assertEquals(emptyList<Fault>(), p.state.lastReport!!.faults)
        assertEquals("buổi Đẩy 3 bài, camera đếm", p.record("2026-12-03").moves.single().text)
        // Làm bù xong thì không còn gì chờ.
        assertEquals(listOf("buổi Bụng", null, null, "buổi Đẩy"), listOf("2026-12-04", "2026-12-05", "2026-12-06", "2026-12-07").map { p.state.name(it) })
    }

    @Test
    fun `dau giua buoi thi doi ca buoi, ngay trong dau thi van di bo duoc`() {
        val p = Play(monday())
        val d = "2026-11-30"
        p.at(d, "05:20") { openDay() }
        assertTrue(p.count(CamJob.Train(CamDrill.BAY_VAI), d, "21:40", 20) is CamStep.DrillDone)
        p.at(d, "21:50") { reportUnwell() }
        assertEquals(listOf(Mark.SKIPPED, "không khỏe, buổi Đẩy dời sang ngày trống kế tiếp"), p.state.move(d).let { listOf(it.mark, it.detail) })
        assertEquals("buổi Đẩy dời từ 30/11", p.state.name("2026-12-01"))
        // Hết đau, bỏ báo thì buổi lại về hôm nay.
        p.at(d, "21:55") { recover() }
        assertEquals(listOf(Mark.TODO, "buổi Đẩy: xong 1/3 bài"), p.state.move(d).let { listOf(it.mark, it.detail) })
        assertEquals(null, p.state.name("2026-12-01"))
        val q = Play(GameState.fresh(day("2026-12-01")))
        q.at("2026-12-01", "05:20") { openDay() }
        q.at("2026-12-01", "06:00") { reportUnwell() }
        assertEquals(Mark.TODO, q.state.move("2026-12-01").mark)
        assertTrue(q.at("2026-12-01", "14:40") { checkMove(MoveKind.NHE, "đi bộ", 12) }.accepted)
    }

    @Test
    fun `hai buoi cung cho thi lam theo thu tu, qua mot tuan thi bo`() {
        val p = Play(monday())
        for (d in listOf("2026-11-30", "2026-12-01", "2026-12-02")) {
            p.at(d, "05:20") { openDay() }
            p.at(d, "05:30") { reportSick("sốt") }
            p.eat(d)
            p.at(d, "21:50") { closeDay(today) }
        }
        // Thứ 5 làm buổi Đẩy của Thứ 2, Thứ 7 làm buổi Chân của Thứ 4.
        assertEquals(
            listOf("buổi Đẩy dời từ 30/11", "buổi Bụng", "buổi Chân dời từ 02/12", null, "buổi Đẩy"),
            listOf("2026-12-03", "2026-12-04", "2026-12-05", "2026-12-06", "2026-12-07").map { p.state.name(it) },
        )
        // Tạm dừng một tuần rồi mới chơi lại thì buổi cũ đã hết hạn chờ.
        p.at("2026-12-10", "08:00") { answerGap(played = false) }
        assertEquals(null, p.state.name("2026-12-10"))
    }

    @Test
    fun `the hoan doi buoi sang mai, camera dem du moi xong`() {
        val p = Play(monday())
        val d = "2026-11-30"
        p.at(d, "05:20") { openDay() }
        assertTrue(p.at(d, "19:00") { defer(MissionId.VAN_DONG, "học bù") }.accepted)
        assertEquals("dời sang ngày mai", p.state.move(d).detail)
        p.eat(d)
        p.at(d, "21:50") { closeDay(today, NightAnswers(studied = true)) }
        val t = "2026-12-01"
        p.at(t, "05:20") { openDay() }
        // Buổi đã dùng thẻ thì không dời thêm lần nữa thành buổi của Thứ 3.
        assertEquals(null, p.state.name(t))
        val owed = p.state.workouts(day(t)).single()
        assertEquals(listOf(Routine.DAY, 3, CamDrill.BAY_VAI), listOf(owed.routine, owed.drills.size, owed.next))
        assertEquals("buổi Đẩy, phải làm hôm nay, không hoãn tiếp", p.state.missions(day(t)).single { it.carried != null }.detail)
        // Đi bộ chỉ tính cho Thứ 3, buổi Đẩy vẫn còn nợ.
        assertTrue(p.at(t, "14:40") { checkMove(MoveKind.NHE, "đi bộ", 15) }.accepted)
        p.at(t, "14:50") { checkMove(MoveKind.DOI_THUONG, "đá bóng", 30) }
        assertFalse(p.state.carried.single { it.mission == MissionId.VAN_DONG }.done)
        val before = p.state.xp
        val step = p.train(t, "15:00")
        assertEquals(Reply(Tone.OK, "Vận động hoãn từ 30/11: xong", "+20 XP · Thể lực +3"), step.reply)
        assertTrue(p.state.carried.single { it.mission == MissionId.VAN_DONG }.done)
        assertTrue(p.record(d).train!!.done)
        assertEquals(before + 20, p.state.xp)
        assertEquals(emptyList<Workout>(), p.state.workouts(day(t)))
    }

    @Test
    fun `buoi hoan khong thay cho van dong cua ngay trong`() {
        val p = Play(monday())
        p.at("2026-11-30", "05:20") { openDay() }
        p.at("2026-11-30", "19:00") { defer(MissionId.VAN_DONG, "học bù") }
        p.eat("2026-11-30")
        p.at("2026-11-30", "21:50") { closeDay(today, NightAnswers(studied = true)) }
        p.at("2026-12-01", "05:20") { openDay() }
        p.train("2026-12-01", "15:00")
        assertEquals(Mark.TODO, p.state.move("2026-12-01").mark)
        val step = p.count(CamJob.Train(CamDrill.SQUAT), "2026-12-01", "15:20", 20) as CamStep.DrillDone
        assertEquals(listOf("Squat 2×10, camera đếm", "+25 XP · Thể lực +1"), step.reply!!.lines)
    }

    @Test
    fun `mot lan dem du ca buoi hom nay lan buoi hoan cung loai`() {
        // Giai đoạn cuối: Thứ 7 Bụng hoãn, sang Chủ nhật; ở đây dựng thẳng hai buổi Đẩy liền nhau.
        val s = monday().copy(stageMark = StageMark(Stage.GIUA, 99), carried = listOf(Carried(MissionId.VAN_DONG, "2026-11-29", "2026-11-30", reason = "bận")))
            .let { it.copy(cycle = Cycle(1, "2026-11-29"), days = mapOf("2026-11-29" to DayRecord("2026-11-29", openedAt = 300, paused = true, train = TrainDay(Routine.DAY, Stage.GIUA)))) }
        val p = Play(s)
        p.at("2026-11-30", "05:20") { openDay() }
        assertEquals(listOf(null, "2026-11-29"), p.state.workouts(day("2026-11-30")).map { it.owed?.from })
        val step = p.train("2026-11-30", "21:40")
        assertEquals(listOf("Vận động: ĐẠT", "Vận động hoãn từ 29/11: xong"), listOf(step.reply!!.title, step.reply!!.lines[2]))
        assertTrue(p.record("2026-11-29").train!!.done && p.record("2026-11-30").train!!.done)
    }

    @Test
    fun `du 80 phan tram so buoi thi len giai doan`() {
        val p = Play(monday())
        // 4 tuần có 12 buổi, bỏ 2 buổi: 10/12 là đạt.
        p.live("2026-11-30", 28, lazy = setOf("2026-12-02", "2026-12-11"))
        assertEquals(StageScore(10, 12, 12), p.state.stageScore(day("2026-12-28")))
        assertEquals(Stage.DAU, p.state.stage)
        p.at("2026-12-28", "05:20") { openDay() }
        assertEquals(StageMark(Stage.GIUA, 9), p.state.stageMark)
        assertTrue(p.notices.any { it.title == "Lên giai đoạn tập tuần 5–8" })
        // Buổi của hôm nay đã theo mức mới: 4 bài, hít đất 3×8.
        assertEquals(4 to SetGoal(3, 8), p.state.workouts(day("2026-12-28")).single().drills.size to p.state.camGoal(CamJob.Train(CamDrill.HIT_DAT)))
        assertEquals(listOf("buổi Chân", null, "buổi Bụng", "buổi Đẩy", "buổi Chân", null), listOf("2026-12-29", "2026-12-30", "2026-12-31", "2027-01-01", "2027-01-02", "2027-01-03").map { p.state.name(it) })
    }

    @Test
    fun `chua du thi tap them mot tuan roi xet lai`() {
        val p = Play(monday())
        p.live("2026-11-30", 28, lazy = setOf("2026-11-30", "2026-12-02", "2026-12-04"))
        p.live("2026-12-28", 1)
        assertEquals(StageMark(Stage.DAU, 6), p.state.stageMark)
        assertTrue(p.notices.any { it.title == "Tập thêm 1 tuần ở mức tuần 1–4" })
        p.live("2026-12-29", 6)
        // Tuần bỏ tập đã lùi ra ngoài 4 tuần gần nhất.
        p.live("2027-01-04", 1)
        assertEquals(StageMark(Stage.GIUA, 10), p.state.stageMark)
    }

    @Test
    fun `ngay om khong tinh la bo tap, nhung om dai thi chua len ngay`() {
        fun play(sick: Int) = Play(monday()).apply {
            repeat(28) { i ->
                val date = day("2026-11-30").plusDays(i.toLong()).toString()
                if (i < sick) {
                    at(date, "05:20") { openDay() }
                    at(date, "05:30") { reportSick("sốt") }
                    eat(date)
                    at(date, "21:50") { closeDay(today) }
                } else live(date, 1)
            }
            at("2026-12-28", "05:20") { openDay() }
        }
        // Ốm 3 ngày đầu: hai buổi lỡ được làm bù vào ngày trống, vẫn đủ.
        assertEquals(Stage.GIUA, play(3).state.stage)
        // Ốm ba tuần: những buổi còn lại làm đủ cũng chưa đủ dày để lên mức.
        assertEquals(StageMark(Stage.DAU, 6), play(21).state.stageMark)
    }

    @Test
    fun `reset thi lich tap ve lai tuan 1`() {
        val p = Play(monday().copy(stageMark = StageMark(Stage.SAU, 99)))
        p.at("2026-11-30", "05:20") { openDay() }
        p.at("2026-11-30", "05:30") { fullReset(today) }
        assertEquals(StageMark(), p.state.stageMark)
    }

    @Test
    fun `du lieu ban 4_4 dang mo do thi hom nay co buoi ngay`() {
        fun old(rec: DayRecord) = StateCodec.decode(StateCodec.encode(monday().copy(version = 1, days = mapOf("2026-11-30" to rec))))
        val fresh = Play(old(DayRecord("2026-11-30", openedAt = 320)))
        assertEquals(null, fresh.state.name("2026-11-30"))
        fresh.at("2026-11-30", "09:00") { settle() }
        assertEquals("buổi Đẩy" to GameState.VERSION, fresh.state.name("2026-11-30") to fresh.state.version)
        // Hôm nay đã vận động bằng cách cũ rồi thì để yên, mai mới theo lịch mới.
        val done = Play(old(DayRecord("2026-11-30", openedAt = 320, moveXp = 15)))
        done.at("2026-11-30", "09:00") { settle() }
        assertEquals(listOf(null, "buổi Chân"), listOf("2026-11-30", "2026-12-02").map { done.state.name(it) })
        // Mở app thêm lần nữa không đổi gì.
        val before = done.state.days
        done.at("2026-11-30", "09:05") { settle() }
        assertEquals(before, done.state.days)
    }

    @Test
    fun `may khong dem duoc bang camera thi ghi tay nhu truoc`() {
        val p = Play(monday().let { it.copy(options = it.options.copy(handTrain = true), penalties = listOf(Penalty(1, 1, drawn = "2026-11-29", due = "2026-11-30"))) })
        val d = "2026-11-30"
        p.at(d, "05:20") { openDay() }
        assertEquals(null, p.state.name(d))
        assertEquals("gợi ý: đi bộ nhẹ 10–15 phút (vận động bất kỳ 10–15' cũng đạt)", p.state.move(d).detail)
        assertTrue(p.at(d, "10:45") { checkMove(MoveKind.NHE, "đi bộ", 15) }.accepted)
        assertTrue(p.at(d, "11:00") { finishPenalty(1) }.accepted)
        assertEquals(StageMark(), p.state.stageMark)
    }

    @Test
    fun `nhac gio tap va dong thoi gian bieu theo buoi`() {
        val s = monday()
        val line = s.timeline(day("2026-11-30")).first { it.kind == TimeEntry.Kind.MOVE }
        assertEquals("21:40–22:10 Vận động buổi Đẩy, 3 bài", "${line.timeText} ${line.title} ${line.detail}")
        fun reminders(date: String) = s.reminders(Moment.at(date, "00:00").epochMs, Moment.at(date, "23:59").epochMs)
        val push = reminders("2026-11-30").first { it.title == "Tập buổi Đẩy" }
        assertEquals(hm(21, 40), Moment(push.atMs).minute)
        assertEquals("Bay vai ngang, Hít đất thường, Hít đất rộng tay. Camera đếm đủ mới đạt.", push.text)
        assertTrue(reminders("2026-12-01").any { it.title == "Vận động" })
    }
}

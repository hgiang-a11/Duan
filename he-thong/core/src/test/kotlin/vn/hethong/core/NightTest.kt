package vn.hethong.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tổng kết, hình phạt, thưởng, reset (mục 12). */
class NightTest {
    private fun start(date: String = "2026-11-28") = Play(GameState.fresh(LocalDate.parse(date)))

    @Test
    fun `ngay hoan hao cong 30 XP, ky luat va quay the`() {
        val play = start()
        play.perfectDay("2026-11-28")
        val r = play.state.lastReport!!
        assertEquals(emptyList<Fault>(), r.faults)
        assertTrue(r.perfect)
        // 3 bữa chính 45 + 2 bữa phụ 20 + học 25 + Tiếng Anh 15 + vận động 15 + check đúng giờ 5 + hoàn hảo 30.
        assertEquals(155, play.state.xp)
        // Bữa ăn 2+2+2+1+1, đủ 100% +2, vận động nhẹ +1.
        assertEquals(Stats(11, 4, 1), play.state.stats)
        assertEquals(1, play.state.perfectStreak)
        assertNotNull(r.roll)
        assertEquals(perfectRollItem(r.roll!!), r.rollItem)
    }

    @Test
    fun `qua ngay 21 van chay tiep, khong ve ngay 1`() {
        val play = start()
        for (i in 0..29) {
            val date = LocalDate.parse("2026-11-28").plusDays(i.toLong())
            play.perfectDay(date.toString(), closeAt = if (date.dayOfWeek.value == 7) "21:30" else "22:06")
            assertEquals("ngày ${i + 1}: ${play.state.lastReport!!.faults}", true, play.state.lastReport!!.perfect)
            assertEquals(i + 1, play.state.lastReport!!.dayNumber)
        }
        val s = play.state
        assertEquals(Cycle(1, "2026-11-28"), s.cycle)
        assertEquals(30, s.perfectStreak)
        assertEquals(30, s.stats.discipline)
        assertTrue(s.log.last().line, "TỔNG KẾT ngày 30 |" in s.log.last().line)
        // Mức ăn giữ ở tuần 3, môn phụ vẫn có từ Ngày 8 trở đi.
        assertEquals(2500, s.kcalFor(LocalDate.parse("2026-12-28")).total)
        assertTrue(s.hasSide(LocalDate.parse("2026-12-30")))
        // Đọc lại từ file vẫn y nguyên.
        assertEquals(s, StateCodec.decode(StateCodec.encode(s)))
    }

    @Test
    fun `bo bua chinh khong an thi mo vung phat, quen check thi mot loi`() {
        fun almost(): Play {
            val play = start()
            play.at("2026-11-28", "05:20") { openDay() }
            play.at("2026-11-28", "06:10") { checkMeal(Meal.SANG, 700, "xôi", true) }
            play.at("2026-11-28", "08:15") { checkMove(MoveKind.NHE, "đi bộ", 15) }
            play.at("2026-11-28", "09:00") { startStudy(StudyRequest(SessionKind.HOC, Subject.TRIET)) }
            play.at("2026-11-28", "09:45") { finishStudy(newPhoto()) }
            play.at("2026-11-28", "10:00") { checkEnglish(newPhoto()) }
            play.at("2026-11-28", "18:30") { checkMeal(Meal.TOI, 700, "cơm", true) }
            return play
        }
        val asked = almost()
        val questions = asked.state.nightQuestions(LocalDate.parse("2026-11-28"))
        assertEquals(listOf(Meal.TRUA), questions.meals)
        assertFalse(questions.study)

        asked.at("2026-11-28", "22:00") { closeDay(today, NightAnswers(meals = mapOf(Meal.TRUA to MealAnswer(true, 500, "cơm hộp")))) }
        assertEquals(listOf("quên ghi bữa trưa"), asked.state.lastReport!!.faults.map { it.text })
        assertTrue(asked.state.lastReport!!.zoneOpened.isEmpty())
        assertEquals(1900, asked.state.lastReport!!.eaten)

        val skipped = almost()
        skipped.at("2026-11-28", "22:00") { closeDay(today) }
        val s = skipped.state
        assertEquals(listOf("bỏ bữa trưa"), s.lastReport!!.zoneOpened)
        assertEquals(listOf("bỏ bữa trưa"), s.zone!!.reasons)
        // Tiến trình vẫn còn, hôm sau là Ngày 2.
        assertTrue(s.xp > 0)
        assertEquals(0, s.resets)
        assertEquals(2, s.cycle.dayOf(LocalDate.parse("2026-11-29")))
    }

    @Test
    fun `khong hoc ca ngay thi mo vung phat, hoan hoac om thi khong`() {
        val play = start()
        play.at("2026-11-28", "05:20") { openDay() }
        Meal.entries.forEach { m -> play.at("2026-11-28", clockText(play.state.plan.slot(m).start + 5)) { checkMeal(m, 700, "cơm", true) } }
        val preview = play.state.previewNight(LocalDate.parse("2026-11-28"), NightAnswers(), Moment.at("2026-11-28", "22:00"))!!
        assertEquals(listOf("cả ngày không học"), preview.zoneOpened)
        assertNull(play.state.zone)
        play.at("2026-11-28", "20:00") { defer(MissionId.HOC, "ôn thi") }
        play.at("2026-11-28", "22:00") { closeDay(today) }
        assertTrue(play.state.lastReport!!.zoneOpened.isEmpty())
        // Tiếng Anh và vận động thiếu.
        assertEquals(2, play.state.lastReport!!.faults.size)
    }

    @Test
    fun `no nhan doi moi ngay tre, dung o tran va mo vung phat`() {
        val play = start()
        play.perfectDay("2026-11-28")
        play.state = play.state.copy(penalties = listOf(Penalty(1, 7, 1, "2026-11-28", "2026-11-29")), nextPenaltyId = 2)
        play.perfectDay("2026-11-29", "21:30")
        assertEquals(1, play.state.waitingPenalties.single().times)
        play.at("2026-11-30", "05:20") { openDay() }
        val debt = play.state.waitingPenalties.single()
        assertEquals(2, debt.times)
        assertTrue(debt.debt)
        assertEquals("2026-11-30", debt.due)
        assertEquals("Hình phạt 7: cắt mạng xã hội 2 giờ", debt.text)
        assertTrue(play.state.debtWarnings().single().startsWith("nợ màn hình 2/3 giờ"))
        // Ngày 30/11 có 1 lỗi nên không được giảm án; sang 1/12 nợ dừng ở trần 3 giờ chứ không thành 4.
        play.at("2026-11-30", "22:00") {
            edit(today) { it.copy(skipped = MissionId.entries.toSet() - MissionId.TIENG_ANH - MissionId.CUOI_NGAY) }
            closeDay(today)
        }
        assertEquals(1, play.state.lastReport!!.faults.size)
        assertTrue(play.state.lastReport!!.zoneOpened.isEmpty())
        play.at("2026-12-01", "05:20") { openDay() }
        assertEquals(3, play.state.waitingPenalties.first { it.card == 7 && it.debt }.times)
        play.perfectDay("2026-12-01")
        assertEquals(listOf("nợ màn hình 3 giờ, chạm trần 3 giờ"), play.state.lastReport!!.zoneOpened)
    }

    @Test
    fun `giam an xoa the no cu nhat`() {
        val play = start()
        play.perfectDay("2026-11-28")
        play.state = play.state.copy(
            penalties = listOf(Penalty(1, 4, 1, "2026-11-28", "2026-11-28"), Penalty(2, 1, 1, "2026-11-28", "2026-11-30")), nextPenaltyId = 3,
        )
        play.perfectDay("2026-11-29", "21:30")
        assertEquals(4, play.state.lastReport!!.pardoned)
        assertEquals(listOf(1), play.state.waitingPenalties.map { it.card })
    }

    @Test
    fun `rut the - trung thi lay so ke tiep, thieu an thi cam the the luc`() {
        assertEquals(7, rawCard(6, 0))
        // M = 10: lần rút 0 → 1, lần 1 → 8, lần 2 → 5.
        assertEquals(listOf(1, 8, 5), drawCards(10, 3, false, PenaltyLoad()).first.map { it.number })
        // Thiếu năng lượng: hình phạt 1, 2, 3 bị cấm nên lấy 4.
        assertEquals(listOf(4, 8, 5), drawCards(10, 3, true, PenaltyLoad()).first.map { it.number })
        // Rút 4 lần: 1, 8, 5, 2.
        assertEquals(listOf(1, 8, 5, 2), drawCards(10, 4, false, PenaltyLoad()).first.map { it.number })
        // Rút 10 lần thì ra đủ 10 số khác nhau; lần thứ 11 không còn gì để rút.
        val (cards, lost) = drawCards(33, 11, false, PenaltyLoad())
        assertEquals((1..10).toSet(), cards.map { it.number }.toSet())
        assertEquals(1, lost)
    }

    @Test
    fun `the moi vuot tran thi doi thanh tru 20 XP`() {
        // Đã có 3 hiệp đang chờ: hình phạt thể lực mới vượt trần, loại kỷ luật thì không có trần.
        val full = PenaltyLoad(sets = 3)
        assertTrue(drawCards(10, 1, false, full).first.single().overCap)
        assertFalse(drawCards(8, 1, false, full).first.single().overCap) // hình phạt 9
        // 45 phút học thêm đã đầy thì hình phạt giải bài cũng vượt.
        assertTrue(drawCards(3, 1, false, PenaltyLoad(studyMinutes = 45)).first.single().overCap)
        assertFalse(drawCards(3, 1, false, PenaltyLoad(studyMinutes = 20)).first.single().overCap)
    }

    @Test
    fun `quen check cuoi ngay thi tong ket bu va them mot loi`() {
        val play = start()
        play.at("2026-11-28", "05:20") { openDay() }
        Meal.entries.forEach { m -> play.at("2026-11-28", clockText(play.state.plan.slot(m).start + 5)) { checkMeal(m, 700, "cơm", true) } }
        play.at("2026-11-28", "09:00") { startStudy(StudyRequest(SessionKind.HOC, Subject.TRIET)) }
        play.at("2026-11-28", "09:40") { finishStudy(newPhoto()) }
        play.at("2026-11-28", "10:00") { checkEnglish(newPhoto()) }
        play.at("2026-11-28", "10:10") { checkMove(MoveKind.NHE, "đi bộ", 15) }
        // Sáng hôm sau: phải tổng kết bù trước, chưa check được việc mới.
        val blocked = play.at("2026-11-29", "07:02") { checkMeal(Meal.SANG, 500, "xôi", true) }
        assertFalse(blocked.accepted)
        val phase = play.state.phase(Moment.at("2026-11-29", "07:03"))
        assertEquals(Phase.CatchUp(LocalDate.parse("2026-11-28"), true, 1), phase)
        play.at("2026-11-29", "07:04") { closeDay(LocalDate.parse("2026-11-28")) }
        val r = play.state.lastReport!!
        assertEquals(listOf("bỏ tổng kết cuối ngày"), r.faults.map { it.text })
        assertTrue(r.late)
        // Hình phạt rút sáng nay phải làm trong hôm nay.
        assertEquals("2026-11-29", play.state.waitingPenalties.single().due)
        assertEquals(Phase.Unopened, play.state.phase(Moment.at("2026-11-29", "07:05")))
        assertTrue(play.at("2026-11-29", "07:05") { checkMeal(Meal.SANG, 500, "xôi", true) }.accepted)
    }

    @Test
    fun `the cho doi cuu duoc check cuoi ngay sau nua dem 5 phut`() {
        val play = start()
        play.state = play.state.copy(items = mapOf(Item.CHO_DOI to 1))
        play.at("2026-11-28", "05:20") { openDay() }
        val after = Moment.at("2026-11-29", "00:03")
        assertTrue(play.state.waitTargets(after).any { it.first == WaitTarget.NightCheck })
        assertTrue(play.at("2026-11-29", "00:03") { useWait(WaitTarget.NightCheck) }.accepted)
        assertEquals(false, (play.state.phase(Moment.at("2026-11-29", "00:04")) as Phase.CatchUp).late)
        assertEquals(true, (play.state.phase(Moment.at("2026-11-29", "00:05")) as Phase.CatchUp).late)
        // Quá 5 phút thì không dùng được nữa.
        assertTrue(play.state.waitTargets(Moment.at("2026-11-29", "00:11")).isEmpty())
    }

    @Test
    fun `nghi nhieu ngay thi hoi truoc, tam dung thi doi han phat`() {
        val play = start()
        play.perfectDay("2026-11-28")
        play.state = play.state.copy(penalties = listOf(Penalty(1, 7, 1, "2026-11-28", "2026-11-29")), nextPenaltyId = 2)
        val now = Moment.at("2026-12-02", "08:00")
        assertEquals(Phase.Gap(LocalDate.parse("2026-11-29"), 3), play.state.phase(now))
        play.at("2026-12-02", "08:00") { answerGap(played = false) }
        assertEquals(Phase.Unopened, play.state.phase(now))
        assertEquals(5, play.state.cycle.dayOf(LocalDate.parse("2026-12-02")))
        assertEquals(2, play.state.cycle.playedOf(LocalDate.parse("2026-12-02")))
        assertEquals("2026-12-02", play.state.waitingPenalties.single().due)
        play.at("2026-12-02", "08:01") { openDay() }
        assertEquals(1, play.state.waitingPenalties.single().times)

        val other = start()
        other.perfectDay("2026-11-28")
        other.at("2026-12-02", "08:00") { answerGap(played = true) }
        assertEquals(Phase.CatchUp(LocalDate.parse("2026-11-29"), true, 3), other.state.phase(now))
    }

    @Test
    fun `chinh muc an theo can Chu nhat`() {
        fun after(kg: Double): Int {
            val play = start()
            play.state = play.state.copy(weights = listOf(Weight("2026-11-22", 45.0)))
            play.perfectDay("2026-11-28")
            play.at("2026-11-29", "07:00") { openDay() }
            play.at("2026-11-29", "07:01") { weigh(kg) }
            return play.state.kcalFor(LocalDate.parse("2026-12-05")).total
        }
        assertEquals(2450, after(45.1)) // dưới 0,2: bảng tuần 2 + 200
        assertEquals(2450, after(44.0)) // giảm
        assertEquals(2250, after(45.2))
        assertEquals(2250, after(45.7))
        assertEquals(2000, after(45.8)) // trên 0,7: giữ mức tuần vừa rồi
        val level = nextKcalLevel(2, KcalLevel.WEEK1, KcalAdjust.CONG_200)
        assertEquals(400, level.phu1)
        assertEquals(300, level.phu2)
    }

    @Test
    fun `can tang vua phai duoc 50 XP, can lai khong duoc hai lan`() {
        val play = start()
        play.state = play.state.copy(weights = listOf(Weight("2026-11-22", 45.0)))
        play.perfectDay("2026-11-28")
        val before = play.state.xp
        play.at("2026-11-29", "07:00") { weigh(45.4) }
        assertEquals(before + 50, play.state.xp)
        play.at("2026-11-29", "07:02") { weigh(45.5) }
        assertEquals(before + 50, play.state.xp)
        play.at("2026-11-29", "07:03") { weigh(47.0) }
        assertEquals(before, play.state.xp)
        assertEquals(2, play.state.weights.size)
    }

    @Test
    fun `vung trung phat mo khi 3 ngay loi lien tiep va dong khi xong het`() {
        val play = start()
        play.perfectDay("2026-11-28")
        play.state = play.state.copy(faultStreak = 2)
        play.at("2026-11-29", "05:20") { openDay() }
        play.at("2026-11-29", "21:30") {
            edit(today) { it.copy(skipped = MissionId.entries.toSet() - MissionId.VAN_DONG - MissionId.CUOI_NGAY) }
            closeDay(today)
        }
        val r = play.state.lastReport!!
        assertEquals(listOf("3 ngày có lỗi liên tiếp"), r.zoneOpened)
        // 1 lỗi + 2 ngày lỗi liền trước = 3 thẻ.
        assertEquals(3, r.cards.size)
        assertFalse(play.at("2026-11-30", "08:00") { closeZone() }.accepted)
        play.state.waitingPenalties.forEach { p -> play.at("2026-11-30", "08:00") { waive(p.id) } }
        play.at("2026-11-30", "08:01") { startStudy(StudyRequest(SessionKind.VUNG_PHAT, Subject.TRIET)) }
        assertTrue(play.at("2026-11-30", "08:40") { finishStudy(newPhoto()) }.accepted)
        assertTrue(play.at("2026-11-30", "08:41") { closeZone() }.accepted)
        assertNull(play.state.zone)
    }

    @Test
    fun `om thi the phat doi them mot ngay, khong nhan doi`() {
        val play = start()
        play.perfectDay("2026-11-28")
        play.state = play.state.copy(penalties = listOf(Penalty(1, 1, 1, "2026-11-28", "2026-11-29"), Penalty(2, 7, 1, "2026-11-28", "2026-11-29")), nextPenaltyId = 3)
        play.at("2026-11-29", "07:00") { reportSick("sốt") }
        listOf(Meal.SANG to "07:05", Meal.TRUA to "11:05", Meal.TOI to "18:05").forEach { (m, t) -> play.at("2026-11-29", t) { checkMeal(m, 700, "cháo", true) } }
        assertNotNull(play.state.penaltyBlock(play.state.waitingPenalties.first(), Moment.at("2026-11-29", "12:00")))
        play.at("2026-11-29", "21:30") { closeDay(today) }
        play.at("2026-11-30", "05:20") { openDay() }
        assertEquals(listOf(1, 1), play.state.waitingPenalties.map { it.times })
        assertEquals(listOf("2026-11-30", "2026-11-30"), play.state.waitingPenalties.map { it.due })
    }

    @Test
    fun `bao cao tuan vao Chu nhat`() {
        val play = start()
        play.state = play.state.copy(weights = listOf(Weight("2026-11-22", 45.0)))
        play.perfectDay("2026-11-28")
        play.at("2026-11-29", "07:00") { weigh(45.4) }
        play.perfectDay("2026-11-29", "21:30")
        val week = play.state.lastReport!!.week!!
        assertEquals(45.4, week.weight!!, 0.001)
        assertEquals(0.4, week.weightChange!!, 0.001)
        assertEquals(2250, week.nextKcal)
        assertEquals(2, week.perfectDays)
        assertEquals(0, week.faults)
        assertEquals(play.state.xp, week.xp)
        assertTrue(week.text(), "+ Cân: 45,4 kg (+0,4)" in week.text())
    }

    @Test
    fun `reset toan bo mo mua giai moi`() {
        val play = start()
        play.perfectDay("2026-11-28")
        play.at("2026-11-29", "08:00") { fullReset(LocalDate.parse("2026-12-01")) }
        assertEquals(2, play.state.race.season)
        assertEquals(listOf(600, 0, 185, 0, 0, 230, 0, 0), play.state.race.racers.map { it.xp })
        assertEquals("2026-12-01", play.state.race.seasonStart)
        assertEquals(Phase.Waiting(LocalDate.parse("2026-12-01")), play.state.phase(Moment.at("2026-11-30", "10:00")))
        assertEquals(Phase.Unopened, play.state.phase(Moment.at("2026-12-01", "05:00")))
    }

    @Test
    fun `reset giu ban be, muc an, can nang va xoa phan con lai`() {
        val play = start()
        play.perfectDay("2026-11-28")
        val friend = Friend("ABCDEFGH", "Lan", 500, sent = "2026-11-28")
        play.state = play.state.copy(weights = listOf(Weight("2026-11-27", 45.0)), dishes = listOf(SavedDish("cơm mẹ nấu", 700, true)), friends = listOf(friend), worn = Gear.AO_VAI, playerPhoto = "QUJD")
        val id = play.state.playerId
        play.at("2026-11-29", "08:00") { fullReset(today) }
        val s = play.state
        assertEquals(0, s.xp)
        assertEquals(Stats(), s.shownStats)
        assertEquals(mapOf(Item.HOAN to 2), s.items)
        assertTrue(s.days.isEmpty() && s.penalties.isEmpty())
        assertEquals(1, s.cycle.dayOf(LocalDate.parse("2026-11-29")))
        assertEquals(listOf(friend), s.friends)
        assertEquals(id, s.playerId)
        assertEquals("QUJD", s.playerPhoto)
        assertEquals(1, s.weights.size)
        assertEquals(1, s.dishes.size)
        assertEquals(2000, s.kcalPlan.current!!.total)
    }

    @Test
    fun `choi hon mot nam thi ngay cu van con tren lich`() {
        val first = LocalDate.parse("2026-01-01")
        val days = (0L until 400).associate { i ->
            val date = first.plusDays(i).toString()
            date to if (i % 7 == 3L) DayRecord(date, paused = true) else DayRecord(date, xpGained = 50, report = report(date, i.toInt() + 1, faults = (i % 3).toInt()))
        }
        val play = Play(GameState.fresh(first).copy(days = days))
        val now = first.plusDays(400)
        play.at(now.toString(), "06:00") { settle() }
        val s = play.state
        assertEquals(Phase.Unopened, s.phase(Moment.at(now.toString(), "06:00")))
        assertEquals(150, s.days.size)
        assertEquals(250, s.old.size)
        assertEquals(DayFace.PERFECT, s.face(first, now))
        assertEquals(DayFace.FAULTY, s.face(first.plusDays(1), now))
        assertEquals(DayFace.PAUSED, s.face(first.plusDays(3), now))
        assertEquals(401, s.dayNumber(now))
        assertEquals(2, s.dayNumber(first.plusDays(1)))
        assertEquals(s, StateCodec.decode(StateCodec.encode(s)))
    }

    private fun report(date: String, number: Int, faults: Int) = NightReport(
        date = date, dayNumber = number, cycle = 1, closedAt = 1320, done = 8, total = 8, faults = List(faults) { Fault(text = "thiếu") },
        eaten = 2000, kcalTarget = 2000, xpBefore = 0, xpAfter = 50, perfect = faults == 0,
    )
}

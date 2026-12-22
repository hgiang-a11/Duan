package vn.hethong.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Luật trong ngày: các ví dụ của luatvalich.txt. */
class DayTest {
    /** Trạng thái đầu ngày 5 (Thứ 4, 02/12): bốn ngày trước đã chốt, chưa có điểm. */
    private fun dayFive(): GameState {
        val base = cycleTwo()
        val closed = (0..3).associate {
            val date = LocalDate.parse("2026-11-28").plusDays(it.toLong()).toString()
            date to DayRecord(date = date, paused = true)
        }
        return base.copy(days = closed, kcalPlan = KcalPlan(KcalLevel.WEEK1, 2, 1))
    }

    private fun Play.exampleDayFive() {
        val d = "2026-12-02"
        at(d, "06:50") { openDay() }
        at(d, "06:55") { checkMeal(Meal.SANG, 500, "bánh mì trứng", true) }
        at(d, "08:02") { startStudy(StudyRequest(SessionKind.HOC, Subject.VE, "phối cảnh 1 điểm")) }
        at(d, "08:51") { finishStudy(newPhoto()) }
        at(d, "10:41") { finishWorkout(mapOf("keo_balo" to listOf(12, 12), "sieu_nhan" to listOf(12, 12), "cuon_tay" to listOf(10, 10)), 30) }
        at(d, "11:40") { checkMeal(Meal.TRUA, 650, "cơm tấm sườn + trứng", true) }
        at(d, "12:50") { checkMeal(Meal.PHU1, 250, "sữa + chuối", true) }
        at(d, "18:30") { checkMeal(Meal.TOI, 500, "cơm, thịt kho", true) }
    }

    @Test
    fun `vi du ngay 5 - tong ket 110 XP va rut the 7`() {
        val play = Play(dayFive())
        play.exampleDayFive()
        play.at("2026-12-02", "22:06") { closeDay(today) }
        val report = play.state.lastReport!!
        assertEquals(110, play.state.xp)
        assertEquals(2, play.state.level)
        assertEquals(Rank.E, play.state.rank)
        assertEquals(3, play.state.stats.wisdom)
        assertEquals(0, play.state.stats.discipline)
        assertEquals(listOf("thiếu Tiếng Anh"), report.faults.map { it.text })
        assertEquals(listOf(7), report.cards.map { it.number })
        assertEquals("rút: phút 06 → thẻ 7", report.drawText())
        assertEquals(1, play.state.faultStreak)
        assertEquals(1, play.state.rewardsWaiting)
        assertNull(report.resetReason)
        val penalty = play.state.waitingPenalties.single()
        assertEquals("2026-12-03", penalty.due)
        assertEquals("Thẻ 7: cắt mạng xã hội 1 giờ", penalty.text)
    }

    @Test
    fun `bang tong ket dung mau muc 15`() {
        val play = Play(dayFive())
        play.exampleDayFive()
        play.at("2026-12-02", "22:06") { closeDay(today) }
        val text = play.state.nightText(play.state.lastReport!!)
        val expected = """
            [HỆ THỐNG] TỔNG KẾT
            Ngày 5 - 22:06 - Thứ 4 - 02/12

            XP: 110 (+110)
            Cấp độ: 2 ▲ Lên cấp!
            Cấp bậc: E

            Chỉ số:
            + Thể lực: 10 (+10)
            + Trí tuệ: 3 (+3, chuỗi đúng: 0)
            + Kỷ luật: 0

            Vật phẩm:
            + Thẻ hoãn ×2
            + Chờ chọn thưởng lên cấp: Thẻ hoãn / Thẻ gợi ý bài / Thẻ chờ đợi / Thẻ thử thách

            Nhiệm vụ:
            ☑ Ăn sáng — ~500 kcal
            ☑ Ăn trưa — ~650 kcal
            ☑ Phụ 1 — ~250 kcal
            ☑ Ăn tối — ~500 kcal
            ☐ Phụ 2
            ☑ Đủ calo: 1.900/2.000 kcal
            ☑ Học chính — Vẽ 49'
            ☒ Tiếng Anh
            ☑ Vận động — kéo balo cúi người 2×12, siêu nhân 2×12, cuốn tay 2×10 30'
            ☑ Check cuối ngày
            ☐ Phạt mới — Thẻ 7: cắt mạng xã hội 1 giờ (hạn 23:59 03/12) · rút: phút 06 → thẻ 7
        """.trimIndent()
        assertTrue(text, text.startsWith(expected))
        assertTrue(text, text.contains("Kết quả: 1 lỗi (thiếu Tiếng Anh) · chuỗi lỗi 1 · chuỗi hoàn hảo 0 · hạng "))
    }

    @Test
    fun `dong nhat ky dung mau muc 13`() {
        val play = Play(dayFive())
        play.exampleDayFive()
        play.at("2026-12-02", "22:06") { closeDay(today) }
        val lines = play.state.log.map { it.line }
        assertTrue(lines.toString(), "02/12 06:50 | mở hệ thống | Ngày 5/21" in lines)
        assertTrue(lines.toString(), "02/12 08:02 | bắt đầu học | Vẽ – phối cảnh 1 điểm" in lines)
        assertTrue(lines.toString(), "02/12 11:40 | ăn trưa | cơm tấm sườn + trứng ~650/600 kcal | đạt | +15 XP · Thể lực +2" in lines)
        val last = lines.last()
        assertTrue(last, last.startsWith("02/12 22:06 | TỔNG KẾT ngày 5/21 | 7/8 việc, 1 lỗi (thiếu Tiếng Anh) | calo ~1.900/2.000 | +110 XP → 110, Cấp độ 2, Cấp bậc E | TL 10 · TT 3 · KL 0 · chuỗi đúng 0 | hoàn hảo 0 · lỗi liên tiếp 1 | hạng "))
        assertTrue(last, last.endsWith("| phạt: thẻ 7 (hạn 23:59 03/12) | nợ: không | vật phẩm: thẻ hoãn 2"))
    }

    @Test
    fun `mo he thong muon thi bo qua viec da qua gio`() {
        val play = Play(dayFive())
        play.at("2026-12-02", "11:12") { openDay() }
        val rec = play.record("2026-12-02")
        assertEquals(setOf(MissionId.AN_SANG, MissionId.HOC, MissionId.TIENG_ANH, MissionId.VAN_DONG), rec.skipped)
        assertEquals(1550, rec.kcalTarget)
        assertEquals(1240, rec.kcalEnough)
        assertEquals(
            "02/12 11:12 | mở hệ thống | Ngày 5/21 | bỏ qua vì đã qua giờ: ăn sáng, học chính Vẽ + Tiếng Anh, vận động | mục tiêu calo hôm nay 1.550 (đủ khi từ 1.240)",
            play.state.log.last().line,
        )
        // Việc đã bỏ qua không tính lỗi, không xét reset; vẫn làm thì vẫn có XP nhưng không có +5.
        play.at("2026-12-02", "11:30") { checkMeal(Meal.TRUA, 600, "cơm", true) }
        play.at("2026-12-02", "18:30") { checkMeal(Meal.TOI, 650, "cơm", true) }
        play.at("2026-12-02", "20:00") { checkMove(MoveKind.NHE, "đi bộ", 15) }
        assertEquals(10, play.record("2026-12-02").moveXp)
        play.at("2026-12-02", "22:00") { closeDay(today) }
        assertEquals(emptyList<Fault>(), play.state.lastReport!!.faults)
        assertNull(play.state.lastReport!!.resetReason)
        assertTrue(play.state.lastReport!!.perfect)
    }

    @Test
    fun `bua sang chi bi bo qua khi qua khung hon 30 phut`() {
        val state = dayFive()
        val date = LocalDate.parse("2026-12-02")
        assertFalse(MissionId.AN_SANG in state.overdueMissions(date, hm(7, 30)))
        assertTrue(MissionId.AN_SANG in state.overdueMissions(date, hm(7, 31)))
        assertFalse(MissionId.HOC in state.overdueMissions(date, hm(9)))
        assertTrue(MissionId.HOC in state.overdueMissions(date, hm(9, 1)))
        // Từ Ngày 8 mới có môn phụ: Thứ 4 ngày 9/12 có, ngày 2/12 không.
        assertFalse(MissionId.MON_PHU in state.overdueMissions(date, hm(12)))
        assertTrue(MissionId.MON_PHU in state.overdueMissions(date.plusDays(7), hm(12)))
    }

    @Test
    fun `lich 21 ngay dung bang muc 6`() {
        val state = cycleTwo()
        val expected = "Triết,Vẽ,Triết,Toán,Vẽ,Toán,Vẽ,Triết,Vẽ,Triết,Toán,Vẽ,Toán,Vẽ,Triết,Vẽ,Triết,Toán,Vẽ,Toán,Vẽ".split(',')
        val side = setOf(8, 12, 14, 15, 19, 21)
        val workout = mapOf(4 to WorkoutPlan.A, 5 to WorkoutPlan.B, 7 to WorkoutPlan.C, 11 to WorkoutPlan.A, 12 to WorkoutPlan.B, 14 to WorkoutPlan.C, 18 to WorkoutPlan.A, 19 to WorkoutPlan.B, 21 to WorkoutPlan.C)
        for (n in 1..21) {
            val date = LocalDate.parse("2026-11-28").plusDays(n - 1L)
            val day = state.plan.day(date)
            assertEquals("ngày $n", n, state.cycle.dayOf(date))
            assertEquals("ngày $n", expected[n - 1], day.subject.label)
            assertEquals("ngày $n", n in side, state.hasSide(date))
            assertEquals("ngày $n", workout[n], day.workout)
            assertEquals("ngày $n", date.dayOfWeek.value != 7, day.english)
            assertEquals("ngày $n", if (date.dayOfWeek.value == 7) 30 else 45, day.studyMinutes)
        }
        assertEquals(listOf(1, 1, 2, 2, 3, 3), listOf(1, 7, 8, 14, 15, 21).map { state.cycle.weekOf(LocalDate.parse("2026-11-28").plusDays(it - 1L)) })
    }

    @Test
    fun `mo he thong dau ngay dung mau muc 15`() {
        val play = Play(dayFive())
        play.exampleDayFive()
        play.at("2026-12-02", "22:06") { closeDay(today) }
        play.at("2026-12-03", "05:20") { openDay() }
        val text = play.state.openingText(Moment.at("2026-12-03", "05:20"))
        assertTrue(text, text.startsWith("[HỆ THỐNG]\nNgày 6 - 05:20 - Thứ 5 - 03/12\n\nXP: 110\nCấp độ: 2\nCấp bậc: E\n\nChỉ số:\n+ Thể lực: 10\n+ Trí tuệ: 3 (chuỗi đúng: 0)\n+ Kỷ luật: 0"))
        listOf(
            "☐ Ăn sáng 6:00–7:00 — 450 kcal", "☐ Ăn trưa 11:00–12:00 — 600 kcal", "☐ Phụ 1 12:00–14:00 — 250 kcal",
            "☐ Ăn tối 18:00–19:00 — 550 kcal", "☐ Phụ 2 19:00–21:00 — 150 kcal", "☐ Đủ calo: ≥1.600/2.000 kcal",
            "☐ Học chính 11:30 — Toán 45'", "☐ Tiếng Anh 15'",
            "☐ Vận động — gợi ý: thể dục ở trường 7:00 (vận động bất kỳ 10–15' cũng đạt)",
            "☐ Check cuối ngày 22:00", "☐ Phạt — Thẻ 7: cắt mạng xã hội 1 giờ (hạn 23:59)",
        ).forEach { assertTrue("Thiếu dòng: $it\n$text", "\n$it" in text) }
    }

    @Test
    fun `an 80 phan tram la dat, 60 la gan dat`() {
        assertEquals(MealVerdict.DAT, mealVerdict(480, 600))
        assertEquals(MealVerdict.GAN_DAT, mealVerdict(479, 600))
        assertEquals(MealVerdict.GAN_DAT, mealVerdict(360, 600))
        assertEquals(MealVerdict.CHUA_DAT, mealVerdict(359, 600))
    }

    @Test
    fun `check lai cung bua khong duoc cong hai lan`() {
        val play = Play(dayFive())
        play.at("2026-12-02", "06:10") { checkMeal(Meal.SANG, 200, "chuối", false) }
        assertEquals(0, play.state.xp)
        play.at("2026-12-02", "06:40") { checkMeal(Meal.SANG, 460, "bánh mì trứng", true) }
        assertEquals(15, play.state.xp)
        assertEquals(2, play.state.stats.strength)
        play.at("2026-12-02", "06:45") { checkMeal(Meal.SANG, 460, "bánh mì trứng", true) }
        assertEquals(15, play.state.xp)
        play.at("2026-12-02", "06:50") { undoMeal(Meal.SANG) }
        assertEquals(0, play.state.xp)
        assertEquals(0, play.state.stats.strength)
        assertNull(play.record("2026-12-02").meals[Meal.SANG])
    }

    @Test
    fun `khung dung gio bua an rong them 30 phut`() {
        fun xpAt(time: String): Int {
            val play = Play(dayFive())
            play.at("2026-12-02", "05:00") { openDay() }
            play.at("2026-12-02", time) { checkMeal(Meal.SANG, 450, "xôi", true) }
            return play.state.xp
        }
        assertEquals(listOf(10, 15, 15, 10), listOf("05:29", "05:30", "07:30", "07:31").map(::xpAt))
    }

    @Test
    fun `luat 30 phut va check gia`() {
        val play = Play(dayFive().copy(xp = 100, topLevel = 2))
        val d = "2026-12-02"
        play.at(d, "08:00") { startStudy(StudyRequest(SessionKind.HOC, Subject.VE)) }
        val early = play.at(d, "08:10") { finishStudy(newPhoto()) }
        assertEquals("Mới 10 phút. Làm tiếp, gửi lại sau 08:30.", early.title)
        assertEquals(100, play.state.xp)
        val again = play.at(d, "08:20") { finishStudy(newPhoto()) }
        assertEquals("CHECK GIẢ", again.title)
        assertEquals(70, play.state.xp)
        // Lần 3 trong cùng buổi chỉ nhắc, không phạt chồng.
        play.at(d, "08:25") { finishStudy(newPhoto()) }
        assertEquals(1, play.record(d).fakeChecks)
        // Đủ 30 phút thì vẫn nhận bài.
        assertTrue(play.at(d, "08:30") { finishStudy(newPhoto()) }.accepted)
        play.at(d, "09:00") { checkEnglish(newPhoto()) }
        play.at(d, "11:10") { checkMeal(Meal.TRUA, 900, "cơm", true) }
        play.at(d, "18:10") { checkMeal(Meal.TOI, 900, "cơm", true) }
        play.at(d, "19:10") { checkMove(MoveKind.NHE, "đi bộ", 12) }
        play.at(d, "22:03") { closeDay(today) }
        val report = play.state.lastReport!!
        assertEquals(listOf("check giả", "check giả"), report.faults.map { it.text })
        assertNotNull(play.state.zone)
        assertEquals(listOf("có check giả"), play.state.zone!!.reasons)
        assertEquals(2, report.cards.size)
    }

    @Test
    fun `anh trung lan dau hoi lai, lan hai la check gia`() {
        val play = Play(dayFive().copy(xp = 100, topLevel = 2, photoPrints = listOf("cu|00ff00ff00ff00ff")))
        val d = "2026-12-02"
        play.at(d, "08:00") { startStudy(StudyRequest(SessionKind.HOC, Subject.VE)) }
        assertFalse(play.at(d, "08:40") { finishStudy(emptyList()) }.accepted)
        // Ảnh chụp lại màn hình: mã băm khác nhưng vân nhìn lệch 1 bit.
        assertFalse(play.at(d, "08:41") { finishStudy(listOf("khac|00ff00ff00ff00fe")) }.accepted)
        assertEquals(0, play.record(d).fakeChecks)
        assertEquals("CHECK GIẢ", play.at(d, "08:42") { finishStudy(listOf("cu|1234")) }.title)
        assertTrue(play.at(d, "08:43") { finishStudy(listOf("moi|0f0f0f0f0f0f0f0f")) }.accepted)
    }

    @Test
    fun `chuoi dung cong tri tue 2, 5, 2 nhu vi du muc 12_6`() {
        val play = Play(cycleTwo().copy(rightStreak = 0))
        fun lesson(date: String, wrongAt: Int?, count: Int = 5): Int {
            val before = play.state.stats.wisdom
            play.at(date, "05:00") { if (phase is Phase.Unopened) openDay() }
            play.at(date, "13:30") { startStudy(StudyRequest(kind = SessionKind.HOC, subject = Subject.TOAN, count = count)) }
            play.at(date, "14:30") {
                s.studySession()!!.exercises.forEachIndexed { i, e -> answer(SessionKind.HOC, i, if (i == wrongAt) "999999" else e.answers.first()) }
                finishStudy()
            }
            return play.state.stats.wisdom - before
        }
        // Thứ 3 1/12, Thứ 5 3/12, Thứ 3 8/12 là ba buổi Toán liền nhau; các ngày giữa coi như đã chốt.
        fun jump(date: String) {
            val day = LocalDate.parse(date)
            val closed = generateSequence(LocalDate.parse("2026-11-28")) { it.plusDays(1) }.takeWhile { it < day }.associate { it.toString() to DayRecord(date = it.toString(), paused = true) }
            play.state = play.state.copy(days = closed)
        }
        jump("2026-12-01")
        assertEquals(1 + 2, lesson("2026-12-01", null))
        assertEquals(5, play.state.rightStreak)
        jump("2026-12-03")
        assertEquals(1 + 5, lesson("2026-12-03", null))
        assertEquals(10, play.state.rightStreak)
        jump("2026-12-08")
        assertEquals(1 + 2, lesson("2026-12-08", 1))
        assertEquals(3, play.state.rightStreak)
    }

    @Test
    fun `hoc sai mon bi bao nham, deadline thi duoc doi`() {
        val play = Play(dayFive())
        val d = "2026-12-02"
        val wrong = play.at(d, "08:00") { startStudy(StudyRequest(SessionKind.HOC, Subject.TOAN)) }
        assertEquals("Nhầm môn: hôm nay học Vẽ", wrong.title)
        assertTrue(play.at(d, "08:01") { setDeadline(Subject.TOAN) }.accepted)
        assertTrue(play.at(d, "08:02") { startStudy(StudyRequest(kind = SessionKind.HOC, subject = Subject.TOAN, deadline = true)) }.accepted)
        assertTrue(play.state.studySession()!!.exercises.isEmpty())
        val done = play.at(d, "08:40") { finishStudy(newPhoto()) }
        assertTrue(done.text, done.accepted)
        assertEquals(25, play.record(d).study!!.xp)
    }

    @Test
    fun `van dong cong don tu 10 phut, khong cong XP hai lan`() {
        val play = Play(dayFive())
        val d = "2026-12-02"
        play.at(d, "05:00") { openDay() }
        assertEquals(Tone.INFO, play.at(d, "10:00") { checkMove(MoveKind.NHE, "đi bộ", 6) }.tone)
        assertEquals(0, play.state.xp)
        play.at(d, "10:20") { checkMove(MoveKind.NHE, "đi bộ", 5) }
        assertEquals(15, play.state.xp)
        assertEquals(1, play.state.stats.strength)
        play.at(d, "17:30") { checkMove(MoveKind.DOI_THUONG, "đá bóng", 30) }
        assertEquals(15, play.state.xp)
        assertEquals(3, play.state.stats.strength)
        play.at(d, "18:30") { finishWorkout(mapOf("squat" to listOf(12, 12), "plank" to listOf(20)), 20) }
        assertEquals(25, play.state.xp)
        assertEquals(3, play.state.stats.strength)
    }

    @Test
    fun `om chi giu an uong va giam con 80 phan tram`() {
        val play = Play(dayFive())
        val d = "2026-12-02"
        play.at(d, "05:30") { openDay() }
        play.at(d, "05:40") { reportSick("sốt, mệt") }
        assertEquals(1600, play.record(d).kcalTarget)
        play.at(d, "06:30") { checkMeal(Meal.SANG, 360, "cháo", true) }
        play.at(d, "11:30") { checkMeal(Meal.TRUA, 480, "cháo", true) }
        play.at(d, "18:30") { checkMeal(Meal.TOI, 440, "cháo", true) }
        play.at(d, "22:00") { closeDay(today) }
        val report = play.state.lastReport!!
        assertEquals(emptyList<Fault>(), report.faults)
        assertNull(report.resetReason)
        assertTrue(report.perfect)
    }

    @Test
    fun `hoan mot viec sang hom sau, khong lam thi mot loi`() {
        val play = Play(dayFive())
        val d = "2026-12-02"
        play.at(d, "05:30") { openDay() }
        assertFalse(play.at(d, "06:00") { defer(MissionId.AN_SANG, "bận") }.accepted)
        assertFalse(play.at(d, "06:00") { defer(MissionId.TIENG_ANH, " ") }.accepted)
        assertTrue(play.at(d, "06:00") { defer(MissionId.TIENG_ANH, "ôn thi giữa kỳ") }.accepted)
        assertEquals(1, play.state.item(Item.HOAN))
        assertTrue(play.state.log.last().line, play.state.log.last().text.startsWith("hoãn | Tiếng Anh → 03/12 | lý do: ôn thi giữa kỳ"))
        play.at(d, "06:30") { checkMeal(Meal.SANG, 500, "xôi", true) }
        play.at(d, "08:00") { startStudy(StudyRequest(SessionKind.HOC, Subject.VE)) }
        play.at(d, "08:45") { finishStudy(newPhoto()) }
        play.at(d, "10:00") { checkMove(MoveKind.NHE, "đi bộ", 15) }
        play.at(d, "11:30") { checkMeal(Meal.TRUA, 700, "cơm", true) }
        play.at(d, "18:30") { checkMeal(Meal.TOI, 700, "cơm", true) }
        play.at(d, "22:00") { closeDay(today) }
        assertEquals(emptyList<Fault>(), play.state.lastReport!!.faults)
        // Hôm sau: làm bù việc hoãn rồi mới tới việc của ngày.
        play.at("2026-12-03", "05:30") { openDay() }
        assertEquals(1, play.state.missions(LocalDate.parse("2026-12-03")).count { it.carried != null })
        play.at("2026-12-03", "12:10") { checkEnglish(newPhoto()) }
        assertTrue(play.state.carried.single { it.from == "2026-12-02" }.done)
        assertNull(play.record("2026-12-03").english)
    }

    @Test
    fun `viec hoan khong lam thi mot loi`() {
        val play = Play(dayFive())
        play.at("2026-12-02", "05:30") { openDay() }
        play.at("2026-12-02", "06:00") { defer(MissionId.VAN_DONG, "đau chân") }
        play.state = play.state.copy(days = play.state.days + ("2026-12-02" to play.record("2026-12-02").copy(paused = true)))
        play.perfectDay("2026-12-03")
        assertEquals(listOf("chưa làm Vận động hoãn từ 02/12"), play.state.lastReport!!.faults.map { it.text })
        assertTrue(play.state.carried.isEmpty())
    }
}

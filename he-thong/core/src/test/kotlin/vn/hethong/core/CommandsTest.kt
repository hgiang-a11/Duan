package vn.hethong.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Câu lệnh gõ (mục 14) và đọc nhật ký từ chat. */
class CommandsTest {
    private val day = "2026-12-05" // Thứ 7, Ngày 8: có môn phụ

    private fun play(): Play {
        val base = GameState.fresh(LocalDate.parse("2026-11-28")).copy(
            items = Item.entries.associateWith { 3 }, rewardsWaiting = 1,
            penalties = listOf(Penalty(1, 6, 1, "2026-12-04", day), Penalty(2, 9, 1, "2026-12-04", day), Penalty(3, 1, 1, "2026-12-04", day)), nextPenaltyId = 4,
        )
        val closed = (0..6).associate { LocalDate.parse("2026-11-28").plusDays(it.toLong()).toString().let { d -> d to DayRecord(d, paused = true) } }
        return Play(base.copy(days = closed)).also { p -> p.at(day, "05:30") { openDay() } }
    }

    private fun Play.type(text: String, time: String = "09:00", date: String = day): Answer = at(date, time) { command(text) }.single()

    @Test
    fun `moi mau lenh trong bang deu duoc hieu`() {
        COMMAND_HELP.forEach { help ->
            val answer = play().type(help.sample)
            assertFalse("${help.sample} → ${answer.text}", "Chưa rõ lệnh" in answer.text)
        }
    }

    @Test
    fun `go gi hien nay`() {
        val p = play()
        assertTrue(p.type("check nhiệm vụ").text.startsWith("[HỆ THỐNG] Nhiệm vụ — 09:00 Thứ 7 05/12\n☐ Ăn sáng 6:00–7:00 — 500 kcal"))
        val items = p.type("vật phẩm").text
        assertTrue(items, items.startsWith("[HỆ THỐNG] Vật phẩm:\n+ Thẻ hoãn ×3"))
        assertFalse("XP" in items)
        assertTrue(p.type("chỉ số").text.contains("+ Trí tuệ: 0 (chuỗi đúng: 0)"))
        val status = p.type("trạng thái").text
        assertTrue(status, "Phạt — Thẻ 6: học bù 20 phút môn bị lỡ (hạn 23:59)" in status)
        assertFalse("Ăn sáng" in status)
        assertTrue(p.type("bxh").board)
        assertTrue(p.type("check bảng xếp hạng").board)
        assertEquals(Go.RivalInfo(Rival.ETHAN), p.type("vì sao Ethan bị trừ điểm").go)
    }

    @Test
    fun `go thieu dau hoac sai nhe van nhan`() {
        fun ok(text: String) = play().type(text).let { assertFalse("$text → ${it.text}", "Chưa rõ" in it.text); it }
        assertEquals(Go.Eat(Meal.TRUA), ok("check an trua").go)
        assertEquals(Go.Eat(Meal.TRUA), ok("CHECK ĂN TRƯA").go)
        assertEquals(Go.Eat(Meal.TOI), ok("chek ăn tối").go)
        assertEquals(Go.Eat(Meal.PHU2), ok("check ăn phụ 2").go)
        assertTrue("Nhiệm vụ" in ok("nhiemvu").text)
        assertTrue("Nhiệm vụ" in ok("nhiem vu").text)
        ok("bat dau hoc triet - phep bien chung")
        ok("tong ket")
        ok("check cuối")
    }

    @Test
    fun `hay go nham - lam dung cot giua cua bang`() {
        assertTrue("Check gì?" in play().type("check").text)
        // "check ăn" không nói bữa: bữa gần giờ nhất.
        assertEquals(Go.Eat(Meal.TRUA), play().type("check ăn", "10:50").go)
        assertTrue("Xong việc gì?" in play().type("xong").text)
        val p = play()
        p.type("bắt đầu học Triết – phép biện chứng", "09:00")
        assertTrue(p.type("xong", "09:10").text.contains("Mới 10 phút. Làm tiếp, gửi lại sau 09:30."))
        assertEquals(Go.Study, p.type("check học", "09:40").go)
        assertTrue("Chưa có buổi học nào" in play().type("check học").text)
        assertTrue("Vận động" in play().type("check tập – hít đất 20 phút").text)
        assertTrue("số mấy" in play().type("check phạt").text)
        assertTrue("Xong thẻ phạt 1" in play().type("làm phạt xong 1").text)
        assertTrue("Lý do hoãn Tiếng Anh" in play().type("dùng thẻ hoãn tiếng anh").text)
        assertTrue("Tổng kết mở từ 21:00" in play().type("check cuối ngày").text)
        assertEquals(Go.Night, play().type("check cuối ngày", "21:30").go)
    }

    @Test
    fun `lenh khong ro thi hoi lai mot dong, khong lam gi`() {
        val p = play()
        val before = p.state
        val a = p.type("hôm nay trời đẹp")
        assertTrue(a.text, a.text.startsWith("[HỆ THỐNG] Chưa rõ lệnh."))
        assertEquals(1, a.text.lines().size)
        val b = p.type("chọn thửong")
        assertFalse("Chưa rõ" in b.text)
        assertEquals(before.xp, p.state.xp)
    }

    @Test
    fun `chu thuong gap khong bi hieu nham thanh lenh`() {
        listOf("an toàn là gì", "học gì hôm nay", "cần giúp đỡ", "ôm gấu bông", "hoàn thành rồi", "ăn gì cho tăng cân").forEach { text ->
            val p = play()
            val before = p.state
            val a = p.type(text)
            assertTrue("$text → ${a.text}", "Chưa rõ lệnh" in a.text)
            assertEquals(before.days, p.state.days)
            assertEquals(before.sessions, p.state.sessions)
        }
        fun ok(text: String) = play().type(text).also { assertFalse("$text → ${it.text}", "Chưa rõ" in it.text) }
        assertEquals(Go.Eat(Meal.TRUA), ok("ăn trưa").go)
        assertTrue("ĐẠT" in ok("ăn trưa – 2 chén cơm, 2 trứng, 1 hộp sữa").text)
        assertTrue("ĐÃ GHI" in ok("ăn phụ 1 - 1 chuối").text)
        assertTrue("cơm" in ok("ăn 2 chén cơm, 2 trứng").text || "ĐẠT" in ok("ăn 2 chén cơm, 2 trứng").text)
        assertEquals(Go.Study, ok("học Triết – phép biện chứng").go)
        assertTrue("45,5" in ok("cân 45,5").text || "45,5" in play().also { it.type("cân 45,5") }.state.log.last().text)
        assertTrue("Bao nhiêu kg" in ok("cân").text)
        ok("ốm sốt mệt")
        assertTrue("Hoãn việc nào" in ok("hoãn").text)
        // Đang học mà báo xong việc khác thì không nộp bài.
        val p = play()
        p.type("bắt đầu học Triết – phép biện chứng", "09:00")
        assertTrue("Xong việc gì" in p.type("xong ăn sáng", "09:05").text)
        assertEquals(0, p.state.studySession()!!.earlyTries)
    }

    @Test
    fun `check an ghi mon, khoi luong, gio an`() {
        val p = play()
        val a = p.type("check ăn phụ 1 – 1 hộp sữa + 1 chuối", "12:30")
        assertTrue(a.text, a.text.startsWith("[HỆ THỐNG] ✅ Bữa phụ 1: ĐÃ GHI — ~230 kcal"))
        val b = p.type("check ăn sáng – ăn lúc 7:00, 1 bánh mì trứng", "12:31")
        assertTrue(b.text, "ĐẠT" in b.text)
        assertEquals(hm(7), p.record(day).meals[Meal.SANG]!!.at)
        assertTrue(p.record(day).meals[Meal.SANG]!!.onTime)
        assertTrue(p.state.log.last().line, "(tự ghi: ăn lúc 07:00)" in p.state.log.last().line)
        val c = p.type("check ăn tối – 200 g cơm, 2 trứng", "18:20")
        assertEquals(260 + 2 * Foods.ALL.first { it.name == "Trứng gà" || it.name.startsWith("Trứng") }.kcal, p.record(day).meals[Meal.TOI]!!.kcal)
        assertNotNull(c)
        assertEquals(Go.Eat(Meal.TRUA, "món lạ hoắc", null), p.type("check ăn trưa – món lạ hoắc", "12:40").go)
    }

    @Test
    fun `van dong doan dung loai va so phut`() {
        assertEquals(MoveKind.DOI_THUONG, guessMove("phụ khiêng đồ 20 phút").first)
        assertEquals(MoveKind.DOI_THUONG, guessMove("chạy nhảy, đá bóng 30 phút").first)
        assertEquals(MoveKind.NHE, guessMove("đi bộ quanh nhà").first)
        assertEquals(MoveKind.O_TRUONG, guessMove("giờ thể dục ở trường").first)
        assertEquals(MoveKind.BUOI_TAP to 2, guessMove("hít đất 2×10, squat 2×15"))
        assertEquals(20, minutesIn("phụ khiêng đồ 20 phút"))
        assertEquals(20, minutesIn("đi bộ 20'"))
        assertEquals(75, minutesIn("1 giờ 15 phút"))
        assertEquals(90, minutesIn("bơi 1 tiếng rưỡi"))
        assertEquals(30, minutesIn("nửa tiếng"))
        assertNull(minutesIn("hít đất 2×10"))
        val p = play()
        p.type("check vận động – phụ khiêng đồ 20 phút", "17:30")
        assertEquals(3, p.state.stats.strength)
        assertEquals("05/12 17:30 | check vận động | phụ khiêng đồ 20 phút | đạt | +10 XP · Thể lực +3", p.state.log.last().line)
        assertEquals(mapOf("hit_dat" to listOf(10, 10), "squat" to listOf(15, 15)), parseDrills("hít đất 2×10, squat 2×15"))
    }

    @Test
    fun `dung vat pham bang lenh`() {
        val p = play()
        assertTrue("hạn thẻ phạt 6 lùi đến 00:04 06/12" in p.type("dùng thẻ chờ đợi phạt 6").text)
        assertTrue("Đã xóa thẻ phạt 9" in p.type("dùng thẻ miễn phạt 9").text)
        assertTrue("Nhận Thẻ hoãn" in p.type("chọn thưởng thẻ hoãn").text)
        assertEquals(4, p.state.item(Item.HOAN))
        assertEquals(Go.ChallengePlay, p.type("dùng thẻ thử thách Toán", "14:00").go)
        assertTrue("Hôm nay đã dùng" in p.type("dùng thẻ thử thách ngẫu nhiên", "15:00").text || "Đang có thử thách" in p.state.challenge.toString())
        p.type("bắt đầu phụ lập trình – vòng lặp", "15:00")
        assertEquals(3, p.state.studySession()!!.exercises.size)
        assertTrue("nấc 1" in p.type("dùng thẻ gợi ý 2", "15:01").text)
        assertTrue("nấc 2" in p.type("gợi ý tiếp", "15:02").text)
        assertEquals(2, p.state.item(Item.GOI_Y))
    }

    @Test
    fun `nhieu lenh trong mot tin`() {
        val p = play()
        val answers = p.at(day, "17:30") { command("check vận động - đi bộ 20 phút\n\ncheck ăn phụ 1 - 1 chuối\nvật phẩm") }
        assertEquals(3, answers.size)
        assertTrue(p.state.xp > 0)
    }

    @Test
    fun `go ngay lech ngay that thi bao`() {
        val p = play()
        val a = p.type("28/11", "05:40")
        assertTrue(a.text, a.text.startsWith("Bạn gõ \"28/11\" nhưng hôm nay là Thứ 7 05/12."))
        assertTrue(p.type("5/12", "05:41").text.startsWith("[HỆ THỐNG]\nNgày 8 - 05:41 - Thứ 7 - 05/12"))
        assertTrue(p.type("Ngày 8", "05:41").text.startsWith("[HỆ THỐNG]"))
    }

    // ----- Đọc nhật ký từ chat -------------------------------------------------

    private val summary = "- [stated] 02/12 22:06 | TỔNG KẾT ngày 5/21 | 7/8 việc, 1 lỗi (thiếu Tiếng Anh) | calo ~1.900/2.000 | +110 XP → 110, Cấp độ 2, Cấp bậc E | TL 12 · TT 3 · KL 0 · chuỗi đúng 0 | hoàn hảo 0 · lỗi liên tiếp 1 | hạng 8/9 | phạt: thẻ 7 (hạn 23:59 03/12) | nợ: không | vật phẩm: thẻ hoãn 2, thẻ chờ đợi 1"
    private val raceLine = "- [stated] 11/12 06:05 | tính ca 1–2 ngày 11/12 (Thứ 6) | số phận dòng 42 cột 8 | Ca 1: Ethan +30 · Lucas +55 Hăng say · Kevin +25 ★ Tăng ca · Sofia +80 Bùng nổ · Hannah +60 Hăng say | Ca 2: Ethan +45 Hăng say · Lucas −20 Mất động lực · Kevin +25 ★ · Sofia +60 Hăng say | XP: Ethan 1.075 · Mia 600 · Lucas 735 · Kevin 350 · Sofia 640 · Noah 650 · Hannah 610 · Daniel 450 | hôm nay 11/12: Ethan +75 · Lucas +35 · Kevin +50 · Sofia +140 · Hannah +60 · còn lại 0 | trạng thái: h Ethan 45 · Mia 35 · Lucas −20 · Kevin 25 · Sofia 60 · Noah 55 · Hannah 60 · Daniel 50 · Daniel n 0 · Sofia Cảm hứng còn 2 ca · Hannah Hăm hở mỏi 7 | biến cố: Kevin Tăng ca (Uể oải) đến hết 12/12 | Bạn 400, hạng 8/9"

    @Test
    fun `doc dong tong ket mau muc 13`() {
        val data = ChatImport.parse("$summary\n- [stated] 06/12 08:05 | cân | 52,4 kg (+0,4)", LocalDate.parse("2026-12-07"))
        assertEquals(110, data.xp)
        assertEquals(Stats(12, 3, 0), data.stats)
        assertEquals(1, data.faultStreak)
        assertEquals(mapOf(Item.HOAN to 2, Item.CHO_DOI to 1), data.items)
        assertEquals(listOf(Triple(7, 1, false)), data.penalties)
        assertEquals(2000, data.kcal)
        assertEquals(LocalDate.parse("2026-12-02"), data.closedOn)
        assertEquals(52.4, data.weights.single().kg, 0.0)
        val state = data.toState(LocalDate.parse("2026-12-03"), null, "Bạn")
        assertEquals(6, state.cycle.dayOf(LocalDate.parse("2026-12-03")))
        assertEquals(2, state.cycle.number)
        assertEquals(110, state.xp)
        assertEquals("2026-12-03", state.waitingPenalties.single().due)
        // Hôm sau chơi tiếp ngay, không bị hỏi về các ngày trước đó.
        assertEquals(Phase.Unopened, state.phase(Moment.at("2026-12-03", "06:00")))
        assertEquals(2000, state.kcalFor(LocalDate.parse("2026-12-03")).total)
    }

    @Test
    fun `nhap giua luot vao dung hom vua tong ket hoac sau khi nghi vai ngay`() {
        val data = ChatImport.parse(summary, LocalDate.parse("2026-12-02"))
        val sameDay = data.toState(LocalDate.parse("2026-12-02"), null, "Bạn")
        assertEquals(5, sameDay.cycle.dayOf(LocalDate.parse("2026-12-02")))
        assertEquals(Phase.Closed, sameDay.phase(Moment.at("2026-12-02", "22:30")))
        assertEquals("2026-12-03", sameDay.waitingPenalties.single().due)
        assertEquals(Phase.Unopened, sameDay.phase(Moment.at("2026-12-03", "05:20")))

        val later = data.toState(LocalDate.parse("2026-12-09"), null, "Bạn")
        assertEquals(6, later.cycle.dayOf(LocalDate.parse("2026-12-09")))
        assertEquals(Phase.Unopened, later.phase(Moment.at("2026-12-09", "05:20")))
        val play = Play(later)
        play.perfectDay("2026-12-09")
        assertEquals(6, play.state.lastReport!!.dayNumber)
        assertTrue(play.state.lastReport!!.perfect)
    }

    @Test
    fun `doc dong bang xep hang mau muc 7 roi tinh tiep dung nhu cu`() {
        val now = Moment.at("2026-12-11", "06:05:12.428161")
        val race = ChatImport.parse(raceLine, LocalDate.parse("2026-12-11")).race!!
        assertEquals(listOf(1075, 600, 735, 350, 640, 650, 610, 450), race.racers.map { it.xp })
        assertEquals(listOf(45, 35, -20, 25, 60, 55, 60, 50), race.racers.map { it.h })
        assertEquals(2, race.racer(Rival.SOFIA).special)
        assertEquals(7, race.racer(Rival.HANNAH).fatigue)
        assertEquals(ActiveEvent(0, "2026-12-11"), race.racer(Rival.KEVIN).event)
        assertEquals(140, race.racer(Rival.SOFIA).today)
        assertEquals("2026-12-11", race.lastDate)
        assertEquals(2, race.lastShift)
        assertTrue(race.advance(now, 400).computed.isEmpty())
        // Tính tiếp một tuần thì trùng khớp với bản không qua chữ viết.
        val later = Moment.at("2026-12-18", "22:06:31.774")
        val direct = race.copy(lines = emptyList()).advance(later, 900).state
        val again = ChatImport.parse("- [stated] " + race.copy(lines = emptyList()).advance(later, 900).state.lines.last(), LocalDate.parse("2026-12-18")).race!!
        // n chỉ dùng cho Daniel, độ mỏi chỉ dùng khi Hannah còn hăm hở: dòng ghi nhớ không ghi phần thừa.
        fun useful(r: Racer) = r.copy(n = if (r.id == Rival.DANIEL) r.n else 0, fatigue = if (r.phase == HannahPhase.HAM_HO) r.fatigue else 0)
        assertEquals(direct.racers.map(::useful), again.racers.map(::useful))
    }

    @Test
    fun `luot da xong thi vao luot moi va giu XP`() {
        val done = summary.replace("02/12", "18/12").replace("ngày 5/21", "ngày 21/21").replace("→ 110", "→ 2.310").replace("thẻ hoãn 2, ", "")
        val today = LocalDate.parse("2026-12-22")
        val data = ChatImport.parse(done, today)
        assertEquals(2310, data.xp)
        val state = data.toState(today, start = today, name = "Bạn")
        assertEquals(1, state.cycle.dayOf(today))
        assertEquals(3, state.cycle.number)
        assertEquals(state.cycle, data.toState(today, start = null, name = "Bạn").cycle)
        assertEquals(2310, state.xp)
        assertEquals(listOf(TITLE_AWAKENED), state.titles)
        assertEquals(2, state.item(Item.HOAN))
        assertEquals(0, state.rewardsWaiting)
        assertEquals(Phase.Unopened, state.phase(Moment.at("2026-12-22", "08:00")))
        // Chữ không liên quan thì không nhận bừa.
        assertFalse(ChatImport.parse("xin chào\n12/12 trời đẹp", today).any)
    }
}

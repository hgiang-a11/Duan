package vn.hethong.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Đọc nhật ký chép từ dự án chat để chơi tiếp trong app. */
class ChatImportTest {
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
        assertEquals(1, state.cycle.number)
        assertEquals(110, state.xp)
        assertEquals("2026-12-03", state.waitingPenalties.single().due)
        // Hôm sau chơi tiếp ngay, không bị hỏi về các ngày trước đó.
        assertEquals(Phase.Unopened, state.phase(Moment.at("2026-12-03", "06:00")))
        assertEquals(2000, state.kcalFor(LocalDate.parse("2026-12-03")).total)
    }

    @Test
    fun `doc duoc ca chu the phat cu lan chu hinh phat moi`() {
        fun read(text: String) = ChatImport.parse(summary.replace("phạt: thẻ 7 (hạn", "phạt: $text (hạn"), LocalDate.parse("2026-12-07")).penalties
        assertEquals(listOf(Triple(7, 1, false)), read("thẻ phạt 7"))
        assertEquals(listOf(Triple(7, 1, false), Triple(3, 2, false)), read("hình phạt 7, hình phạt 3 ×2"))
        assertEquals(listOf(Triple(7, 1, false), Triple(3, 2, false)), read("thẻ 7, thẻ 3 ×2"))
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
    fun `qua ngay 21 van dem tiep va giu XP`() {
        val done = summary.replace("02/12", "18/12").replace("ngày 5/21", "ngày 21/21").replace("→ 110", "→ 2.310").replace("thẻ hoãn 2, ", "")
        val today = LocalDate.parse("2026-12-22")
        val data = ChatImport.parse(done, today)
        assertEquals(2310, data.xp)
        val on = data.toState(today, start = null, name = "Bạn")
        assertEquals(22, on.cycle.dayOf(today))
        assertEquals(2310, on.xp)
        assertEquals(Phase.Unopened, on.phase(Moment.at("2026-12-22", "08:00")))
        // Chọn chơi lại từ hôm nay thì về Ngày 1.
        assertEquals(1, data.toState(today, start = today, name = "Bạn").cycle.dayOf(today))
        // Chữ không liên quan thì không nhận bừa.
        assertFalse(ChatImport.parse("xin chào\n12/12 trời đẹp", today).any)
    }

    @Test
    fun `doc gio go tay`() {
        assertEquals(listOf(450, 450, 420, 1435, 780), listOf("7:30", "7h30", "7h", " 23.55 ", "13").map(::parseClock))
        assertEquals(listOf(null, null, null), listOf("24:00", "7:61", "sáng").map(::parseClock))
    }
}

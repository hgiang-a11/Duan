package vn.hethong.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bảng xếp hạng: ví dụ tính ở mục 9 của bangxephang.txt phải ra đúng từng con số. */
class RaceTest {
    private val now = Moment.at("2026-12-11", "06:05:12.428161")

    private fun example(): RaceState {
        val base = RaceState.newSeason(2, LocalDate.parse("2026-11-28"))
        val xp = listOf(1000, 600, 700, 300, 500, 650, 550, 450)
        val h = listOf(30, 35, 0, 0, 0, 55, 0, 50)
        return base.copy(
            lastDate = "2026-12-10", lastShift = 8,
            racers = base.racers.mapIndexed { i, r ->
                r.copy(xp = xp[i], h = h[i], fatigue = if (r.id == Rival.HANNAH) 6 else 0)
            },
        )
    }

    @Test
    fun `bang so ngau nhien doc dung o bat dau`() {
        val reader = RandomTable.reader(now)
        assertEquals("dòng 42 cột 8", reader.startText)
        assertEquals("70893119114382612 2".replace(" ", ""), (1..18).joinToString("") { reader.next().toString() })
    }

    @Test
    fun `vi du muc 9 ra dung bang mau`() {
        val result = example().advance(now, playerXp = 400).state
        assertEquals(listOf(1075, 600, 735, 350, 640, 650, 610, 450), result.racers.map { it.xp })
        val rows = result.rows(now, playerXp = 400, playerToday = 0)
        val table = rows.map { "${it.place} | ${it.name} | ${it.xp.grouped()} | ${it.level} · ${it.rank.letter} | ${it.today.signed()}${when (it.working) { true -> " 📖"; false -> " 💤"; null -> "" }}" }
        assertEquals(
            listOf(
                "1 | Ethan Walker | 1.075 | 5 · D | +75 📖",
                "2 | Lucas Brandt | 735 | 4 · E | +35 📖",
                "3 | Noah Kim | 650 | 4 · E | +0 💤",
                "4 | Sofia Rossi | 640 | 4 · E | +140 💤",
                "5 | Hannah Brooks | 610 | 4 · E | +60 💤",
                "6 | Mia Chen | 600 | 4 · E | +0 💤",
                "7 | Daniel Reyes | 450 | 3 · E | +0 📖",
                "8 | Bạn | 400 | 3 · E | +0",
                "9 | Kevin Tran | 350 | 3 · E | +50 💤",
            ),
            table,
        )
        assertEquals(
            "Ethan +45 Hăng say · Lucas −20 Mất động lực · Kevin +25 ★ Tăng ca · Sofia +60 Hăng say",
            result.recent.last().text,
        )
    }

    @Test
    fun `dong ghi nho dung mau muc 7`() {
        val result = example().advance(now, playerXp = 400).state
        val expected = "11/12 06:05 | tính ca 1–2 ngày 11/12 (Thứ 6) | số phận dòng 42 cột 8 | " +
            "Ca 1: Ethan +30 · Lucas +55 Hăng say · Kevin +25 ★ Tăng ca · Sofia +80 Bùng nổ · Hannah +60 Hăng say | " +
            "Ca 2: Ethan +45 Hăng say · Lucas −20 Mất động lực · Kevin +25 ★ Tăng ca · Sofia +60 Hăng say | " +
            "XP: Ethan 1.075 · Mia 600 · Lucas 735 · Kevin 350 · Sofia 640 · Noah 650 · Hannah 610 · Daniel 450 | " +
            "hôm nay 11/12: Ethan +75 · Lucas +35 · Kevin +50 · Sofia +140 · Hannah +60 · còn lại 0 | " +
            "trạng thái: h Ethan 45 · Mia 35 · Lucas −20 · Kevin 25 · Sofia 60 · Noah 55 · Hannah 60 · Daniel 50 · Daniel n 0 · " +
            "Sofia Cảm hứng còn 2 ca · Hannah Hăm hở mỏi 7 | biến cố: Kevin Tăng ca (Uể oải) đến hết 12/12 | Bạn 400, hạng 8/9"
        assertEquals(expected, result.lines.last())
    }

    @Test
    fun `ca da tinh khong bao gio tinh lai`() {
        val once = example().advance(now, 400)
        val again = once.state.advance(Moment.at("2026-12-11", "08:59:59.999"), 9999)
        assertEquals(once.state, again.state)
        assertTrue(again.computed.isEmpty())
        val next = once.state.advance(Moment.at("2026-12-11", "09:00:00.000"), 400)
        assertEquals(listOf(3), next.computed.map { it.shift })
    }

    @Test
    fun `lam tron ra xa so 0 khi dung giua`() {
        assertEquals(55, roundTo5(52.5))
        assertEquals(-20, roundTo5(-17.5))
        assertEquals(25, roundTo5(22.5))
        assertEquals(0, roundTo5(0.0))
        assertEquals(10, roundTo5(10.01))
    }

    @Test
    fun `ca mua giai dai khong vuot tran ngay va khong am`() {
        var race = RaceState.newSeason(1, LocalDate.parse("2026-11-28"))
        var minute = 0
        var moment = Moment.at("2026-11-28", "00:00:00.000")
        // 60 ngày, xem bảng ở những lúc lẻ khác nhau.
        while (minute < 60 * 1440) {
            val step = 137 + minute % 211
            minute += step
            moment = Moment(Moment.at("2026-11-28", "00:00:00.000").epochMs + minute * 60_000L + (minute * 7919L) % 60_000)
            race = race.advance(moment, playerXp = minute / 20).state
            race.racers.forEach {
                assertTrue("${rival(it.id).name} ${it.today}", it.today <= RaceState.DAILY_CAP)
                assertTrue(it.xp >= 0)
            }
            assertTrue(race.lines.size <= RaceState.KEEP_LINES)
        }
        // Mục tiêu của tài liệu: một cuộc đua cân sức chứ không ai bỏ xa vô lý.
        val xp = race.racers.map { it.xp }
        assertTrue("$xp", xp.min() > 2_000 && xp.max() < 15_000)
        assertTrue(race.racer(Rival.HANNAH).phase != HannahPhase.HAM_HO)
    }

    @Test
    fun `lich cay dung bang muc 1`() {
        val sunday = LocalDate.parse("2026-12-13")
        val tuesday = LocalDate.parse("2026-12-15")
        assertEquals(listOf(1, 2, 3, 4), rival(Rival.NOAH).shiftsOf(sunday))
        assertEquals(listOf(4, 5), rival(Rival.NOAH).shiftsOf(tuesday))
        assertEquals(listOf(4, 7), rival(Rival.DANIEL).shiftsOf(sunday))
        assertEquals(listOf(3, 4, 7), rival(Rival.DANIEL).shiftsOf(tuesday))
        val start = LocalDate.parse("2026-11-28")
        assertEquals(listOf(40, 45, 55, 60, 60), listOf("2026-12-04", "2026-12-05", "2026-12-18", "2026-12-19", "2027-02-01").map { rival(Rival.KEVIN).power(start, LocalDate.parse(it)) })
    }

    @Test
    fun `ly do khong bao gio trai voi con so`() {
        var race = RaceState.newSeason(1, LocalDate.parse("2026-11-28"))
        for (day in 0..80) {
            race = race.advance(Moment(Moment.at("2026-11-28", "23:59:00.000").epochMs + day * 86_400_000L + day * 37L), 500).state
            RIVALS.forEach { r ->
                race.shiftsOf(r.id).forEach { shift ->
                    assertTrue(shift.story.isNotBlank())
                    assertEquals(shift.story, shift.result.points < 0, "Bị trừ" in shift.story)
                }
            }
        }
        val why = race.whyText(Rival.LUCAS, "vì sao Lucas bị trừ điểm", Moment.at("2027-02-17", "08:00"))
        assertTrue(why, why.startsWith("[HỆ THỐNG] Lucas Brandt — Munich đang là 02:00"))
        assertTrue(why, why.lines().size in 2..3)
    }
}

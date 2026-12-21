package vn.hethong.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.hethong.app.data.ItemType
import vn.hethong.app.data.MealType
import vn.hethong.app.data.RngTable
import vn.hethong.app.data.ScheduleCatalog
import vn.hethong.app.data.SystemState
import vn.hethong.app.engine.CommandProcessor
import vn.hethong.app.engine.LeaderboardEngine
import vn.hethong.app.engine.SystemEngine
import vn.hethong.app.engine.TimeUtils
import java.time.LocalDate
import java.time.LocalDateTime

class SystemAndLeaderboardTest {

    @Test
    fun rngTableHasExact100RowsOf10Digits() {
        assertEquals(100, RngTable.ROWS.size)
        RngTable.ROWS.forEach { row ->
            assertEquals(10, row.length)
            assertTrue(row.all { it in '0'..'9' })
        }
        // Verify wrap-around from row 99 col 9 -> row 00 col 0
        val c = RngTable.Cursor(99, 9)
        assertEquals(7, c.nextDigit())
        assertEquals(8, c.nextDigit())
    }

    @Test
    fun roundingAwayFromZeroMatchesSpec() {
        assertEquals(55, TimeUtils.roundToNearest5AwayFromZero(52.5))
        assertEquals(-20, TimeUtils.roundToNearest5AwayFromZero(-17.5))
        assertEquals(25, TimeUtils.roundToNearest5AwayFromZero(22.5))
        assertEquals(50, TimeUtils.roundToNearest5AwayFromZero(52.4))
        assertEquals(-15, TimeUtils.roundToNearest5AwayFromZero(-17.4))
    }

    @Test
    fun levelAndRankCurveMatchesSpec() {
        assertEquals(0, SystemEngine.totalXpForLevel(1))
        assertEquals(100, SystemEngine.totalXpForLevel(2))
        assertEquals(300, SystemEngine.totalXpForLevel(3))
        assertEquals(600, SystemEngine.totalXpForLevel(4))
        assertEquals(1000, SystemEngine.totalXpForLevel(5))
        assertEquals(10500, SystemEngine.totalXpForLevel(15))

        assertEquals(1, SystemEngine.levelFromXp(0))
        assertEquals(2, SystemEngine.levelFromXp(100))
        assertEquals(3, SystemEngine.levelFromXp(400))
        assertEquals(5, SystemEngine.levelFromXp(1075))
        assertEquals("E", SystemEngine.rankLetterFromLevel(4))
        assertEquals("D", SystemEngine.rankLetterFromLevel(5))
        assertEquals("C", SystemEngine.rankLetterFromLevel(10))
        assertEquals("B", SystemEngine.rankLetterFromLevel(15))
        assertEquals("A", SystemEngine.rankLetterFromLevel(20))
        assertEquals("S", SystemEngine.rankLetterFromLevel(25))
    }

    /**
     * Exact reproduction of the worked example in bangxephang.txt Mục 2, 7 & 9!
     * Friday 11/12/2026 06:05:12.428161 -> row 42 col 8!
     */
    @Test
    fun leaderboardWorkedExampleMatchesExactNumbers() {
        val lb = LeaderboardEngine.createSeason2State(2, "2026-11-28")
        // Set exact pre-state from Mục 9:
        val startXp = mapOf(
            1 to 1000, 2 to 600, 3 to 700, 4 to 300,
            5 to 500, 6 to 650, 7 to 550, 8 to 450
        )
        lb.bots.forEach { b ->
            b.xp = startXp[b.id]!!
            b.todayDateIso = "2026-12-11"
            b.todayPoints = 0
        }
        lb.bots.first { it.id == 1 }.lastH = 30
        lb.bots.first { it.id == 7 }.apply {
            hannahPhase = "Hăm hở"
            hannahFatigue = 6
        }
        // Mark 10/12 shift 8 as already computed so calculation starts at 11/12 shift 1!
        lb.lastComputedDateIso = "2026-12-10"
        lb.lastComputedShift = 8

        val snap = TimeUtils.ClockSnapshot(LocalDateTime.of(2026, 12, 11, 6, 5, 12), 428161)
        assertEquals(42 to 8, snap.rollRowCol())

        LeaderboardEngine.computeUpToNow(lb, yourXp = 400, nowSnap = snap)

        val xpById = lb.bots.associate { it.id to it.xp }
        assertEquals(1075, xpById[1]) // Ethan Walker
        assertEquals(600, xpById[2])  // Mia Chen
        assertEquals(735, xpById[3])  // Lucas Brandt
        assertEquals(350, xpById[4])  // Kevin Tran
        assertEquals(640, xpById[5])  // Sofia Rossi
        assertEquals(650, xpById[6])  // Noah Kim
        assertEquals(610, xpById[7])  // Hannah Brooks
        assertEquals(450, xpById[8])  // Daniel Reyes

        val sofia = lb.bots.first { it.id == 5 }
        assertEquals("Cảm hứng", sofia.specialMode)
        assertEquals(2, sofia.specialRemaining)

        val hannah = lb.bots.first { it.id == 7 }
        assertEquals("Hăm hở", hannah.hannahPhase)
        assertEquals(7, hannah.hannahFatigue)

        val kevin = lb.bots.first { it.id == 4 }
        assertEquals("2026-12-12", kevin.activeEvent?.endDateIso)
        assertEquals("Uể oải", kevin.activeEvent?.funcName)

        assertEquals(
            "Ca gần nhất (03–06h): Ethan +45 Hăng say · Lucas −20 Mất động lực · Kevin +25 ★ Tăng ca · Sofia +60 Hăng say",
            lb.lastShiftSummaryLine
        )
    }

    @Test
    fun kevinBaseBCurveMatchesSpec() {
        assertEquals(40, ScheduleCatalog.kevinBaseB(LocalDate.of(2026, 11, 28)))
        assertEquals(40, ScheduleCatalog.kevinBaseB(LocalDate.of(2026, 12, 4)))
        assertEquals(45, ScheduleCatalog.kevinBaseB(LocalDate.of(2026, 12, 5)))
        assertEquals(45, ScheduleCatalog.kevinBaseB(LocalDate.of(2026, 12, 11)))
        assertEquals(55, ScheduleCatalog.kevinBaseB(LocalDate.of(2026, 12, 12)))
        assertEquals(55, ScheduleCatalog.kevinBaseB(LocalDate.of(2026, 12, 18)))
        assertEquals(60, ScheduleCatalog.kevinBaseB(LocalDate.of(2026, 12, 19)))
    }

    @Test
    fun study30MinRuleAndFakeCheckWork() {
        val state = SystemState(cycleStartDateIso = "2026-12-01")
        state.xp = 100
        state.leaderboard = LeaderboardEngine.createSeason2State()
        val startSnap = TimeUtils.ClockSnapshot(LocalDateTime.of(2026, 12, 2, 8, 0, 0), 111000)
        SystemEngine.startStudy(state, false, "Vẽ", "Phối cảnh", startSnap, epochMs = 1_000_000L)

        // First early finish (10 min): warning only, NO fake check yet
        val early1 = SystemEngine.finishStudy(state, false, 0, 0, "", false, startSnap, epochMs = 1_000_000L + 10 * 60_000L)
        assertFalse(early1.first)
        assertEquals(100, state.xp)
        assertFalse(state.penaltyZoneActive)

        // Second early finish (15 min): FAKE CHECK -> -30 XP, Punishment Zone ON
        val early2 = SystemEngine.finishStudy(state, false, 0, 0, "", false, startSnap, epochMs = 1_000_000L + 15 * 60_000L)
        assertFalse(early2.first)
        assertEquals(70, state.xp)
        assertTrue(state.penaltyZoneActive)
        assertEquals(1, SystemEngine.getOrCreateDailyRecord(state, startSnap.date).fakeCheckCount)
    }

    @Test
    fun perfectDayDrawsZeroPenaltyAndGrants30XpAndItemRoll() {
        val state = SystemState(cycleStartDateIso = "2026-11-28")
        state.leaderboard = LeaderboardEngine.createSeason2State()
        val date = LocalDate.of(2026, 11, 29) // Sunday, day 2 (no English, no Side)
        val openSnap = TimeUtils.ClockSnapshot(LocalDateTime.of(2026, 11, 29, 7, 0, 0), 123456)
        SystemEngine.openDay(state, openSnap)
        SystemEngine.logMeal(state, MealType.SANG, 450, "Xôi", true, 7 * 60, "", openSnap)
        SystemEngine.logMeal(state, MealType.TRUA, 600, "Cơm sườn", true, 11 * 60 + 30, "", openSnap)
        SystemEngine.logMeal(state, MealType.TOI, 560, "Cơm cá", true, 18 * 60 + 15, "", openSnap)
        val studySnap = TimeUtils.ClockSnapshot(LocalDateTime.of(2026, 11, 29, 9, 0, 0), 123456)
        SystemEngine.startStudy(state, false, "Vẽ", "Khối", studySnap, 1_000_000L)
        SystemEngine.finishStudy(state, false, 0, 0, "", false, studySnap, 1_000_000L + 35 * 60_000L)
        SystemEngine.logWorkout(state, "Đi bộ", 15, "LIGHT", 0, "", false, studySnap)

        val eodSnap = TimeUtils.ClockSnapshot(LocalDateTime.of(2026, 11, 29, 21, 35, 0), 428161)
        val eod = SystemEngine.runEndOfDay(state, eodSnap, updateLeaderboard = false, forcedRowCol = 99 to 0)
        // Row 99 col 0,1 = "95" -> Thẻ miễn phạt!
        assertTrue(eod.isPerfectDay)
        assertEquals(0, eod.errorsCount)
        assertEquals(0, eod.drawnPenalties.size)
        assertEquals(1, state.discipline)
        assertEquals(95, eod.perfectRollDigits)
        assertEquals(1, state.getItemCount(ItemType.MIEN_PHAT))
    }

    @Test
    fun commandProcessorRespectsShowOnlyRequested() {
        val state = SystemState(cycleStartDateIso = "2026-11-28")
        state.leaderboard = LeaderboardEngine.createSeason2State()
        val snap = TimeUtils.ClockSnapshot(LocalDateTime.of(2026, 12, 3, 12, 0, 0), 123456)

        val inv = CommandProcessor.execute(state, "vật phẩm", snap)
        assertTrue(inv.contains("Thẻ hoãn ×2"))
        assertFalse(inv.contains("Bảng xếp hạng"))
        assertFalse(inv.contains("Thể lực"))

        val stats = CommandProcessor.execute(state, "chỉ số", snap)
        assertTrue(stats.contains("Thể lực"))
        assertFalse(stats.contains("Thẻ hoãn"))
    }
}

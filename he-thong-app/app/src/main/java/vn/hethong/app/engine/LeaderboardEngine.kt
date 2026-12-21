package vn.hethong.app.engine

import vn.hethong.app.data.BotEventState
import vn.hethong.app.data.BotState
import vn.hethong.app.data.LeaderboardState
import vn.hethong.app.data.RngTable
import vn.hethong.app.data.ScheduleCatalog
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

data class RankedRow(
    val rank: Int,
    val name: String,
    val isYou: Boolean,
    val botId: Int?,
    val xp: Int,
    val level: Int,
    val rankLetter: String,
    val todayPoints: Int,
    val isStudyingNow: Boolean?, // null for You
    val hasActiveEvent: Boolean = false
)

object LeaderboardEngine {

    const val DAILY_BOT_CAP = 250

    fun createSeason2State(season: Int = 2, startDateIso: String = "2026-11-28"): LeaderboardState {
        val bots = ScheduleCatalog.BOT_PROFILES.map {
            BotState(
                id = it.id,
                name = it.name,
                xp = it.startXp,
                hannahPhase = "Hăm hở",
                hannahFatigue = 0,
                todayDateIso = startDateIso
            )
        }.toMutableList()
        return LeaderboardState(
            season = season,
            seasonStartDateIso = startDateIso,
            lastComputedDateIso = "",
            lastComputedShift = 0,
            lastShiftSummaryLine = "Mùa giải $season — chưa có ca nào kết thúc.",
            bots = bots,
            historyLines = mutableListOf(
                "MÙA GIẢI $season | xuất phát $startDateIso | Ethan 600 · Noah 230 · Lucas 185 · Mia/Kevin/Sofia/Hannah/Daniel 0 · Bạn 0"
            )
        )
    }

    /**
     * Computes all finished shifts not yet recorded up to `nowSnap`,
     * strictly matching bangxephang.txt sections 1, 3, 4, 5, 6, 7.
     *
     * Returns the RngTable.Cursor after leaderboard calculation so a perfect-day
     * card roll can continue consuming the next 2 digits with zero extra clock calls!
     */
    fun computeUpToNow(
        lb: LeaderboardState,
        yourXp: Int,
        yourRankAfter: ((Int) -> Unit)? = null,
        nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn(),
        forcedRowCol: Pair<Int, Int>? = null
    ): RngTable.Cursor {
        val startDate = TimeUtils.parseIso(lb.seasonStartDateIso)
        val currentDate = nowSnap.date
        val completedShiftToday = TimeUtils.currentRunningShift(nowSnap.time) - 1 // 0..7

        val (startRow, startCol) = forcedRowCol ?: nowSnap.rollRowCol()
        val cursor = RngTable.Cursor(startRow, startCol)

        // Determine first uncomputed (date, shift)
        var iterDate: LocalDate
        var iterShift: Int
        if (lb.lastComputedDateIso.isEmpty() || lb.lastComputedShift <= 0) {
            iterDate = startDate
            iterShift = 1
        } else {
            val lastDate = TimeUtils.parseIso(lb.lastComputedDateIso)
            if (lb.lastComputedShift >= 8) {
                iterDate = lastDate.plusDays(1)
                iterShift = 1
            } else {
                iterDate = lastDate
                iterShift = lb.lastComputedShift + 1
            }
        }

        // Check if target is already caught up
        val hasWork = iterDate < currentDate || (iterDate == currentDate && iterShift <= completedShiftToday)
        if (!hasWork) {
            lb.lastCursorRow = cursor.currentRow
            lb.lastCursorCol = cursor.currentCol
            return cursor
        }

        val shiftLogs = mutableListOf<String>()
        var lastShiftRange = ""
        var lastShiftSummaryParts = listOf<String>()
        var finalComputedDate = if (lb.lastComputedDateIso.isNotEmpty()) lb.lastComputedDateIso else lb.seasonStartDateIso
        var finalComputedShift = lb.lastComputedShift

        while (iterDate < currentDate || (iterDate == currentDate && iterShift <= completedShiftToday)) {
            val dateIso = TimeUtils.formatIso(iterDate)

            // Reset daily bot totals at Shift 1 of a new VN day
            if (iterShift == 1) {
                lb.bots.forEach { b ->
                    b.todayDateIso = dateIso
                    b.todayPoints = 0
                }
                // Expire finished events & check new events for players 1..8
                for (bot in lb.bots.sortedBy { it.id }) {
                    val ev = bot.activeEvent
                    if (ev != null && dateIso > ev.endDateIso) {
                        bot.activeEvent = null
                    }
                    val digit = cursor.nextDigit()
                    val alreadyInEvent = bot.activeEvent != null
                    val hannahBlocked = bot.id == 7 && bot.hannahPhase != "Cân bằng"
                    if (!alreadyInEvent && !hannahBlocked && digit == 9) {
                        val pickDigit = cursor.nextDigit()
                        val evNum = when (pickDigit) {
                            in 0..3 -> 1
                            in 4..6 -> 2
                            else -> 3
                        }
                        val prof = ScheduleCatalog.botProfile(bot.id)
                        val days = prof.eventDays[evNum - 1]
                        val endIso = TimeUtils.formatIso(iterDate.plusDays((days - 1).toLong()))
                        val thirdFunc = if (bot.id == 2 && evNum == 3) "Nghỉ" else null
                        bot.activeEvent = BotEventState(
                            eventNumber = evNum,
                            eventName = prof.eventNames[evNum - 1],
                            startDateIso = dateIso,
                            endDateIso = endIso,
                            funcName = prof.eventFuncs[evNum - 1],
                            thirdDayFuncName = thirdFunc
                        )
                    }
                }
            } else {
                // Ensure today's date bucket stays aligned if starting mid-day
                lb.bots.forEach { b ->
                    if (b.todayDateIso != dateIso) {
                        b.todayDateIso = dateIso
                        b.todayPoints = 0
                    }
                }
            }

            val parts = mutableListOf<String>()
            val rangeLabel = TimeUtils.shiftHourRange(iterShift)

            for (bot in lb.bots.sortedBy { it.id }) {
                if (!ScheduleCatalog.isBotScheduled(bot.id, iterDate, iterShift)) continue

                // Always consume 1 digit for scheduled player, even if overridden by event or auto-function!
                val dice = cursor.nextDigit()
                val res = applyShiftForBot(bot, iterDate, iterShift, dice, yourXp)

                val shortName = bot.name.substringBefore(' ')
                val deltaStr = TimeUtils.formatSigned(res.actualDelta)
                val labelPart = buildString {
                    append(shortName).append(' ').append(deltaStr)
                    if (res.wasEvent) {
                        append(" ★ ").append(res.eventShortLabel)
                    } else if (res.funcName != "Ổn định") {
                        append(' ').append(res.funcName)
                    }
                }
                parts.add(labelPart)

                bot.lastShiftFunc = res.funcName
                bot.lastShiftDelta = res.actualDelta
                bot.lastShiftWasEvent = res.wasEvent
                bot.lastShiftEventName = res.eventFullName
                bot.lastShiftRange = rangeLabel
                bot.lastReasonSaved = buildReason(bot, iterDate, iterShift, res)
            }

            if (parts.isNotEmpty()) {
                lastShiftRange = rangeLabel
                lastShiftSummaryParts = parts
                shiftLogs.add("Ca $iterShift (${TimeUtils.formatShort(iterDate)}): ${parts.joinToString(" · ")}")
            }

            finalComputedDate = dateIso
            finalComputedShift = iterShift

            if (iterShift >= 8) {
                iterDate = iterDate.plusDays(1)
                iterShift = 1
            } else {
                iterShift += 1
            }
        }

        lb.lastComputedDateIso = finalComputedDate
        lb.lastComputedShift = finalComputedShift
        lb.lastRollPosition = "dòng ${String.format("%02d", startRow)} cột $startCol"
        lb.lastCursorRow = cursor.currentRow
        lb.lastCursorCol = cursor.currentCol

        if (lastShiftSummaryParts.isNotEmpty()) {
            lb.lastShiftSummaryLine = "Ca gần nhất ($lastShiftRange): ${lastShiftSummaryParts.joinToString(" · ")}"
        }

        // Persist concise memory line (max 10 lines per bangxephang.txt mục 7)
        val rows = buildRankedRows(lb, yourXp, nowSnap)
        val yourRow = rows.first { it.isYou }
        yourRankAfter?.invoke(yourRow.rank)

        val xpSummary = lb.bots.sortedBy { it.id }.joinToString(" · ") {
            "${it.name.substringBefore(' ')} ${TimeUtils.formatDotNumber(it.xp)}"
        }
        val line = "${TimeUtils.formatShort(nowSnap.date)} ${TimeUtils.formatTime(nowSnap.time)} | " +
            "đến ca $finalComputedShift ngày ${TimeUtils.formatShort(TimeUtils.parseIso(finalComputedDate))} | " +
            "số phận ${lb.lastRollPosition} | " +
            (shiftLogs.takeLast(2).joinToString(" | ")) +
            " | XP: $xpSummary | Bạn ${TimeUtils.formatDotNumber(yourXp)}, hạng ${yourRow.rank}/9"
        lb.historyLines.add(line)
        while (lb.historyLines.size > 10) lb.historyLines.removeAt(0)

        return cursor
    }

    private data class ShiftResult(
        val funcName: String,
        val rawBeforeCap: Int,
        val actualDelta: Int,
        val wasEvent: Boolean,
        val eventFullName: String,
        val eventShortLabel: String
    )

    private fun applyShiftForBot(
        bot: BotState,
        vnDate: LocalDate,
        shift: Int,
        dice: Int,
        yourXp: Int
    ): ShiftResult {
        val dateIso = TimeUtils.formatIso(vnDate)
        val b = if (bot.id == 4) ScheduleCatalog.kevinBaseB(vnDate) else ScheduleCatalog.botProfile(bot.id).baseB
        val x = bot.xp
        val h = bot.lastH
        val n = bot.consecutiveNonPos

        val evFunc = bot.activeEvent?.funcForDate(dateIso)
        var usedEvent = false
        var eventFullName = ""
        var eventShortLabel = ""
        var usedSpecialMode: String? = null
        var usedAutoFunc = false

        // Selection priority (bangxephang.txt mục 5)
        val funcName: String = when {
            evFunc != null -> {
                usedEvent = true
                eventFullName = bot.activeEvent!!.eventName
                eventShortLabel = shortEventName(eventFullName)
                evFunc
            }
            bot.pendingAutoAfterEvent != null -> {
                usedAutoFunc = true
                val f = bot.pendingAutoAfterEvent!!
                bot.pendingAutoAfterEvent = null
                f
            }
            bot.autoFunc != null -> {
                usedAutoFunc = true
                val f = bot.autoFunc!!
                bot.autoFunc = null
                f
            }
            bot.specialMode != null && bot.specialRemaining > 0 -> {
                usedSpecialMode = bot.specialMode
                rollSpecialTable(bot.id, bot.specialMode!!, dice)
            }
            else -> {
                rollNormalTable(bot, vnDate, shift, dice)
            }
        }

        // Evaluate raw value & round to nearest 5 away from zero (mục 3)
        val rawDouble: Double = when (funcName) {
            "Ổn định" -> b.toDouble()
            "Hăng say" -> 1.5 * b
            "Bùng nổ" -> 2.0 * b
            "Theo đà" -> {
                if (h <= 0) 0.5 * b
                else minOf(h + 5.0, 2.0 * b)
            }
            "Lãi kép" -> maxOf(x / 100.0, 0.5 * b)
            "Uể oải" -> 0.5 * b
            "Nghỉ" -> 0.0
            "Mất động lực" -> -0.5 * b
            "Sụp đổ" -> -b.toDouble()
            "Cày bù" -> minOf(b + 10.0 * n, 3.0 * b)
            "Đuổi theo" -> {
                if (yourXp > x) minOf(b + (yourXp - x) / 10.0, 2.5 * b)
                else b.toDouble()
            }
            else -> b.toDouble()
        }
        val roundedRaw = TimeUtils.roundToNearest5AwayFromZero(rawDouble)

        // Apply daily +250 cap & XP >= 0 floor
        val cappedDelta = if (roundedRaw > 0) {
            val remainingCap = (DAILY_BOT_CAP - bot.todayPoints).coerceAtLeast(0)
            minOf(roundedRaw, remainingCap)
        } else {
            roundedRaw
        }
        val newXp = (bot.xp + cappedDelta).coerceAtLeast(0)
        val actualDelta = newXp - bot.xp

        // State updates
        bot.xp = newXp
        bot.todayPoints += actualDelta
        bot.lastH = actualDelta

        // n counts non-positive shifts BEFORE daily cap, for ALL active shifts including events (mục 3 & 5)
        if (roundedRaw <= 0) {
            bot.consecutiveNonPos += 1
        } else {
            bot.consecutiveNonPos = 0
        }

        // Decrement special mode remaining if used
        if (usedSpecialMode != null) {
            bot.specialRemaining = (bot.specialRemaining - 1).coerceAtLeast(0)
            if (bot.specialRemaining == 0) {
                if (bot.id == 7 && usedSpecialMode == "Kiệt sức") {
                    bot.hannahPhase = "Cân bằng"
                }
                bot.specialMode = null
            }
        }

        // Traits (mục 5 & 6)
        when (bot.id) {
            1 -> { // Ethan: Cỗ máy — non-positive non-event shift -> next shift auto Ổn định
                if (!usedEvent && roundedRaw <= 0) {
                    bot.autoFunc = "Ổn định"
                }
            }
            2 -> { // Mia: Cầu toàn — non-positive non-event (not already Tự ép) -> next shift Tự ép
                if (!usedEvent && usedSpecialMode != "Tự ép" && roundedRaw <= 0) {
                    bot.specialMode = "Tự ép"
                    bot.specialRemaining = 1
                }
            }
            3 -> { // Lucas: Cú đêm — ANY Bùng nổ (including event!) -> next non-event shift auto Uể oải
                if (funcName == "Bùng nổ") {
                    if (usedEvent) bot.pendingAutoAfterEvent = "Uể oải"
                    else bot.autoFunc = "Uể oải"
                }
            }
            5 -> { // Sofia: Cảm hứng — ANY Bùng nổ (unless already in Cảm hứng) -> 3 shifts Cảm hứng
                if (funcName == "Bùng nổ" && usedSpecialMode != "Cảm hứng") {
                    bot.specialMode = "Cảm hứng"
                    bot.specialRemaining = 3
                }
            }
            7 -> { // Hannah: Độ mỏi — only in Hăm hở
                if (!usedEvent && bot.hannahPhase == "Hăm hở" && usedSpecialMode == null) {
                    if (funcName == "Hăng say" || funcName == "Bùng nổ" || funcName == "Theo đà") {
                        bot.hannahFatigue += 1
                        if (bot.hannahFatigue >= 15) {
                            bot.hannahPhase = "Kiệt sức"
                            bot.specialMode = "Kiệt sức"
                            bot.specialRemaining = 16
                        }
                    }
                }
            }
        }

        return ShiftResult(
            funcName = funcName,
            rawBeforeCap = roundedRaw,
            actualDelta = actualDelta,
            wasEvent = usedEvent,
            eventFullName = eventFullName,
            eventShortLabel = eventShortLabel
        )
    }

    private fun rollSpecialTable(botId: Int, mode: String, dice: Int): String = when {
        botId == 2 && mode == "Tự ép" -> if (dice in 0..6) "Bùng nổ" else "Mất động lực"
        botId == 5 && mode == "Cảm hứng" -> when (dice) {
            in 0..4 -> "Hăng say"
            in 5..7 -> "Bùng nổ"
            else -> "Theo đà"
        }
        botId == 7 && mode == "Kiệt sức" -> when (dice) {
            in 0..3 -> "Nghỉ"
            in 4..6 -> "Mất động lực"
            else -> "Uể oải"
        }
        else -> "Ổn định"
    }

    private fun rollNormalTable(bot: BotState, vnDate: LocalDate, shift: Int, dice: Int): String {
        val dow = vnDate.dayOfWeek
        return when (bot.id) {
            1 -> when (dice) { // Ethan
                0 -> "Mất động lực"
                in 1..5 -> "Ổn định"
                in 6..7 -> "Hăng say"
                8 -> "Theo đà"
                else -> "Lãi kép"
            }
            2 -> if (dow == DayOfWeek.SUNDAY) { // Mia CN
                when (dice) {
                    in 0..1 -> "Nghỉ"
                    in 2..5 -> "Uể oải"
                    in 6..8 -> "Ổn định"
                    else -> "Hăng say"
                }
            } else { // Mia T2-T7
                when (dice) {
                    0 -> "Sụp đổ"
                    in 1..2 -> "Ổn định"
                    in 3..6 -> "Hăng say"
                    in 7..8 -> "Bùng nổ"
                    else -> "Theo đà"
                }
            }
            3 -> { // Lucas
                val isWeekendNight = (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) && shift in 1..3
                if (isWeekendNight) {
                    when (dice) {
                        in 0..1 -> "Nghỉ"
                        in 2..3 -> "Uể oải"
                        in 4..8 -> "Bùng nổ"
                        else -> "Hăng say"
                    }
                } else {
                    when (dice) {
                        0 -> "Nghỉ"
                        1 -> "Mất động lực"
                        in 2..3 -> "Ổn định"
                        in 4..5 -> "Hăng say"
                        in 6..8 -> "Bùng nổ"
                        else -> "Theo đà"
                    }
                }
            }
            4 -> when (dice) { // Kevin
                0 -> "Mất động lực"
                1 -> "Uể oải"
                in 2..4 -> "Ổn định"
                5 -> "Hăng say"
                in 6..8 -> "Đuổi theo"
                else -> "Theo đà"
            }
            5 -> when (dice) { // Sofia
                0 -> "Nghỉ"
                1 -> "Uể oải"
                2 -> "Mất động lực"
                in 3..5 -> "Ổn định"
                6 -> "Hăng say"
                in 7..8 -> "Bùng nổ"
                else -> "Hăng say"
            }
            6 -> { // Noah
                val isWeekend = dow == DayOfWeek.SUNDAY || dow == DayOfWeek.MONDAY
                if (isWeekend) {
                    when (dice) {
                        0 -> "Ổn định"
                        in 1..5 -> "Hăng say"
                        in 6..8 -> "Bùng nổ"
                        else -> "Theo đà"
                    }
                } else {
                    when (dice) {
                        0 -> "Uể oải"
                        in 1..7 -> "Ổn định"
                        else -> "Theo đà"
                    }
                }
            }
            7 -> if (bot.hannahPhase == "Hăm hở") { // Hannah
                when (dice) {
                    0 -> "Ổn định"
                    in 1..3 -> "Hăng say"
                    in 4..6 -> "Bùng nổ"
                    in 7..8 -> "Theo đà"
                    else -> "Hăng say"
                }
            } else { // Cân bằng
                when (dice) {
                    0 -> "Nghỉ"
                    1 -> "Uể oải"
                    in 2..5 -> "Ổn định"
                    in 6..7 -> "Hăng say"
                    else -> "Theo đà"
                }
            }
            8 -> if (dow == DayOfWeek.SUNDAY) { // Daniel CN
                when (dice) {
                    in 0..3 -> "Nghỉ"
                    in 4..6 -> "Uể oải"
                    else -> "Cày bù"
                }
            } else { // Daniel T2-T7
                when (dice) {
                    0 -> "Nghỉ"
                    1 -> "Uể oải"
                    in 2..4 -> "Ổn định"
                    in 5..6 -> "Cày bù"
                    in 7..8 -> "Hăng say"
                    else -> "Ổn định"
                }
            }
            else -> "Ổn định"
        }
    }

    private fun shortEventName(full: String): String = when {
        full.contains("trà sữa") -> "Tăng ca"
        full.contains("đồ án") -> "Đồ án"
        full.contains("Cúm") -> "Cúm"
        full.contains("thực tập") -> "Thực tập"
        full.contains("Sốt") -> "Sốt"
        full.contains("bệnh viện") -> "Ca trực"
        full.contains("kiểm tra") && full.contains("Tuần") -> "Kiểm tra"
        full.contains("Hackathon") -> "Hackathon"
        full.contains("Laptop") -> "Hỏng máy"
        full.contains("Cãi nhau") -> "Cãi thầy"
        full.contains("chơi game") -> "Thức game"
        full.contains("10 điểm") -> "Điểm 10"
        full.contains("triển lãm") -> "Triển lãm"
        full.contains("bức tranh") -> "Bán tranh"
        full.contains("Bí ý tưởng") -> "Bí ý"
        full.contains("cuối quý") -> "Tăng ca"
        full.contains("nghỉ phép") -> "Nghỉ phép"
        full.contains("Kiệt sức") -> "Kiệt sức"
        full.contains("Giải bơi") -> "Giải bơi"
        full.contains("Bài luận") -> "Khen bài"
        full.contains("Nhớ nhà") -> "Nhớ nhà"
        full.contains("Bão") -> "Bão mất điện"
        full.contains("đám cưới") -> "Đám cưới"
        full.contains("ý tưởng kinh doanh") -> "Thắng thi"
        else -> full.take(12)
    }

    private fun buildReason(bot: BotState, vnDate: LocalDate, shift: Int, res: ShiftResult): String {
        val prof = ScheduleCatalog.botProfile(bot.id)
        val midHour = (shift - 1) * 3 + 1
        val localDt = LocalDateTime.of(vnDate.year, vnDate.month, vnDate.dayOfMonth, midHour, 0)
        val cityTime = TimeUtils.localCityTime(localDt, prof.offsetHoursFromVn)
        return if (res.wasEvent) {
            "Lúc $cityTime ở ${prof.city}, ${prof.name.substringBefore(' ')} đang dính biến cố \"${res.eventFullName}\" nên ca ${TimeUtils.shiftHourRange(shift)} rơi vào ${res.funcName} (${TimeUtils.formatSigned(res.actualDelta)} XP)."
        } else {
            when (res.funcName) {
                "Bùng nổ" -> "Khoảng $cityTime ở ${prof.city}, ${prof.name.substringBefore(' ')} vào guồng rất cháy (${res.funcName} ${TimeUtils.formatSigned(res.actualDelta)} XP)."
                "Hăng say" -> "Lúc $cityTime ở ${prof.city}, tiến độ trôi chảy hơn thường ngày (${res.funcName} ${TimeUtils.formatSigned(res.actualDelta)} XP)."
                "Theo đà" -> "Tiếp nối đà ca trước lúc $cityTime ở ${prof.city} (${res.funcName} ${TimeUtils.formatSigned(res.actualDelta)} XP)."
                "Lãi kép" -> "Nền tảng kỷ luật tích lũy của Ethan phát huy tác dụng lúc $cityTime (${res.funcName} ${TimeUtils.formatSigned(res.actualDelta)} XP)."
                "Đuổi theo" -> "Thấy hạng của Bạn cạnh tranh trực tiếp, Kevin tăng tốc bám sát lúc $cityTime ở San Jose (${res.funcName} ${TimeUtils.formatSigned(res.actualDelta)} XP)."
                "Cày bù" -> "Sau các ca chững lại, Daniel tập trung gỡ điểm lúc $cityTime ở Manila (${res.funcName} ${TimeUtils.formatSigned(res.actualDelta)} XP)."
                "Uể oải" -> "Tầm $cityTime tại ${prof.city}, ${prof.name.substringBefore(' ')} hơi đuối sức nên chỉ nhích nhẹ (${TimeUtils.formatSigned(res.actualDelta)} XP)."
                "Nghỉ" -> "Ở ${prof.city} lúc $cityTime, ${prof.name.substringBefore(' ')} tạm nghỉ cả ca này (+0 XP)."
                "Mất động lực" -> "Khoảng $cityTime ở ${prof.city}, ${prof.name.substringBefore(' ')} xao nhãng bỏ dở ca nên bị hệ thống riêng trừ điểm (${TimeUtils.formatSigned(res.actualDelta)} XP)."
                "Sụp đổ" -> "Áp lực nặng nề lúc $cityTime ở ${prof.city} khiến ${prof.name.substringBefore(' ')} bỏ hoàn toàn ca (${TimeUtils.formatSigned(res.actualDelta)} XP)."
                else -> "Ca bình thường, giữ nhịp đều lúc $cityTime ở ${prof.city} (${TimeUtils.formatSigned(res.actualDelta)} XP)."
            }
        }
    }

    fun buildRankedRows(
        lb: LeaderboardState,
        yourXp: Int,
        nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn(),
        yourTodayXp: Int = 0
    ): List<RankedRow> {
        val currentShift = TimeUtils.currentRunningShift(nowSnap.time)
        val todayIso = TimeUtils.formatIso(nowSnap.date)

        data class RawEntry(
            val name: String,
            val isYou: Boolean,
            val botId: Int?,
            val xp: Int,
            val todayPoints: Int,
            val isStudyingNow: Boolean?,
            val hasEvent: Boolean
        )

        val entries = mutableListOf<RawEntry>()
        lb.bots.sortedBy { it.id }.forEach { b ->
            val todayPts = if (b.todayDateIso == todayIso) b.todayPoints else 0
            entries.add(
                RawEntry(
                    name = b.name,
                    isYou = false,
                    botId = b.id,
                    xp = b.xp,
                    todayPoints = todayPts,
                    isStudyingNow = ScheduleCatalog.isBotScheduled(b.id, nowSnap.date, currentShift),
                    hasEvent = b.activeEvent?.funcForDate(todayIso) != null
                )
            )
        }
        entries.add(RawEntry("Bạn", true, null, yourXp, yourTodayXp, null, false))

        val sorted = entries.sortedWith(compareByDescending<RawEntry> { it.xp }.thenByDescending { it.isYou })
        val result = mutableListOf<RankedRow>()
        var lastXp: Int? = null
        var lastRank = 0
        sorted.forEachIndexed { idx, e ->
            val rank = if (lastXp != null && e.xp == lastXp) lastRank else idx + 1
            lastXp = e.xp
            lastRank = rank
            val lvl = SystemEngine.levelFromXp(e.xp)
            val rLetter = SystemEngine.rankLetterFromLevel(lvl)
            result.add(
                RankedRow(
                    rank = rank,
                    name = e.name,
                    isYou = e.isYou,
                    botId = e.botId,
                    xp = e.xp,
                    level = lvl,
                    rankLetter = rLetter,
                    todayPoints = e.todayPoints,
                    isStudyingNow = e.isStudyingNow,
                    hasActiveEvent = e.hasEvent
                )
            )
        }
        return result
    }

    fun explainBot(lb: LeaderboardState, nameOrQuery: String, nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn()): String {
        val q = nameOrQuery.lowercase()
        val prof = ScheduleCatalog.BOT_PROFILES.firstOrNull {
            q.contains(it.name.substringBefore(' ').lowercase()) || q.contains(it.name.lowercase())
        } ?: return "[HỆ THỐNG] Không tìm thấy người chơi ảo phù hợp. Thử tên: Ethan, Mia, Lucas, Kevin, Sofia, Noah, Hannah, Daniel."
        val bot = lb.bots.first { it.id == prof.id }
        val cityTime = TimeUtils.localCityTime(nowSnap.dateTime, prof.offsetHoursFromVn)
        val todayIso = TimeUtils.formatIso(nowSnap.date)
        val activeEv = bot.activeEvent?.takeIf { it.funcForDate(todayIso) != null }
        val sb = StringBuilder()
        sb.append("[HỆ THỐNG] ${prof.name} (${prof.city}, hiện $cityTime):\n")
        if (bot.lastReasonSaved.isNotEmpty()) {
            sb.append(bot.lastReasonSaved)
        } else {
            sb.append("Chưa có ca gần nhất được tính. ${prof.bio}")
        }
        if (activeEv != null) {
            sb.append("\n★ Biến cố đang chạy: ${activeEv.eventName} (${activeEv.funcName}) đến hết ${TimeUtils.formatShort(TimeUtils.parseIso(activeEv.endDateIso))}.")
        }
        if (bot.id == 7) {
            sb.append("\nTrạng thái: ${bot.hannahPhase}" + if (bot.hannahPhase == "Hăm hở") " (mỏi ${bot.hannahFatigue}/15)." else if (bot.hannahPhase == "Kiệt sức") " (còn ${bot.specialRemaining} ca)." else ".")
        }
        return sb.toString()
    }
}

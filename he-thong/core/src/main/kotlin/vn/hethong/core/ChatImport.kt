package vn.hethong.core

import java.time.LocalDate
import java.time.LocalTime

/**
 * Đọc nhật ký đã ghi trong dự án chat để chơi tiếp trong app: dòng TỔNG KẾT mới nhất, dòng "Diễn biến"
 * mới nhất của bảng xếp hạng, các dòng cân và dòng RESET (mẫu ở luatvalich.txt mục 13, bangxephang.txt mục 7).
 */
data class ChatImport(
    /** Ngày của dòng TỔNG KẾT mới nhất. */
    val closedOn: LocalDate? = null,
    val dayNumber: Int = 0,
    val xp: Int? = null,
    val stats: Stats = Stats(),
    val rightStreak: Int = 0,
    val perfectStreak: Int = 0,
    val faultStreak: Int = 0,
    val items: Map<Item, Int> = emptyMap(),
    /** Thẻ phạt và nợ: số thẻ → số lần nhân. */
    val penalties: List<Triple<Int, Int, Boolean>> = emptyList(),
    val race: RaceState? = null,
    val weights: List<Weight> = emptyList(),
    val kcal: Int? = null,
) {
    val any: Boolean get() = xp != null || race != null || weights.isNotEmpty()

    /** Những gì đã nhận ra, để người chơi soát lại. */
    val found: List<String>
        get() = buildList {
            if (xp != null) {
                add("Tổng kết ngày ${closedOn?.dayMonth()}: Ngày $dayNumber/${Rules.CYCLE_DAYS}, ${xp.grouped()} XP, cấp ${levelForXp(xp)}")
                add("Thể lực ${stats.strength} · Trí tuệ ${stats.wisdom} · Kỷ luật ${stats.discipline}")
                add("Chuỗi đúng $rightStreak · hoàn hảo $perfectStreak · lỗi $faultStreak")
                add("Vật phẩm: " + items.entries.joinToString(", ") { "${it.key.label} ×${it.value}" }.ifEmpty { "không" })
                if (penalties.isNotEmpty()) add("Phạt đang chờ: " + penalties.joinToString(", ") { "thẻ ${it.first}${if (it.second > 1) " ×${it.second}" else ""}" })
            }
            race?.let { r -> add("Bảng xếp hạng đến ca ${r.lastShift} ngày ${LocalDate.parse(r.lastDate).dayMonth()}: " + r.racers.maxBy { it.xp }.let { "${rival(it.id).firstName} dẫn đầu ${it.xp.grouped()} XP" }) }
            if (weights.isNotEmpty()) add("${weights.size} lần cân, gần nhất ${LocalDate.parse(weights.last().date).dayMonth()}")
        }

    /** Lượt đã đủ 21 ngày: chỉ còn cách mở lượt mới. */
    val cycleDone: Boolean get() = dayNumber >= Rules.CYCLE_DAYS

    /** Đang dở giữa lượt: hôm nay (hoặc ngày mai, nếu hôm nay đã tổng kết) là ngày tiếp theo. */
    val canContinue: Boolean get() = xp != null && dayNumber in 1 until Rules.CYCLE_DAYS

    /** Số thứ tự của lượt đang đọc: tài liệu gốc ghi lượt 2 bắt đầu 28/11/2026. */
    private val cycleNumber: Int
        get() = if (closedOn != null && closedOn.minusDays(dayNumber - 1L) >= SECOND_CYCLE) 2 else 1

    /**
     * Dựng trạng thái để chơi tiếp. [start] là ngày bắt đầu lượt mới; null nghĩa là nối tiếp đúng lượt đang dở.
     */
    fun toState(today: LocalDate, start: LocalDate?, name: String): GameState {
        val closed = closedOn ?: today.minusDays(1)
        val resume = start == null && canContinue
        // Nối tiếp giữa lượt: các ngày từ sau lần tổng kết gần nhất đến hôm qua coi như tạm dừng, không tính lỗi.
        val lastDone = if (closed >= today) today else today.minusDays(1)
        val cycleStart = if (resume) lastDone.minusDays(dayNumber - 1L) else start ?: maxOf(closed.plusDays(1), today)
        val passed = if (!resume) emptyMap() else generateSequence(cycleStart) { it.plusDays(1) }.takeWhile { it <= lastDone }
            .associate { it.toString() to DayRecord(date = it.toString(), paused = true) }
        val fresh = GameState.fresh(cycleStart)
        val level = levelForXp(xp ?: 0)
        var id = 1
        val due = maxOf(cycleStart, today, closed.plusDays(1))
        return fresh.copy(
            playerName = name,
            cycle = Cycle(if (xp == null) 1 else if (resume) cycleNumber else cycleNumber + 1, cycleStart.toString()),
            days = passed,
            xp = xp ?: 0, topLevel = level, stats = stats, rightStreak = rightStreak, perfectStreak = perfectStreak, faultStreak = faultStreak,
            items = if (xp != null) (if (cycleDone && (items[Item.HOAN] ?: 0) < 2) items + (Item.HOAN to 2) else items) else fresh.items,
            titles = if (cycleDone) listOf(TITLE_AWAKENED) else emptyList(),
            penalties = penalties.map { (card, times, debt) -> Penalty(id++, card, times, closed.toString(), due.toString(), debt = debt) },
            nextPenaltyId = penalties.size + 1,
            race = race ?: fresh.race, weights = weights,
            kcalPlan = KcalPlan(
                current = kcal?.let { total -> listOf(KcalLevel.WEEK1, KcalLevel.WEEK2, KcalLevel.WEEK3).lastOrNull { it.total <= total }?.let { base -> base.plusSnacks(total - base.total) } },
                // Còn trong cùng tuần của lượt thì giữ nguyên mức đang ăn; sang tuần mới thì tính lại lúc mở ngày.
                cycle = if (resume) cycleNumber else 0, week = if (resume) (dayNumber - 1) / 7 + 1 else 0,
            ),
        )
    }

    companion object {
        private val SECOND_CYCLE: LocalDate = LocalDate.of(2026, 11, 28)

        fun parse(text: String, today: LocalDate): ChatImport {
            val lines = text.lines().map { it.replace("**", "").trim().removePrefix("-").trim().removePrefix("[stated]").trim() }.filter { it.isNotEmpty() }
            var out = ChatImport()
            lines.forEach { line ->
                val head = Regex("^(\\d{1,2})/(\\d{1,2})\\s+(\\d{1,2}):(\\d{2})\\s*\\|\\s*(.*)$").find(line) ?: return@forEach
                val (d, m, _, _, body) = head.destructured
                val date = nearest(d.toInt(), m.toInt(), today) ?: return@forEach
                out = when {
                    body.startsWith("TỔNG KẾT") -> summary(out, body, date)
                    body.startsWith("RESET") -> ChatImport(weights = out.weights, race = out.race, kcal = number(Regex("calo\\s+([\\d.]+)"), body) ?: out.kcal)
                    Regex("^cân\\s*\\|").containsMatchIn(body) -> Regex("(\\d+(?:[.,]\\d+)?)\\s*kg").find(body)
                        ?.let { w -> out.copy(weights = out.weights.filter { it.date != date.toString() } + Weight(date.toString(), w.groupValues[1].replace(',', '.').toDouble())) } ?: out
                    body.startsWith("tính ") -> race(body, today)?.let { out.copy(race = it) } ?: out
                    else -> out
                }
            }
            return out.copy(weights = out.weights.sortedBy { it.date })
        }

        /** Ngày/tháng không ghi năm: lấy năm gần hôm nay nhất. */
        private fun nearest(day: Int, month: Int, today: LocalDate): LocalDate? =
            (today.year - 1..today.year + 1).mapNotNull { y -> runCatching { LocalDate.of(y, month, day) }.getOrNull() }
                .minByOrNull { kotlin.math.abs(daysBetween(it, today)) }

        private fun number(pattern: Regex, text: String): Int? =
            pattern.find(text)?.groupValues?.get(1)?.replace(".", "")?.replace("−", "-")?.trim()?.toIntOrNull()

        private fun summary(old: ChatImport, body: String, date: LocalDate): ChatImport {
            val after = { label: String -> body.split('|').map { it.trim() }.firstOrNull { it.startsWith(label) }?.removePrefix(label)?.trim().orEmpty() }
            fun cards(text: String, debt: Boolean) = Regex("thẻ\\s+(\\d+)(?:\\s*[×x]\\s*(\\d+))?").findAll(text)
                .mapNotNull { m -> m.groupValues[1].toInt().takeIf { it in 1..10 }?.let { Triple(it, m.groupValues[2].toIntOrNull() ?: if (debt) 2 else 1, debt) } }.toList()
            val items = after("vật phẩm:").lowercase()
            return old.copy(
                closedOn = date,
                dayNumber = number(Regex("ngày\\s+(\\d+)"), body) ?: 1,
                xp = number(Regex("→\\s*([\\d.]+)"), body) ?: old.xp ?: 0,
                stats = Stats(number(Regex("TL\\s+(\\d+)"), body) ?: 0, number(Regex("TT\\s+(\\d+)"), body) ?: 0, number(Regex("KL\\s+(\\d+)"), body) ?: 0),
                rightStreak = number(Regex("chuỗi đúng\\s+(\\d+)"), body) ?: 0,
                perfectStreak = number(Regex("hoàn hảo\\s+(\\d+)"), body) ?: 0,
                faultStreak = number(Regex("lỗi liên tiếp\\s+(\\d+)"), body) ?: 0,
                items = Item.entries.mapNotNull { item ->
                    Regex(Regex.escape(item.label.lowercase()) + "\\s*[×x]?\\s*(\\d+)").find(items)?.let { item to it.groupValues[1].toInt() }
                }.filter { it.second > 0 }.toMap(),
                penalties = cards(after("phạt:"), false) + cards(after("nợ:"), true),
                kcal = number(Regex("calo\\s*~?[\\d.]+/([\\d.]+)"), body) ?: old.kcal,
            )
        }

        /** Dòng ghi nhớ của bảng xếp hạng: đọc điểm và trạng thái mang sang của 8 người. */
        private fun race(body: String, today: LocalDate): RaceState? {
            val parts = body.split('|').map { it.trim() }
            val computed = Regex("ca\\s+(?:\\d+\\s*[–-]\\s*)?(\\d+)\\s+ngày\\s+(\\d{1,2})/(\\d{1,2})").findAll(parts.first()).lastOrNull() ?: return null
            val (shift, d, m) = computed.destructured
            val last = nearest(d.toInt(), m.toInt(), today) ?: return null
            fun section(name: String) = parts.firstOrNull { it.startsWith(name) }?.removePrefix(name)?.trim().orEmpty()
            fun byName(text: String, name: String): Int? = Regex("$name\\s+([+−-]?[\\d.]+)").find(text)?.groupValues?.get(1)
                ?.replace(".", "")?.replace("−", "-")?.replace("+", "")?.toIntOrNull()
            val xp = section("XP:")
            val state = section("trạng thái:")
            val points = parts.firstOrNull { it.startsWith("hôm nay") }.orEmpty().substringAfter(':')
            val events = section("biến cố:")
            if (RIVALS.any { byName(xp, it.firstName) == null }) return null
            val h = state.substringAfter("h ", "").substringBefore(" · Daniel n")
            val racers = RIVALS.map { r ->
                val name = r.firstName
                val event = Regex("$name\\s+([^·(]+)\\(([^)]+)\\)\\s*đến hết\\s+(\\d{1,2})/(\\d{1,2})").find(events)?.let { e ->
                    val index = r.events.indexOfFirst { it.short.equals(e.groupValues[1].trim(), ignoreCase = true) || it.name.startsWith(e.groupValues[1].trim(), ignoreCase = true) }
                    val end = nearest(e.groupValues[3].toInt(), e.groupValues[4].toInt(), today)
                    if (index < 0 || end == null) null else ActiveEvent(index, end.minusDays(r.events[index].days.size - 1L).toString())
                }
                Racer(
                    id = r.id, xp = byName(xp, name) ?: 0, h = byName(h, name) ?: 0,
                    n = if (r.id == Rival.DANIEL) number(Regex("Daniel n\\s+(\\d+)"), state) ?: 0 else 0,
                    auto = when (r.id) {
                        Rival.ETHAN -> "Ethan tự động" in state
                        Rival.LUCAS -> "Lucas tự động" in state
                        else -> false
                    },
                    special = when (r.id) {
                        Rival.MIA -> if ("Mia Tự ép" in state) 1 else 0
                        Rival.SOFIA -> number(Regex("Sofia Cảm hứng(?:\\s+còn)?\\s+(\\d+)"), state) ?: 0
                        Rival.HANNAH -> number(Regex("Hannah Kiệt sức(?:\\s+còn)?\\s+(\\d+)"), state) ?: 0
                        else -> 0
                    },
                    phase = when {
                        r.id != Rival.HANNAH || "Hannah Hăm hở" in state -> HannahPhase.HAM_HO
                        "Hannah Kiệt sức" in state -> HannahPhase.KIET_SUC
                        "Hannah Cân bằng" in state -> HannahPhase.CAN_BANG
                        else -> HannahPhase.HAM_HO
                    },
                    fatigue = if (r.id == Rival.HANNAH) number(Regex("Hăm hở\\s+mỏi\\s+(\\d+)"), state) ?: 0 else 0,
                    event = event, today = byName(points, name) ?: 0,
                )
            }
            // Mùa giải 2 bắt đầu 28/11/2026 (bangxephang.txt, mục 8): quyết định sức của Kevin theo tuần.
            val seasonStart = LocalDate.of(2026, 11, 28).takeIf { it <= last } ?: last
            return RaceState(season = 2, seasonStart = seasonStart.toString(), lastDate = last.toString(), lastShift = shift.toInt(), racers = racers)
        }
    }
}

/** "7:30", "7h30", "7h" → phút trong ngày. */
fun parseClock(text: String): Int? {
    val m = Regex("^\\s*(\\d{1,2})\\s*(?:[:hg.]\\s*(\\d{1,2})?)?\\s*$").find(text.lowercase()) ?: return null
    val hour = m.groupValues[1].toInt()
    val minute = m.groupValues[2].toIntOrNull() ?: 0
    return runCatching { LocalTime.of(hour, minute) }.getOrNull()?.let { it.hour * 60 + it.minute }
}

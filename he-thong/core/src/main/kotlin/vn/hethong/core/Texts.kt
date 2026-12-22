package vn.hethong.core

import java.time.LocalDate

// Các bảng chữ đúng mẫu mục 15. Dùng cho ô Lệnh, nút sao chép và xuất nhật ký.

fun GameState.xpBlock(): String = "XP: ${xp.grouped()}\nCấp độ: $level\nCấp bậc: ${rank.letter}"

fun GameState.statsBlock(): String =
    "Chỉ số:\n+ Thể lực: ${stats.strength}\n+ Trí tuệ: ${stats.wisdom} (chuỗi đúng: $rightStreak)\n+ Kỷ luật: ${stats.discipline}"

fun GameState.itemsBlock(): String = buildList {
    add("Vật phẩm:")
    addAll(itemLines(items, rewardsWaiting))
}.joinToString("\n")

private fun itemLines(items: Map<Item, Int>, rewards: Int): List<String> = buildList {
    Item.entries.filter { (items[it] ?: 0) > 0 }.forEach { add("+ ${it.label} ×${items[it]}") }
    if (isEmpty()) add("+ Chưa có thẻ nào")
    if (rewards > 0) add("+ Chờ chọn thưởng lên cấp${if (rewards > 1) " ×$rewards" else ""}: ${Item.REWARDS.joinToString(" / ") { it.label }}")
}

/** "☐ Phạt — Thẻ 7: cắt mạng xã hội 1 giờ (hạn 23:59)" */
fun GameState.penaltyLines(today: LocalDate): List<String> = waitingPenalties.sortedWith(compareBy({ it.due }, { it.card })).map {
    "☐ ${if (it.debt) "Nợ phạt" else "Phạt"} — ${it.text} (hạn ${it.dueText(today)})"
}

fun GameState.missionsBlock(date: LocalDate): String = buildList {
    addAll(missions(date).map { it.line })
    addAll(penaltyLines(date))
    zone?.let { add("☐ Vùng trừng phạt — ${if (it.makeupDone) "đã học bù" else "còn 30 phút học bù"}, chưa đóng thì không giải trí") }
    val warnings = resetWarnings()
    if (warnings.isNotEmpty()) add("⚠ Cảnh báo reset: ${warnings.joinToString("; ")}")
}.joinToString("\n")

fun GameState.boardBlock(now: Moment): String = buildList {
    add("Bảng xếp hạng:")
    add("")
    add("| # | Người chơi | XP | Cấp | Hôm nay |")
    add("|---|---|---|---|---|")
    val rec = recordOrPreview(now.date)
    race.rows(now, xp, rec.xpGained - rec.xpLost, playerName).forEach { row ->
        val cells = listOf("${row.place}", row.name, row.xp.grouped(), "${row.level} · ${row.rank.letter}", row.todayText)
        add("| " + cells.withIndex().joinToString(" | ") { (i, c) -> if (row.rival == null && i > 0) "**$c**" else c } + " |")
    }
    race.latestShiftText()?.let {
        add("")
        add(it)
    }
}.joinToString("\n")

/** Bảng đầy đủ khi mở hệ thống đầu ngày. */
fun GameState.openingText(now: Moment): String = listOf(
    "[HỆ THỐNG]\nNgày ${dayNumber(now.date)} - ${clockText(now.minute)} - ${now.date.weekdayText()} - ${now.date.dayMonth()}",
    xpBlock(),
    statsBlock(),
    itemsBlock(),
    "Nhiệm vụ (không hoàn thành sẽ bị phạt):\n${missionsBlock(now.date)}",
    boardBlock(now),
).joinToString("\n\n")

/** Trả lời "nhiệm vụ". */
fun GameState.missionsText(now: Moment): String =
    "[HỆ THỐNG] Nhiệm vụ — ${clockText(now.minute)} ${now.date.weekdayText()} ${now.date.dayMonth()}\n${missionsBlock(now.date)}"

/** Trả lời "trạng thái": XP, cấp, chuỗi, nợ, phạt đang chờ. */
fun GameState.statusText(today: LocalDate): String = buildList {
    add("[HỆ THỐNG] Trạng thái")
    add(xpBlock())
    add("Chuỗi hoàn hảo: $perfectStreak · chuỗi lỗi: $faultStreak · chuỗi đúng: $rightStreak")
    if (titles.isNotEmpty()) add("Danh hiệu: ${titles.last()}${if (titles.size > 1) " ×${titles.size}" else ""}")
    val lines = penaltyLines(today)
    if (lines.isEmpty()) add("Nợ: 0 · Phạt đang chờ: 0") else addAll(lines)
    if (zone != null) add("Vùng trừng phạt đang mở")
}.joinToString("\n")

/** "Quay thẻ: 47 → Thẻ chờ đợi" */
fun NightReport.rollText(): String? = roll?.let { "Quay thẻ: ${it.toString().padStart(2, '0')} → ${rollItem?.label ?: "Ô trống"}" }

/** "rút: phút 06 → thẻ 7" */
fun NightReport.drawText(): String? = drawMinute?.let { m ->
    "rút: phút ${m.toString().padStart(2, '0')} → thẻ ${cards.joinToString(", ") { it.number.toString() }}"
}

/** Bảng tổng kết cuối ngày. */
fun GameState.nightText(r: NightReport): String {
    val date = LocalDate.parse(r.date)
    val day = r.gained
    val up = levelForXp(r.xpAfter) > levelForXp(r.xpBefore)
    val head = "[HỆ THỐNG] TỔNG KẾT${if (r.late) " BÙ" else ""}\n" +
        "Ngày ${r.dayNumber} - ${clockText(r.closedAt)} - ${date.weekdayText()} - ${date.dayMonth()}"
    fun part(value: Int) = if (value != 0) " (${value.signed()})" else ""
    val xpPart = "XP: ${r.xpAfter.grouped()} (${(r.xpAfter - r.xpBefore).signed()})\n" +
        "Cấp độ: ${levelForXp(r.xpAfter)}${if (up) " ▲ Lên cấp!" else ""}\nCấp bậc: ${Rank.ofXp(r.xpAfter).letter}"
    val wisdom = listOfNotNull(if (day.wisdom != 0) day.wisdom.signed() else null, "chuỗi đúng: ${r.rightStreak}").joinToString(", ")
    val statsPart = "Chỉ số:\n+ Thể lực: ${r.statsAfter.strength}${part(day.strength)}\n" +
        "+ Trí tuệ: ${r.statsAfter.wisdom} ($wisdom)\n+ Kỷ luật: ${r.statsAfter.discipline}${part(day.discipline)}"
    val items = "Vật phẩm:\n" + itemLines(r.items, r.rewardsWaiting).joinToString("\n")
    val fresh = r.cards.withIndex().map { (i, card) ->
        val text = PenaltyCard.of(card.number).text(1)
        val due = r.cardsDue?.let { LocalDate.parse(it).dayMonth() } ?: ""
        if (card.overCap) "☐ Phạt mới — Thẻ ${card.number}: vượt trần ngày, đổi thành −${-Rules.XP_OVER_CAP} XP"
        else "☐ Phạt mới — Thẻ ${card.number}: $text (hạn 23:59 $due)" + if (i == 0) r.drawText()?.let { " · $it" }.orEmpty() else ""
    }
    val missions = "Nhiệm vụ:\n" + (r.lines.map { Mission(it.id, it.mark, it.title, it.detail, it.required).line } + fresh).joinToString("\n")
    val faults = if (r.faults.isEmpty()) "0 lỗi" else "${r.faults.size} lỗi (${r.faults.joinToString(", ") { it.text }})"
    val result = buildList {
        add("Kết quả: $faults · chuỗi lỗi ${r.faultStreak} · chuỗi hoàn hảo ${r.perfectStreak} · hạng ${r.place}/9")
        r.rollText()?.let { add(it) }
        r.pardoned?.let { add("Giảm án: xóa thẻ nợ $it") }
        if (r.zoneOpened.isNotEmpty()) add("⚠ Mở Vùng trừng phạt: ${r.zoneOpened.joinToString(", ")}")
        r.health?.let { add("⚠ $it") }
    }.joinToString("\n")
    return (listOf(head, xpPart, statsPart, items, missions, result) + listOfNotNull(r.week?.text())).joinToString("\n\n")
}

/** Báo cáo tuần (mục 16). */
fun WeekReport.text(): String = buildList {
    add("Báo cáo tuần ${LocalDate.parse(from).dayMonth()}–${LocalDate.parse(to).dayMonth()}")
    add("+ Cân: " + (weight?.let { "${it.kgText()} kg" } ?: "chưa cân") + (weightChange?.let { " (${it.kgSigned()})" } ?: ""))
    add("+ Mức ăn tuần sau: ${nextKcal.grouped()} kcal, ${kcalAdjust.text}")
    add("+ Ngày hoàn hảo: $perfectDays · lỗi: $faults · XP tuần: ${xp.signed()}")
    add("+ Làm tốt nhất: $best")
    add("+ Cần sửa: $fix")
    add("+ Hạng: $placeStart → $placeEnd")
}.joinToString("\n")

/** Thông báo reset (mẫu mục 15). Gọi sau khi đã reset. */
fun GameState.resetText(r: NightReport): String {
    val date = LocalDate.parse(r.date)
    val start = cycle.startDate
    val keep = listOfNotNull(
        kcalPlan.current?.let { "mức ăn ${it.total.grouped()} kcal" }, "mức tập ${training.sets} hiệp", "cân nặng", "món quen",
    )
    val whenText = if (start == date.plusDays(1) && r.late.not()) "ngày mai (${start.dayMonth()})" else start.dayMonth()
    return listOf(
        "[HỆ THỐNG] ⚠ ĐIỀU KIỆN RESET ĐÃ KÍCH HOẠT",
        "Lý do: ${r.resetReason} (${date.dayMonth()})",
        "Toàn bộ tiến trình đã bị xóa:\nXP: 0\nCấp độ: 1\nCấp bậc: E\nChỉ số: Thể lực 0 · Trí tuệ 0 · Kỷ luật 0\nVật phẩm: Thẻ hoãn ×2",
        "Giữ lại: ${keep.joinToString(" · ")}",
        "Bảng xếp hạng: người chơi khác vẫn giữ điểm, Bạn xuống cuối bảng với 0 XP.",
        "Lượt mới bắt đầu $whenText: Ngày 1/${Rules.CYCLE_DAYS}.",
    ).joinToString("\n\n")
}

// ---------------------------------------------------------------------------
// Tổng kết cả lượt 21 ngày
// ---------------------------------------------------------------------------

data class CycleSummary(
    val number: Int,
    val from: LocalDate,
    val to: LocalDate,
    val days: Int,
    val perfectDays: Int,
    val faults: Int,
    val xp: Int,
    val stats: Stats,
    val studyMinutes: Int,
    val problemsRight: Int,
    val problems: Int,
    val moveDays: Int,
    val weightChange: Double?,
)

fun GameState.cycleSummary(number: Int): CycleSummary? {
    val records = days.values.filter { it.report?.cycle == number }.sortedBy { it.date }
    if (records.isEmpty()) return null
    val from = records.first().day
    val to = records.last().day
    val studies = records.flatMap { listOfNotNull(it.study, it.side, it.english, it.media) }
    val inside = weights.filter { LocalDate.parse(it.date) in from.minusDays(3)..to }
    return CycleSummary(
        number = number, from = from, to = to, days = records.size,
        perfectDays = records.count { it.report!!.perfect }, faults = records.sumOf { it.report!!.faults.size },
        xp = records.sumOf { it.xpGained - it.xpLost },
        stats = records.fold(Stats()) { sum, r -> sum + r.gained },
        studyMinutes = studies.sumOf { it.minutes }, problemsRight = studies.sumOf { it.right ?: 0 }, problems = studies.sumOf { it.total ?: 0 },
        moveDays = records.count { it.moveXp > 0 },
        weightChange = if (inside.size >= 2) inside.last().kg - inside.first().kg else null,
    )
}

/** Toàn bộ nhật ký dạng chữ, để sao chép hoặc chia sẻ. */
fun GameState.logText(): String = log.joinToString("\n") { "- [stated] ${it.line}" } +
    race.lines.joinToString("\n", prefix = "\n\nBảng xếp hạng, 10 dòng gần nhất:\n") { "- [stated] $it" }

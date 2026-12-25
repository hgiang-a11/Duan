package vn.hethong.core

import java.time.LocalDate

// Các bảng chữ đúng mẫu mục 15. Dùng cho nút sao chép và xuất nhật ký.

private fun itemLines(items: Map<Item, Int>, rewards: Int): List<String> = buildList {
    Item.entries.filter { (items[it] ?: 0) > 0 }.forEach { add("+ ${it.label} ×${items[it]}") }
    if (isEmpty()) add("+ Chưa có thẻ nào")
    if (rewards > 0) add("+ Chờ chọn thưởng lên cấp${if (rewards > 1) " ×$rewards" else ""}: ${Item.REWARDS.joinToString(" / ") { it.label }}")
}

/** "Quay thẻ: 47 → Thẻ chờ đợi" */
fun NightReport.rollText(): String? = roll?.let { "Quay thẻ: ${it.toString().padStart(2, '0')} → ${rollItem?.label ?: "Ô trống"}" }

/** "rút: phút 06 → hình phạt 7" */
fun NightReport.drawText(): String? = drawMinute?.let { m ->
    "rút: phút ${m.toString().padStart(2, '0')} → hình phạt ${cards.joinToString(", ") { it.number.toString() }}"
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
        if (card.overCap) "☐ Phạt mới — Hình phạt ${card.number}: vượt trần ngày, đổi thành −${-Rules.XP_OVER_CAP} XP"
        else "☐ Phạt mới — Hình phạt ${card.number}: $text (hạn 23:59 $due)" + if (i == 0) r.drawText()?.let { " · $it" }.orEmpty() else ""
    }
    // Bảng chữ này gửi về dự án chat nên giữ đúng từ của mục 15, khác chữ trên màn hình.
    fun ReportLine.old() = Mission(id, mark, if (id == MissionId.CUOI_NGAY) "Check cuối ngày" else title, detail.replace(" calo", " kcal"), required).line
    val missions = "Nhiệm vụ:\n" + (r.lines.map { it.old() } + fresh).joinToString("\n")
    val faults = if (r.faults.isEmpty()) "0 lỗi" else "${r.faults.size} lỗi (${r.faults.joinToString(", ") { it.text }})"
    val result = buildList {
        add("Kết quả: $faults · chuỗi lỗi ${r.faultStreak} · chuỗi hoàn hảo ${r.perfectStreak} · hạng ${r.place}/${r.players}")
        r.rollText()?.let { add(it) }
        r.pardoned?.let { add("Giảm án: xóa hình phạt nợ $it") }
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

/** Toàn bộ nhật ký dạng chữ, để sao chép hoặc chia sẻ. */
fun GameState.logText(): String = log.joinToString("\n") { "- [stated] ${it.line}" } +
    race.lines.joinToString("\n", prefix = "\n\nBảng xếp hạng, 10 dòng gần nhất:\n") { "- [stated] $it" }

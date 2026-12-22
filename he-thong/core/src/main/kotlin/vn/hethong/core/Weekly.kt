package vn.hethong.core

import java.time.LocalDate
import kotlin.math.roundToInt

/** Báo cáo tuần (mục 16), tính trên 7 ngày gần nhất đã tổng kết. */
internal fun Game.weekReport(date: LocalDate, current: NightReport): WeekReport {
    val from = date.minusDays(6)
    val records = s.days.values.filter { !it.paused && it.day in from..date && (it.report != null || it.day == date) }.sortedBy { it.date }
    val reports = records.mapNotNull { if (it.day == date) current else it.report }

    class Tally(val name: String, val done: Int, val total: Int)

    val tallies = reports.flatMap { it.lines }.filter { it.required && !it.carried && it.mark != Mark.SKIPPED && it.mark != Mark.DEFERRED }
        .groupBy { it.id }
        .map { (_, lines) -> Tally(lines.last().title, lines.count { it.mark == Mark.DONE }, lines.size) }
    val best = tallies.filter { it.done > 0 }.maxWithOrNull(compareBy<Tally> { it.done.toDouble() / it.total }.thenBy { it.done })
    val worst = tallies.filter { it.done < it.total }.minWithOrNull(compareBy<Tally> { it.done.toDouble() / it.total }.thenByDescending { it.total })

    val weight = s.weights.lastOrNull { LocalDate.parse(it.date) in from..date }
    val previous = weight?.let { w -> s.weights.lastOrNull { daysBetween(LocalDate.parse(it.date), LocalDate.parse(w.date)) >= 4 } }
    val adjust = s.kcalPlan.pending ?: KcalAdjust.THEO_BANG
    val nextWeek = s.cycle.weekOf(date) + 1
    val next = nextKcalLevel(if (nextWeek > 3) 1 else nextWeek, s.kcalPlan.current, adjust)
    val startPlace = s.days.values.filter { it.day < from && it.report != null }.maxByOrNull { it.date }?.report?.place
        ?: reports.firstOrNull()?.place ?: current.place

    return WeekReport(
        from = records.firstOrNull()?.date ?: date.toString(), to = date.toString(),
        weight = weight?.kg,
        weightChange = if (weight != null && previous != null) ((weight.kg - previous.kg) * 10).roundToInt() / 10.0 else null,
        nextKcal = next.total, kcalAdjust = adjust,
        perfectDays = reports.count { it.perfect }, faults = reports.sumOf { it.faults.size },
        xp = records.sumOf { it.xpGained - it.xpLost },
        best = best?.let { "${it.name}: ${it.done}/${it.total} ngày" } ?: "Chưa có việc nào nổi bật",
        fix = worst?.let { "${it.name}: mới ${it.done}/${it.total} ngày" } ?: "Không có. Giữ nhịp này.",
        placeStart = startPlace, placeEnd = current.place,
    )
}

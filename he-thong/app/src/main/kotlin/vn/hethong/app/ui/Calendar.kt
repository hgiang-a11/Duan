package vn.hethong.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import vn.hethong.app.ui.metal.Alloy
import vn.hethong.app.ui.metal.Choices
import vn.hethong.app.ui.metal.CutText
import vn.hethong.app.ui.metal.CycleBoard
import vn.hethong.app.ui.metal.Finish
import vn.hethong.app.ui.metal.Glyph
import vn.hethong.app.ui.metal.Groove
import vn.hethong.app.ui.metal.Hole
import vn.hethong.app.ui.metal.Icon
import vn.hethong.app.ui.metal.Ink
import vn.hethong.app.ui.metal.Key
import vn.hethong.app.ui.metal.LocalLight
import vn.hethong.app.ui.metal.LocalWorkshop
import vn.hethong.app.ui.metal.MetalText
import vn.hethong.app.ui.metal.Plate
import vn.hethong.app.ui.metal.Pocket
import vn.hethong.app.ui.metal.Stud
import vn.hethong.app.ui.metal.Tag
import vn.hethong.app.ui.metal.TapRow
import vn.hethong.app.ui.metal.Txt
import vn.hethong.app.ui.metal.Type
import vn.hethong.app.ui.metal.disc
import vn.hethong.app.ui.metal.rememberPlace
import vn.hethong.app.ui.metal.track
import vn.hethong.core.GameState
import vn.hethong.core.Mark
import vn.hethong.core.Rules
import vn.hethong.core.TimeEntry
import vn.hethong.core.Weight
import vn.hethong.core.cycleDays
import vn.hethong.core.cycleSummary
import vn.hethong.core.dayMonth
import vn.hethong.core.dayNumber
import vn.hethong.core.grouped
import vn.hethong.core.kgSigned
import vn.hethong.core.kgText
import vn.hethong.core.missions
import vn.hethong.core.shortVietnamese
import vn.hethong.core.signed
import vn.hethong.core.timeline
import vn.hethong.core.weekdayText

@Composable
fun CalendarScreen(model: AppModel) {
    val s = model.game
    val board = s.cycleDays()
    val holes = s.holes(model.today)
    TabFrame {
        MetalText("LỊCH", Type.Huge, height = 1.5.dp)
        Plate(
            title = "Lượt ${s.cycle.number}", note = "${board.first().date.weekdayText()} ${board.first().date.dayMonth()} đến ${board.last().date.weekdayText()} ${board.last().date.dayMonth()}",
            trailing = { Tag("${holes.count { it == Hole.PERFECT || it == Hole.CLEAN || it == Hole.FAULTY || it == Hole.PASSED }}/${Rules.CYCLE_DAYS} ngày", Ink.Text) },
        ) {
            CycleBoard(holes) { n -> model.sheet = Sheet.DayInfo(board[n - 1].date) }
            Spacer(Modifier.height(10.dp))
            HoleLegend(holes)
        }
        TimetablePlate(model)
        WeightPlate(model)
        WeekReports(s)
        PastCycles(s)
        Key("Nhật ký", { model.open(Page.Journal) }, Modifier.fillMaxWidth(), icon = Icon.PEN)
    }
}

/** Giải thích các loại đinh tán đang có trên bàn. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HoleLegend(holes: List<Hole>) {
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Hole.entries.filter { it != Hole.FUTURE && it != Hole.TODAY && it in holes }.forEach { hole ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val place = rememberPlace()
                Canvas(Modifier.size(12.dp).track(place)) {
                    val alloy = when (hole) {
                        Hole.PERFECT -> Alloy.GOLD
                        Hole.CLEAN -> Alloy.SILVER
                        Hole.FAULTY -> Alloy.RUST
                        Hole.PASSED -> Alloy.IRON
                        else -> Alloy.BRASS
                    }
                    disc(shop, light, alloy, place.root, place.screen, center, 5.5.dp.toPx(), bevel = 1.2.dp.toPx(), ambient = 0.2f)
                }
                Txt(hole.label, Type.Small, Ink.Soft)
            }
        }
        Txt("Chạm vào một ngày để xem", Type.Small, Ink.Faint)
    }
}

// ---------------------------------------------------------------------------
// Thời gian biểu
// ---------------------------------------------------------------------------

@Composable
private fun TimetablePlate(model: AppModel) {
    var dow by remember { mutableStateOf(model.today.dayOfWeek) }
    val date = generateSequence(model.today) { it.plusDays(1) }.first { it.dayOfWeek == dow }
    Plate(title = "Thời gian biểu", note = if (date == model.today) "Hôm nay" else "${date.weekdayText()} ${date.dayMonth()}") {
        Choices(DayOfWeek.entries, dow, { it.shortVietnamese() }, { dow = it }, even = true)
        Spacer(Modifier.height(14.dp))
        Timeline(model.game.timeline(date), if (date == model.today) model.now.minute else null)
        Spacer(Modifier.height(12.dp))
        Key("Sửa lịch", { model.open(Page.WeekPlan) }, Modifier.fillMaxWidth(), compact = true, icon = Icon.PEN)
    }
}

/** Các mốc trong ngày dọc theo một thanh ray. [minute] khác null thì đánh dấu mốc đang diễn ra. */
@Composable
fun Timeline(entries: List<TimeEntry>, minute: Int?) {
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val live = if (minute == null) -1 else entries.indexOfLast { e -> minute >= e.at && (e.end == null || minute < e.end!!) && (e.end != null || minute - e.at < 30) }
    Column {
        entries.forEachIndexed { i, e ->
            val main = e.kind == TimeEntry.Kind.MEAL || e.kind == TimeEntry.Kind.STUDY || e.kind == TimeEntry.Kind.MOVE || e.kind == TimeEntry.Kind.NIGHT
            val past = minute != null && minute >= (e.end ?: (e.at + 30))
            val ink = if (i == live) Ink.Brass else if (past) Ink.Faint else if (main) Ink.Bright else Ink.Soft
            Row(Modifier.height(IntrinsicSize.Min)) {
                Txt(e.timeText, Type.Small, if (i == live) Ink.Brass else if (past) Ink.Faint else Ink.Soft, Modifier.width(84.dp).padding(top = 7.dp))
                val place = rememberPlace()
                Canvas(Modifier.width(18.dp).fillMaxHeight().track(place)) {
                    val x = center.x
                    val y = 18.dp.toPx()
                    drawLine(Color.Black, Offset(x, if (i == 0) y else 0f), Offset(x, if (i == entries.lastIndex) y else size.height), 3.dp.toPx())
                    drawLine(Color.White.copy(alpha = 0.12f), Offset(x + 1.8.dp.toPx(), if (i == 0) y else 0f), Offset(x + 1.8.dp.toPx(), if (i == entries.lastIndex) y else size.height), 0.8.dp.toPx())
                    val alloy = if (i == live) Alloy.BRASS else if (main) Alloy.STEEL else Alloy.GUN
                    disc(shop, light, alloy, place.root, place.screen, Offset(x, y), (if (main) 5.5.dp else 4.dp).toPx(), bevel = 1.2.dp.toPx(), ambient = if (i == live) 0.4f else 0.14f)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                    Txt(e.title, if (main) Type.Strong else Type.Body, ink)
                    if (e.detail.isNotEmpty()) Txt(e.detail, Type.Small, if (past) Ink.Faint else Ink.Soft)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Chi tiết một ngày
// ---------------------------------------------------------------------------

@Composable
fun DaySheet(model: AppModel, date: LocalDate) {
    val s = model.game
    val rec = s.record(date)
    val report = rec?.report
    SheetFrame(model, "Ngày ${s.dayNumber(date)}/${Rules.CYCLE_DAYS}", "${date.weekdayText()} ${date.dayMonth()}" + if (date == model.today) " · hôm nay" else "") {
        when {
            report != null -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tag(if (report.resetReason != null) "reset" else if (report.perfect) "hoàn hảo" else if (report.faults.isEmpty()) "không lỗi" else "${report.faults.size} lỗi", if (report.faults.isEmpty() && report.resetReason == null) Ink.Ok else Ink.Rust)
                    Tag("${(report.xpAfter - report.xpBefore).signed()} XP", Ink.Bright)
                    Tag("${report.done}/${report.total} việc", Ink.Text)
                }
                report.faults.forEach { Txt("· ${it.text}", Type.Body, Ink.Rust) }
                Key("Xem tổng kết", { model.open(Page.Report(report)) }, Modifier.fillMaxWidth(), Finish.BRASS, Icon.MOON)
                DayDetails(s, date)
            }
            rec?.paused == true -> Txt("Ngày này không có ghi nhận trong app và không tính lỗi.", Type.Body, Ink.Soft)
            date < model.today -> {
                Txt("Ngày này chưa tổng kết.", Type.Body, Ink.Brass)
                Key("Tổng kết bù", { model.show(Tab.TODAY) }, Modifier.fillMaxWidth(), Finish.BRASS, Icon.MOON)
            }
            date == model.today -> {
                val need = s.missions(date).filter { it.required }
                Txt("Đã xong ${need.count { it.mark == Mark.DONE }}/${need.size} việc.", Type.Lead, Ink.Bright)
                Key("Mở việc hôm nay", { model.show(Tab.TODAY) }, Modifier.fillMaxWidth(), Finish.BRASS, Icon.TODAY)
                Timeline(s.timeline(date), model.now.minute)
            }
            else -> Timeline(s.timeline(date), null)
        }
    }
}

/** Ghi nhận trong ngày: món đã ăn, buổi học, vận động. */
@Composable
private fun DayDetails(s: GameState, date: LocalDate) {
    val rec = s.record(date) ?: return
    Pocket(Modifier.fillMaxWidth()) {
        rec.meals.toSortedMap().forEach { (meal, log) ->
            Txt("${meal.label}: ${log.text}" + if (s.options.hideKcal) "" else " · ~${log.kcal.grouped()} kcal", Type.Body)
        }
        listOfNotNull(rec.study, rec.english, rec.side, rec.media).forEach { l ->
            Txt("Học ${l.subject.label}${if (l.topic.isNotEmpty() && l.subject.label != l.topic) " – ${l.topic}" else ""}" + if (l.minutes > 0) " · ${l.minutes} phút" else "", Type.Body)
        }
        rec.moves.forEach { Txt("Vận động: ${it.text} · ${it.minutes} phút", Type.Body) }
        rec.weight?.let { Txt("Cân: ${it.kgText()} kg", Type.Body) }
        rec.sick?.let { Txt("Ốm: $it", Type.Body) }
    }
}

// ---------------------------------------------------------------------------
// Cân nặng
// ---------------------------------------------------------------------------

@Composable
private fun WeightPlate(model: AppModel) {
    val list = model.game.weights
    var table by remember { mutableStateOf(false) }
    var picked by remember(list.size) { mutableIntStateOf(list.lastIndex) }
    Plate(title = "Cân nặng", trailing = { if (list.size > 1) Key(if (table) "Biểu đồ" else "Bảng số", { table = !table }, compact = true) }) {
        when {
            list.isEmpty() -> Empty("Chưa có lần cân nào. Cân sáng Chủ nhật để chỉnh mức ăn tuần sau.")
            table || list.size == 1 -> list.asReversed().take(20).forEachIndexed { i, w ->
                if (i > 0) Groove()
                val before = list.getOrNull(list.lastIndex - i - 1)
                Row(Modifier.padding(vertical = 7.dp)) {
                    Txt("${LocalDate.parse(w.date).weekdayText()} ${LocalDate.parse(w.date).dayMonth()}", Type.Body, Ink.Soft, Modifier.weight(1f))
                    if (before != null) Txt((w.kg - before.kg).kgSigned(), Type.Body, Ink.Soft, Modifier.padding(end = 14.dp))
                    Txt("${w.kg.kgText()} kg", Type.Strong, Ink.Bright)
                }
            }
            else -> {
                val w = list[picked.coerceIn(0, list.lastIndex)]
                val first = list.first()
                Row(verticalAlignment = Alignment.Bottom) {
                    CutText("${w.kg.kgText()} kg", Type.Large, Ink.Bright)
                    Spacer(Modifier.width(10.dp))
                    Txt(
                        LocalDate.parse(w.date).dayMonth() + if (w === first) "" else ", ${(w.kg - first.kg).kgSigned()} kg từ ${LocalDate.parse(first.date).dayMonth()}",
                        Type.Small, Ink.Soft, Modifier.padding(bottom = 7.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                WeightChart(list, picked.coerceIn(0, list.lastIndex)) { picked = it }
            }
        }
        Spacer(Modifier.height(12.dp))
        Key("Ghi cân nặng", { model.sheet = Sheet.Weigh }, Modifier.fillMaxWidth(), compact = true, icon = Icon.SCALE)
    }
}

/** Đường cân nặng theo ngày. Chạm hoặc kéo ngang để đọc từng lần cân. */
@OptIn(ExperimentalTextApi::class)
@Composable
private fun WeightChart(list: List<Weight>, picked: Int, onPick: (Int) -> Unit) {
    val measurer = rememberTextMeasurer()
    val pick by rememberUpdatedState(onPick)
    val days = remember(list) { list.map { LocalDate.parse(it.date).toEpochDay() } }
    val from = days.first()
    val span = (days.last() - from).coerceAtLeast(1)
    val low = list.minOf { it.kg }
    val high = list.maxOf { it.kg }
    val step = when {
        high - low <= 1.5 -> 0.5
        high - low <= 4 -> 1.0
        high - low <= 9 -> 2.0
        else -> 5.0
    }
    val bottom = floor(low / step - 0.2) * step
    val top = maxOf(ceil(high / step + 0.2) * step, bottom + 2 * step)
    Pocket(Modifier.fillMaxWidth()) {
        Canvas(
            Modifier.fillMaxWidth().height(156.dp)
                .semantics { contentDescription = "Biểu đồ cân nặng, ${list.size} lần cân, từ ${list.first().kg.kgText()} đến ${list.last().kg.kgText()} kg" }
                .pointerInput(list) {
                    val left = 40.dp.toPx()
                    fun near(x: Float): Int {
                        val at = from + (x - left) / (size.width - left - 10.dp.toPx()) * span
                        return days.indices.minBy { abs(days[it] - at) }
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        pick(near(down.position.x))
                        horizontalDrag(down.id) { pick(near(it.position.x)); it.consume() }
                    }
                },
        ) {
            val left = 40.dp.toPx()
            val right = size.width - 10.dp.toPx()
            val y0 = 8.dp.toPx()
            val y1 = size.height - 22.dp.toPx()
            fun x(i: Int) = left + (right - left) * (days[i] - from) / span
            fun y(kg: Double) = (y1 - (y1 - y0) * ((kg - bottom) / (top - bottom))).toFloat()
            val small = Type.Tiny.copy(fontSize = 13.sp / fontScale.coerceAtLeast(1f), lineHeight = 15.sp / fontScale.coerceAtLeast(1f))
            var v = bottom
            while (v <= top + 0.001) {
                drawLine(Color.White.copy(alpha = 0.10f), Offset(left, y(v)), Offset(right, y(v)), 1.dp.toPx())
                val t = measurer.measure(AnnotatedString(v.kgText()), small)
                drawText(t, Ink.Soft, Offset(left - 8.dp.toPx() - t.size.width, y(v) - t.size.height / 2f))
                v += step
            }
            val path = Path()
            list.indices.forEach { i -> if (i == 0) path.moveTo(x(i), y(list[i].kg)) else path.lineTo(x(i), y(list[i].kg)) }
            drawPath(path, Color.Black.copy(alpha = 0.7f), style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, Ink.Brass, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            val dense = list.size > 24
            list.indices.forEach { i ->
                if (dense && i != picked && i != list.lastIndex) return@forEach
                val at = Offset(x(i), y(list[i].kg))
                if (i == picked) drawLine(Color.White.copy(alpha = 0.35f), Offset(at.x, y0), Offset(at.x, y1), 1.dp.toPx())
                drawCircle(Color(0xFF0A0B0D), (if (i == picked) 8.dp else 6.dp).toPx(), at)
                drawCircle(if (i == picked) Color(0xFFFFE9BC) else Ink.Brass, (if (i == picked) 6.dp else 4.dp).toPx(), at)
            }
            listOf(0, list.lastIndex).forEach { i ->
                val t = measurer.measure(AnnotatedString(LocalDate.ofEpochDay(days[i]).dayMonth()), small)
                drawText(t, Ink.Soft, Offset((x(i) - t.size.width / 2f).coerceIn(left, right - t.size.width + 8.dp.toPx()), y1 + 5.dp.toPx()))
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Báo cáo tuần, các lượt trước
// ---------------------------------------------------------------------------

@Composable
private fun WeekReports(s: GameState) {
    val list = s.days.values.mapNotNull { it.report?.week }.sortedByDescending { it.to }
    if (list.isEmpty()) return
    var open by remember { mutableIntStateOf(0) }
    WeekPlate(list[open.coerceIn(0, list.lastIndex)])
    if (list.size > 1) {
        Plate(title = "Các tuần khác") {
            list.forEachIndexed { i, w ->
                if (i == open) return@forEachIndexed
                TapRow({ open = i }) {
                    Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Txt("${LocalDate.parse(w.from).dayMonth()}–${LocalDate.parse(w.to).dayMonth()}", Type.Strong, Ink.Bright, Modifier.weight(1f))
                        Txt("${w.perfectDays} hoàn hảo · ${w.faults} lỗi · ${w.xp.signed()} XP", Type.Small, Ink.Soft)
                        Glyph(Icon.NEXT, Ink.Faint, 18.dp)
                    }
                }
                Groove()
            }
        }
    }
}

@Composable
private fun PastCycles(s: GameState) {
    val list = s.days.values.mapNotNull { it.report?.cycle }.distinct().filter { it != s.cycle.number }.sortedDescending().mapNotNull { s.cycleSummary(it) }
    if (list.isEmpty()) return
    Plate(title = "Các lượt trước") {
        list.forEachIndexed { i, c ->
            if (i > 0) Groove()
            Column(Modifier.padding(vertical = 8.dp)) {
                Txt("Lượt ${c.number}: ${c.days} ngày, ${c.from.dayMonth()}–${c.to.dayMonth()}", Type.Strong, Ink.Bright)
                Txt("${c.perfectDays} ngày hoàn hảo · ${c.faults} lỗi · ${c.xp.signed()} XP · học ${c.studyMinutes / 60} giờ ${c.studyMinutes % 60} phút", Type.Small, Ink.Soft)
            }
        }
    }
}

package vn.hethong.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import vn.hethong.app.platform.picture
import vn.hethong.app.ui.craft.*
import vn.hethong.core.*

@Composable
fun CalendarScreen(model: AppModel) {
    TabFrame("Lịch", "Ngày ${model.game.dayNumber(model.today).coerceAtLeast(1)}, chơi từ ${model.game.cycle.startDate.fullDate()}") {
        MonthPlate(model)
        TimetablePlate(model)
        WeightPlate(model)
        WeekReports(model.game)
        Key("Nhật ký", { model.open(Page.Journal) }, Modifier.fillMaxWidth(), icon = Icon.PEN)
    }
}

// ---------------------------------------------------------------------------
// Lịch tháng
// ---------------------------------------------------------------------------

private val DayFace.dye: Dye?
    get() = when (this) {
        DayFace.PERFECT -> Dye.COIN
        DayFace.CLEAN -> Dye.GREEN
        DayFace.FAULTY -> Dye.RED
        DayFace.PAUSED -> Dye.GREY
        else -> null
    }

/** Lịch một tháng, mỗi ngày đã qua là một dấu sáp. Không lùi quá tháng bắt đầu, không tới quá tháng sau. */
@Composable
private fun MonthPlate(model: AppModel) {
    val s = model.game
    val today = model.today
    val first = YearMonth.from(s.cycle.startDate)
    val last = maxOf(YearMonth.from(today), first).plusMonths(1)
    var month by remember(first) { mutableStateOf(maxOf(YearMonth.from(today), first)) }
    val days = (1..month.lengthOfMonth()).map { month.atDay(it) }
    val faces = days.map { s.face(it, today) }
    Plate {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconKey(Icon.BACK, "Tháng trước", { month = month.minusMonths(1) }, size = 42.dp, enabled = month > first)
            CapFont(1.1f) { Heading("Tháng ${month.monthValue}/${month.year}", if (LocalWide.current < 350f) Type.Head else Type.Title, Modifier.weight(1f), align = TextAlign.Center) }
            IconKey(Icon.NEXT, "Tháng sau", { month = month.plusMonths(1) }, size = 42.dp, enabled = month < last)
        }
        Spacer(Modifier.height(12.dp))
        Row { DayOfWeek.entries.forEach { Label(it.shortVietnamese(), Type.Tiny, Ink.Soft, Modifier.weight(1f), align = TextAlign.Center) } }
        Spacer(Modifier.height(4.dp))
        val blank = month.atDay(1).dayOfWeek.value - 1
        val rows = (blank + days.size + 6) / 7
        repeat(rows) { r ->
            Row {
                repeat(7) { c ->
                    val i = r * 7 + c - blank
                    if (i !in days.indices) Spacer(Modifier.weight(1f))
                    else DayCell(days[i], faces[i], s.dayNumber(days[i]), days[i] == today, Modifier.weight(1f)) { model.sheet = Sheet.DayInfo(days[i]) }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Legend(faces)
    }
}

@OptIn(ExperimentalTextApi::class)
@Composable
private fun DayCell(date: LocalDate, face: DayFace, number: Int, now: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val seals = picture(Picture.SEALS)
    val measurer = rememberTextMeasurer(cacheSize = 2)
    val tap = LocalTap.current
    val live = face != DayFace.BEFORE
    val dye = face.dye
    val ink = dye?.mark ?: if (now) Ink.Bright else if (live) Ink.Text else Ink.Faint
    val ring = Ink.Gold
    val warn = Ink.Red
    Canvas(
        modifier.aspectRatio(1f)
            .then(if (live) Modifier.clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { tap(); onClick() } else Modifier)
            .semantics { contentDescription = "Ngày ${date.dayMonth()}, " + if (live) "ngày thứ $number, ${face.label}" else face.label },
    ) {
        val r = size.minDimension / 2 - 2.dp.toPx()
        if (dye != null) seal(seals, dye, center, r)
        // Hôm nay có vòng vàng, ngày quên tổng kết có vòng đỏ.
        if (now) drawCircle(ring, r - 0.6.dp.toPx(), center, style = Stroke(2.2.dp.toPx()))
        else if (face == DayFace.OPEN) drawCircle(warn, r - 1.dp.toPx(), center, style = Stroke(1.6.dp.toPx()))
        val px = minOf(r * 0.92f, 19.dp.toPx()) / density / fontScale
        val t = measurer.measure(AnnotatedString("${date.dayOfMonth}"), Type.Number.copy(fontSize = px.sp, lineHeight = px.sp))
        drawText(t, ink, Offset(center.x - t.size.width / 2f, center.y - t.size.height / 2f))
    }
}

/** Giải thích các dấu đang có trong tháng. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend(faces: List<DayFace>) {
    val seals = picture(Picture.SEALS)
    val warn = Ink.Red
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        DayFace.entries.filter { it in faces && (it.dye != null || it == DayFace.OPEN) }.forEach { face ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Canvas(Modifier.size(16.dp)) {
                    val dye = face.dye
                    if (dye != null) seal(seals, dye, center, size.minDimension / 2) else drawCircle(warn, 6.dp.toPx(), center, style = Stroke(1.6.dp.toPx()))
                }
                Txt(face.label, Type.Small, Ink.Soft)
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
        CapFont(1.1f) { Choices(DayOfWeek.entries, dow, { it.shortVietnamese() }, { dow = it }, even = true) }
        Spacer(Modifier.height(14.dp))
        Timeline(model.game.timeline(date), if (date == model.today) model.now.minute else null)
        Spacer(Modifier.height(12.dp))
        Key("Sửa lịch", { model.open(Page.WeekPlan) }, Modifier.fillMaxWidth(), compact = true, icon = Icon.PEN)
    }
}

/** Các mốc trong ngày dọc theo một sợi mực. [minute] khác null thì đánh dấu mốc đang diễn ra. */
@Composable
fun Timeline(entries: List<TimeEntry>, minute: Int?) {
    val live = if (minute == null) -1 else entries.indexOfLast { e -> minute >= e.at && (e.end == null || minute < e.end!!) && (e.end != null || minute - e.at < 30) }
    val thread = Ink.Faint
    val dot = Ink.Text
    val seals = picture(Picture.SEALS)
    Column {
        entries.forEachIndexed { i, e ->
            val main = e.kind == TimeEntry.Kind.MEAL || e.kind == TimeEntry.Kind.STUDY || e.kind == TimeEntry.Kind.MOVE || e.kind == TimeEntry.Kind.NIGHT
            val past = minute != null && minute >= (e.end ?: (e.at + 30))
            val ink = if (i == live) Ink.Gold else if (past) Ink.Faint else if (main) Ink.Bright else Ink.Soft
            Row(Modifier.height(IntrinsicSize.Min)) {
                Txt(e.timeText, Type.Small, if (i == live) Ink.Gold else if (past) Ink.Faint else Ink.Soft, Modifier.width(88.dp).padding(top = 7.dp))
                Canvas(Modifier.width(20.dp).fillMaxHeight()) {
                    val x = center.x
                    val y = 18.dp.toPx()
                    drawLine(thread, Offset(x, if (i == 0) y else 0f), Offset(x, if (i == entries.lastIndex) y else size.height), 1.4.dp.toPx())
                    if (i == live) seal(seals, Dye.GOLD, Offset(x, y), 9.dp.toPx())
                    else drawCircle(if (past) thread else dot, (if (main) 4.4.dp else 3.dp).toPx(), Offset(x, y))
                }
                Spacer(Modifier.width(9.dp))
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
    SheetFrame(model, "Ngày ${s.dayNumber(date)}", "${date.weekdayText()} ${date.dayMonth()}" + if (date == model.today) " · hôm nay" else "") {
        when {
            report != null -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tag(if (report.perfect) "hoàn hảo" else if (report.faults.isEmpty()) "không lỗi" else "${report.faults.size} lỗi", if (report.faults.isEmpty()) Ink.Ok else Ink.Red)
                    Tag("${(report.xpAfter - report.xpBefore).signed()} XP", Ink.Bright)
                    Tag("${report.done}/${report.total} việc", Ink.Text)
                }
                report.faults.forEach { Txt("· ${it.text}", Type.Body, Ink.Red) }
                Key("Xem tổng kết", { model.open(Page.Report(report)) }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.MOON)
                DayDetails(s, date)
            }
            s.old[date.toString()] != null -> {
                // Ngày cũ hơn 150 ngày chỉ còn giữ kết quả gọn.
                val past = s.old.getValue(date.toString())
                if (past.paused) Txt("Ngày này không có ghi nhận trong app và không tính lỗi.", Type.Body, Ink.Soft)
                else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tag(if (past.perfect) "hoàn hảo" else if (past.faults == 0) "không lỗi" else "${past.faults} lỗi", if (past.faults == 0) Ink.Ok else Ink.Red)
                    Tag("${past.xp.signed()} XP", Ink.Bright)
                }
            }
            rec?.paused == true -> Txt("Ngày này không có ghi nhận trong app và không tính lỗi.", Type.Body, Ink.Soft)
            date < model.today -> {
                Txt("Ngày này chưa tổng kết.", Type.Body, Ink.Gold)
                Key("Tổng kết bù", { model.show(Tab.HOME) }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.MOON)
            }
            date == model.today -> {
                val need = s.missions(date).filter { it.required }
                Txt("Đã xong ${need.count { it.mark == Mark.DONE }}/${need.size} việc.", Type.Lead, Ink.Bright)
                Key("Mở nhiệm vụ", { model.show(Tab.QUESTS) }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.QUEST)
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
                if (i > 0) InkLine()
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
                    Label("${w.kg.kgText()} kg", Type.Large, Ink.Bright)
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
    val soft = Ink.Soft
    val line = Ink.Red
    val dark = Ink.Bright
    val grid = Ink.Faint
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
                drawLine(grid.copy(alpha = 0.35f), Offset(left, y(v)), Offset(right, y(v)), 1.dp.toPx())
                val t = measurer.measure(AnnotatedString(v.kgText()), small)
                drawText(t, soft, Offset(left - 8.dp.toPx() - t.size.width, y(v) - t.size.height / 2f))
                v += step
            }
            val path = Path()
            list.indices.forEach { i -> if (i == 0) path.moveTo(x(i), y(list[i].kg)) else path.lineTo(x(i), y(list[i].kg)) }
            drawPath(path, line, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            val dense = list.size > 24
            list.indices.forEach { i ->
                if (dense && i != picked && i != list.lastIndex) return@forEach
                val at = Offset(x(i), y(list[i].kg))
                if (i == picked) drawLine(dark.copy(alpha = 0.4f), Offset(at.x, y0), Offset(at.x, y1), 1.dp.toPx())
                drawCircle(Color(0xFFF3E3BC), (if (i == picked) 8.dp else 6.dp).toPx(), at)
                drawCircle(if (i == picked) dark else line, (if (i == picked) 6.dp else 4.dp).toPx(), at)
            }
            listOf(0, list.lastIndex).forEach { i ->
                val t = measurer.measure(AnnotatedString(LocalDate.ofEpochDay(days[i]).dayMonth()), small)
                drawText(t, soft, Offset((x(i) - t.size.width / 2f).coerceIn(left, right - t.size.width + 8.dp.toPx()), y1 + 5.dp.toPx()))
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Báo cáo tuần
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
                InkLine()
            }
        }
    }
}

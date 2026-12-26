package vn.hethong.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import vn.hethong.app.platform.safeArea
import vn.hethong.app.ui.craft.BigSeal
import vn.hethong.app.ui.craft.CapFont
import vn.hethong.app.ui.craft.Digits
import vn.hethong.app.ui.craft.Dye
import vn.hethong.app.ui.craft.Finish
import vn.hethong.app.ui.craft.Heading
import vn.hethong.app.ui.craft.Icon
import vn.hethong.app.ui.craft.IconKey
import vn.hethong.app.ui.craft.Ink
import vn.hethong.app.ui.craft.Key
import vn.hethong.app.ui.craft.KeyRow
import vn.hethong.app.ui.craft.Label
import vn.hethong.app.ui.craft.Plate
import vn.hethong.app.ui.craft.Txt
import vn.hethong.app.ui.craft.Type
import vn.hethong.app.ui.craft.WoodInks
import vn.hethong.app.ui.craft.planks
import vn.hethong.app.ui.craft.slip
import vn.hethong.core.CamDrill
import vn.hethong.core.CamJob
import vn.hethong.core.CamPause
import vn.hethong.core.CamPhase
import vn.hethong.core.CamStep
import vn.hethong.core.CamTally
import vn.hethong.core.Count
import vn.hethong.core.Leg
import vn.hethong.core.RepCounter
import vn.hethong.core.SetGoal
import vn.hethong.core.camGoal
import vn.hethong.core.camTally
import vn.hethong.core.workouts

/** Màu khung xương và lời nhắc trên nền tối: xanh là đang ở tư thế bắt đầu, cam là đang làm một cái. */
private val Ready = Color(0xFF6FE07C)
private val Moving = Color(0xFFFF9A2E)
private val Warn = Color(0xFFFFD75E)
private val Idle = Color(0xFFE9E2D2)

/** Số đo của bộ đếm, hiện khi bấm Số đo: thấy đếm sai thì chụp màn hình lại là biết sai ở đâu. */
data class Gauge(val angle: Int? = null, val extra: String? = null, val peak: Int? = null, val why: String? = null, val left: Boolean = false, val rate: Int = 0)

/** Một lần mở màn camera. Đóng màn là bỏ hết, còn số cái đã đếm thì luật chơi giữ tới hết ngày. */
@Stable
class CamRun(val job: CamJob) {
    private var counter = RepCounter(job.drill)

    /** Hình mới nhất. Chỉ lúc vẽ mới đọc, nên hình tới liên tục mà không phải dựng lại cả màn. */
    var shot: CamShot? by mutableStateOf(null)
        private set
    var phase by mutableStateOf(CamPhase.LOST)
        private set
    var hint: String? by mutableStateOf(null)
        private set
    var gauge by mutableStateOf(Gauge())
        private set

    /** Số cái đếm được từ lúc mở màn, dùng khi đếm thử. */
    var count by mutableIntStateOf(0)
        private set

    /** Đủ bài: việc vừa được xác nhận và bài kế tiếp. */
    var done: CamStep.DrillDone? by mutableStateOf(null)
        private set

    /** Đang tập mà không được tập nữa, ví dụ quá giờ. */
    var stopped: String? by mutableStateOf(null)
        private set

    /** Camera không chạy. */
    var failed: String? by mutableStateOf(null)
    val over: Boolean get() = done != null || stopped != null

    /** Đang phóng to hình hướng dẫn. */
    var big by mutableStateOf(false)
    var numbers by mutableStateOf(false)

    /** Số lần bấm Thử lại. */
    var tries by mutableIntStateOf(0)
        private set

    private var beatFrom = 0L
    private var beats = 0
    private var rate = 0

    /** Lời nhắc đổi chân, ở lại một lúc cho kịp đọc. */
    private var swap: String? = null
    private var swapUntil = 0L

    /** Camera vừa đưa một hình. */
    fun see(model: AppModel, next: CamShot) {
        if (over) return
        failed = null
        shot = next
        pace(next.body.ms)
        // Đang nghỉ thì không xem dáng người: đi lại, uống nước không bị nhắc và không bị đếm.
        if (pause(model) == CamPause.REST) counter.restart() else if (counter.see(next.body)) counted(model, next.body.ms)
        phase = counter.phase
        hint = swap?.takeIf { next.body.ms < swapUntil } ?: counter.hint
        count = counter.count
        gauge = Gauge(counter.angle, counter.extra, counter.peak, counter.why, counter.left, rate)
    }

    private fun counted(model: AppModel, ms: Long) {
        val leg = counter.leg
        swapUntil = 0
        when (val step = model.countRep(job, leg)) {
            CamStep.Rep -> {
                if (!job.drill.timed || loudSecond(model)) model.beep(Beep.REP)
                if (leg != null && legFull(model, leg)) askSwap(leg, ms)
            }
            CamStep.Swap -> {
                model.beep(Beep.GO)
                if (leg != null) askSwap(leg, ms)
            }
            CamStep.SetDone -> model.beep(Beep.SET)
            is CamStep.DrillDone -> {
                model.beep(Beep.SET)
                done = step
            }
            is CamStep.Stopped -> stopped = step.why
        }
    }

    private fun askSwap(from: Leg, ms: Long) {
        swap = "Đổi sang ${Leg.entries.first { it != from }.label}"
        swapUntil = ms + SWAP_MS
    }

    /** Chân này vừa đủ số cái của hiệp. */
    private fun legFull(model: AppModel, leg: Leg): Boolean {
        val goal = model.game.camGoal(job) ?: return false
        val (left, right) = model.game.camTally(job, model.today).legs(goal)
        return (if (leg == Leg.TRAI) left else right) >= goal.reps
    }

    /** Bài tính giờ: báo mỗi 10 giây và 3 giây cuối, không kêu từng giây. */
    private fun loudSecond(model: AppModel): Boolean {
        val goal = model.game.camGoal(job)
        val now = if (goal == null) counter.count else model.game.camTally(job, model.today).inSet(goal)
        return now % 10 == 0 || goal != null && now >= goal.perSet - 3
    }

    /** Giữa hai hiệp đang ở đoạn nào. */
    fun pause(model: AppModel): CamPause {
        val goal = model.game.camGoal(job) ?: return CamPause.NONE
        return model.game.camTally(job, model.today).pause(goal, model.tick)
    }

    /** Đếm xem mỗi giây máy xử lý được mấy hình. */
    private fun pace(ms: Long) {
        beats++
        val span = ms - beatFrom
        if (span < 1000) return
        rate = if (span < 5000) (beats * 1000f / span).roundToInt() else 0
        beatFrom = ms
        beats = 0
    }

    /** Camera sắp mở hoặc vừa đổi: bỏ hình cũ và cái đang làm dở. */
    fun fresh() {
        shot = null
        counter.restart()
        phase = CamPhase.LOST
        hint = null
    }

    /** Đếm thử lại từ 0. */
    fun again() {
        counter = RepCounter(job.drill)
        count = 0
        swapUntil = 0
    }

    fun retry() {
        failed = null
        tries++
    }
}

// ---------------------------------------------------------------------------
// Màn tập
// ---------------------------------------------------------------------------

/** Màn tập chiếm cả màn hình. Số và lời nhắc viết lớn để đứng cách máy 2 m vẫn đọc được. */
@Composable
fun CamScreen(model: AppModel, run: CamRun) {
    val back = model.options.camBack
    KeepAwake(model)
    DisposableEffect(run) {
        model.device.turnFreely(true)
        onDispose { model.device.turnFreely(false) }
    }
    DisposableEffect(back, run.over, run.tries) {
        run.fresh()
        val close = if (run.over) null else model.device.watch(back, { run.see(model, it) }, { run.failed = it })
        onDispose { close?.invoke() }
    }
    LaunchedEffect(back, run.over, run.tries) {
        delay(SLOW_MS)
        if (run.shot == null && !run.over && run.failed == null) run.failed = "Chờ mãi chưa có hình. Đóng app khác đang dùng camera rồi thử lại."
    }
    val pause = run.pause(model)
    RestBell(model, pause)
    BoxWithConstraints(Modifier.fillMaxSize().planks().pointerInput(Unit) { detectTapGestures {} }.padding(safeArea()).padding(horizontal = 8.dp, vertical = 6.dp)) {
        val done = run.done
        val why = run.stopped
        val high = maxHeight
        val side = (maxWidth * 0.4f).coerceIn(210.dp, 380.dp)
        when {
            done != null -> DrillEnd(model, run, done)
            why != null -> CamEnd(model, Dye.GREY, Icon.PAUSE, "Dừng tập", listOf(why)) { Key("Đóng", model::closeCamera, Modifier.fillMaxWidth(), Finish.GOLD) }
            maxWidth > maxHeight -> Row(Modifier.fillMaxSize(), Arrangement.spacedBy(10.dp)) {
                CamView(run, Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.width(side).fillMaxHeight(), Arrangement.spacedBy(6.dp)) {
                    CamBar(model, run)
                    CamWord(model, run, pause, Modifier.fillMaxWidth().weight(1f))
                    CamCount(model, run, pause, Modifier.fillMaxWidth().weight(1.3f))
                    CamKeys(model, run)
                }
            }
            else -> Column(Modifier.fillMaxSize(), Arrangement.spacedBy(7.dp)) {
                CamBar(model, run)
                CamView(run, Modifier.weight(1f).fillMaxWidth())
                CamWord(model, run, pause, Modifier.fillMaxWidth().height(if (high > 620.dp) 56.dp else 46.dp))
                CamCount(model, run, pause, Modifier.fillMaxWidth().height(if (high > 760.dp) 146.dp else if (high > 620.dp) 108.dp else 82.dp))
                CamKeys(model, run)
            }
        }
        if (run.big) BigArt(run)
    }
}

/** Nghỉ đủ thì báo một tiếng, nghỉ quá lâu thì báo thêm lần nữa. */
@Composable
private fun RestBell(model: AppModel, pause: CamPause) {
    val before = remember { arrayOf(pause) }
    LaunchedEffect(pause) {
        val was = before[0]
        before[0] = pause
        if (was == CamPause.REST && pause == CamPause.GO || was == CamPause.GO && pause == CamPause.LATE) model.beep(Beep.GO)
    }
}

@Composable
private fun CamBar(model: AppModel, run: CamRun) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    val sound = model.options.camSound
    IconKey(Icon.CLOSE, "Đóng camera", model::closeCamera)
    CapFont(1.1f) {
        Heading(if (run.job is CamJob.Trial) "Thử ${run.job.drill.label.lowercase()}" else run.job.drill.label, Type.Title, Modifier.weight(1f), maxLines = 2, align = TextAlign.Center)
    }
    IconKey(if (sound) Icon.SOUND else Icon.MUTE, if (sound) "Tắt tiếng" else "Bật tiếng", { model.options { it.copy(camSound = !it.camSound) } })
    IconKey(Icon.FLIP, if (model.options.camBack) "Dùng camera trước" else "Dùng camera sau", { model.options { it.copy(camBack = !it.camBack) } })
}

/** Hình từ camera, khung xương, hình hướng dẫn nhỏ ở góc. */
@Composable
private fun CamView(run: CamRun, modifier: Modifier) = Box(modifier, contentAlignment = Alignment.Center) {
    val blank by remember(run) { derivedStateOf { run.shot == null } }
    val failed = run.failed
    if (failed != null) {
        Column(Modifier.widthIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(horizontal = 8.dp), Arrangement.spacedBy(12.dp)) {
            Notice(Icon.CAMERA, "Camera chưa chạy", failed)
            Key("Thử lại", run::retry, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CAMERA)
        }
        return@Box
    }
    if (blank) {
        Txt("Đang mở camera…", Type.Lead, WoodInks.soft)
        return@Box
    }
    Canvas(Modifier.fillMaxSize().semantics { contentDescription = "Hình từ camera" }) { run.shot?.let { body(it, run.phase, run.gauge.left, both = run.job.drill.aim.front) } }
    if (run.numbers) Numbers(run, Modifier.align(Alignment.TopStart).padding(9.dp))
    Box(
        Modifier.align(Alignment.TopEnd).padding(9.dp).slip()
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { run.big = true }
            .clearAndSetSemantics { contentDescription = "Phóng to hình hướng dẫn" }.padding(5.dp),
    ) { CycleArt(run.job.drill, Modifier.width(84.dp), words = false) }
}

@Composable
private fun Numbers(run: CamRun, modifier: Modifier) {
    val g = run.gauge
    fun Int?.degrees() = if (this == null) "–" else "$this°"
    val drill = run.job.drill
    Column(modifier.widthIn(max = 210.dp).background(Color.Black.copy(alpha = 0.66f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 7.dp)) {
        val lines = listOfNotNull("${drill.joint}: ${g.angle.degrees()}", g.extra, if (drill.timed) null else "Lần vừa rồi: ${g.peak.degrees()}")
        Txt(lines.joinToString("\n"), Type.Strong, WoodInks.bright)
        Txt("Đo ${if (drill.aim.front) "cả hai bên" else if (g.left) "bên trái" else "bên phải"}, ${g.rate} hình mỗi giây", Type.Small, WoodInks.text)
        g.why?.let { Txt("Không tính: $it", Type.SmallStrong, Warn) }
    }
}

/** Lời nhắc hoặc trạng thái, một câu ngắn. */
@Composable
private fun CamWord(model: AppModel, run: CamRun, pause: CamPause, modifier: Modifier) = BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
    val blank by remember(run) { derivedStateOf { run.shot == null } }
    if (blank || run.failed != null) return@BoxWithConstraints
    val hint = run.hint
    val goal = model.game.camGoal(run.job)
    val enter = if (goal == null || pause == CamPause.NONE) null else "Vào hiệp ${model.game.camTally(run.job, model.today).setNumber(goal)}"
    val (text, color) = when {
        pause == CamPause.REST -> "Nghỉ" to WoodInks.bright
        hint != null -> hint to Warn
        run.phase == CamPhase.MOVING -> (if (run.job.drill.timed) "Đang giữ" else "Đang làm") to Moving
        run.phase == CamPhase.READY -> (enter ?: "Sẵn sàng") to Ready
        else -> (enter ?: "Vào tư thế") to WoodInks.bright
    }
    // Cỡ chữ lớn nhất mà câu còn nằm gọn trong chỗ trống, viết một dòng hoặc hai dòng.
    fun fit(lines: Int) = minOf(maxWidth.value * lines / (text.length * 0.58f), maxHeight.value / (lines * 1.3f))
    val size = maxOf(fit(1), fit(2)).coerceAtMost(40f)
    CapFont(1f) {
        Label(text, Type.Strong.copy(fontSize = size.sp, lineHeight = (size * 1.2f).sp), color, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, maxLines = 2, align = TextAlign.Center)
    }
}

/** Một con số trong hàng số: chữ nhỏ [name] ở trên, số to [value], phần sau dấu gạch nhỏ hơn. */
private class Figure(val value: String, val of: String = "", val name: String? = null, val part: Float = 1f)

/** Bề ngang của một chữ số so với cỡ chữ. */
private const val DIGIT = 0.6f

/** Số hiệp và số cái, lúc nghỉ thì là đồng hồ đếm ngược. */
@Composable
private fun CamCount(model: AppModel, run: CamRun, pause: CamPause, modifier: Modifier) = BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
    val goal = model.game.camGoal(run.job)
    val tally = model.game.camTally(run.job, model.today)
    val count = if (goal == null) run.count else tally.inSet(goal)
    val pop = remember { Animatable(1f) }
    LaunchedEffect(count) {
        if (count == 0 || model.device.calm) return@LaunchedEffect
        pop.snapTo(1.16f)
        pop.animateTo(1f, tween(260))
    }
    val unit = if (run.job.drill.timed) "giây" else null
    val figures = when {
        goal == null -> listOf(Figure("$count", name = unit))
        pause == CamPause.REST -> listOf(Figure(countdown(tally.restLeft(goal, model.tick)), part = 0.84f))
        goal.count == Count.MOI_CHAN -> tally.legs(goal).let { (left, right) -> listOf(Figure("$left", "/${goal.reps}", "trái", 0.72f), Figure("$right", "/${goal.reps}", "phải", 0.72f)) }
        else -> listOf(Figure("$count", "/${goal.reps}", unit))
    }
    val sets = goal?.let { "${tally.setNumber(it)}/${it.sets}" }
    // Cộng bề ngang mọi con số để chọn cỡ lớn nhất còn nằm gọn trong hàng.
    val span = figures.sumOf { ((it.value.length + it.of.length * OF) * DIGIT * it.part + GAP).toDouble() }.toFloat() + if (sets == null) 0f else sets.length * DIGIT * SETS
    val big = minOf(maxWidth.value * 0.97f / span, maxHeight.value * if (figures.any { it.name != null }) 0.78f else 0.96f, 170f)
    fun size(part: Float): TextStyle = Type.Number.copy(fontSize = (big * part).sp, lineHeight = (big * part).sp)
    CapFont(1f) {
        Row(
            Modifier.clearAndSetSemantics { contentDescription = countText(run.job.drill, goal, tally, count, pause, model) },
            Arrangement.spacedBy((big * GAP).dp), Alignment.CenterVertically,
        ) {
            if (sets != null) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Label("hiệp", size(0.21f), WoodInks.soft)
                Digits(sets, size(SETS), WoodInks.bright)
            }
            figures.forEach { f ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    f.name?.let { Label(it, size(0.2f), WoodInks.soft) }
                    Row {
                        Digits(f.value, size(f.part), if (pause == CamPause.REST) WoodInks.gold else WoodInks.bright, Modifier.alignByBaseline().graphicsLayer { scaleX = pop.value; scaleY = pop.value })
                        if (f.of.isNotEmpty()) Digits(f.of, size(f.part * OF), WoodInks.soft, Modifier.alignByBaseline())
                    }
                }
            }
        }
    }
}

/** Trong hàng số: cỡ của số hiệp, của phần sau dấu gạch, và khoảng hở, so với con số to nhất. */
private const val SETS = 0.38f
private const val OF = 0.42f
private const val GAP = 0.24f

private fun countText(drill: CamDrill, goal: SetGoal?, tally: CamTally, count: Int, pause: CamPause, model: AppModel): String {
    val unit = if (drill.timed) "giây" else "cái"
    if (goal == null) return "Đếm thử được $count $unit"
    val set = "${tally.setNumber(goal)} trên ${goal.sets}"
    if (pause == CamPause.REST) return "Nghỉ còn ${countdown(tally.restLeft(goal, model.tick))}, sau đó vào hiệp $set"
    if (goal.count != Count.MOI_CHAN) return "Hiệp $set, $count trên ${goal.reps} $unit"
    val (left, right) = tally.legs(goal)
    return "Hiệp $set, chân trái $left trên ${goal.reps} cái, chân phải $right trên ${goal.reps} cái"
}

@Composable
private fun CamKeys(model: AppModel, run: CamRun) = KeyRow(gap = 10.dp) {
    Key("Số đo", { run.numbers = !run.numbers }, finish = if (run.numbers) Finish.GOLD else Finish.OAK, icon = Icon.ANGLE, compact = true)
    if (run.job is CamJob.Trial) Key("Đếm lại", run::again, icon = Icon.BACK, compact = true)
    else Key("Không khỏe", { model.closeCamera(); model.sheet = Sheet.Sick }, finish = Finish.DARK, icon = Icon.SICK, compact = true)
}

/** Đủ một bài: báo việc vừa được xác nhận, hoặc còn mấy bài nữa mới đủ buổi. */
@Composable
private fun DrillEnd(model: AppModel, run: CamRun, done: CamStep.DrillDone) {
    val reply = done.reply
    val next = done.next
    val left = model.game.workouts(model.today).firstOrNull { next in it.drills }?.let { "Còn ${it.drills.size - it.done.size} bài nữa là đủ buổi ${it.routine.label}." }
    val good = reply?.accepted != false
    CamEnd(
        model, if (good) Dye.GREEN else Dye.GREY, if (good) Icon.CHECK else Icon.WARN, reply?.title ?: "Xong ${run.job.drill.label.lowercase()}",
        reply?.lines.orEmpty() + listOfNotNull(left),
    ) {
        if (next == null) Key("Xong", model::closeCamera, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CHECK)
        else {
            Key("Tới bài ${next.label}", { model.nextDrill(next) }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.NEXT)
            Key("Để sau", model::closeCamera, Modifier.fillMaxWidth(), compact = true)
        }
    }
}

/** Tập xong hoặc phải dừng: camera đã tắt, chỉ còn kết quả. */
@Composable
private fun CamEnd(model: AppModel, dye: Dye, icon: Icon, title: String, lines: List<String>, keys: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
) {
    BigSeal(dye, icon, drop = !model.device.calm)
    Heading(title, Type.Huge, maxLines = 3, align = TextAlign.Center)
    lines.forEach { Txt(it, Type.Lead, Ink.Text, align = TextAlign.Center) }
    Column(Modifier.widthIn(max = 360.dp), Arrangement.spacedBy(12.dp), content = keys)
}

/** Hình hướng dẫn phóng to, chạm đâu cũng thu lại. */
@Composable
private fun BigArt(run: CamRun) = BoxWithConstraints(
    Modifier.fillMaxSize().background(Color(0xE8100804)).clickable(remember { MutableInteractionSource() }, null) { run.big = false }
        .semantics { contentDescription = "Thu nhỏ hình hướng dẫn" },
    contentAlignment = Alignment.Center,
) {
    val room = maxHeight - 92.dp
    Plate(Modifier.widthIn(max = 560.dp)) {
        CycleArt(run.job.drill, Modifier.heightIn(max = room).align(Alignment.CenterHorizontally))
        Txt(run.job.drill.loopText, Type.Strong, Ink.Bright, Modifier.fillMaxWidth().padding(top = 6.dp), TextAlign.Center)
    }
}

// ---------------------------------------------------------------------------
// Vẽ hình và khung xương
// ---------------------------------------------------------------------------

/** Các đoạn xương bên trái, đánh số theo MediaPipe. Bên phải là số liền sau. */
private val SIDE = listOf(11 to 13, 13 to 15, 11 to 23, 23 to 25, 25 to 27, 27 to 31)
private val ACROSS = listOf(11 to 12, 23 to 24)

/** Vẽ trọn hình vào khung, camera trước thì soi gương. Bên đang đo vẽ đậm, bên kia vẽ mờ. [both] là đo cả hai bên. */
private fun DrawScope.body(shot: CamShot, phase: CamPhase, left: Boolean, both: Boolean) {
    val k = minOf(size.width / shot.image.width, size.height / shot.image.height)
    val wide = shot.image.width * k
    val tall = shot.image.height * k
    val from = Offset((size.width - wide) / 2, (size.height - tall) / 2)
    val color = when (phase) {
        CamPhase.READY -> Ready
        CamPhase.MOVING -> Moving
        else -> Idle
    }
    scale(if (shot.mirror) -1f else 1f, 1f) {
        drawImage(
            shot.image, dstOffset = IntOffset(from.x.roundToInt(), from.y.roundToInt()), dstSize = IntSize(wide.roundToInt(), tall.roundToInt()),
            filterQuality = FilterQuality.Low,
        )
        val joints = shot.body.joints
        if (joints.size > 32) {
            fun spot(i: Int) = joints[i].takeIf { it.seen >= 0.5f && it.inside }?.let { Offset(from.x + it.x * wide, from.y + it.y * tall) }
            fun draw(bones: List<Pair<Int, Int>>, near: Boolean) {
                val thick = (if (near) 6.dp else 3.5.dp).toPx()
                val ink = if (near) color else color.copy(alpha = 0.5f)
                bones.forEach { (a, b) ->
                    val p = spot(a) ?: return@forEach
                    val q = spot(b) ?: return@forEach
                    if (near) drawLine(Color.Black.copy(alpha = 0.55f), p, q, thick + 3.dp.toPx(), StrokeCap.Round)
                    drawLine(ink, p, q, thick, StrokeCap.Round)
                }
                bones.flatMap { listOf(it.first, it.second) }.toSet().forEach { i -> spot(i)?.let { drawCircle(ink, thick * 0.95f, it) } }
            }
            draw(SIDE.map { (a, b) -> if (left) a + 1 to b + 1 else a to b }, near = both)
            draw(ACROSS, near = both)
            draw(SIDE.map { (a, b) -> if (left) a to b else a + 1 to b + 1 }, near = true)
        }
    }
    // Viền cả hình cùng màu với khung xương, đứng xa vẫn nhận ra.
    val edge = 5.dp.toPx()
    drawRect(color.copy(alpha = if (phase == CamPhase.READY || phase == CamPhase.MOVING) 1f else 0.35f), from + Offset(edge / 2, edge / 2), Size(wide - edge, tall - edge), style = Stroke(edge))
}

/** Chờ hình đầu tiên lâu hơn mức này thì coi như camera không chạy. */
private const val SLOW_MS = 9000L

/** Lời nhắc đổi chân ở lại chừng này. */
private const val SWAP_MS = 3500L

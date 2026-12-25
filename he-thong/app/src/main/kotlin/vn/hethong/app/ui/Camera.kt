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
import vn.hethong.core.CamJob
import vn.hethong.core.CamPause
import vn.hethong.core.CamPhase
import vn.hethong.core.CamStep
import vn.hethong.core.CamTally
import vn.hethong.core.RepCounter
import vn.hethong.core.Reply
import vn.hethong.core.SetGoal
import vn.hethong.core.camGoal
import vn.hethong.core.camTally

/** Màu khung xương và lời nhắc trên nền tối: xanh là đang ở tư thế bắt đầu, cam là đang làm một cái. */
private val Ready = Color(0xFF6FE07C)
private val Moving = Color(0xFFFF9A2E)
private val Warn = Color(0xFFFFD75E)
private val Idle = Color(0xFFE9E2D2)

/** Số đo của bộ đếm, hiện khi bấm Số đo: thấy đếm sai thì chụp màn hình lại là biết sai ở đâu. */
data class Gauge(val angle: Int? = null, val back: Int? = null, val lowest: Int? = null, val why: String? = null, val left: Boolean = false, val rate: Int = 0)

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

    /** Đủ bài: câu trả lời của luật chơi. */
    var done: Reply? by mutableStateOf(null)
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

    /** Camera vừa đưa một hình. */
    fun see(model: AppModel, next: CamShot) {
        if (over) return
        failed = null
        shot = next
        pace(next.body.ms)
        // Đang nghỉ thì không xem dáng người: đi lại, uống nước không bị nhắc và không bị đếm.
        if (pause(model) == CamPause.REST) counter.restart() else if (counter.see(next.body)) counted(model)
        phase = counter.phase
        hint = counter.hint
        count = counter.count
        gauge = Gauge(counter.angle, counter.back, counter.lowest, counter.why, counter.left, rate)
    }

    private fun counted(model: AppModel) {
        when (val step = model.countRep(job)) {
            CamStep.Rep -> model.beep(Beep.REP)
            CamStep.SetDone -> model.beep(Beep.SET)
            is CamStep.AllDone -> {
                model.beep(Beep.SET)
                done = step.reply
            }
            is CamStep.Stopped -> stopped = step.why
        }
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
        val reply = run.done
        val why = run.stopped
        val high = maxHeight
        val side = (maxWidth * 0.4f).coerceIn(210.dp, 380.dp)
        when {
            reply != null -> CamEnd(model, if (reply.accepted) Dye.GREEN else Dye.GREY, if (reply.accepted) Icon.CHECK else Icon.WARN, reply.title, reply.lines, "Xong")
            why != null -> CamEnd(model, Dye.GREY, Icon.PAUSE, "Dừng tập", listOf(why), "Đóng")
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
    Canvas(Modifier.fillMaxSize().semantics { contentDescription = "Hình từ camera" }) { run.shot?.let { body(it, run.phase, run.gauge.left) } }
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
    val back = if (run.job.drill.straight != null) "\nLưng: ${g.back.degrees()}" else ""
    Column(modifier.widthIn(max = 210.dp).background(Color.Black.copy(alpha = 0.66f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 7.dp)) {
        Txt("${run.job.drill.jointLabel}: ${g.angle.degrees()}$back\nThấp nhất: ${g.lowest.degrees()}", Type.Strong, WoodInks.bright)
        Txt("Đo bên ${if (g.left) "trái" else "phải"}, ${g.rate} hình mỗi giây", Type.Small, WoodInks.text)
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
        run.phase == CamPhase.MOVING -> "Đang làm" to Moving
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
    val big = minOf(maxWidth.value * 0.4f, maxHeight.value * 0.96f, 170f)
    fun figure(part: Float): TextStyle = Type.Number.copy(fontSize = (big * part).sp, lineHeight = (big * part).sp)
    CapFont(1f) {
        Row(
            Modifier.clearAndSetSemantics { contentDescription = countText(goal, tally, count, pause, model) },
            Arrangement.spacedBy((big * 0.24f).dp), Alignment.CenterVertically,
        ) {
            if (goal != null) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Label("hiệp", figure(0.21f), WoodInks.soft)
                Digits("${tally.setNumber(goal)}/${goal.sets}", figure(0.38f), WoodInks.bright)
            }
            if (goal != null && pause == CamPause.REST) {
                Digits(countdown(tally.restLeft(goal, model.tick)), figure(0.84f), WoodInks.gold)
            } else {
                Row {
                    Digits("$count", figure(1f), WoodInks.bright, Modifier.alignByBaseline().graphicsLayer { scaleX = pop.value; scaleY = pop.value })
                    if (goal != null) Digits("/${goal.reps}", figure(0.42f), WoodInks.soft, Modifier.alignByBaseline())
                }
            }
        }
    }
}

private fun countText(goal: SetGoal?, tally: CamTally, count: Int, pause: CamPause, model: AppModel): String = when {
    goal == null -> "Đếm thử được $count cái"
    pause == CamPause.REST -> "Nghỉ còn ${countdown(tally.restLeft(goal, model.tick))}, sau đó vào hiệp ${tally.setNumber(goal)} trên ${goal.sets}"
    else -> "Hiệp ${tally.setNumber(goal)} trên ${goal.sets}, $count trên ${goal.reps} cái"
}

@Composable
private fun CamKeys(model: AppModel, run: CamRun) = KeyRow(gap = 10.dp) {
    Key("Số đo", { run.numbers = !run.numbers }, finish = if (run.numbers) Finish.GOLD else Finish.OAK, icon = Icon.ANGLE, compact = true)
    if (run.job is CamJob.Trial) Key("Đếm lại", run::again, icon = Icon.BACK, compact = true)
    else Key("Không khỏe", { model.closeCamera(); model.sheet = Sheet.Sick }, finish = Finish.DARK, icon = Icon.SICK, compact = true)
}

/** Tập xong hoặc phải dừng: camera đã tắt, chỉ còn kết quả. */
@Composable
private fun CamEnd(model: AppModel, dye: Dye, icon: Icon, title: String, lines: List<String>, key: String) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
) {
    BigSeal(dye, icon, drop = !model.device.calm)
    Heading(title, Type.Huge, maxLines = 3, align = TextAlign.Center)
    lines.forEach { Txt(it, Type.Lead, Ink.Text, align = TextAlign.Center) }
    Key(key, model::closeCamera, Modifier.widthIn(max = 360.dp).fillMaxWidth(), Finish.GOLD, if (dye == Dye.GREEN) Icon.CHECK else null)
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
        Txt("Đi hết 1 vòng này tính 1 cái.", Type.Strong, Ink.Bright, Modifier.fillMaxWidth().padding(top = 6.dp), TextAlign.Center)
    }
}

// ---------------------------------------------------------------------------
// Vẽ hình và khung xương
// ---------------------------------------------------------------------------

/** Các đoạn xương bên trái, đánh số theo MediaPipe. Bên phải là số liền sau. */
private val SIDE = listOf(11 to 13, 13 to 15, 11 to 23, 23 to 25, 25 to 27, 27 to 31)
private val ACROSS = listOf(11 to 12, 23 to 24)

/** Vẽ trọn hình vào khung, camera trước thì soi gương. Bên đang đo vẽ đậm, bên kia vẽ mờ. */
private fun DrawScope.body(shot: CamShot, phase: CamPhase, left: Boolean) {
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
            draw(SIDE.map { (a, b) -> if (left) a + 1 to b + 1 else a to b }, near = false)
            draw(ACROSS, near = false)
            draw(SIDE.map { (a, b) -> if (left) a to b else a + 1 to b + 1 }, near = true)
        }
    }
    // Viền cả hình cùng màu với khung xương, đứng xa vẫn nhận ra.
    val edge = 5.dp.toPx()
    drawRect(color.copy(alpha = if (phase == CamPhase.READY || phase == CamPhase.MOVING) 1f else 0.35f), from + Offset(edge / 2, edge / 2), Size(wide - edge, tall - edge), style = Stroke(edge))
}

/** Chờ hình đầu tiên lâu hơn mức này thì coi như camera không chạy. */
private const val SLOW_MS = 9000L

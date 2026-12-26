package vn.hethong.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import vn.hethong.app.platform.picture
import vn.hethong.app.platform.safeArea
import vn.hethong.app.ui.craft.*
import vn.hethong.core.*

/** Màn chính: nút ngày ở giữa, cấp, và đúng một ô cho việc nên làm ngay. Mọi thứ nằm vừa màn hình nên không có phần cuộn. */
@Composable
fun HomeScreen(model: AppModel) {
    val today = model.today
    val phase = model.phase
    val title = "${today.weekdayText()} ${today.dayMonth()}"
    val clock = clockText(model.now.minute)
    val safe = safeArea()
    val way = LocalLayoutDirection.current
    val wide = LocalWide.current > LocalTall.current && LocalWide.current >= 560f
    // Ít chỗ thì chữ quanh dấu sáp ngắn lại để con dấu còn đủ to mà bấm.
    val short = wide || LocalTight.current || LocalTall.current < 700f
    Box(
        // Xoay ngang thì thanh điều hướng và tai thỏ nằm ở hai bên, phải chừa ra kẻo đè lên phím hồ sơ.
        Modifier.fillMaxSize().padding(
            start = safe.calculateStartPadding(way) + 16.dp, end = safe.calculateEndPadding(way) + 16.dp,
            top = safe.calculateTopPadding() + (if (wide) 8.dp else 12.dp), bottom = safe.calculateBottomPadding() + (if (wide) 78.dp else 104.dp),
        ),
        contentAlignment = Alignment.TopCenter,
    ) {
        StillLayout(
            wide, Modifier.widthIn(max = if (wide) 980.dp else WIDE).fillMaxSize(),
            top = { if (wide) TopRow(title, clock, Type.Title, trailing = {}) else TopRow(title, clock, if (short) Type.Title else Type.Large) },
            seal = { DayButton(model, phase, short) },
            level = {
                if (wide) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                    LevelLine(model.game.xp, Modifier.weight(1f))
                    ProfileKey()
                } else LevelLine(model.game.xp)
            },
            plate = { StagePlates(model, phase) { NowPlate(model, phase) } },
        )
    }
}

/**
 * Xếp màn chính vừa khít chỗ đang có. Dấu sáp nhận phần còn trống nên to nhỏ theo máy, tờ giấy giữ đủ cỡ chữ;
 * máy quá thấp hoặc chữ phóng quá to thì cả hai cùng nhường nhau. [wide] = xoay ngang: dấu sáp bên trái, việc bên phải.
 */
@Composable
private fun StillLayout(
    wide: Boolean, modifier: Modifier, top: @Composable () -> Unit, seal: @Composable () -> Unit, level: @Composable () -> Unit, plate: @Composable () -> Unit,
) = Layout(
    content = {
        Box { top() }
        Box(contentAlignment = Alignment.Center) { seal() }
        Box { level() }
        Box(Modifier.shrinkToFit(if (wide) 0.dp else 124.dp)) { plate() }
    },
    modifier,
) { (topItem, sealItem, levelItem, plateItem), limits ->
    val gap = (if (wide) 10.dp else 16.dp).roundToPx()
    val high = limits.maxHeight
    // Xoay ngang thì chừa khoảng giữa cho dấu sáp nhô lên của thanh dưới.
    val middle = if (wide) 96.dp.roundToPx() else 0
    val left = if (wide) (limits.maxWidth - middle) * 2 / 5 else limits.maxWidth
    val right = if (wide) limits.maxWidth - middle - left else limits.maxWidth
    val head = topItem.measure(Constraints.fixedWidth(left))
    val rank = levelItem.measure(Constraints.fixedWidth(right))
    val above = rank.height + gap + if (wide) 0 else head.height + 2 * gap
    val sheet = plateItem.measure(Constraints(right, right, 0, (high - above).coerceAtLeast(0)))
    val space = if (wide) high - head.height - gap else high - above - sheet.height
    val face = sealItem.measure(Constraints.fixed(left, space.coerceAtLeast(0)))
    layout(limits.maxWidth, high) {
        head.place(0, 0)
        // Chỗ còn lại quá hẹp thì để riêng cho tờ giấy.
        if (space >= 56.dp.roundToPx()) face.place(0, head.height + gap)
        val x = limits.maxWidth - right
        val y = if (wide) ((high - rank.height - gap - sheet.height) / 2).coerceAtLeast(0) else head.height + gap + face.height + gap
        rank.place(x, y)
        sheet.place(x, y + rank.height + gap)
    }
}

/**
 * Cao quá chỗ cho phép thì thu nhỏ đều cả tờ cho vừa, không cắt và không cuộn. Cố chừa [spare] cho dấu sáp,
 * nhưng chữ đã phải nhỏ còn 4/5 mà vẫn thiếu chỗ thì lấy tiếp phần của dấu sáp.
 */
private fun Modifier.shrinkToFit(spare: Dp) = layout { item, limits ->
    val face = item.measure(limits.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val whole = if (limits.hasBoundedHeight) limits.maxHeight.toFloat() / face.height.coerceAtLeast(1) else 1f
    val k = maxOf(whole - spare.toPx() / face.height.coerceAtLeast(1), minOf(0.8f, whole)).coerceIn(0f, 1f)
    layout(face.width, (face.height * k).roundToInt()) {
        face.placeWithLayer(0, 0) {
            scaleX = k
            scaleY = k
            transformOrigin = TransformOrigin(0.5f, 0f)
        }
    }
}

/** Tờ giấy theo giai đoạn của ngày: chưa bắt đầu, cần tổng kết bù, có khoảng trống, hoặc [otherwise] khi chơi bình thường. */
@Composable
fun StagePlates(model: AppModel, phase: Phase, otherwise: @Composable () -> Unit) = when (phase) {
    is Phase.Waiting -> Plate(title = "Chưa bắt đầu") { Txt("Ngày 1 là ${phase.start.weekdayText()} ${phase.start.dayMonth()}. Tối nay chuẩn bị đồ ăn sáng và ngủ sớm.") }
    is Phase.CatchUp -> Plate(title = phase.head) { CatchUpBody(model, phase) }
    is Phase.Gap -> GapPlate(model, phase)
    else -> otherwise()
}

// ---------------------------------------------------------------------------
// Nút ngày
// ---------------------------------------------------------------------------

/** Dấu sáp lớn mang số ngày. Vòng ngoài là số việc đã xong. Bấm vào thì làm đúng bước tiếp theo của ngày. */
@OptIn(ExperimentalTextApi::class)
@Composable
private fun DayButton(model: AppModel, phase: Phase, short: Boolean) {
    val s = model.game
    val today = model.today
    val need = s.missions(today).filter { it.required }
    val done = need.count { it.mark == Mark.DONE }
    val day = if (phase is Phase.CatchUp) s.dayNumber(phase.date) else s.dayNumber(today)
    val report = s.record(today)?.report
    val dye = when {
        phase == Phase.Unopened || phase is Phase.CatchUp -> Dye.RED
        phase == Phase.Closed -> if (report?.perfect == true) Dye.COIN else Dye.GREEN
        phase == Phase.Running -> Dye.GOLD
        else -> Dye.GREY
    }
    // Giờ máy bị vặn lùi thì mọi mốc giờ đều sai, phải báo trước mọi câu khác.
    val wrongClock = s.clockTurnedBack(model.now)
    val hint = when {
        wrongClock -> "Giờ điện thoại đang lùi, bật lại giờ tự động trong cài đặt máy"
        phase == Phase.Unopened -> "Bấm để mở ngày $day"
        phase is Phase.CatchUp -> "Bấm để tổng kết ngày $day"
        phase == Phase.Closed -> if (report?.perfect == true) "Ngày hoàn hảo, bấm để xem lại" else "Đã tổng kết, bấm để xem lại"
        phase == Phase.Running -> "Xong $done trên ${need.size} việc" + if (short) "" else ", bấm để xem nhiệm vụ"
        phase is Phase.Waiting -> "Bắt đầu ${phase.start.dayMonth()}"
        else -> "Trả lời câu hỏi bên dưới"
    }
    val seals = picture(Picture.SEALS)
    val measurer = rememberTextMeasurer()
    val part by animateFloatAsState(if (need.isEmpty()) 0f else done.toFloat() / need.size, spring(dampingRatio = 0.8f, stiffness = 60f))
    val glow = remember { Animatable(0f) }
    LaunchedEffect(phase) {
        if (phase != Phase.Unopened || model.device.calm) glow.snapTo(0f)
        else glow.animateTo(1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse))
    }
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val press by animateFloatAsState(if (down) 1f else 0f, tween(if (down) 40 else 170))
    val tap = LocalTap.current
    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        Canvas(
            Modifier.weight(1f, fill = false).sizeIn(maxWidth = 236.dp, maxHeight = 236.dp).aspectRatio(1f, matchHeightConstraintsFirst = true).clickable(source, null, role = Role.Button) {
                tap()
                when {
                    phase == Phase.Unopened -> model.act { openDay() }
                    phase is Phase.CatchUp -> model.open(Page.Night)
                    phase == Phase.Closed && report != null -> model.open(Page.Report(report))
                    else -> model.show(Tab.QUESTS)
                }
            }.semantics { contentDescription = "Ngày $day. $hint" },
        ) {
            // Mọi bề dày co giãn cùng con dấu, lấy cỡ 224 làm chuẩn.
            val unit = size.minDimension / 224f
            if (unit * 224f < 24.dp.toPx()) return@Canvas
            val r = 103f * unit
            if (glow.value > 0f) for (i in 1..4) drawCircle(Color(0xFFF2B84B).copy(alpha = 0.09f * glow.value), r + i * 3.2f * unit, center)
            ring(center, r - 4f * unit, 13f * unit, part, Dye.GREEN, need.size)
            val inner = 82f * unit * (1f - 0.035f * press)
            seal(seals, dye, center, inner)
            // Chữ vẽ theo cỡ con dấu, không theo cỡ chữ của máy, để không tràn ra mép.
            val px = inner / 82f / density / fontScale
            val number = "$day"
            val big = measurer.measure(AnnotatedString(number), Type.Giant.copy(fontSize = ((if (number.length > 3) 44f else 60f) * px).sp, lineHeight = (64f * px).sp))
            val small = measurer.measure(AnnotatedString("Ngày"), Type.Title.copy(fontSize = (27f * px).sp, lineHeight = (30f * px).sp))
            val k = inner / 82f
            fun put(t: androidx.compose.ui.text.TextLayoutResult, foot: Float) {
                val at = Offset(center.x - t.size.width / 2f, center.y + foot * k - t.firstBaseline)
                drawText(t, Color.Black.copy(alpha = 0.4f), at + Offset(0f, 1.6f * k))
                drawText(t, dye.mark, at)
            }
            put(small, -20f)
            put(big, 33f)
        }
        Spacer(Modifier.height(6.dp))
        CapFont(1.12f) { Label(hint, Type.Label, if (wrongClock) Ink.Red else if (phase == Phase.Unopened || phase is Phase.CatchUp) Ink.Gold else Ink.Soft, maxLines = 2, align = TextAlign.Center) }
    }
}

/** Một dòng cấp số, cấp chữ và thanh kinh nghiệm. */
@Composable
fun LevelLine(xp: Int, modifier: Modifier = Modifier) {
    val level = levelForXp(xp)
    val rank = Rank.ofLevel(level)
    val from = xpForLevel(level)
    val to = xpForLevel(level + 1)
    CapFont(1.12f) { Row(modifier.fillMaxWidth(), Arrangement.spacedBy(13.dp), Alignment.CenterVertically) {
        LetterSeal(rank.letter, rank.dye, if (LocalWide.current < 350f) 44.dp else 54.dp, Modifier.semantics { contentDescription = "Cấp bậc ${rank.letter}" })
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Heading("Cấp $level", if (LocalWide.current < 350f) Type.Head else Type.Title, Modifier.weight(1f))
                Digits("${xp.grouped()} / ${to.grouped()} XP", Type.Label, Ink.Soft)
            }
            Spacer(Modifier.height(4.dp))
            ProgressRail(((xp - from).toFloat() / (to - from)).coerceIn(0f, 1f), dye = Dye.GREEN, height = 17.dp, marks = 10)
        }
    } }
}

/** Tấm báo có biểu tượng, dùng cho cảnh báo. */
@Composable
fun Notice(icon: Icon, title: String, text: String, tone: Tone = Tone.WARN) {
    Plate {
        val ink = Ink.of(tone)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Glyph(icon, ink, 26.dp)
            Column(Modifier.weight(1f)) {
                Label(title, Type.Head, ink, maxLines = 3)
                Txt(text, Type.Body)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Bây giờ
// ---------------------------------------------------------------------------

@Composable
private fun NowPlate(model: AppModel, phase: Phase) {
    val s = model.game
    val session = s.studySession()
    val challenge = s.challenge?.takeIf { !it.finished }
    when {
        challenge != null -> Plate(title = "Thử thách ${challenge.type.label}", note = "Ải ${challenge.gate}/${challenge.type.gates}") {
            Digits(countdown(challenge.leftMs(model.tick)), Type.Huge, color = Ink.Bright)
            Spacer(Modifier.height(12.dp))
            Key("Vào thử thách", { model.open(Page.ChallengePlay) }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.BOLT)
        }
        session != null -> Plate(title = session.doing, note = session.subjectText) {
            SessionClock(session, model.tick)
            Spacer(Modifier.height(14.dp))
            Key("Mở buổi đang làm", { model.go(if (session.penaltyId != null) Go.PenaltyInfo(session.penaltyId!!) else Go.Study) }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.BOOKOPEN)
        }
        phase == Phase.Unopened -> Plate(title = "Hôm nay chưa mở hệ thống") { OpenBody(model) }
        phase == Phase.Closed -> ClosedPlate(model)
        else -> NextPlate(model, s.nextUps(model.now))
    }
}

/** Đang làm gì, gọi theo loại buổi. Tên môn nằm ở dòng dưới. */
private val Session.doing: String
    get() = when (kind) {
        SessionKind.HOC -> "Đang học chính"
        SessionKind.MON_PHU -> "Đang học môn phụ"
        SessionKind.MEDIA -> "Đang làm media"
        SessionKind.HOAN -> "Đang làm việc hoãn"
        SessionKind.VUNG_PHAT -> "Đang học bù"
        SessionKind.THE_PHAT, SessionKind.MAN_HINH -> "Đang làm hình phạt"
    }

val Session.subjectText: String get() = if (topic.isEmpty()) subject.label else if (penaltyId != null) topic else "${subject.label} – $topic"

/** Phút:giây còn lại hoặc đã trôi qua. */
fun countdown(ms: Long): String {
    val total = (ms.coerceAtLeast(0) + 999) / 1000
    return clock(total)
}

fun clock(seconds: Long): String {
    val h = seconds / 3600
    val m = seconds / 60 % 60
    val s = seconds % 60
    return if (h > 0) "$h:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}" else "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
}

/** Đồng hồ của một buổi: thời gian đã làm và thanh tới mốc được nộp. */
@Composable
fun SessionClock(session: Session, tick: Moment) {
    val ms = session.elapsedMs(tick)
    val need = session.minMinutes * 60_000L
    val ready = ms >= need
    Row(verticalAlignment = Alignment.Bottom) {
        Digits(clock(ms / 1000), Type.Huge, color = Ink.Bright)
        Spacer(Modifier.width(12.dp))
        Label(if (ready) "đủ ${session.minMinutes} phút" else "xong từ ${clockText(session.readyAt(tick).minute)}", Type.Label, if (ready) Ink.Ok else Ink.Soft, Modifier.weight(1f).padding(bottom = 9.dp), maxLines = 2)
    }
    Spacer(Modifier.height(6.dp))
    ProgressRail((ms.toFloat() / need).coerceIn(0f, 1f), dye = if (ready) Dye.GREEN else Dye.GOLD)
}

/** Phần mở ngày, dùng chung cho màn chính và khung việc hôm nay. */
@Composable
fun OpenBody(model: AppModel) {
    val s = model.game
    val now = model.now
    val late = s.overdueMissions(now.date, now.minute)
    if (late.isEmpty()) Txt("Mở ngày để nhận nhiệm vụ. Mọi mốc giờ tính theo giờ thật của máy.")
    else Txt("Mở lúc ${clockText(now.minute)} thì bỏ qua: ${late.joinToString(", ") { it.spoken }}. Các việc này không tính lỗi.")
    Spacer(Modifier.height(14.dp))
    Key("Mở ngày ${s.dayNumber(now.date)}", { model.act { openDay() } }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.BOLT)
}

@Composable
private fun ClosedPlate(model: AppModel) {
    val s = model.game
    val report = s.record(model.today)?.report ?: return
    val day = s.plan.day(model.today)
    val next = model.today.plusDays(1)
    Plate(title = if (report.perfect) "Ngày hoàn hảo" else "Đã tổng kết lúc ${clockText(report.closedAt)}") {
        Txt("Ngủ lúc ${clockText(day.sleep)}. Mai là ${next.weekdayText()}, dậy ${clockText(s.plan.day(next).wake)}.")
        if (report.underfed) Txt("Hôm nay còn thiếu năng lượng. Ăn thêm 1 bữa nhẹ trước khi ngủ, ví dụ sữa và chuối.", color = Ink.Gold)
        Spacer(Modifier.height(14.dp))
        KeyRow {
            Key("Xem tổng kết", { model.open(Page.Report(report)) }, compact = true)
            if (report.underfed) Key("Ăn bù", { model.sheet = Sheet.Extra }, compact = true, icon = Icon.MEAL)
        }
    }
}

private val NextUp.icon: Icon
    get() = when (mission) {
        MissionId.CAN -> Icon.SCALE
        MissionId.HOC, MissionId.MON_PHU, MissionId.MEDIA -> Icon.BOOK
        MissionId.TIENG_ANH -> Icon.ENGLISH
        MissionId.VAN_DONG -> Icon.BARBELL
        MissionId.CUOI_NGAY -> Icon.MOON
        null -> Icon.CARD
        else -> Icon.MEAL
    }

private val NextUp.action: String
    get() = when (mission) {
        null -> "Làm hình phạt"
        MissionId.HOC, MissionId.MON_PHU -> "Bắt đầu học"
        MissionId.CAN -> "Ghi cân nặng"
        MissionId.CUOI_NGAY -> "Tổng kết ngày"
        MissionId.TIENG_ANH -> "Ghi Tiếng Anh"
        MissionId.VAN_DONG -> if ((go as? Go.Move)?.train == true) "Vào tập" else "Ghi vận động"
        else -> "Ghi ${mission?.meal?.spoken}"
    }

@Composable
private fun NextPlate(model: AppModel, list: List<NextUp>) {
    val first = list.firstOrNull() ?: return
    val head = when (first.state) {
        NextUp.State.LIVE -> "Bây giờ"
        NextUp.State.LATE -> "Còn thiếu"
        NextUp.State.SOON -> "Sắp tới"
    }
    val nightEarly = first.mission == MissionId.CUOI_NGAY && first.state == NextUp.State.SOON
    Plate {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label(head, Type.Label, if (first.state == NextUp.State.LATE) Ink.Red else Ink.Gold)
                Heading(first.title, Type.Large, maxLines = 2)
                Txt(first.detail, Type.Small, Ink.Soft)
            }
            Glyph(first.icon, Ink.Soft, 34.dp)
        }
        Spacer(Modifier.height(14.dp))
        if (nightEarly) {
            Txt("Mọi việc đã xong. Tổng kết mở từ ${clockText(model.game.nightOpensAt(model.today))}.", Type.Body)
        } else {
            Key(first.action, { model.go(first.go) }, Modifier.fillMaxWidth(), if (first.state == NextUp.State.SOON) Finish.OAK else Finish.GOLD, first.icon)
        }
        // Việc khác cũng làm được ngay. Hình phạt thì đã có chỗ riêng ở màn Nhiệm vụ. Máy thấp thì để chỗ cho dấu sáp.
        val more = if (LocalTight.current || LocalTall.current < 700f) emptyList() else list.drop(1).filter { it.state != NextUp.State.SOON && it.mission != null }.take(2)
        if (more.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            KeyRow { more.forEach { up -> Key(up.title, { model.go(up.go) }, compact = true, icon = up.icon) } }
        }
    }
}

// ---------------------------------------------------------------------------
// Ngày cũ chưa tổng kết, khoảng trống
// ---------------------------------------------------------------------------

internal val Phase.CatchUp.head: String get() = "Chưa tổng kết ${date.weekdayText()} ${date.dayMonth()}"

/** Phần tổng kết bù, dùng chung cho màn chính và khung việc hôm nay. */
@Composable
fun CatchUpBody(model: AppModel, p: Phase.CatchUp) {
    Txt(
        (if (p.late) "Đã quá hạn 23:59 nên tính thêm 1 lỗi. " else "") +
            "Tổng kết ngày này trước, rồi mới ghi được việc hôm nay." + if (p.left > 1) " Còn ${p.left} ngày cần tổng kết." else "",
    )
    Spacer(Modifier.height(14.dp))
    Key("Tổng kết ngày ${p.date.dayMonth()}", { model.open(Page.Night) }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.MOON)
}

@Composable
private fun GapPlate(model: AppModel, p: Phase.Gap) {
    val last = p.from.plusDays(p.days - 1L)
    Plate(title = "${p.days} ngày liền không có ghi nhận") {
        Txt("Từ ${p.from.dayMonth()} đến ${last.dayMonth()} bạn có chơi không? Không chơi thì hạn phạt dời lại, không tính lỗi. Có chơi mà quên ghi thì tổng kết bù, mỗi ngày thêm 1 lỗi.")
        Spacer(Modifier.height(14.dp))
        KeyRow {
            Key("Không chơi", { model.act { answerGap(false) } }, finish = Finish.GOLD)
            Key("Có chơi", { model.act { answerGap(true) } })
        }
    }
}

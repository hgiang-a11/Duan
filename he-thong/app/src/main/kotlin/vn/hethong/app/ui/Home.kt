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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.hethong.app.platform.picture
import vn.hethong.app.ui.craft.*
import vn.hethong.core.*

/** Màn chính: nút ngày ở giữa, việc nên làm ngay ở dưới. */
@Composable
fun HomeScreen(model: AppModel) {
    val s = model.game
    val now = model.now
    val today = model.today
    val phase = model.phase
    TabFrame("${today.weekdayText()} ${today.dayMonth()}", clockText(now.minute)) {
        DayButton(model, phase)
        LevelLine(s)
        if (s.clockTurnedBack(now)) {
            Notice(Icon.CLOCK, "Giờ điện thoại đang lùi", "Giờ máy sớm hơn lần mở trước. Chỉnh lại giờ tự động trong cài đặt điện thoại để Hệ thống tính đúng.")
        }
        StagePlates(model, phase) { NowPlate(model, phase) }
        if (s.rewardsWaiting > 0) {
            Plate(title = "Thưởng lên cấp", trailing = { Tag("×${s.rewardsWaiting}", Ink.Gold) }) {
                Key("Chọn 1 thẻ", { model.sheet = Sheet.Reward }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.GIFT)
            }
        }
        val warnings = s.debtWarnings()
        if (warnings.isNotEmpty()) Notice(Icon.WARN, "Nợ phạt sắp chạm trần", warnings.joinToString("\n") { it.replaceFirstChar(Char::uppercase) } + "\nChạm trần là mở Vùng trừng phạt.")
    }
}

/** Nội dung theo giai đoạn của ngày: chưa bắt đầu, cần tổng kết bù, có khoảng trống, hoặc [else] khi chơi bình thường. */
@Composable
fun StagePlates(model: AppModel, phase: Phase, otherwise: @Composable () -> Unit) = when (phase) {
    is Phase.Waiting -> Plate(title = "Chưa bắt đầu") { Txt("Ngày 1 là ${phase.start.weekdayText()} ${phase.start.dayMonth()}. Tối nay chuẩn bị đồ ăn sáng và ngủ sớm.") }
    is Phase.CatchUp -> CatchUpPlate(model, phase)
    is Phase.Gap -> GapPlate(model, phase)
    else -> otherwise()
}

// ---------------------------------------------------------------------------
// Nút ngày
// ---------------------------------------------------------------------------

/** Dấu sáp lớn mang số ngày. Vòng ngoài là số việc đã xong. Bấm vào thì làm đúng bước tiếp theo của ngày. */
@OptIn(ExperimentalTextApi::class)
@Composable
private fun DayButton(model: AppModel, phase: Phase) {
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
    val hint = when {
        phase == Phase.Unopened -> "Bấm để mở ngày $day"
        phase is Phase.CatchUp -> "Bấm để tổng kết ngày $day"
        phase == Phase.Closed -> if (report?.perfect == true) "Ngày hoàn hảo, bấm để xem lại" else "Đã tổng kết, bấm để xem lại"
        phase == Phase.Running -> "Xong $done trên ${need.size} việc, bấm để xem nhiệm vụ"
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
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.size(224.dp).clickable(source, null, role = Role.Button) {
                tap()
                when {
                    phase == Phase.Unopened -> model.act { openDay() }
                    phase is Phase.CatchUp -> model.open(Page.Night)
                    phase == Phase.Closed && report != null -> model.open(Page.Report(report))
                    else -> model.show(Tab.QUESTS)
                }
            }.semantics { contentDescription = "Ngày $day. $hint" },
        ) {
            val r = size.minDimension / 2 - 9.dp.toPx()
            if (glow.value > 0f) for (i in 1..4) drawCircle(Color(0xFFF2B84B).copy(alpha = 0.09f * glow.value), r + i * 3.2.dp.toPx(), center)
            ring(center, r - 4.dp.toPx(), 13.dp.toPx(), part, Dye.GREEN, need.size)
            val inner = (r - 21.dp.toPx()) * (1f - 0.035f * press)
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
        Label(hint, Type.Label, if (phase == Phase.Unopened || phase is Phase.CatchUp) Ink.Gold else Ink.Soft, maxLines = 2)
    }
}

/** Một dòng cấp số, cấp chữ và thanh kinh nghiệm. */
@Composable
fun LevelLine(s: GameState, modifier: Modifier = Modifier) {
    val from = xpForLevel(s.level)
    val to = xpForLevel(s.level + 1)
    CapFont(1.12f) { Row(modifier.fillMaxWidth(), Arrangement.spacedBy(13.dp), Alignment.CenterVertically) {
        LetterSeal(s.rank.letter, s.rank.dye, if (LocalWide.current < 350f) 44.dp else 54.dp, Modifier.semantics { contentDescription = "Cấp bậc ${s.rank.letter}" })
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Heading("Cấp ${s.level}", if (LocalWide.current < 350f) Type.Head else Type.Title, Modifier.weight(1f))
                Digits("${s.xp.grouped()} / ${to.grouped()} XP", Type.Label, Ink.Soft)
            }
            Spacer(Modifier.height(4.dp))
            ProgressRail(((s.xp - from).toFloat() / (to - from)).coerceIn(0f, 1f), dye = Dye.GREEN, height = 17.dp, marks = 10)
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
    val screen = s.session(SessionKind.MAN_HINH)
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
        phase == Phase.Unopened -> OpenPlate(model)
        phase == Phase.Closed -> ClosedPlate(model)
        else -> NextPlate(model, s.nextUps(model.now))
    }
    if (screen != null) {
        Plate(title = "Đang cắt màn hình") {
            SessionClock(screen, model.tick)
            Spacer(Modifier.height(12.dp))
            Key("Mở thẻ phạt", { screen.penaltyId?.let { model.open(Page.PenaltyWork(it)) } }, Modifier.fillMaxWidth(), compact = true)
        }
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
        SessionKind.THE_PHAT, SessionKind.MAN_HINH -> "Đang làm thẻ phạt"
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
        Label(if (ready) "đủ ${session.minMinutes} phút" else "xong từ ${clockText(session.readyAt(tick).minute)}", Type.Label, if (ready) Ink.Ok else Ink.Soft, Modifier.padding(bottom = 9.dp))
    }
    Spacer(Modifier.height(6.dp))
    ProgressRail((ms.toFloat() / need).coerceIn(0f, 1f), dye = if (ready) Dye.GREEN else Dye.GOLD)
}

@Composable
fun OpenPlate(model: AppModel) {
    val s = model.game
    val now = model.now
    val late = s.overdueMissions(now.date, now.minute)
    Plate(title = "Hôm nay chưa mở hệ thống") {
        if (late.isEmpty()) Txt("Mở ngày để nhận nhiệm vụ. Mọi mốc giờ tính theo giờ thật của máy.")
        else Txt("Mở lúc ${clockText(now.minute)} thì bỏ qua: ${late.joinToString(", ") { it.spoken }}. Các việc này không tính lỗi.")
        Spacer(Modifier.height(14.dp))
        Key("Mở ngày ${s.dayNumber(now.date)}", { model.act { openDay() } }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.BOLT)
    }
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

private fun NextUp.action(s: GameState): String = when {
    mission == MissionId.HOC || mission == MissionId.MON_PHU -> "Bắt đầu học"
    mission == MissionId.CAN -> "Ghi cân nặng"
    mission == MissionId.CUOI_NGAY -> "Tổng kết ngày"
    mission == null -> "Làm thẻ phạt"
    else -> "Check ${title.replaceFirstChar(Char::lowercase)}"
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
            Key(first.action(model.game), { model.go(first.go) }, Modifier.fillMaxWidth(), if (first.state == NextUp.State.SOON) Finish.OAK else Finish.GOLD, first.icon)
        }
        val more = list.drop(1).filter { it.state != NextUp.State.SOON }.take(2)
        if (more.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            KeyRow { more.forEach { up -> Key(up.title, { model.go(up.go) }, compact = true, icon = up.icon) } }
        }
    }
}

// ---------------------------------------------------------------------------
// Ngày cũ chưa tổng kết, khoảng trống
// ---------------------------------------------------------------------------

@Composable
private fun CatchUpPlate(model: AppModel, p: Phase.CatchUp) {
    Plate(title = "Chưa tổng kết ${p.date.weekdayText()} ${p.date.dayMonth()}") {
        Txt(
            (if (p.late) "Đã quá hạn 23:59 nên tính thêm 1 lỗi bỏ check cuối ngày. " else "") +
                "Tổng kết ngày này trước, rồi mới check được việc hôm nay." + if (p.left > 1) " Còn ${p.left} ngày cần tổng kết." else "",
        )
        Spacer(Modifier.height(14.dp))
        Key("Tổng kết ngày ${p.date.dayMonth()}", { model.open(Page.Night) }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.MOON)
    }
}

@Composable
private fun GapPlate(model: AppModel, p: Phase.Gap) {
    val last = p.from.plusDays(p.days - 1L)
    Plate(title = "${p.days} ngày liền không có ghi nhận") {
        Txt("Từ ${p.from.dayMonth()} đến ${last.dayMonth()}. Những ngày đó bạn có chơi không?")
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Key("Không chơi, tạm dừng", { model.act { answerGap(false) } }, Modifier.fillMaxWidth(), Finish.GOLD)
            Txt("Hạn phạt dời lại ${p.days} ngày, không tính lỗi. Ngày vẫn đếm tiếp.", Type.Small, Ink.Soft)
            Key("Có chơi, quên ghi", { model.act { answerGap(true) } }, Modifier.fillMaxWidth())
            Txt("Tổng kết bù từng ngày, mỗi ngày thêm 1 lỗi.", Type.Small, Ink.Soft)
        }
    }
}

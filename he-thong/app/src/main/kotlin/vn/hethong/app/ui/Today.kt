package vn.hethong.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import vn.hethong.app.ui.metal.Alloy
import vn.hethong.app.ui.metal.Cut
import vn.hethong.app.ui.metal.CutText
import vn.hethong.app.ui.metal.Digits
import vn.hethong.app.ui.metal.Finish
import vn.hethong.app.ui.metal.Glyph
import vn.hethong.app.ui.metal.Groove
import vn.hethong.app.ui.metal.Hole
import vn.hethong.app.ui.metal.Icon
import vn.hethong.app.ui.metal.IconKey
import vn.hethong.app.ui.metal.Ink
import vn.hethong.app.ui.metal.KcalGauge
import vn.hethong.app.ui.metal.Key
import vn.hethong.app.ui.metal.KeyRow
import vn.hethong.app.ui.metal.LevelDial
import vn.hethong.app.ui.metal.LocalLight
import vn.hethong.app.ui.metal.LocalTight
import vn.hethong.app.ui.metal.LocalWorkshop
import vn.hethong.app.ui.metal.MetalText
import vn.hethong.app.ui.metal.Plate
import vn.hethong.app.ui.metal.ProgressRail
import vn.hethong.app.ui.metal.Stud
import vn.hethong.app.ui.metal.Tag
import vn.hethong.app.ui.metal.TapRow
import vn.hethong.app.ui.metal.Txt
import vn.hethong.app.ui.metal.Type
import vn.hethong.app.ui.metal.disc
import vn.hethong.app.ui.metal.ink
import vn.hethong.app.ui.metal.rememberPlace
import vn.hethong.app.ui.metal.steel
import vn.hethong.app.ui.metal.track
import vn.hethong.core.GameState
import vn.hethong.core.Go
import vn.hethong.core.Mark
import vn.hethong.core.Meal
import vn.hethong.core.Mission
import vn.hethong.core.MissionId
import vn.hethong.core.Moment
import vn.hethong.core.NextUp
import vn.hethong.core.Phase
import vn.hethong.core.Rules
import vn.hethong.core.Session
import vn.hethong.core.SessionKind
import vn.hethong.core.answerGap
import vn.hethong.core.answerPhaseTwo
import vn.hethong.core.clockText
import vn.hethong.core.clockTurnedBack
import vn.hethong.core.cycleDays
import vn.hethong.core.closeZone
import vn.hethong.core.dayMonth
import vn.hethong.core.dayNumber
import vn.hethong.core.dueText
import vn.hethong.core.durationText
import vn.hethong.core.grouped
import vn.hethong.core.meal
import vn.hethong.core.missions
import vn.hethong.core.nextUps
import vn.hethong.core.nightOpensAt
import vn.hethong.core.openDay
import vn.hethong.core.overdueMissions
import vn.hethong.core.playerPlace
import vn.hethong.core.recordOrPreview
import vn.hethong.core.recover
import vn.hethong.core.resetWarnings
import vn.hethong.core.studySession
import vn.hethong.core.title
import vn.hethong.core.weekdayText

@Composable
fun TodayScreen(model: AppModel) {
    val s = model.game
    val now = model.now
    val phase = model.phase
    TabFrame {
        Header(model, phase)
        if (s.clockTurnedBack(now)) {
            Notice(Icon.CLOCK, "Giờ điện thoại đang lùi", "Giờ máy sớm hơn lần mở trước. Chỉnh lại giờ tự động trong cài đặt điện thoại để Hệ thống tính đúng.")
        }
        DialRow(s)
        when (phase) {
            is Phase.Waiting -> Plate(title = "Lượt ${s.cycle.number} chưa bắt đầu") {
                Txt("Ngày 1 là ${phase.start.weekdayText()} ${phase.start.dayMonth()}. Tối nay chuẩn bị đồ ăn sáng và ngủ sớm.")
            }
            is Phase.CatchUp -> CatchUpPlate(model, phase)
            is Phase.Gap -> GapPlate(model, phase)
            else -> NowPlate(model, phase)
        }
        if (s.askPhaseTwo) PhaseTwoPlate(model)
        if (s.rewardsWaiting > 0) {
            Plate(title = "Thưởng lên cấp", trailing = { Tag("×${s.rewardsWaiting}", Ink.Brass) }) {
                Key("Chọn 1 thẻ", { model.sheet = Sheet.Reward }, Modifier.fillMaxWidth(), Finish.BRASS, Icon.GIFT)
            }
        }
        val warnings = s.resetWarnings()
        if (warnings.isNotEmpty()) Notice(Icon.WARN, "Sắp chạm điều kiện reset", warnings.joinToString("\n") { it.replaceFirstChar(Char::uppercase) })
        if (s.zone != null || s.waitingPenalties.isNotEmpty()) PenaltyPlate(model)
        if (phase !is Phase.Waiting && phase !is Phase.Gap) MissionPlate(model, phase)
    }
}

@Composable
private fun Header(model: AppModel, phase: Phase) {
    val s = model.game
    val today = model.today
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                CutText("${today.weekdayText()} · ${today.dayMonth()} · ${clockText(model.now.minute)}", Type.Label, Ink.Soft)
                MetalText(if (phase is Phase.Waiting) "CHUẨN BỊ" else "NGÀY ${s.dayNumber(today).coerceIn(1, Rules.CYCLE_DAYS)}", Type.Huge, height = 1.5.dp)
            }
            IconKey(Icon.GEAR, "Cài đặt", { model.open(Page.Settings) })
        }
        Spacer(Modifier.height(6.dp))
        RivetStrip(s.holes(today))
    }
}

/** Trạng thái 21 ngày của lượt đang chơi. */
fun GameState.holes(today: LocalDate): List<Hole> = cycleDays().map { day ->
    val report = day.report
    when {
        report != null && report.perfect -> Hole.PERFECT
        report != null && report.faults.isEmpty() -> Hole.CLEAN
        report != null -> Hole.FAULTY
        record(day.date)?.paused == true -> Hole.PASSED
        day.date == today -> Hole.TODAY
        day.date < today -> Hole.OPEN
        else -> Hole.FUTURE
    }
}

/** Hàng 21 đinh tán chạy ngang đầu màn hình. */
@Composable
private fun RivetStrip(holes: List<Hole>) {
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
    val done = holes.count { it == Hole.PERFECT || it == Hole.CLEAN || it == Hole.FAULTY || it == Hole.PASSED }
    Canvas(Modifier.fillMaxWidth().height(18.dp).track(place).semantics { contentDescription = "Đã xong $done trên ${holes.size} ngày" }) {
        val step = size.width / holes.size
        val gap = step * 0.10f
        val r = minOf(5.4.dp.toPx(), step * 0.36f)
        holes.forEachIndexed { i, hole ->
            // Hở nhẹ sau mỗi tuần để dễ đếm.
            val c = Offset(step * (i + 0.5f) + (i / 7 - 1) * gap, size.height / 2)
            steel(shop, light, Cut.Pocket.copy(radius = r.toDp(), bevel = 1.dp, depth = 2.dp), place.root, place.screen, Offset(c.x - r, c.y - r), androidx.compose.ui.geometry.Size(r * 2, r * 2))
            val alloy = when (hole) {
                Hole.PERFECT -> Alloy.GOLD
                Hole.CLEAN -> Alloy.SILVER
                Hole.FAULTY -> Alloy.RUST
                Hole.PASSED -> Alloy.IRON
                else -> null
            }
            if (alloy != null) disc(shop, light, alloy, place.root, place.screen, c, r - 0.8.dp.toPx(), bevel = 1.2.dp.toPx(), ambient = 0.2f)
            if (hole == Hole.TODAY) drawCircle(Ink.Brass, r + 1.6.dp.toPx(), c, style = Stroke(1.5.dp.toPx()))
            if (hole == Hole.OPEN) drawCircle(Ink.Brass, 1.6.dp.toPx(), c)
        }
    }
}

@Composable
private fun DialRow(s: GameState) {
    val tight = LocalTight.current
    val place = "hạng ${s.race.playerPlace(s.xp)}/9"
    val stats = listOf("Thể lực" to s.stats.strength, "Trí tuệ" to s.stats.wisdom, "Kỷ luật" to s.stats.discipline)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        LevelDial(s.level, s.rank, s.xp, size = 176.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tight) {
                CutText("Cấp bậc ${s.rank.letter}", Type.Head, s.rank.ink)
                CutText(place, Type.Label, Ink.Soft)
            } else {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    CutText("Cấp bậc ${s.rank.letter}", Type.Head, s.rank.ink, Modifier.weight(1f))
                    CutText(place, Type.Label, Ink.Soft)
                }
                stats.forEach { (name, value) -> StatRow(name, value) }
            }
        }
    }
    if (tight) Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        stats.forEach { (name, value) ->
            Column(Modifier.weight(1f).steel(Cut.Pocket).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CutText(name, Type.Tiny, Ink.Soft)
                CutText(value.toString(), Type.Title, Ink.Bright)
            }
        }
    }
}

@Composable
fun StatRow(name: String, value: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().steel(Cut.Pocket).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        CutText(name, Type.Label, Ink.Soft, Modifier.weight(1f))
        CutText(value.toString(), Type.Head, Ink.Bright)
    }
}

/** Tấm báo có biểu tượng, dùng cho cảnh báo. */
@Composable
fun Notice(icon: Icon, title: String, text: String, ink: Color = Ink.Brass) {
    Plate {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Glyph(icon, ink, 26.dp)
            Column(Modifier.weight(1f)) {
                CutText(title, Type.Head, ink, maxLines = 3)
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
            Digits(countdown(challenge.leftMs(model.tick)), Type.Huge, alloy = Alloy.LETTER)
            Spacer(Modifier.height(12.dp))
            Key("Vào thử thách", { model.open(Page.ChallengePlay) }, Modifier.fillMaxWidth(), Finish.BRASS, Icon.BOLT)
        }
        session != null -> Plate(title = "Đang ${session.title.lowercase()}", note = session.subjectText) {
            SessionClock(session, model.tick)
            Spacer(Modifier.height(14.dp))
            Key("Mở buổi đang làm", { model.go(if (session.penaltyId != null) Go.PenaltyInfo(session.penaltyId!!) else Go.Study) }, Modifier.fillMaxWidth(), Finish.BRASS, Icon.BOOKOPEN)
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
        Digits(clock(ms / 1000), Type.Huge, alloy = Alloy.LETTER, height = 1.4.dp)
        Spacer(Modifier.width(12.dp))
        CutText(if (ready) "đủ ${session.minMinutes} phút" else "xong từ ${clockText(session.readyAt(tick).minute)}", Type.Label, if (ready) Ink.Ok else Ink.Soft, Modifier.padding(bottom = 9.dp))
    }
    Spacer(Modifier.height(6.dp))
    ProgressRail((ms.toFloat() / need).coerceIn(0f, 1f), alloy = if (ready) Alloy.PATINA else Alloy.BRASS)
}

@Composable
private fun OpenPlate(model: AppModel) {
    val s = model.game
    val now = model.now
    val late = s.overdueMissions(now.date, now.minute)
    Plate(title = "Hôm nay chưa mở hệ thống") {
        if (late.isEmpty()) Txt("Mở ngày để nhận nhiệm vụ. Mọi mốc giờ tính theo giờ thật của máy.")
        else Txt("Mở lúc ${clockText(now.minute)} thì bỏ qua: ${late.joinToString(", ") { it.label.lowercase() }}. Các việc này không tính lỗi.")
        Spacer(Modifier.height(14.dp))
        Key("Mở ngày ${s.dayNumber(now.date).coerceIn(1, Rules.CYCLE_DAYS)}", { model.act { openDay() } }, Modifier.fillMaxWidth(), Finish.BRASS, Icon.BOLT)
    }
}

@Composable
private fun ClosedPlate(model: AppModel) {
    val s = model.game
    val report = s.record(model.today)?.report ?: return
    val day = s.plan.day(model.today)
    val next = model.today.plusDays(1)
    Plate(title = if (report.resetReason != null) "Đã reset" else if (report.perfect) "Ngày hoàn hảo" else "Đã tổng kết lúc ${clockText(report.closedAt)}") {
        Txt("Ngủ lúc ${clockText(day.sleep)}. Mai là ${next.weekdayText()}, dậy ${clockText(s.plan.day(next).wake)}.")
        if (report.underfed) Txt("Hôm nay còn thiếu năng lượng. Ăn thêm 1 bữa nhẹ trước khi ngủ, ví dụ sữa và chuối.", color = Ink.Brass)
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
                CutText(head, Type.Label, if (first.state == NextUp.State.LATE) Ink.Rust else Ink.Brass)
                MetalText(first.title, Type.Large, maxLines = 2)
                Txt(first.detail, Type.Small, Ink.Soft)
            }
            Glyph(first.icon, Ink.Soft, 34.dp)
        }
        Spacer(Modifier.height(14.dp))
        if (nightEarly) {
            Txt("Mọi việc đã xong. Tổng kết mở từ ${clockText(model.game.nightOpensAt(model.today))}.", Type.Body)
        } else {
            Key(first.action(model.game), { model.go(first.go) }, Modifier.fillMaxWidth(), if (first.state == NextUp.State.SOON) Finish.STEEL else Finish.BRASS, first.icon)
        }
        val more = list.drop(1).filter { it.state != NextUp.State.SOON }.take(2)
        if (more.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            KeyRow { more.forEach { up -> Key(up.title, { model.go(up.go) }, compact = true, icon = up.icon) } }
        }
    }
}

// ---------------------------------------------------------------------------
// Ngày cũ chưa tổng kết, khoảng trống, giai đoạn 2
// ---------------------------------------------------------------------------

@Composable
private fun CatchUpPlate(model: AppModel, p: Phase.CatchUp) {
    Plate(title = "Chưa tổng kết ${p.date.weekdayText()} ${p.date.dayMonth()}") {
        Txt(
            (if (p.late) "Đã quá hạn 23:59 nên tính thêm 1 lỗi bỏ check cuối ngày. " else "") +
                "Tổng kết ngày này trước, rồi mới check được việc hôm nay." + if (p.left > 1) " Còn ${p.left} ngày cần tổng kết." else "",
        )
        Spacer(Modifier.height(14.dp))
        Key("Tổng kết ngày ${p.date.dayMonth()}", { model.open(Page.Night) }, Modifier.fillMaxWidth(), Finish.BRASS, Icon.MOON)
    }
}

@Composable
private fun GapPlate(model: AppModel, p: Phase.Gap) {
    val last = p.from.plusDays(p.days - 1L)
    Plate(title = "${p.days} ngày liền không có ghi nhận") {
        Txt("Từ ${p.from.dayMonth()} đến ${last.dayMonth()}. Những ngày đó bạn có chơi không?")
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Key("Không chơi, tạm dừng", { model.act { answerGap(false) } }, Modifier.fillMaxWidth(), Finish.BRASS)
            Txt("Lượt và hạn phạt dời lại ${p.days} ngày, không tính lỗi.", Type.Small, Ink.Soft)
            Key("Có chơi, quên ghi", { model.act { answerGap(true) } }, Modifier.fillMaxWidth())
            Txt("Tổng kết bù từng ngày, mỗi ngày thêm 1 lỗi.", Type.Small, Ink.Soft)
        }
    }
}

@Composable
private fun PhaseTwoPlate(model: AppModel) {
    Plate(title = "Đủ 21 ngày: mở giai đoạn 2?") {
        Txt("Giai đoạn 2 thêm 30 phút Media vào sáng Thứ 7, không bắt buộc. Tắt lại được trong Cài đặt.")
        Spacer(Modifier.height(14.dp))
        KeyRow {
            Key("Thêm Media", { model.act { answerPhaseTwo(true) } }, finish = Finish.BRASS, compact = true)
            Key("Giữ như cũ", { model.act { answerPhaseTwo(false) } }, compact = true)
        }
    }
}

// ---------------------------------------------------------------------------
// Phạt
// ---------------------------------------------------------------------------

@Composable
fun PenaltyPlate(model: AppModel) {
    val s = model.game
    val list = s.waitingPenalties.sortedWith(compareBy({ it.due }, { it.card }))
    Plate(title = if (s.zone != null) "Vùng trừng phạt" else "Phạt đang chờ", trailing = { Tag("${list.size} thẻ", Ink.Rust) }) {
        s.zone?.let { zone ->
            Txt("Mở vì ${zone.reasons.joinToString(", ")}. Chưa giải trí, chưa mạng xã hội cho tới khi xong mọi thẻ phạt và 30 phút học bù.")
            Spacer(Modifier.height(10.dp))
        }
        list.forEach { p ->
            Groove()
            TapRow({ model.open(Page.PenaltyWork(p.id)) }) {
                Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Txt("Thẻ ${p.card} · ${p.kind.short}${if (p.times > 1) " ×${p.times}" else ""}", Type.Strong, Ink.Bright)
                        Txt(p.kind.text(p.times).replaceFirstChar(Char::uppercase), Type.Small, Ink.Soft)
                        Txt((if (p.debt) "Nợ, đã nhân đôi · " else "") + "hạn ${p.dueText(model.today)}", Type.Small, if (p.debt) Ink.Rust else Ink.Soft)
                    }
                    Glyph(Icon.NEXT, Ink.Faint, 20.dp)
                }
            }
        }
        s.zone?.let { zone ->
            Groove()
            Spacer(Modifier.height(12.dp))
            ZoneKeys(model, zone.makeupDone, list.isEmpty())
        }
    }
}

@Composable
private fun ColumnScope.ZoneKeys(model: AppModel, makeupDone: Boolean, cardsDone: Boolean) {
    if (!makeupDone) {
        Key("Học bù 30 phút", { if (model.game.studySession() != null) model.open(Page.Study) else model.sheet = Sheet.StartStudy(SessionKind.VUNG_PHAT) }, Modifier.fillMaxWidth(), icon = Icon.BOOK, compact = true)
    } else {
        Txt("Đã xong 30 phút học bù.", Type.Body, Ink.Ok)
    }
    if (makeupDone && cardsDone) {
        Spacer(Modifier.height(10.dp))
        Key("Đóng Vùng trừng phạt", { model.act { closeZone() } }, Modifier.fillMaxWidth(), Finish.PATINA)
    }
}

// ---------------------------------------------------------------------------
// Việc hôm nay
// ---------------------------------------------------------------------------

@Composable
private fun MissionPlate(model: AppModel, phase: Phase) {
    val s = model.game
    val today = model.today
    val rec = s.recordOrPreview(today)
    val list = s.missions(today)
    val need = list.filter { it.required }
    Plate(title = "Việc hôm nay", trailing = { Tag("${need.count { it.mark == Mark.DONE }}/${need.size}", if (need.all { it.mark == Mark.DONE }) Ink.Ok else Ink.Text) }) {
        if (!s.options.hideKcal && rec.kcalTarget > 0) {
            Row(verticalAlignment = Alignment.Bottom) {
                CutText(rec.eaten.grouped(), Type.Large, Ink.Bright)
                Spacer(Modifier.width(8.dp))
                CutText("kcal đã ăn", Type.Label, Ink.Soft, Modifier.weight(1f).padding(bottom = 6.dp))
            }
            Spacer(Modifier.height(4.dp))
            KcalGauge(rec.eaten, rec.kcalEnough, rec.kcalTarget)
            Spacer(Modifier.height(8.dp))
        }
        list.forEach { m ->
            Groove()
            MissionRow(m) { model.openMission(m) }
        }
        if (phase == Phase.Running) {
            Groove()
            Spacer(Modifier.height(12.dp))
            KeyRow {
                Key("Cân nặng", { model.sheet = Sheet.Weigh }, compact = true, icon = Icon.SCALE)
                if (rec.sick != null || rec.unwell) Key("Đã khỏe lại", { model.act { recover() } }, compact = true, icon = Icon.SICK)
                else Key("Không khỏe", { model.sheet = Sheet.Sick }, compact = true, icon = Icon.SICK)
            }
        }
    }
}

@Composable
private fun MissionRow(m: Mission, onClick: () -> Unit) {
    TapRow(onClick, describe = "${m.title}, ${m.mark.spoken}, ${m.detail}") {
        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Stud(m.mark)
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Txt(m.title, Type.Strong, if (m.mark == Mark.SKIPPED || m.mark == Mark.DEFERRED) Ink.Soft else Ink.Bright)
                if (m.detail.isNotEmpty()) Txt(m.detail, Type.Small, if (m.mark == Mark.DONE) Ink.Ok else Ink.Soft)
            }
            if (m.mark == Mark.TODO && m.id != MissionId.DU_CALO) Glyph(Icon.NEXT, Ink.Faint, 20.dp)
        }
    }
}

val Mark.spoken: String
    get() = when (this) {
        Mark.TODO -> "chưa làm"
        Mark.DONE -> "đã xong"
        Mark.MISSED -> "bị lỡ"
        Mark.DEFERRED -> "đã hoãn"
        Mark.SKIPPED -> "bỏ qua"
    }

/** Mở đúng việc của một lời nhắc. [slot] là tên việc, "PHAT", "MO_NGAY" hoặc "BUOI_…" (xem [vn.hethong.core.reminders]). */
fun AppModel.openSlot(slot: String) {
    val s = state ?: return
    show(Tab.TODAY)
    if (slot.startsWith("BUOI_")) {
        val session = s.sessions.firstOrNull { slot == "BUOI_${it.kind}" } ?: return
        open(session.penaltyId?.let { Page.PenaltyWork(it) } ?: Page.Study)
        return
    }
    // Ngày chưa mở hoặc đã chốt thì đứng ở màn Hôm nay, có sẵn phím cần bấm.
    if (phase != Phase.Running) return
    s.missions(today).firstOrNull { it.id.name == slot && it.mark == Mark.TODO }?.let { openMission(it) }
}

private fun AppModel.openMission(m: Mission) {
    val report = game.record(today)?.report
    if (report != null) {
        open(Page.Report(report))
        return
    }
    val meal: Meal? = m.id.meal
    when {
        meal != null -> sheet = Sheet.Eat(meal)
        m.carried != null -> go(if (m.id == MissionId.TIENG_ANH) Go.English else if (m.id == MissionId.VAN_DONG) Go.Move() else Go.Carried(m.id))
        m.id == MissionId.CAN -> sheet = Sheet.Weigh
        m.id == MissionId.HOC -> if (m.mark == Mark.DONE && game.lastLesson?.date == today.toString()) open(Page.LessonResult) else go(Go.Study)
        m.id == MissionId.MON_PHU -> go(Go.Side)
        m.id == MissionId.MEDIA -> sheet = Sheet.StartStudy(SessionKind.MEDIA)
        m.id == MissionId.TIENG_ANH -> sheet = Sheet.English
        m.id == MissionId.VAN_DONG -> sheet = Sheet.Move()
        m.id == MissionId.CUOI_NGAY -> open(Page.Night)
        else -> Unit
    }
}

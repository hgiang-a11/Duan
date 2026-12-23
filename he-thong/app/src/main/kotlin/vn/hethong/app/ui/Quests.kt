package vn.hethong.app.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import vn.hethong.app.ui.craft.*
import vn.hethong.core.*

/** Màn nhiệm vụ: mọi việc của hôm nay, calo đã ăn, hình phạt, Vùng trừng phạt. */
@Composable
fun QuestScreen(model: AppModel) {
    val s = model.game
    val today = model.today
    val phase = model.phase
    TabFrame("Nhiệm vụ", if (phase is Phase.Waiting) "Chưa bắt đầu" else "Ngày ${s.dayNumber(today)} · ${today.weekdayText()} ${today.dayMonth()}") {
        StagePlates(model, phase) { if (phase == Phase.Unopened) OpenPlate(model) }
        s.zone?.let { ZonePlate(model, it) }
        // Có hình phạt đang chờ thì đứng trước việc hôm nay, hết rồi thì lùi xuống cuối.
        val waiting = s.waitingPenalties.sortedWith(compareBy({ it.due }, { it.card }))
        if (waiting.isNotEmpty()) PenaltyPlate(model, waiting)
        if (phase !is Phase.Waiting && phase !is Phase.Gap) QuestPlate(model, phase)
        if (waiting.isEmpty() && phase !is Phase.Waiting) PenaltyPlate(model, waiting)
    }
}

/** Các hình phạt đang chờ. Chạm vào một dòng thì mở ra làm. */
@Composable
private fun PenaltyPlate(model: AppModel, list: List<Penalty>) {
    Plate(title = "Hình phạt", trailing = { if (list.isNotEmpty()) Tag("${list.size}", Ink.Red) }) {
        list.forEachIndexed { i, p ->
            if (i > 0) InkLine()
            val running = model.game.sessions.any { it.penaltyId == p.id }
            val due = "Hạn ${p.dueText(model.today)}${if (p.debt) " · nợ, đã nhân đôi" else ""}${if (running) " · đang làm" else ""}"
            TapRow({ model.open(Page.PenaltyWork(p.id)) }, describe = "Hình phạt ${p.kind.text(p.times)}, $due") {
                Row(Modifier.padding(vertical = 9.dp), Arrangement.spacedBy(13.dp), Alignment.CenterVertically) {
                    ThingView(p.kind.thing, 42.dp)
                    Column(Modifier.weight(1f)) {
                        Txt(p.kind.text(p.times).replaceFirstChar(Char::uppercase), Type.Strong, Ink.Bright)
                        Txt(due, Type.Small, if (p.debt) Ink.Red else Ink.Soft)
                    }
                    Glyph(Icon.NEXT, Ink.Faint, 20.dp)
                }
            }
        }
        if (list.isEmpty()) Empty("Không có hình phạt nào.")
    }
}

@Composable
private fun ZonePlate(model: AppModel, zone: Zone) {
    val left = model.game.waitingPenalties.size
    Plate(title = "Vùng trừng phạt", trailing = { Glyph(Icon.LOCK, Ink.Red, 26.dp) }) {
        Txt("Mở vì ${zone.reasons.joinToString(", ")}. Chưa giải trí, chưa mạng xã hội cho tới khi xong mọi hình phạt và 30 phút học bù.")
        Spacer(Modifier.height(12.dp))
        ZoneKeys(model, zone.makeupDone, left == 0)
        if (left > 0) Txt("Còn $left hình phạt phải làm.", Type.Small, Ink.Soft, Modifier.padding(top = 8.dp))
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
        Key("Đóng Vùng trừng phạt", { model.act { closeZone() } }, Modifier.fillMaxWidth(), Finish.GREEN)
    }
}

@Composable
private fun QuestPlate(model: AppModel, phase: Phase) {
    val s = model.game
    val today = model.today
    val rec = s.recordOrPreview(today)
    val list = s.missions(today)
    val need = list.filter { it.required }
    Plate(title = "Việc hôm nay", trailing = { Tag("${need.count { it.mark == Mark.DONE }}/${need.size}", if (need.all { it.mark == Mark.DONE }) Ink.Ok else Ink.Text) }) {
        if (!s.options.hideKcal && rec.kcalTarget > 0) {
            Row(verticalAlignment = Alignment.Bottom) {
                Label(rec.eaten.grouped(), Type.Large, Ink.Bright)
                Spacer(Modifier.width(8.dp))
                Label("kcal đã ăn", Type.Label, Ink.Soft, Modifier.weight(1f).padding(bottom = 6.dp))
            }
            Spacer(Modifier.height(4.dp))
            KcalGauge(rec.eaten, rec.kcalEnough, rec.kcalTarget)
            Spacer(Modifier.height(8.dp))
        }
        list.forEach { m ->
            InkLine()
            MissionRow(m) { model.openMission(m) }
        }
        if (phase == Phase.Running) {
            InkLine()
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
            Tick(m.mark)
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
    // Hình phạt luôn nằm ở màn Nhiệm vụ. Ngày chưa mở hoặc đã chốt thì đứng ở màn chính, có sẵn nút cần bấm.
    show(if (slot == "PHAT" || phase == Phase.Running) Tab.QUESTS else Tab.HOME)
    if (slot.startsWith("BUOI_")) {
        val session = s.sessions.firstOrNull { slot == "BUOI_${it.kind}" } ?: return
        open(session.penaltyId?.let { Page.PenaltyWork(it) } ?: Page.Study)
        return
    }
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

package vn.hethong.app.ui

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
import androidx.compose.ui.unit.dp
import vn.hethong.app.ui.craft.*
import vn.hethong.core.*

/** Màn nhiệm vụ: một khung duy nhất, calo đã ăn đứng đầu rồi tới từng việc của hôm nay. */
@Composable
fun QuestScreen(model: AppModel) {
    val s = model.game
    val today = model.today
    val phase = model.phase
    TabFrame("Nhiệm vụ", if (phase is Phase.Waiting) "Chưa bắt đầu" else "Ngày ${s.dayNumber(today)} · ${today.weekdayText()} ${today.dayMonth()}") {
        if (phase is Phase.Waiting || phase is Phase.Gap) StagePlates(model, phase) {} else QuestPlate(model, phase)
    }
}

/** Phím ở góc phải khung nhiệm vụ: mở các hình phạt đang chờ và Vùng trừng phạt. Có gì phải làm thì phím đỏ lên. */
@Composable
private fun PunishKey(model: AppModel) {
    val n = model.game.waitingPenalties.size
    val zone = model.game.zone != null
    Key(if (n > 0) "Phạt $n" else "Phạt", { model.open(Page.Punish) }, finish = if (n > 0 || zone) Finish.RED else Finish.OAK, icon = if (zone) Icon.LOCK else Icon.WARN, compact = true)
}

@Composable
private fun QuestPlate(model: AppModel, phase: Phase) {
    val s = model.game
    val today = model.today
    val rec = s.recordOrPreview(today)
    val list = s.missions(today)
    val need = list.filter { it.required }
    Plate(title = "Việc hôm nay", note = "Xong ${need.count { it.mark == Mark.DONE }} trên ${need.size} việc", trailing = { PunishKey(model) }) {
        if (phase == Phase.Unopened) First("Hôm nay chưa mở hệ thống") { OpenBody(model) }
        if (phase is Phase.CatchUp) First(phase.head) { CatchUpBody(model, phase) }
        if (!s.options.hideKcal && rec.kcalTarget > 0) {
            Row(verticalAlignment = Alignment.Bottom) {
                Label(rec.eaten.grouped(), Type.Large, Ink.Bright)
                Spacer(Modifier.width(8.dp))
                Label("calo đã ăn", Type.Label, Ink.Soft, Modifier.weight(1f).padding(bottom = 6.dp))
            }
            Spacer(Modifier.height(4.dp))
            KcalGauge(rec.eaten, rec.kcalEnough, rec.kcalTarget)
            Spacer(Modifier.height(8.dp))
        }
        list.forEach { m ->
            InkLine()
            MissionRow(m) { model.openMission(m) }
        }
    }
}

/** Việc phải làm trước khi ghi được các việc khác: mở ngày, tổng kết bù. */
@Composable
private fun ColumnScope.First(title: String, content: @Composable ColumnScope.() -> Unit) {
    Label(title, Type.Label, Ink.Red, maxLines = 2)
    Spacer(Modifier.height(4.dp))
    content()
    Spacer(Modifier.height(16.dp))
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
    // Ngày chưa mở hoặc đã chốt thì đứng ở màn chính, có sẵn nút cần bấm.
    show(if (slot == "PHAT" || phase == Phase.Running) Tab.QUESTS else Tab.HOME)
    if (slot == "PHAT") {
        open(Page.Punish)
        return
    }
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

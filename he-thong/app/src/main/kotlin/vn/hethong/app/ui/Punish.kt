package vn.hethong.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import vn.hethong.app.ui.craft.*
import vn.hethong.core.*

/** Khung Phạt, mở từ góc phải khung nhiệm vụ: Vùng trừng phạt và các hình phạt đang chờ. */
@Composable
fun PunishPage(model: AppModel) {
    val s = model.game
    val list = s.waitingPenalties.sortedWith(compareBy({ it.due }, { it.card }))
    val zone = s.zone
    PageFrame("Phạt", { model.back() }) {
        if (zone != null) ZonePlate(model, zone, list.size)
        PenaltyPlate(model, list)
        if (zone == null) ZoneShutPlate(s)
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

/** Vùng trừng phạt đang mở: vì sao, còn gì phải làm mới đóng được. */
@Composable
private fun ZonePlate(model: AppModel, zone: Zone, left: Int) {
    Plate(title = "Vùng trừng phạt", trailing = { Tag("đang mở", Ink.Red) }) {
        Txt("Mở vì ${zone.reasons.joinToString(", ")}. Chưa giải trí, chưa mạng xã hội cho tới khi xong mọi hình phạt và 30 phút học bù.")
        Spacer(Modifier.height(12.dp))
        if (!zone.makeupDone) {
            Key("Học bù 30 phút", { if (model.game.studySession() != null) model.open(Page.Study) else model.sheet = Sheet.StartStudy(SessionKind.VUNG_PHAT) }, Modifier.fillMaxWidth(), icon = Icon.BOOK, compact = true)
        } else {
            Txt("Đã xong 30 phút học bù.", Type.Body, Ink.Ok)
        }
        if (left > 0) Txt("Còn $left hình phạt phải làm.", Type.Small, Ink.Soft, Modifier.padding(top = 8.dp))
        else if (zone.makeupDone) {
            Spacer(Modifier.height(10.dp))
            Key("Đóng Vùng trừng phạt", { model.act { closeZone() } }, Modifier.fillMaxWidth(), Finish.GREEN)
        }
    }
}

/** Vùng trừng phạt đang đóng: khi nào thì mở, và nợ đang gần trần tới đâu. */
@Composable
private fun ZoneShutPlate(s: GameState) {
    Plate(title = "Vùng trừng phạt", trailing = { Tag("đang đóng", Ink.Ok) }) {
        Txt("Mở khi một ngày có từ 4 lỗi, bỏ một bữa chính, cả ngày không học, khai gian, nợ phạt chạm trần, hoặc 3 ngày có lỗi liên tiếp.")
        val debts = s.debtWarnings()
        if (debts.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            val full = s.debtFull
            Label(if (full) "Nợ đã chạm trần" else "Nợ sắp chạm trần", Type.Label, if (full) Ink.Red else Ink.Gold)
            debts.forEach { Txt(it.replaceFirstChar(Char::uppercase), Type.Body) }
            if (full) Txt("Làm bớt trước khi tổng kết hôm nay, không thì vùng này mở.", Type.Small, Ink.Soft)
        }
    }
}

/** Làm một hình phạt: mỗi loại có đúng bằng chứng mà luật yêu cầu (mục 12.2). */
@Composable
fun PenaltyPage(model: AppModel, id: Int) {
    val s = model.game
    val p = s.penalty(id)
    if (p == null || !p.waiting) {
        LaunchedEffect(Unit) { model.close(Page.PenaltyWork(id)) }
        return
    }
    val block = s.penaltyBlock(p, model.now)
    val session = s.sessions.firstOrNull { it.penaltyId == id }
    val before = "phat-$id-truoc"
    val after = "phat-$id-sau"
    var lines by remember { mutableStateOf("") }
    val written = lines.lines().count { it.trim().length >= 8 }
    val sets = remember(id) { mutableStateListOf<Int>() }
    val need = penaltySets(p)
    // Máy đếm được bằng camera thì hít đất, squat và plank chỉ tính khi camera đếm đủ.
    val count = p.camDrill?.takeIf { model.device.canCount }?.let { CamJob.Fine(id, it) }
    val ready = session != null && session.minutesAt(model.tick) >= session.minMinutes
    val left = p.exercises.count { !it.answered }

    fun finish() {
        val reply = model.act { finishPenalty(id, model.prints(after), lines) }
        if (reply.accepted) {
            model.clearPhotos(before)
            model.clearPhotos(after)
            model.close(Page.PenaltyWork(id))
        }
    }

    PageFrame(
        "Hình phạt ${p.card}", { model.back() }, note = "${p.kind.group.label} · hạn ${p.dueText(model.today)}${if (p.debt) " · nợ, đã nhân đôi" else ""}",
        bottom = {
            when {
                block != null -> Txt(block, Type.Body, Ink.Gold)
                count != null -> Key("Đếm bằng camera", { model.open(Page.CamGuide(count)) }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CAMERA)
                p.kind.physical -> Key("Đã làm đủ", ::finish, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CHECK, enabled = sets.size >= need.size)
                p.kind == PenaltyCard.GIAI_BAI && p.exercises.isEmpty() -> Txt("Chọn môn để nhận bài.", Type.Body, Ink.Soft)
                p.kind == PenaltyCard.GIAI_BAI -> Key(if (left > 0) "Còn $left bài chưa trả lời" else "Nộp bài", ::finish, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CHECK, enabled = left == 0)
                p.kind == PenaltyCard.TOM_TAT -> Key("Nộp tóm tắt", ::finish, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CHECK, enabled = photoOk(model, after))
                p.kind == PenaltyCard.BA_DONG -> Key("Nộp $written/${3 * p.times} dòng", ::finish, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CHECK, enabled = written >= 3 * p.times)
                session == null -> Key(
                    "Bắt đầu ${clockText(model.now.minute)}", { model.act { startPenalty(id, photos = model.prints(before)) } }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CLOCK,
                    enabled = p.kind != PenaltyCard.DON_BAN || photoOk(model, before),
                )
                else -> Key(
                    if (ready) "Xong hình phạt" else "Xong được từ ${clockText(session.readyAt(model.tick).minute)}", ::finish, Modifier.fillMaxWidth(), Finish.GOLD,
                    if (ready) Icon.CHECK else Icon.LOCK, enabled = ready && (p.kind == PenaltyCard.MANG_XA_HOI || p.kind == PenaltyCard.GIAI_TRI || photoOk(model, after)),
                )
            }
        },
    ) {
        Plate(title = p.kind.short) {
            Txt(p.kind.text(p.times).replaceFirstChar(Char::uppercase) + ".", Type.Lead, Ink.Bright)
            Txt("Quá hạn thì thành nợ và nhân đôi mỗi ngày.", Type.Small, Ink.Soft)
        }
        when (p.kind) {
            PenaltyCard.HIT_DAT, PenaltyCard.SQUAT, PenaltyCard.PLANK -> {
                s.eatingAdvice(model.now)?.let { Notice(Icon.MEAL, "Trước khi tập", it) }
                if (count != null) CountedPlate(model, count)
                else Plate(title = "Từng hiệp", note = if (p.kind == PenaltyCard.PLANK) "Nghỉ 30–60 giây giữa các lần." else "Nghỉ 60–90 giây giữa các hiệp.") {
                    need.forEachIndexed { i, text ->
                        TapRow({ if (i in sets) sets.remove(i) else sets.add(i) }) {
                            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Tick(if (i in sets) Mark.DONE else Mark.TODO)
                                Spacer(Modifier.width(13.dp))
                                Txt(text, Type.Strong, Ink.Bright)
                            }
                        }
                    }
                }
                Txt("Chóng mặt hoặc đau thì dừng ngay rồi bấm phím dưới đây, hình phạt được dời chứ không nhân đôi.", Type.Small, Ink.Soft)
                Key("Không khỏe", { model.sheet = Sheet.Sick }, Modifier.fillMaxWidth(), Finish.DARK, Icon.SICK, compact = true)
            }
            PenaltyCard.GIAI_BAI -> {
                if (p.exercises.isEmpty()) {
                    Plate(title = "Chọn môn") {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Key("Toán", { model.act { startPenalty(id, Subject.TOAN) } }, Modifier.weight(1f), Finish.GOLD)
                            Key("Lập trình", { model.act { startPenalty(id, Subject.LAP_TRINH) } }, Modifier.weight(1f), Finish.GOLD)
                        }
                    }
                } else {
                    PenaltyExercises(model, p)
                }
            }
            PenaltyCard.TOM_TAT -> Plate { PhotoRow(model, after, "Ảnh trang tóm tắt viết tay, đủ ${p.times} trang") }
            PenaltyCard.BA_DONG -> Plate(title = "Vì sao lỡ, lần sau sửa thế nào", note = "Mỗi dòng một ý, từ 8 chữ cái trở lên.") {
                Field(lines, { lines = it }, Modifier.fillMaxWidth(), "Dòng 1: Vì sao lỡ\nDòng 2: Lần sau sửa thế nào\nDòng 3: Bắt đầu từ khi nào", singleLine = false, minHeight = 150.dp)
            }
            PenaltyCard.HOC_BU, PenaltyCard.DON_BAN -> {
                if (p.kind == PenaltyCard.DON_BAN && session == null) Plate { PhotoRow(model, before, "Ảnh bàn học trước khi dọn") }
                if (session != null) {
                    KeepAwake(model)
                    Plate { SessionClock(session, model.tick) }
                    Plate { PhotoRow(model, after, if (p.kind == PenaltyCard.HOC_BU) "Ảnh ghi chép buổi học bù" else "Ảnh bàn học sau khi dọn") }
                }
            }
            PenaltyCard.MANG_XA_HOI, PenaltyCard.GIAI_TRI -> {
                if (session != null) Plate { SessionClock(session, model.tick) }
                Txt("Bấm bắt đầu rồi cất điện thoại. Vẫn học, ăn, tập được trong giờ này.", Type.Body, Ink.Soft)
            }
        }
        if (s.item(Item.MIEN_PHAT) > 0) {
            ConfirmKey(
                "Dùng Thẻ miễn phạt (còn ${s.item(Item.MIEN_PHAT)})", "Xóa hình phạt này mà không phải làm?",
                { model.act { pardon(id) }; model.close(Page.PenaltyWork(id)) }, Modifier.fillMaxWidth(), Finish.GREEN, Icon.SHIELD, compact = true,
            )
        }
        Spacer(Modifier.height(1.dp))
    }
}

/** Hình phạt đếm bằng camera: phải làm bao nhiêu, hôm nay đã đếm tới đâu. */
@Composable
private fun CountedPlate(model: AppModel, job: CamJob.Fine) {
    val goal = model.game.camGoal(job) ?: return
    val reps = model.game.camTally(job, model.today).reps.sum()
    Plate(title = "${job.drill.label}: ${goal.text}") {
        Txt("Camera đếm đủ mới xong, không xác nhận tay. Nghỉ ${CamPlan.REST.first}–${CamPlan.REST.last} giây giữa hiệp.", Type.Body)
        if (reps > 0) {
            ProgressRail(reps / goal.total.toFloat(), Modifier.fillMaxWidth().padding(top = 9.dp, bottom = 4.dp), marks = goal.sets)
            Txt("Hôm nay đã đếm $reps/${goal.total} ${if (job.drill.timed) "giây" else "cái"}.", Type.Small, Ink.Soft)
        }
    }
}

private fun photoOk(model: AppModel, slot: String) = !model.options.requirePhoto || model.photosOf(slot).isNotEmpty()

private fun penaltySets(p: Penalty): List<String> = when (p.kind) {
    PenaltyCard.HIT_DAT -> List(p.times) { "Hiệp ${it + 1}: 10 cái hít đất" }
    PenaltyCard.SQUAT -> List(p.times) { "Hiệp ${it + 1}: 15 cái squat" }
    PenaltyCard.PLANK -> List(3 * p.times) { "Lần ${it + 1}: 30 giây" }
    else -> emptyList()
}

@Composable
private fun PenaltyExercises(model: AppModel, p: Penalty) {
    var active by remember { mutableIntStateOf(-1) }
    Txt("Trả lời đủ là xong. Làm sai không bị phạt thêm.", Type.Body, Ink.Soft)
    p.exercises.forEachIndexed { i, e ->
        Plate(title = "Bài ${i + 1}") {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Question(e)
                AnswerBox(e, active == i, { active = if (it) i else -1 }) { v -> model.change { answerPenalty(p.id, i, v) } }
            }
        }
    }
}

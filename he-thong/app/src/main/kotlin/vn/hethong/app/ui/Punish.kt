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
                Plate(title = "Từng hiệp", note = if (p.kind == PenaltyCard.PLANK) "Nghỉ 30–60 giây giữa các lần." else "Nghỉ 60–90 giây giữa các hiệp.") {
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
                if (p.kind == PenaltyCard.HIT_DAT) {
                    val style = Workouts.task(Workouts.drill("hit_dat"), s.cycle.weekOf(model.today), s.training).style
                    Txt("Kiểu đang tập: ${style.name}. ${style.cue}", Type.Body, Ink.Soft)
                }
                Txt("Chóng mặt hoặc đau thì dừng ngay và báo \"Không khỏe\" ở màn Nhiệm vụ, hình phạt được dời chứ không nhân đôi.", Type.Small, Ink.Soft)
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

package vn.hethong.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import vn.hethong.app.ui.craft.Choices
import vn.hethong.app.ui.craft.Finish
import vn.hethong.app.ui.craft.Heading
import vn.hethong.app.ui.craft.Icon
import vn.hethong.app.ui.craft.Ink
import vn.hethong.app.ui.craft.Key
import vn.hethong.app.ui.craft.Plate
import vn.hethong.app.ui.craft.ProgressRail
import vn.hethong.app.ui.craft.Txt
import vn.hethong.app.ui.craft.Type
import vn.hethong.core.CamDrill
import vn.hethong.core.CamJob
import vn.hethong.core.CamPlan
import vn.hethong.core.GameState
import vn.hethong.core.camBlock
import vn.hethong.core.camDrill
import vn.hethong.core.camGoal
import vn.hethong.core.camTally
import vn.hethong.core.eatingAdvice
import vn.hethong.core.penalty
import vn.hethong.core.routine
import vn.hethong.core.stage
import vn.hethong.core.weekdayText

/** Hôm nay là buổi gì và bài nào được chọn sẵn. */
private fun GameState.camDay(date: LocalDate): String {
    val routine = routine(date)
    val fit = camDrill(date)
    val day = "Tuần ${cycle.weekOf(date)}, ${date.weekdayText()}: "
    return day + when {
        fit != null -> "buổi ${routine!!.label}, tập ${fit.label}."
        routine != null -> "buổi ${routine.label}, bài của buổi này chưa đếm được bằng camera. Vẫn tập được 2 bài dưới đây."
        else -> "không có buổi tập. Vẫn tập được 2 bài dưới đây."
    }
}

/** Xem trước khi mở camera: thế nào là một cái, đặt máy ở đâu, phải làm bao nhiêu. */
@Composable
fun CamGuidePage(model: AppModel, page: Page.CamGuide) {
    val s = model.game
    val fine = page.job as? CamJob.Fine
    if (fine != null && s.penalty(fine.id)?.waiting != true) {
        LaunchedEffect(Unit) { model.close(page) }
        return
    }
    var drill by remember { mutableStateOf(page.job.drill) }
    val job = fine ?: CamJob.Train(drill)
    val goal = s.camGoal(job) ?: return
    val tally = s.camTally(job, model.today)
    val full = tally.full(goal)
    val block = s.camBlock(job, model.now)
    // Có thể vừa cấp quyền trong cài đặt của máy rồi quay lại, nên phải xem lại mỗi giây.
    val allowed = remember(model.tick) { model.device.cameraAllowed() }
    var refused by remember { mutableStateOf(false) }

    fun start(next: CamJob) = model.device.askCamera { ok ->
        refused = !ok
        if (ok) model.openCamera(next)
    }

    PageFrame(
        "Đếm bằng camera", { model.back() }, note = if (fine != null) "Hình phạt ${s.penalty(fine.id)!!.card}: ${drill.label.lowercase()}" else s.camDay(model.today),
        bottom = {
            when {
                block != null -> Txt(block, Type.Body, Ink.Gold)
                refused && !allowed -> {
                    Txt("Chưa có quyền camera nên chưa đếm được. Nếu máy mở trang cài đặt thì chọn Quyền, Máy ảnh, Cho phép.", Type.Body, Ink.Gold)
                    Key("Cấp quyền camera", { start(job) }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CAMERA)
                }
                else -> {
                    if (full) Txt("Hôm nay đã đủ bài này.", Type.Strong, Ink.Ok)
                    val go: (@Composable (Modifier) -> Unit)? = if (full) null else { m -> Key(if (tally.reps.isEmpty()) "Bắt đầu" else "Đếm tiếp", { start(job) }, m, Finish.GOLD, Icon.CAMERA) }
                    val trial: @Composable (Modifier) -> Unit = { m -> Key("Đếm thử, không tính vào nhiệm vụ", { start(CamJob.Trial(drill)) }, m, compact = true) }
                    // Xoay ngang thì khung rộng mà thấp: hai phím đứng cạnh nhau, nhường chỗ cho hình.
                    BoxWithConstraints {
                        if (go != null && maxWidth >= 460.dp) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { go(Modifier.weight(1f)); trial(Modifier.weight(1.5f)) }
                        else Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) { go?.invoke(Modifier.fillMaxWidth()); trial(Modifier.fillMaxWidth()) }
                    }
                }
            }
        },
    ) {
        if (fine == null) Choices(CamDrill.entries, drill, { it.label }, { drill = it })
        Plate {
            val reps = tally.reps.sum()
            Heading(goal.text, Type.Title, maxLines = 2)
            Txt("${if (fine == null) "Mức ${s.stage.label}. " else ""}Nghỉ ${CamPlan.REST.first}–${CamPlan.REST.last} giây giữa hiệp. Đủ thì tự xác nhận.", Type.Body, Ink.Soft)
            if (reps > 0) {
                ProgressRail(reps / goal.total.toFloat(), Modifier.fillMaxWidth().padding(top = 9.dp, bottom = 4.dp), marks = goal.sets)
                Txt("Hôm nay đã đếm $reps/${goal.total} cái.", Type.Small, Ink.Soft)
            }
        }
        s.eatingAdvice(model.now)?.let { if (block == null && !full) Notice(Icon.MEAL, "Trước khi tập", it) }
        Plate(title = "Thế nào là 1 cái") {
            CycleArt(drill, Modifier.fillMaxWidth())
            Txt("Đi hết 1 vòng này tính 1 cái.", Type.Strong, Ink.Bright, Modifier.padding(top = 6.dp))
            drill.straight?.let { Txt("Giữ lưng thẳng suốt, vai, hông và mắt cá nằm trên một đường.", Type.Body, Ink.Soft) }
        }
        Plate(title = "Đặt máy") {
            PlaceArt(drill)
            Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                SightArt(drill, Modifier.width(if (drill == CamDrill.HIT_DAT) 150.dp else 84.dp))
                Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                    if (drill == CamDrill.HIT_DAT) {
                        Txt("Đặt máy nằm ngang, sát sàn, tựa vào chồng sách cho gần thẳng đứng.", Type.Body)
                    } else {
                        Txt("Dựng máy đứng trên ghế, cao ngang hông, tựa cho gần thẳng đứng.", Type.Body)
                    }
                }
            }
            Txt("Quay hông về phía máy. Trên màn phải thấy trọn người, từ đầu tới chân.", Type.Body, Ink.Text, Modifier.padding(top = 9.dp))
        }
        Txt("Hình chỉ xử lý trong máy này, không lưu, không gửi đi đâu.", Type.Small, Ink.Soft)
    }
}

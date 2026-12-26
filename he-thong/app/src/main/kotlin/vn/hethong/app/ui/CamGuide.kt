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
import vn.hethong.core.Routine
import vn.hethong.core.Stage
import vn.hethong.core.camBlock
import vn.hethong.core.camGoal
import vn.hethong.core.camTally
import vn.hethong.core.eatingAdvice
import vn.hethong.core.penalty
import vn.hethong.core.text
import vn.hethong.core.trainOf
import vn.hethong.core.weekdayText
import vn.hethong.core.workouts

/** Cách làm từng bài, một hai câu ngắn. */
val CamDrill.how: String
    get() = when (this) {
        CamDrill.BAY_VAI -> "Đứng thẳng, hai tay xuôi theo người, cầm chai nước hoặc để tay không. Dang hai tay sang ngang tới vai rồi hạ xuống."
        CamDrill.HIT_DAT -> "Chống hai tay, người thẳng từ vai tới gót. Hạ ngực gần sát sàn rồi đẩy lên cho tay duỗi thẳng."
        CamDrill.HIT_RONG -> "Như hít đất thường, nhưng hai bàn tay đặt rộng, cách nhau từ 1,6 lần bề rộng vai."
        CamDrill.HIT_HEP -> "Như hít đất thường, nhưng hai bàn tay đặt gần nhau, không rộng hơn vai."
        CamDrill.HIT_MONG -> "Chống tay, hai chân thẳng, đẩy mông lên cao thành hình chữ V ngược. Hạ đầu xuống giữa hai tay rồi đẩy lên."
        CamDrill.SQUAT -> "Đứng hai chân rộng bằng vai. Ngồi xuống như ngồi ghế rồi đứng thẳng lên."
        CamDrill.LUNGE -> "Bước một chân lên trước, hạ người cho cả hai gối gập vuông góc rồi đứng thẳng lên. Mỗi chân làm đủ số cái, đổi chân lúc nào cũng được."
        CamDrill.GAP_BUNG -> "Nằm ngửa, co gối, hai tay để trước ngực. Gập người lên cho ngực gần đùi rồi nằm xuống."
        CamDrill.NANG_CHAN -> "Nằm ngửa, hai chân duỗi thẳng. Nâng hai chân lên cao rồi hạ xuống gần sát sàn."
        CamDrill.PLANK -> "Chống hai khuỷu tay xuống sàn, giữ người thẳng từ vai tới gót và đứng yên."
    }

/** Hôm nay là buổi gì. */
private fun GameState.camDay(date: LocalDate): String =
    "Tuần ${cycle.weekOf(date)}, ${date.weekdayText()}: " + (trainOf(date)?.text ?: "ngày trống, xong 1 bài là đạt")

/** Xem trước khi mở camera: làm thế nào, thế nào là một cái, đặt máy ở đâu, phải làm bao nhiêu. */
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
    val goal = s.camGoal(job)
    val works = s.workouts(model.today)
    val work = works.firstOrNull { drill in it.drills }
    // Ngày trống thì bài nào cũng tính. Ngày có buổi thì chỉ tính các bài của buổi đó.
    val counts = goal != null && (fine != null || work != null || s.trainOf(model.today) == null)
    val tally = s.camTally(job, model.today)
    val full = goal != null && tally.full(goal)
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
                    Key("Cấp quyền camera", { start(if (counts && !full) job else CamJob.Trial(drill)) }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CAMERA)
                }
                else -> {
                    if (counts && full) Txt("Hôm nay đã đủ bài này.", Type.Strong, Ink.Ok)
                    val go: (@Composable (Modifier) -> Unit)? = if (!counts || full) null else { m -> Key(if (tally.reps.isEmpty()) "Bắt đầu" else "Đếm tiếp", { start(job) }, m, Finish.GOLD, Icon.CAMERA) }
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
        if (fine == null) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Choices(Routine.entries, drill.routine, { it.label }, { pick -> if (pick != drill.routine) drill = works.firstOrNull { it.routine == pick }?.next ?: CamDrill.entries.first { it.routine == pick } }, even = true)
            Choices(CamDrill.entries.filter { it.routine == drill.routine }, drill, { it.label }, { drill = it })
        }
        Plate {
            val reps = tally.reps.sum()
            Heading(goal?.text ?: "Chưa tới mức này", Type.Title, maxLines = 2)
            Txt(drill.how, Type.Body, Ink.Text, Modifier.padding(top = 2.dp))
            val rest = "Nghỉ ${CamPlan.REST.first}–${CamPlan.REST.last} giây giữa hiệp."
            Txt(
                when {
                    goal == null -> "Bài này bắt đầu ở giai đoạn ${Stage.entries.first { drill.goals[it.ordinal] != null }.label}. Bây giờ chỉ đếm thử được."
                    fine != null -> "$rest Đủ thì hình phạt tự xác nhận."
                    !counts -> "Bài này không nằm trong buổi hôm nay nên chỉ đếm thử được."
                    work != null -> "Mức ${s.stage.label}. $rest Đủ ${work.drills.size} bài của buổi thì việc Vận động tự xác nhận."
                    else -> "Mức ${s.stage.label}. $rest Đủ bài này thì việc Vận động tự xác nhận."
                },
                Type.Body, Ink.Soft, Modifier.padding(top = 6.dp),
            )
            if (goal != null && reps > 0) {
                ProgressRail(reps / goal.total.toFloat(), Modifier.fillMaxWidth().padding(top = 9.dp, bottom = 4.dp), marks = goal.sets)
                Txt("Hôm nay đã đếm $reps/${goal.total} ${if (drill.timed) "giây" else "cái"}.", Type.Small, Ink.Soft)
            }
        }
        val first = work?.next
        if (block == null && first != null && !full && drill.ordinal > first.ordinal) Txt("Làm từ dễ đến khó: nên xong ${first.label} trước.", Type.Body, Ink.Gold)
        s.eatingAdvice(model.now)?.let { if (block == null && counts && !full) Notice(Icon.MEAL, "Trước khi tập", it) }
        Plate(title = if (drill.timed) "Thế nào là đúng" else "Thế nào là 1 cái") {
            CycleArt(drill, Modifier.fillMaxWidth())
            Txt(drill.loopText, Type.Strong, Ink.Bright, Modifier.padding(top = 6.dp))
        }
        Plate(title = "Đặt máy") {
            PlaceArt(drill)
            Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                SightArt(drill, Modifier.width(if (drill.aim.lying) 150.dp else 84.dp))
                Txt(drill.aim.placeText, Type.Body, Ink.Text, Modifier.weight(1f))
            }
            Txt(drill.aim.seen.replaceFirstChar(Char::uppercase) + ".", Type.Body, Ink.Text, Modifier.padding(top = 9.dp))
        }
        Txt("Hình chỉ xử lý trong máy này, không lưu, không gửi đi đâu.", Type.Small, Ink.Soft)
    }
}

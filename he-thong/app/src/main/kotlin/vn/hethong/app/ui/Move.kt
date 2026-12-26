package vn.hethong.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import vn.hethong.app.ui.craft.*
import vn.hethong.core.*

/**
 * Khung Vận động. Ngày có buổi tập thì là danh sách bài, camera đếm đủ mới đạt. Ngày trống thì ghi tay việc đã làm, hoặc
 * tập một bài bằng camera.
 */
@Composable
fun MoveSheet(model: AppModel, ask: Sheet.Move) {
    val s = model.game
    val rec = s.recordOrPreview(model.today)
    val train = s.trainOf(model.today)
    val works = s.workouts(model.today)
    val resting = rec.sick != null || rec.unwell
    val note = when {
        train == null -> "Vận động bất kỳ, cộng dồn từ ${Rules.MOVE_MINUTES} phút là đạt."
        train.done -> "Đã xong ${train.text}."
        else -> "Hôm nay có ${train.text}, camera đếm đủ mới đạt."
    }
    SheetFrame("Vận động", note) {
        if (rec.moves.isNotEmpty()) {
            Pocket(Modifier.fillMaxWidth()) {
                rec.moves.forEach { m -> Txt("${clockText(m.at)}  ${m.text}", Type.Body) }
                val done = rec.moveXp > 0
                Txt(
                    if (done && train != null) "Đã đạt." else if (done) "Đã đạt. Ghi thêm thì chỉ lấy mức XP cao nhất." else "Cộng dồn ${rec.moveMinutes}/${Rules.MOVE_MINUTES} phút",
                    Type.Small, if (done) Ink.Ok else Ink.Soft,
                )
            }
        }
        if (resting && works.any { it.next != null }) Notice(Icon.SICK, "Hôm nay nghỉ tập", "Buổi tập dời sang ngày trống kế tiếp, không tính lỗi. Khỏe lại thì bấm Sức khỏe bên dưới.")
        works.forEach { WorkPlate(model, it) }
        if (works.isNotEmpty()) TrainKeys(model, works, resting)
        if (train == null) HandMove(model, ask, works.isEmpty())
        StageLine(s, model.today)
    }
}

/** Các bài của một buổi, theo thứ tự từ dễ đến khó, kèm số đã đếm được. */
@Composable
private fun WorkPlate(model: AppModel, work: Workout) {
    val s = model.game
    val owed = work.owed
    Plate(
        title = "Buổi ${work.routine.label}", note = if (owed == null) "Làm lần lượt từ dễ đến khó." else "Hoãn từ ${LocalDate.parse(owed.from).dayMonth()}, hôm nay phải làm.",
        trailing = { Tag("${work.done.size}/${work.drills.size} bài", if (work.next == null) Ink.Ok else Ink.Soft) },
    ) {
        work.drills.forEachIndexed { i, drill ->
            val job = CamJob.Train(drill)
            val goal = s.camGoal(job) ?: return@forEachIndexed
            val done = drill in work.done
            val reps = s.camTally(job, model.today).reps.sum()
            val state = if (done) "đã đủ" else if (reps > 0) "đã đếm $reps/${goal.total} ${if (drill.timed) "giây" else "cái"}" else null
            if (i > 0) InkLine()
            TapRow({ model.open(Page.CamGuide(job)) }, describe = listOfNotNull(drill.label, goal.text, state).joinToString(", ")) {
                Row(Modifier.padding(vertical = 8.dp), Arrangement.spacedBy(13.dp), Alignment.CenterVertically) {
                    Tick(if (done) Mark.DONE else Mark.TODO)
                    Column(Modifier.weight(1f)) {
                        Txt(drill.label, Type.Strong, Ink.Bright)
                        Txt(listOfNotNull(goal.short, state).joinToString(", "), Type.Small, if (done) Ink.Ok else Ink.Soft)
                    }
                    Glyph(Icon.NEXT, Ink.Faint, 20.dp)
                }
            }
        }
    }
}

@Composable
private fun TrainKeys(model: AppModel, works: List<Workout>, resting: Boolean) {
    val s = model.game
    val next = works.firstNotNullOfOrNull { it.next }
    if (next == null) Txt("Đủ buổi hôm nay. Muốn tập thêm thì bấm vào bài, chọn Đếm thử.", Type.Body, Ink.Ok)
    else {
        val job = CamJob.Train(next)
        val block = s.camBlock(job, model.now)
        val fresh = works.all { it.done.isEmpty() } && s.camTally(job, model.today).reps.isEmpty()
        if (block == null) {
            if (fresh) Txt(CamPlan.WARM_UP, Type.Body)
            Key("${if (fresh) "Bắt đầu" else "Tập tiếp"}: ${next.label}", { model.open(Page.CamGuide(job)) }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CAMERA)
        } else if (!resting) Txt(block, Type.Body, Ink.Gold)
        Key(if (resting) "Sức khỏe" else "Không khỏe", { model.sheet = Sheet.Sick }, Modifier.fillMaxWidth(), Finish.DARK, Icon.SICK, compact = true)
    }
}

/** Đang ở giai đoạn nào, còn bao nhiêu buổi thì lên. */
@Composable
private fun StageLine(s: GameState, today: LocalDate) {
    if (s.options.handTrain) return
    val higher = Stage.entries.getOrNull(s.stage.ordinal + 1)
    val coming = if (s.trainOf(today) != null) null else (1L..6L).map { today.plusDays(it) }.firstOrNull { s.trainOf(it) != null }
    if (coming != null) Txt("Buổi tập kế tiếp: ${s.trainOf(coming)!!.text}, ${coming.weekdayText()} ${coming.dayMonth()}, ${clockText(s.moveSlot(coming).start)}.", Type.Body, Ink.Text)
    if (higher == null) return
    val score = s.stageScore(today.plusDays(1))
    Txt("Giai đoạn ${s.stage.label}: ${CamPlan.STAGE_WEEKS} tuần gần nhất xong ${score.done}/${score.whole} buổi. Xong từ ${score.need} buổi thì lên giai đoạn ${higher.label}.", Type.Small, Ink.Soft)
}

/** Ngày trống: ghi tay việc đã làm. [gold] là việc chính của khung, không có buổi hoãn nào phải làm trước. */
@Composable
private fun HandMove(model: AppModel, ask: Sheet.Move, gold: Boolean) {
    var text by remember { mutableStateOf(ask.text) }
    fun guess(line: String) = guessMove(line).takeIf { it != MoveKind.BUOI_TAP } ?: MoveKind.NHE
    var kind by remember { mutableStateOf(guess(ask.text)) }
    var chosen by remember { mutableStateOf(false) }
    var minutes by remember { mutableIntStateOf(15) }
    if (gold && model.device.canCount) Key("Tập 1 bài bằng camera", { model.open(Page.CamGuide(CamJob.Train(CamDrill.HIT_DAT))) }, Modifier.fillMaxWidth(), Finish.OAK, Icon.CAMERA, compact = true)
    if (model.device.canCount || !gold) InkLine()
    Label(if (model.device.canCount) "Hoặc ghi việc đã làm" else "Ghi việc đã làm", Type.Label, Ink.Soft)
    Field(text, { next ->
        text = next.take(80)
        if (!chosen && next.isNotBlank()) kind = guess(next)
    }, Modifier.fillMaxWidth(), "đi bộ, khiêng đồ, đá cầu...")
    Choices(listOf(MoveKind.NHE, MoveKind.DOI_THUONG, MoveKind.O_TRUONG), kind, { it.label }, { kind = it; chosen = true })
    Row(verticalAlignment = Alignment.CenterVertically) {
        Txt("Số phút", Type.Body, Ink.Text, Modifier.weight(1f))
        Stepper(minutes, { minutes = it }, 5..300, step = 5, text = { "$it phút" }, describe = "5 phút")
    }
    Key("Ghi nhận", {
        val reply = model.act { checkMove(kind, text, minutes) }
        if (reply.lines.isNotEmpty()) model.sheet = null
    }, Modifier.fillMaxWidth(), if (gold) Finish.GOLD else Finish.OAK, Icon.CHECK)
    Txt(
        when (kind) {
            MoveKind.NHE -> "Đi bộ, giãn cơ: Thể lực +1."
            MoveKind.O_TRUONG -> "Giờ thể dục ở trường: Thể lực +3."
            else -> "Khiêng đồ, chạy nhảy, thể thao: Thể lực +3."
        },
        Type.Small, Ink.Soft,
    )
}

// ---------------------------------------------------------------------------
// Hoãn việc, báo ốm
// ---------------------------------------------------------------------------

@Composable
fun DeferSheet(model: AppModel, ask: Sheet.Defer) {
    val s = model.game
    val list = s.missions(model.today).filter { it.id.deferrable && it.mark == Mark.TODO && it.carried == null }
    var pick by remember { mutableStateOf(ask.mission ?: list.firstOrNull()?.id) }
    var reason by remember { mutableStateOf("") }
    val cards = s.item(Item.HOAN)
    SheetFrame("Thẻ hoãn", if (cards > 0) "Đang có $cards" else "Đã dùng hết", lead = { ThingLead(Item.HOAN.thing) }) {
        Txt("Dời 1 việc sang mai, không tính lỗi hôm nay. Mai phải làm, không hoãn tiếp được.", Type.Body, Ink.Text)
        if (list.isEmpty()) {
            Empty("Không còn việc nào hoãn được. Bữa ăn và tổng kết cuối ngày không hoãn được.")
            return@SheetFrame
        }
        Choices(list.map { it.id }, pick, { id -> list.first { it.id == id }.title }, { pick = it })
        Field(reason, { reason = it.take(120) }, Modifier.fillMaxWidth(), "Lý do, ví dụ: họp nhóm đến 21 giờ")
        Key("Dùng 1 Thẻ hoãn (còn $cards)", {
            val reply = model.act { defer(pick ?: MissionId.HOC, reason) }
            if (reply.accepted) model.sheet = null
        }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CARD, enabled = cards > 0 && reason.isNotBlank() && pick != null)
        if (cards == 0) Txt("Hết Thẻ hoãn. Có thêm khi lên cấp hoặc quay được ở ngày hoàn hảo.", Type.Small, Ink.Gold)
        val waiting = s.carried.filter { !it.done && it.due > model.today.toString() }
        waiting.forEach { Txt("Đã dời: ${it.mission.label} sang ${LocalDate.parse(it.due).dayMonth()}", Type.Small, Ink.Soft) }
    }
}

@Composable
fun SickSheet(model: AppModel) {
    var text by remember { mutableStateOf("") }
    val rec = model.game.recordOrPreview(model.today)
    val down = rec.sick != null || rec.unwell
    SheetFrame("Sức khỏe", if (rec.sick != null) "Hôm nay đang nghỉ ốm" else if (down) "Hôm nay đang dừng việc thể lực" else "Hôm nay không khỏe thì báo ở đây") {
        if (down) Key("Đã khỏe lại", { model.act { recover() }; model.sheet = null }, Modifier.fillMaxWidth(), Finish.GREEN, Icon.CHECK)
        if (rec.sick == null) Plate(title = "Ốm") {
            Txt("Chỉ giữ ăn uống với 80% mục tiêu, còn lại nghỉ và không tính lỗi. Buổi tập dời sang ngày trống kế tiếp. Hình phạt dời sang mai, không nhân đôi.")
            Spacer(Modifier.height(12.dp))
            Field(text, { text = it.take(80) }, Modifier.fillMaxWidth(), "sốt, đau bụng...")
            Spacer(Modifier.height(12.dp))
            Key("Báo ốm hôm nay", { model.act { reportSick(text) }; model.sheet = null }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.SICK)
        }
        if (!down) Plate(title = "Chóng mặt hoặc đau khớp") {
            Txt("Dừng mọi việc thể lực hôm nay, các việc khác vẫn tính như thường. Buổi tập dời sang ngày trống kế tiếp, không tính lỗi.")
            Spacer(Modifier.height(12.dp))
            Key("Dừng việc thể lực", { model.act { reportUnwell() }; model.sheet = null }, Modifier.fillMaxWidth(), Finish.OAK, Icon.WARN)
        }
        Txt("Ngất, tim đập nhanh khi nghỉ, khó thở, phù chân hoặc tiêu chảy kéo dài: đi khám ngay.", Type.Body, Ink.Red)
    }
}

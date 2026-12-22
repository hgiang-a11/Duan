package vn.hethong.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import vn.hethong.app.ui.metal.Alloy
import vn.hethong.app.ui.metal.Choices
import vn.hethong.app.ui.metal.Cut
import vn.hethong.app.ui.metal.CutText
import vn.hethong.app.ui.metal.Digits
import vn.hethong.app.ui.metal.Field
import vn.hethong.app.ui.metal.Finish
import vn.hethong.app.ui.metal.Groove
import vn.hethong.app.ui.metal.Icon
import vn.hethong.app.ui.metal.Ink
import vn.hethong.app.ui.metal.Key
import vn.hethong.app.ui.metal.LocalTap
import vn.hethong.app.ui.metal.Plate
import vn.hethong.app.ui.metal.Pocket
import vn.hethong.app.ui.metal.ProgressRail
import vn.hethong.app.ui.metal.Stepper
import vn.hethong.app.ui.metal.Stud
import vn.hethong.app.ui.metal.Tag
import vn.hethong.app.ui.metal.TapRow
import vn.hethong.app.ui.metal.Txt
import vn.hethong.app.ui.metal.Type
import vn.hethong.app.ui.metal.steel
import vn.hethong.core.DrillTask
import vn.hethong.core.Item
import vn.hethong.core.Mark
import vn.hethong.core.MissionId
import vn.hethong.core.MoveKind
import vn.hethong.core.Rules
import vn.hethong.core.WorkoutPlan
import vn.hethong.core.Workouts
import vn.hethong.core.checkMove
import vn.hethong.core.clockText
import vn.hethong.core.dayMonth
import vn.hethong.core.defer
import vn.hethong.core.eatingAdvice
import vn.hethong.core.finishWorkout
import vn.hethong.core.guessMove
import vn.hethong.core.missions
import vn.hethong.core.recordOrPreview
import vn.hethong.core.reportSick
import vn.hethong.core.reportUnwell

@Composable
fun MoveSheet(model: AppModel, ask: Sheet.Move) {
    val s = model.game
    val rec = s.recordOrPreview(model.today)
    val day = s.plan.day(model.today)
    var text by remember { mutableStateOf(ask.text) }
    var kind by remember { mutableStateOf(if (ask.text.isNotBlank()) guessMove(ask.text).first.takeIf { it != MoveKind.BUOI_TAP } ?: MoveKind.NHE else MoveKind.NHE) }
    var chosen by remember { mutableStateOf(false) }
    var minutes by remember { mutableIntStateOf(15) }
    val total = rec.moveMinutes
    SheetFrame(model, "Vận động", "Vận động bất kỳ, cộng dồn từ ${Rules.MOVE_MINUTES} phút là đạt.") {
        if (rec.moves.isNotEmpty()) {
            Pocket(Modifier.fillMaxWidth()) {
                rec.moves.forEach { m -> Txt("${clockText(m.at)}  ${m.text}", Type.Body) }
                Txt(if (rec.moveXp > 0) "Đã đạt. Ghi thêm thì chỉ lấy mức XP cao nhất." else "Cộng dồn $total/${Rules.MOVE_MINUTES} phút", Type.Small, if (rec.moveXp > 0) Ink.Ok else Ink.Soft)
            }
        }
        Key(
            day.workout?.let { "Tập theo bài: ${it.title}" } ?: "Tập theo bài gợi ý", { model.open(Page.Workout) },
            Modifier.fillMaxWidth(), if (day.workout != null) Finish.BRASS else Finish.STEEL, Icon.BARBELL, compact = day.workout == null,
        )
        Groove()
        CutText("Hoặc ghi việc đã làm", Type.Label, Ink.Soft)
        Field(text, { next ->
            text = next.take(80)
            if (!chosen && next.isNotBlank()) kind = guessMove(next).first.takeIf { it != MoveKind.BUOI_TAP } ?: MoveKind.NHE
        }, Modifier.fillMaxWidth(), "đi bộ, khiêng đồ, đá cầu...")
        Choices(listOf(MoveKind.NHE, MoveKind.DOI_THUONG, MoveKind.O_TRUONG), kind, { it.label }, { kind = it; chosen = true })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt("Số phút", Type.Body, Ink.Text, Modifier.weight(1f))
            Stepper(minutes, { minutes = it }, 5..300, step = 5, text = { "$it phút" }, describe = "5 phút")
        }
        Key("Check vận động", {
            val reply = model.act { checkMove(kind, text, minutes) }
            if (reply.lines.isNotEmpty()) model.sheet = null
        }, Modifier.fillMaxWidth(), if (day.workout != null) Finish.STEEL else Finish.BRASS, Icon.CHECK)
        Txt(
            when (kind) {
                MoveKind.NHE -> "Đi bộ, giãn cơ: Thể lực +1."
                MoveKind.O_TRUONG -> "Giờ thể dục ở trường: Thể lực +3."
                else -> "Khiêng đồ, chạy nhảy, thể thao: Thể lực +3."
            },
            Type.Small, Ink.Soft,
        )
    }
}

/** Buổi tập đang làm dở: số lần từng hiệp, giờ bắt đầu, giờ hết nghỉ. */
@Stable
class WorkoutRun {
    var plan: WorkoutPlan? by mutableStateOf(null)
    val reps = mutableStateMapOf<String, List<Int>>()
    val warm = mutableStateListOf<Int>()
    var startedMs by mutableStateOf(0L)
    var restUntilMs by mutableStateOf(0L)
    var picked by mutableStateOf<Pair<String, Int>?>(null)

    fun reset(next: WorkoutPlan?) {
        plan = next
        reps.clear()
        warm.clear()
        startedMs = 0
        restUntilMs = 0
        picked = null
    }

    companion object {
        /** Giữa khoảng 60–90 giây của tài liệu gốc. */
        const val REST_MS = 75_000L
    }
}

@Composable
fun WorkoutPage(model: AppModel) {
    val s = model.game
    val run = model.workout
    val suggested = s.plan.day(model.today).workout
    val plan = run.plan ?: suggested ?: WorkoutPlan.A
    val tasks = Workouts.session(plan, s.cycle.weekOf(model.today), s.training)
    val done = run.reps.values.sumOf { r -> r.count { it > 0 } }
    val total = tasks.sumOf { it.sets }
    KeepAwake(model)
    PageFrame(
        plan.title, { model.back() }, note = plan.focus,
        bottom = {
            RestBar(model, run)
            ConfirmKey(
                "Xong buổi tập", if (done in 1 until total) "Mới $done/$total hiệp. Làm ít hiệp hơn vẫn đạt. Chốt buổi tập?" else null,
                {
                    val minutes = if (run.startedMs > 0) ((model.now.epochMs - run.startedMs) / 60_000).toInt().coerceIn(Rules.MOVE_MINUTES, 180) else Rules.MOVE_MINUTES
                    val reply = model.act { finishWorkout(run.reps.toMap(), minutes) }
                    if (reply.accepted) {
                        run.reset(null)
                        model.show(Tab.TODAY)
                    }
                },
                Modifier.fillMaxWidth(), Finish.BRASS, Icon.CHECK, enabled = done > 0,
            )
        },
    ) {
        val rec = s.recordOrPreview(model.today)
        if (rec.sick != null || rec.unwell) Notice(Icon.SICK, "Hôm nay nghỉ tập", "Đã báo ốm hoặc không khỏe. Khỏe lại rồi tập tiếp.", Ink.Rust)
        s.eatingAdvice(model.now)?.let { Notice(Icon.MEAL, "Trước khi tập", it) }
        if (done == 0) Choices(WorkoutPlan.entries, plan, { it.title }, { run.reset(it) })
        Plate(title = "Khởi động 3 phút") {
            Workouts.WARM_UP.forEachIndexed { i, text ->
                TapRow({ if (i in run.warm) run.warm.remove(i) else run.warm.add(i); if (run.startedMs == 0L) run.startedMs = model.tick.epochMs }) {
                    Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Stud(if (i in run.warm) Mark.DONE else Mark.TODO)
                        Spacer(Modifier.width(12.dp))
                        Txt(text, Type.Body)
                    }
                }
            }
        }
        Txt(Workouts.EFFORT, Type.Body, Ink.Soft)
        tasks.forEach { DrillPlate(model, run, it) }
        Txt("Cuối buổi: ${Workouts.COOL_DOWN.replaceFirstChar(Char::lowercase)}.", Type.Body, Ink.Soft)
    }
}

@Composable
private fun DrillPlate(model: AppModel, run: WorkoutRun, t: DrillTask) {
    val id = t.drill.id
    val reps = run.reps[id] ?: List(t.sets) { 0 }
    Plate(title = t.drill.name, note = t.style.name, trailing = { Tag("${t.from}–${t.to} ${t.drill.unit}", Ink.Text) }) {
        Txt(t.style.cue, Type.Body, Ink.Soft)
        t.last?.let { Txt("Lần trước: ${it.filter { n -> n > 0 }.joinToString(" / ")} ${t.drill.unit}", Type.Small, Ink.Soft) }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            reps.forEachIndexed { i, n ->
                SetSlot("Hiệp ${i + 1}", n, run.picked == id to i, Modifier.weight(1f)) {
                    if (n == 0) {
                        // Hiệp mới: điền số đã làm được ở hiệp trước, chưa có thì lấy mốc thấp.
                        val guess = reps.take(i).lastOrNull { it > 0 } ?: t.last?.getOrNull(i)?.takeIf { it > 0 } ?: t.from
                        run.reps[id] = reps.mapIndexed { k, v -> if (k == i) guess else v }
                        run.restUntilMs = model.tick.epochMs + WorkoutRun.REST_MS
                        if (run.startedMs == 0L) run.startedMs = model.tick.epochMs
                        run.picked = id to i
                    } else {
                        run.picked = if (run.picked == id to i) null else id to i
                    }
                }
            }
        }
        val picked = run.picked?.takeIf { it.first == id }?.second
        if (picked != null) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt("Hiệp ${picked + 1} làm được", Type.Body, Ink.Soft, Modifier.weight(1f))
                Stepper(
                    reps[picked], { n -> run.reps[id] = reps.mapIndexed { k, v -> if (k == picked) n else v }; if (n == 0) run.picked = null },
                    0..300, step = if (t.drill.unit == "giây") 5 else 1, describe = t.drill.unit,
                )
            }
        }
    }
}

@Composable
private fun SetSlot(label: String, n: Int, picked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tap = LocalTap.current
    Column(
        modifier.heightIn(min = 72.dp).steel(if (n > 0) Cut.Key.copy(alloy = Alloy.PATINA_KEY) else Cut.Pocket)
            .drawBehind { if (picked) drawRect(Ink.Brass, Offset(size.width * 0.28f, size.height - 6.dp.toPx()), Size(size.width * 0.44f, 2.dp.toPx())) }
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { tap(); onClick() }
            .semantics { contentDescription = if (n > 0) "$label: $n" else "$label chưa làm" }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        CutText(label, Type.Tiny, if (n > 0) Finish.PATINA.ink else Ink.Soft)
        CutText(if (n > 0) "$n" else "–", Type.Title, if (n > 0) Ink.Bright else Ink.Faint)
    }
}

/** Thanh nghỉ giữa hiệp. Hết giờ thì rung. */
@Composable
private fun RestBar(model: AppModel, run: WorkoutRun) {
    val left = run.restUntilMs - model.tick.epochMs
    LaunchedEffect(run.restUntilMs, left <= 0) {
        if (run.restUntilMs > 0 && left <= 0) {
            model.buzz(Buzz.STAMP)
            run.restUntilMs = 0
        }
    }
    if (left > 0) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CutText("Nghỉ", Type.Label, Ink.Soft)
            Digits(countdown(left), Type.Title, Ink.Bright)
            Box(Modifier.weight(1f)) { ProgressRail((left.toFloat() / WorkoutRun.REST_MS).coerceIn(0f, 1f)) }
            Key("Bỏ qua", { run.restUntilMs = 0 }, compact = true)
        }
    }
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
    SheetFrame(model, "Thẻ hoãn", "Dời 1 việc sang mai, không tính lỗi hôm nay. Mai phải làm, không hoãn tiếp được.") {
        if (list.isEmpty()) {
            Empty("Không còn việc nào hoãn được. Bữa ăn và check cuối ngày không hoãn được.")
            return@SheetFrame
        }
        Choices(list.map { it.id }, pick, { id -> list.first { it.id == id }.title }, { pick = it })
        Field(reason, { reason = it.take(120) }, Modifier.fillMaxWidth(), "Lý do, ví dụ: họp nhóm đến 21 giờ")
        Key("Dùng 1 Thẻ hoãn (còn $cards)", {
            val reply = model.act { defer(pick ?: MissionId.HOC, reason) }
            if (reply.accepted) model.sheet = null
        }, Modifier.fillMaxWidth(), Finish.BRASS, Icon.CARD, enabled = cards > 0 && reason.isNotBlank() && pick != null)
        if (cards == 0) Txt("Hết Thẻ hoãn. Có thêm khi lên cấp hoặc quay được ở ngày hoàn hảo.", Type.Small, Ink.Brass)
        val waiting = s.carried.filter { !it.done && it.due > model.today.toString() }
        waiting.forEach { Txt("Đã dời: ${it.mission.label} sang ${LocalDate.parse(it.due).dayMonth()}", Type.Small, Ink.Soft) }
    }
}

@Composable
fun SickSheet(model: AppModel) {
    var text by remember { mutableStateOf("") }
    SheetFrame(model, "Hôm nay không khỏe") {
        Plate(title = "Ốm") {
            Txt("Chỉ giữ ăn uống với 80% mục tiêu, còn lại nghỉ và không tính lỗi. Thẻ phạt dời sang mai, không nhân đôi.")
            Spacer(Modifier.height(12.dp))
            Field(text, { text = it.take(80) }, Modifier.fillMaxWidth(), "sốt, đau bụng...")
            Spacer(Modifier.height(12.dp))
            Key("Báo ốm hôm nay", { model.act { reportSick(text) }; model.sheet = null }, Modifier.fillMaxWidth(), Finish.BRASS, Icon.SICK)
        }
        Plate(title = "Chóng mặt hoặc đau khớp") {
            Txt("Dừng mọi việc thể lực hôm nay, các việc khác vẫn tính như thường.")
            Spacer(Modifier.height(12.dp))
            Key("Dừng việc thể lực", { model.act { reportUnwell() }; model.sheet = null }, Modifier.fillMaxWidth(), Finish.STEEL, Icon.WARN)
        }
        Txt("Ngất, tim đập nhanh khi nghỉ, khó thở, phù chân hoặc tiêu chảy kéo dài: đi khám ngay.", Type.Body, Ink.Rust)
    }
}

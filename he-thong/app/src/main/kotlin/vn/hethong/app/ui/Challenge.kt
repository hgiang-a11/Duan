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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.hethong.app.ui.craft.*
import vn.hethong.core.*

@Composable
fun ChallengePage(model: AppModel) {
    val c = model.game.challenge
    when {
        c == null -> ChallengeLobby(model)
        c.finished -> ChallengeResult(model, c)
        else -> ChallengeRunning(model, c)
    }
}

@Composable
private fun ChallengeLobby(model: AppModel) {
    val s = model.game
    val cards = s.item(Item.THU_THACH)
    val used = s.recordOrPreview(model.today).challengeUsed
    var pick by remember { mutableStateOf<ChallengeType?>(null) }
    var roll by remember { mutableStateOf<ChallengeRoll?>(null) }
    var stopped by remember { mutableStateOf(false) }
    var measuring by remember { mutableStateOf(false) }
    val block = pick?.takeIf { it == ChallengeType.THE_LUC }?.let { s.physicalChallengeBlock(model.now) }
    val needBase = pick == ChallengeType.GO_PHIM && s.typingBase == null
    PageFrame(
        "Thẻ thử thách", { model.back() }, note = "Còn $cards thẻ · mỗi ngày tối đa 1 thẻ",
        bottom = {
            if (cards == 0) Txt("Chưa có Thẻ thử thách. Chọn khi lên cấp hoặc quay được ở ngày hoàn hảo.", Type.Body, Ink.Gold)
            else if (used) Txt("Hôm nay đã dùng 1 thẻ. Mai chơi tiếp.", Type.Body, Ink.Gold)
            block?.let { Txt(it, Type.Body, Ink.Gold) }
            if (needBase) {
                Key("Đo tốc độ gõ trước", { measuring = true }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.PEN)
            } else {
                Key(
                    pick?.let { "Bắt đầu ${it.label}, ${it.minutes} phút" } ?: "Chọn một loại",
                    { pick?.let { t -> model.act { startChallenge(t, roll) } } }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.BOLT,
                    enabled = pick != null && cards > 0 && !used && block == null,
                )
            }
        },
    ) {
        if (measuring) {
            Plate(title = "Đo tốc độ nền", note = "Chưa tốn thẻ. Gõ hết đoạn là xong.") {
                TypingBox(BASE_PASSAGE, null) { speed, accuracy ->
                    if (accuracy >= 90) {
                        model.change { setTypingBase(speed) }
                        measuring = false
                    }
                }
            }
        }
        Txt("Qua mỗi ải XP nhân đôi: 5, 10, 20, 40. Hết giờ hoặc dừng giữa chừng vẫn giữ phần đã làm.", Type.Body, Ink.Soft)
        Plate(title = "Quay ngẫu nhiên") {
            val r = roll
            if (r != null) {
                Middle { Drums(listOf(r.digits.last()), true) { stopped = true; model.buzz(Buzz.STAMP); pick = r.type } }
                Spacer(Modifier.height(10.dp))
                if (stopped) Txt(r.type?.let { "Ra ${it.label}." } ?: "Ra số 9: tự chọn loại bên dưới.", Type.Strong, Ink.Bright, Modifier.fillMaxWidth(), TextAlign.Center)
            } else {
                Key("Quay 1 số", { roll = s.rollChallenge(model.tick) }, Modifier.fillMaxWidth(), Finish.OAK, Icon.STAR, compact = true, enabled = cards > 0 && !used)
            }
        }
        val locked = roll != null && roll?.type != null
        Plate(title = if (locked) "Loại đã quay" else "Hoặc tự chọn") {
            ChallengeType.entries.filter { !locked || it == roll?.type }.forEachIndexed { i, t ->
                if (i > 0) InkLine()
                TapRow({ pick = t }) {
                    Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Tick(if (pick == t) Mark.DONE else Mark.TODO)
                        Spacer(Modifier.width(13.dp))
                        Column(Modifier.weight(1f)) {
                            Txt(t.label, Type.Strong, Ink.Bright)
                            Txt(t.about, Type.Small, Ink.Soft)
                        }
                        Label("${t.minutes}'", Type.Label, Ink.Soft, Modifier.padding(start = 12.dp))
                    }
                }
            }
        }
        s.typingBase?.let { Txt("Tốc độ gõ nền: $it từ/phút", Type.Small, Ink.Soft) }
    }
}

private const val BASE_PASSAGE = "The quick brown fox jumps over the lazy dog while a calm river keeps moving past the old stone bridge."

@Composable
private fun ChallengeRunning(model: AppModel, c: Challenge) {
    var active by remember(c.gate) { mutableIntStateOf(-1) }
    KeepAwake(model)
    val left = c.leftMs(model.tick)
    PageFrame(
        c.type.label, { model.back() }, note = "Ải ${c.gate}/${c.type.gates} · ${Challenge.pointsAt(c.gate)} XP mỗi thử thách",
        trailing = { Digits(countdown(left), Type.Large, if (left < 120_000) Ink.Red else Ink.Bright) },
        bottom = {
            ProgressRail((left / (c.budgetMinutes * 60_000f)).coerceIn(0f, 1f), dye = if (left < 120_000) Dye.RED else Dye.GOLD)
            ConfirmKey("Dừng thử thách", "Dừng lúc này thì giữ ${c.xp} XP đã được. Không bị phạt.", { model.act { stopChallenge() } }, Modifier.fillMaxWidth(), Finish.OAK, compact = true)
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            c.tasks.indices.forEach { Tick(if (it in c.solved) Mark.DONE else Mark.TODO) }
            Spacer(Modifier.weight(1f))
            Digits("+${c.xp} XP", Type.Number, Ink.Gold)
        }
        c.tasks.forEachIndexed { i, e -> ChallengeTask(model, c, i, e, active == i) { active = if (it) i else -1 } }
    }
}

@Composable
private fun ChallengeTask(model: AppModel, c: Challenge, i: Int, e: Exercise, active: Boolean, onActive: (Boolean) -> Unit) {
    val solved = i in c.solved
    var draft by remember(c.gate, i, e.prompt) { mutableStateOf(e.given) }
    val slot = "thu-thach-${c.startMs}-${c.gate}-$i"
    val ticked = remember(c.gate, i) { mutableStateListOf<Int>() }
    fun send(answer: String) {
        val reply = model.act { submitTask(i, answer, model.prints(slot)) }
        if (reply.accepted) {
            model.clearPhotos(slot)
            onActive(false)
        }
    }
    Plate(title = "Thử thách ${i + 1}", trailing = { if (solved) Tag("đạt", Ink.Ok) }) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (e.format != AnswerFormat.TYPING) Question(e)
            if (solved) return@Column
            when (e.format) {
                AnswerFormat.TYPING -> TypingBox(e.prompt, e.target) { speed, accuracy -> send("$speed/$accuracy") }
                AnswerFormat.REPS -> {
                    e.criteria.forEach { Txt(it, Type.Small, Ink.Soft) }
                    Key("Đã làm đủ", { send(Exercise.DONE) }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CHECK, compact = true)
                }
                AnswerFormat.PHOTO -> {
                    Label("Tự đối chiếu, phải đủ mọi ý", Type.Label, Ink.Soft)
                    e.criteria.forEachIndexed { k, text ->
                        TapRow({ if (k in ticked) ticked.remove(k) else ticked.add(k) }) {
                            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Tick(if (k in ticked) Mark.DONE else Mark.TODO)
                                Spacer(Modifier.width(12.dp))
                                Txt(text, Type.Body)
                            }
                        }
                    }
                    PhotoRow(model, slot, "Ảnh bài vẽ")
                    val ok = ticked.size == e.criteria.size && (!model.options.requirePhoto || model.photosOf(slot).isNotEmpty())
                    Key("Nộp bài vẽ", { send(Exercise.DONE) }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CHECK, enabled = ok, compact = true)
                }
                else -> {
                    AnswerBox(e.copy(given = draft), active, onActive) { draft = it }
                    Key("Nộp", { send(draft.orEmpty()) }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CHECK, enabled = !draft.isNullOrBlank(), compact = true)
                }
            }
        }
    }
}

@Composable
private fun ChallengeResult(model: AppModel, c: Challenge) {
    val won = c.passed.size == c.type.gates && c.passed.all { it.full }
    PageFrame(
        "Thử thách ${c.type.label}", { model.back() },
        bottom = {
            Key("Đóng", { model.change { dismissChallenge() }; model.show(Tab.HOME) }, Modifier.fillMaxWidth(), Finish.GOLD)
        },
    ) {
        Middle {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Digits("+${c.xp} XP", Type.Number.copy(fontSize = 46.sp, lineHeight = 52.sp), Ink.Bright, dye = if (won) Dye.GOLD else null)
                Txt(if (won) "Qua trọn ${c.type.gates} ải" else "Dừng ở ải ${c.gate}/${c.type.gates}", Type.Lead, Ink.Soft)
            }
        }
        Plate(title = "Từng ải") {
            c.summary.split(" · ").forEachIndexed { i, line ->
                if (i > 0) InkLine()
                Txt(line.replaceFirstChar(Char::uppercase), Type.Body, Ink.Text, Modifier.padding(vertical = 7.dp))
            }
            if (c.stats.gainText.isNotEmpty()) {
                InkLine()
                Txt(c.stats.gainText, Type.Strong, Ink.Ok, Modifier.padding(vertical = 7.dp))
            }
        }
        if (!won) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(Icon.SHIELD, Ink.Soft, 22.dp)
            Txt("Không qua cũng không bị phạt.", Type.Body, Ink.Soft)
        }
    }
}

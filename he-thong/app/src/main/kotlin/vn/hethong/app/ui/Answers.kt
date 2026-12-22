package vn.hethong.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import vn.hethong.app.ui.metal.ChoiceKey
import vn.hethong.app.ui.metal.Cut
import vn.hethong.app.ui.metal.CutText
import vn.hethong.app.ui.metal.Field
import vn.hethong.app.ui.metal.Finish
import vn.hethong.app.ui.metal.Glyph
import vn.hethong.app.ui.metal.Icon
import vn.hethong.app.ui.metal.IconKey
import vn.hethong.app.ui.metal.Ink
import vn.hethong.app.ui.metal.Key
import vn.hethong.app.ui.metal.LocalTap
import vn.hethong.app.ui.metal.Pocket
import vn.hethong.app.ui.metal.Txt
import vn.hethong.app.ui.metal.Type
import vn.hethong.app.ui.metal.steel
import vn.hethong.core.AnswerFormat
import vn.hethong.core.Exercise
import vn.hethong.core.Item
import vn.hethong.core.hint
import vn.hethong.core.sentenceProblems

/** Đề của một bài: chữ, công thức, đoạn mã. */
@Composable
fun Question(e: Exercise) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Prompt(e.prompt)
        e.code?.let { CodeBlock(it) }
    }
}

/** Ô trả lời theo đúng dạng của bài. [active] là bài đang mở bàn phím số. */
@Composable
fun AnswerBox(e: Exercise, active: Boolean, onActive: (Boolean) -> Unit, onChange: (String?) -> Unit) {
    val value = e.given.orEmpty()
    when (e.format) {
        AnswerFormat.NUMBER -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberSlot(value, active) { onActive(!active) }
            if (active) NumPad(value, { onChange(it.ifEmpty { null }) }) { onActive(false) }
        }
        AnswerFormat.TEXT -> Field(value, { onChange(it.ifEmpty { null }) }, Modifier.fillMaxWidth(), "Câu trả lời", code = e.code != null)
        AnswerFormat.CHOICE -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            e.choices.forEach { c -> ChoiceKey(c, value == c, { onChange(c) }, Modifier.fillMaxWidth()) }
        }
        AnswerFormat.WORDS -> WordsBox(e, value, onChange)
        AnswerFormat.ESSAY -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(value, { onChange(it.ifEmpty { null }) }, Modifier.fillMaxWidth(), "Viết 1 câu tiếng Anh", singleLine = false, minHeight = 76.dp)
            val left = sentenceProblems(value, e.criteria)
            Txt(if (left.isEmpty()) "Đủ điều kiện nộp" else "Còn: ${left.joinToString(", ")}", Type.Small, if (left.isEmpty()) Ink.Ok else Ink.Soft)
        }
        AnswerFormat.PHOTO, AnswerFormat.REPS, AnswerFormat.TYPING -> Unit
    }
}

/** Ô số chìm, chạm để mở bàn phím thép. */
@Composable
private fun NumberSlot(value: String, active: Boolean, onClick: () -> Unit) {
    val tap = LocalTap.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).steel(Cut.Pocket)
            .drawBehind { if (active) drawRect(Ink.Brass, Offset(0f, size.height - 2.dp.toPx()), Size(size.width, 2.dp.toPx())) }
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { tap(); onClick() }
            .semantics { contentDescription = if (value.isEmpty()) "Nhập đáp số" else "Đáp số $value" }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (value.isEmpty()) Txt(if (active) "Nhập đáp số" else "Chạm để nhập đáp số", Type.Lead, Ink.Faint) else CutText(value, Type.Title, Ink.Bright)
    }
}

/** Bàn phím thép: số, dấu trừ, phân số, dấu phẩy. */
@Composable
fun NumPad(value: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    fun press(c: String) {
        val next = when (c) {
            "−" -> if ('/' in value && !value.substringAfter('/').startsWith("−")) {
                value.substringBefore('/') + "/−" + value.substringAfter('/')
            } else if (value.startsWith("−")) value.drop(1) else "−$value"
            "/" -> if (value.isEmpty() || value == "−" || '/' in value) value else "$value/"
            "," -> value.substringAfterLast('/').let { part -> if (',' in part || part.none(Char::isDigit)) value else "$value," }
            else -> value + c
        }
        if (next.length <= 12) onChange(next)
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        listOf(listOf("7", "8", "9", "⌫"), listOf("4", "5", "6", "−"), listOf("1", "2", "3", "/")).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                row.forEach { c ->
                    if (c == "⌫") IconPad(Icon.BACK, "Xóa số cuối", Modifier.weight(1f)) { onChange(value.dropLast(1)) }
                    else Key(c, { press(c) }, Modifier.weight(1f), if (c[0].isDigit()) Finish.STEEL else Finish.DARK, compact = true)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Key("0", { press("0") }, Modifier.weight(1f), compact = true)
            Key(",", { press(",") }, Modifier.weight(1f), Finish.DARK, compact = true)
            Key("Xong", onDone, Modifier.weight(2f).padding(start = 1.dp), Finish.BRASS, compact = true)
        }
    }
}

@Composable
private fun IconPad(icon: Icon, describe: String, modifier: Modifier, onClick: () -> Unit) =
    Key("", onClick, modifier.semantics { contentDescription = describe }, Finish.DARK, icon, compact = true)

/** Ghép câu: chạm từ để đưa lên, chạm lại để bỏ xuống. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordsBox(e: Exercise, value: String, onChange: (String?) -> Unit) {
    // Từ nào đã dùng: khớp dần từng từ trong câu với kho từ, để từ lặp vẫn đúng số lượng.
    val picks: List<Int> = remember(e.prompt, value) {
        val used = mutableListOf<Int>()
        value.split(' ').filter { it.isNotEmpty() }.forEach { w -> e.words.indices.firstOrNull { it !in used && e.words[it] == w }?.let { used += it } }
        used
    }
    fun send(next: List<Int>) = onChange(next.joinToString(" ") { e.words[it] }.ifEmpty { null })
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Pocket(Modifier.fillMaxWidth().heightIn(min = 58.dp)) {
            if (picks.isEmpty()) Txt("Chạm các từ bên dưới theo đúng thứ tự", Type.Body, Ink.Faint)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                picks.forEach { i -> Key(e.words[i], { send(picks - i) }, compact = true) }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            e.words.forEachIndexed { i, w -> if (i !in picks) Key(w, { send(picks + i) }, compact = true, finish = Finish.DARK) }
        }
    }
}

/** Các nấc gợi ý đã mở, và phím dùng Thẻ gợi ý bài. */
@Composable
fun HintArea(model: AppModel, index: Int, e: Exercise, graded: Boolean) {
    if (e.hint1.isEmpty()) return
    val cards = model.game.item(Item.GOI_Y)
    if (e.hintsOpen == 0 && cards == 0) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (e.hintsOpen > 0) {
            Pocket(Modifier.fillMaxWidth()) {
                CutText("Gợi ý", Type.Tiny, Ink.Brass)
                Spacer(Modifier.height(4.dp))
                Prompt(e.hint1, style = Type.Body, color = Ink.Text)
                if (e.hintsOpen > 1) {
                    Spacer(Modifier.height(10.dp))
                    CutText("Gợi ý tiếp", Type.Tiny, Ink.Brass)
                    Spacer(Modifier.height(4.dp))
                    Prompt(e.hint2, style = Type.Body, color = Ink.Text)
                }
            }
        }
        if (e.hintsOpen < 2) {
            Key(
                if (e.hintsOpen == 0) "Dùng Thẻ gợi ý bài (còn $cards)" else "Gợi ý tiếp, không tốn thẻ",
                { model.act(quiet = true) { hint(index, graded) } }, Modifier.fillMaxWidth(), Finish.DARK, Icon.HINT, compact = true,
            )
        }
    }
}

/** Ảnh nộp kèm: chụp mới hoặc chọn ảnh chụp hôm nay. */
@Composable
fun PhotoRow(model: AppModel, slot: String, what: String, modifier: Modifier = Modifier) {
    val photos = model.photosOf(slot)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(11.dp)) {
        Txt(what, Type.Body, if (photos.isEmpty()) Ink.Text else Ink.Soft)
        if (photos.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                photos.takeLast(4).forEach { p ->
                    Box(Modifier.size(72.dp).steel(Cut.Pocket).padding(4.dp)) {
                        Image(p.thumb, "Ảnh đã chọn", Modifier.size(64.dp).clip(RoundedCornerShape(7.dp)), contentScale = ContentScale.Crop)
                        Box(
                            Modifier.align(Alignment.TopEnd).size(26.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Button) {
                                model.photos[slot] = photos - p
                            }.semantics { contentDescription = "Bỏ ảnh này" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size(20.dp).clip(RoundedCornerShape(10.dp)).drawBehind { drawRect(Color.Black.copy(alpha = 0.72f)) })
                            Glyph(Icon.CLOSE, Ink.Bright, 14.dp)
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Key(if (photos.isEmpty()) "Chụp ảnh" else "Chụp thêm", { model.device.camera(slot) }, Modifier.weight(1f), icon = Icon.CAMERA, compact = true)
            Key("Chọn ảnh", { model.device.gallery(slot) }, Modifier.weight(1f), compact = true)
        }
    }
}

/** Phím cần bấm hai lần khi còn việc dở, để không nộp nhầm. */
@Composable
fun ConfirmKey(text: String, ask: String?, onClick: () -> Unit, modifier: Modifier = Modifier, finish: Finish = Finish.BRASS, icon: Icon? = null, enabled: Boolean = true, compact: Boolean = false) {
    var armed by remember(ask) { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (armed && ask != null) Txt(ask, Type.Body, Ink.Brass)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (armed && ask != null) Key("Khoan đã", { armed = false }, Modifier.weight(1f), compact = compact)
            Key(if (armed && ask != null) "Đồng ý" else text, { if (ask == null || armed) { armed = false; onClick() } else armed = true }, Modifier.weight(1f), finish, icon, enabled, compact)
        }
    }
}

/** Đoạn gõ phím: đúng thì sáng, sai thì đỏ. Giờ tính từ phím đầu tiên. Trả về tốc độ và độ chính xác. */
@Composable
fun TypingBox(passage: String, goal: Int?, onResult: (Int, Int) -> Unit) {
    var typed by remember(passage) { mutableStateOf("") }
    var started by remember(passage) { mutableLongStateOf(0L) }
    var result by remember(passage) { mutableStateOf<Pair<Int, Int>?>(null) }
    val shown = remember(typed, passage) {
        AnnotatedString.Builder(passage).apply {
            typed.indices.forEach { i ->
                if (i < passage.length) addStyle(if (typed[i] == passage[i]) SpanStyle(color = Ink.Ok) else SpanStyle(color = Color(0xFFFFB7A2), background = Color(0xFF5A2418)), i, i + 1)
            }
            if (typed.length < passage.length) addStyle(SpanStyle(color = Ink.Bright, background = Color(0xFF3A4048)), typed.length, typed.length + 1)
        }.toAnnotatedString()
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Pocket(Modifier.fillMaxWidth()) { Txt(shown, Type.Code.copy(fontSize = 15.sp, lineHeight = 24.sp), Ink.Soft) }
        BasicTextField(
            typed,
            { next ->
                // Dán cả đoạn không tính là gõ.
                if (result != null || next.length - typed.length > 3) return@BasicTextField
                if (started == 0L && next.isNotEmpty()) started = System.nanoTime()
                typed = next.take(passage.length)
                if (typed.length >= passage.length) {
                    val minutes = (System.nanoTime() - started) / 60e9
                    val right = passage.indices.count { typed[it] == passage[it] }
                    val pair = (passage.length / 5.0 / minutes.coerceAtLeast(0.01)).roundToInt() to right * 100 / passage.length
                    result = pair
                    onResult(pair.first, pair.second)
                }
            },
            Modifier.fillMaxWidth().semantics { contentDescription = "Gõ đoạn chữ ở trên" },
            textStyle = Type.Code.copy(fontSize = 15.sp, color = Ink.Bright), cursorBrush = SolidColor(Ink.Brass),
            keyboardOptions = KeyboardOptions(autoCorrect = false, imeAction = ImeAction.None),
        ) { inner ->
            Box(Modifier.fillMaxWidth().heightIn(min = 54.dp).steel(Cut.Pocket).padding(14.dp)) {
                if (typed.isEmpty()) Txt("Gõ ở đây, giờ bắt đầu từ phím đầu tiên", Type.Body, Ink.Faint)
                inner()
            }
        }
        result?.let { (speed, accuracy) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                CutText("$speed từ/phút · đúng $accuracy%", Type.Head, if (goal == null || (speed >= goal && accuracy >= 95)) Ink.Ok else Ink.Brass, Modifier.weight(1f))
                IconKey(Icon.PEN, "Gõ lại", { typed = ""; started = 0L; result = null })
            }
        } ?: Txt(if (goal == null) "Đo tốc độ nền. Độ chính xác cần từ 95%." else "Cần $goal từ/phút, đúng từ 95%.", Type.Small, Ink.Soft)
        Spacer(Modifier.width(1.dp))
    }
}

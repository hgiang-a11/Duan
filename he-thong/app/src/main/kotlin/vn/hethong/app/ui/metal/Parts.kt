package vn.hethong.app.ui.metal

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.hethong.core.Mark

/** Rung nhẹ khi bấm phím, do phần điện thoại cung cấp. */
val LocalTap = staticCompositionLocalOf<() -> Unit> { {} }

/** Loại thép của phím. */
enum class Finish(val alloy: Alloy, val ink: Color) {
    STEEL(Alloy.KEY, Ink.Bright),
    BRASS(Alloy.BRASS_KEY, Color(0xFFFFF1D2)),
    RUST(Alloy.RUST_KEY, Color(0xFFFFE5DC)),
    PATINA(Alloy.PATINA_KEY, Color(0xFFE0F7EC)),
    DARK(Alloy.GUN, Ink.Text),
}

/** Nền phím: nổi, ấn vào thì lún xuống. */
private fun Modifier.keyFace(finish: Finish, radius: Dp, press: () -> Float, enabled: Boolean): Modifier = composed {
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
    track(place).drawBehind {
        val p = press()
        val cut = if (enabled) {
            Cut(finish.alloy, 1f, radius, 2.6.dp, (4.2f - 3.2f * p).dp, gloss = 1f - 0.35f * p, streak = 1f, shadow = 1f)
        } else {
            Cut(Alloy.GUN, 1f, radius, 1.4.dp, 1.4.dp, gloss = 0.35f, streak = 0.8f, shadow = 0.7f)
        }
        steel(shop, light, cut, place.root, place.screen)
    }
}

/** Bấm được, không có vệt loang: phím tự lún. [content] nhận độ lún 0..1. */
@Composable
private fun Pressable(
    onClick: () -> Unit, modifier: Modifier, enabled: Boolean, finish: Finish, radius: Dp, describe: String?, content: @Composable BoxScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val press = animateFloatAsState(if (down && enabled) 1f else 0f, tween(if (down) 40 else 170))
    val tap = LocalTap.current
    Box(
        modifier
            .graphicsLayer { translationY = press.value * 1.6.dp.toPx() }
            .keyFace(finish, radius, { press.value }, enabled)
            .clickable(source, null, enabled = enabled, role = Role.Button) { tap(); onClick() }
            .then(if (describe != null) Modifier.semantics { contentDescription = describe } else Modifier),
        contentAlignment = Alignment.Center, content = content,
    )
}

@Composable
fun Key(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, finish: Finish = Finish.STEEL, icon: Icon? = null, enabled: Boolean = true,
    compact: Boolean = false,
) {
    val ink = if (enabled) finish.ink else Ink.Faint
    Pressable(onClick, modifier.heightIn(min = if (compact) 44.dp else 54.dp), enabled, finish, if (compact) 10.dp else 13.dp, null) {
        Row(
            Modifier.padding(horizontal = if (compact) 14.dp else 18.dp, vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Glyph(icon, ink, if (compact) 19.dp else 22.dp)
            if (text.isNotEmpty()) CutText(text, if (compact) Type.Label.copy(fontSize = 16.sp, lineHeight = 20.sp) else Type.Label.copy(fontSize = 19.sp, lineHeight = 23.sp), ink, maxLines = 2)
        }
    }
}

/** Màn hẹp hoặc chữ phóng to: các cặp phím xếp dọc thay vì chen nhau trên một hàng. */
val LocalTight = staticCompositionLocalOf { false }

/** Vài phím rộng và cao bằng nhau trên một hàng. Màn hẹp hoặc chữ dài quá nửa hàng thì mỗi phím một hàng. */
@Composable
fun KeyRow(modifier: Modifier = Modifier, gap: Dp = 12.dp, content: @Composable () -> Unit) {
    val narrow = LocalTight.current
    Layout(content, modifier.fillMaxWidth()) { items, limits ->
        val space = gap.roundToPx()
        val share = ((limits.maxWidth - space * (items.size - 1).coerceAtLeast(0)) / items.size.coerceAtLeast(1)).coerceAtLeast(0)
        val tight = narrow || items.any { it.maxIntrinsicWidth(Constraints.Infinity) > share }
        val wide = if (tight) limits.maxWidth else share
        val tall = if (tight) 0 else items.maxOfOrNull { it.maxIntrinsicHeight(wide) } ?: 0
        val placed = items.map { it.measure(Constraints(minWidth = wide, maxWidth = wide, minHeight = tall)) }
        val height = if (tight) placed.sumOf { it.height } + space * (placed.size - 1).coerceAtLeast(0) else placed.maxOfOrNull { it.height } ?: 0
        layout(limits.maxWidth, height) {
            var x = 0
            var y = 0
            placed.forEach { p ->
                p.placeRelative(x, y)
                if (tight) y += p.height + space else x += wide + space
            }
        }
    }
}

@Composable
fun IconKey(icon: Icon, describe: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 46.dp, finish: Finish = Finish.STEEL, enabled: Boolean = true) {
    Pressable(onClick, modifier.size(size), enabled, finish, 12.dp, describe) { Glyph(icon, if (enabled) finish.ink else Ink.Faint, size * 0.5f) }
}

/** Tấm thép nổi có tiêu đề khắc. */
@Composable
fun Plate(
    modifier: Modifier = Modifier, title: String? = null, note: String? = null, padding: Dp = 16.dp, trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth().steel(Cut.Plate).padding(padding)) {
        if (title != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    CutText(title, Type.Head, Ink.Bright, maxLines = 2)
                    if (note != null) Txt(note, Type.Small, Ink.Soft)
                }
                if (trailing != null) trailing()
            }
            Spacer(Modifier.height(12.dp))
        }
        content()
    }
}

/** Hốc phay chứa số liệu hoặc nội dung chìm. */
@Composable
fun Pocket(modifier: Modifier = Modifier, padding: Dp = 12.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.steel(Cut.Pocket).padding(padding), content = content)
}

/** Rãnh phay ngăn hai dòng. */
@Composable
fun Groove(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(3.dp)) {
        val y = size.height / 2
        val w = 1.1.dp.toPx()
        drawLine(Color.Black.copy(alpha = 0.75f), Offset(0f, y - w / 2), Offset(size.width, y - w / 2), w)
        drawLine(Color.White.copy(alpha = 0.10f), Offset(0f, y + w / 2), Offset(size.width, y + w / 2), w)
    }
}

/** Ô việc: lỗ trống khi chưa làm, đinh tán đóng vào khi xong. */
@Composable
fun Stud(mark: Mark, modifier: Modifier = Modifier, size: Dp = 27.dp) {
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
    val first = remember { mark }
    val pop = remember { Animatable(1f) }
    LaunchedEffect(mark) {
        if (mark != first && (mark == Mark.DONE || mark == Mark.MISSED)) {
            pop.snapTo(0f)
            pop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 420f))
        }
    }
    Canvas(modifier.size(size).track(place)) {
        val r = this.size.minDimension / 2
        steel(shop, light, Cut.Pocket.copy(radius = r.toDp(), bevel = 1.6.dp, depth = 3.dp), place.root, place.screen)
        val alloy = when (mark) {
            Mark.DONE -> Alloy.PATINA
            Mark.MISSED -> Alloy.RUST
            else -> null
        }
        if (alloy != null) {
            val k = 1f + (1f - pop.value) * 0.9f
            disc(shop, light, alloy, place.root, place.screen, center, (r - 2.4.dp.toPx()) * k, bevel = 1.6.dp.toPx(), gloss = 0.8f)
        }
        val g = r * 1.12f
        val at = Offset(center.x - g / 2, center.y - g / 2)
        when (mark) {
            Mark.DONE -> glyph(Icon.CHECK, Color.White, at, g)
            Mark.MISSED -> glyph(Icon.CROSS, Color.White, at, g)
            Mark.DEFERRED -> glyph(Icon.PAUSE, Ink.Soft, at, g)
            Mark.SKIPPED -> glyph(Icon.SKIP, Ink.Faint, at, g)
            Mark.TODO -> Unit
        }
    }
}

/** Hình công tắc gạt: núm khía nhám trượt trong rãnh. Dòng chứa nó mới nhận chạm. */
@Composable
private fun Toggle(on: Boolean) {
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
    val slide by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.75f, stiffness = 700f))
    Canvas(Modifier.size(60.dp, 34.dp).track(place)) {
        val r = size.height / 2
        steel(shop, light, Cut.Pocket.copy(radius = 17.dp, bevel = 1.6.dp), place.root, place.screen)
        val x = r + (size.width - 2 * r) * slide
        if (slide > 0.02f) {
            val inset = 4.5.dp.toPx()
            steel(
                shop, light, Cut(Alloy.PATINA, 0f, 14.dp, gloss = 0.7f, ambient = 0.10f + 0.12f * slide), place.root, place.screen,
                Offset(inset + r * 0.35f, size.height / 2 - 3.dp.toPx()), Size((x - inset - r * 0.35f).coerceAtLeast(1f), 6.dp.toPx()),
            )
        }
        val c = Offset(x, size.height / 2)
        drawCircle(Color.Black.copy(alpha = 0.5f), r - 1.5.dp.toPx(), c + light.away() * 2.5.dp.toPx())
        disc(shop, light, Alloy.KEY, place.root, place.screen, c, r - 3.dp.toPx(), r - 7.dp.toPx(), bevel = 1.dp.toPx(), teeth = 28)
        disc(shop, light, Alloy.STEEL, place.root, place.screen, c, r - 7.dp.toPx(), bevel = 1.4.dp.toPx(), gloss = 0.8f)
    }
}

/** Dòng có công tắc: chạm vào đâu trên dòng cũng gạt được, không phải nhắm đúng cái núm. */
@Composable
fun SwitchLine(text: String, on: Boolean, modifier: Modifier = Modifier, note: String? = null, onChange: (Boolean) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val glow by animateFloatAsState(if (down) 1f else 0f, tween(if (down) 30 else 220))
    val tap = LocalTap.current
    Row(
        modifier.fillMaxWidth().drawBehind { pressed(glow) }
            .toggleable(on, source, null, role = Role.Switch) { tap(); onChange(it) }
            .semantics { stateDescription = if (on) "Bật" else "Tắt" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Txt(text, Type.Body, Ink.Text)
            if (note != null) Txt(note, Type.Small, Ink.Soft)
        }
        Toggle(on)
    }
}

/** Hàng phím chọn một: phím đang chọn lún xuống và sáng chữ. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Choices(options: List<T>, picked: T?, label: (T) -> String, onPick: (T) -> Unit, modifier: Modifier = Modifier, even: Boolean = false, enabled: (T) -> Boolean = { true }) {
    // Các mục ngắn cùng cỡ (thứ trong tuần) chia đều một hàng.
    if (even) Row(modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        options.forEach { option -> ChoiceKey(label(option), option == picked, { onPick(option) }, Modifier.weight(1f), enabled(option), side = 2.dp) }
    } else FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { option -> ChoiceKey(label(option), option == picked, { onPick(option) }, enabled = enabled(option)) }
    }
}

@Composable
fun ChoiceKey(text: String, picked: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, side: Dp = 14.dp) {
    val tap = LocalTap.current
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
    Row(
        modifier.heightIn(min = 44.dp).track(place).drawBehind {
            if (picked) {
                steel(shop, light, Cut.Pocket.copy(radius = 11.dp, bevel = 1.8.dp, depth = 3.5.dp), place.root, place.screen)
                // Vạch đồng thau dưới chân phím đang chọn.
                val w = (size.width * 0.42f).coerceAtMost(46.dp.toPx())
                steel(shop, light, Cut(Alloy.BRASS, 0f, 2.dp, gloss = 1.1f, ambient = 0.42f), place.root, place.screen, Offset((size.width - w) / 2, size.height - 6.5.dp.toPx()), Size(w, 2.2.dp.toPx()))
            } else {
                steel(shop, light, if (enabled) Cut.Key.copy(radius = 11.dp, bevel = 2.dp, depth = 2.8.dp) else Cut(Alloy.GUN, 1f, 11.dp, 1.2.dp, 1.2.dp, gloss = 0.35f, shadow = 0.6f), place.root, place.screen)
            }
        }
            .clickable(remember { MutableInteractionSource() }, null, enabled = enabled, role = Role.RadioButton) { tap(); onClick() }
            .semantics { selected = picked }
            .padding(horizontal = side, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) { CutText(text, Type.Label.copy(fontSize = 16.sp, lineHeight = 21.sp), if (!enabled) Ink.Faint else if (picked) Ink.Brass else Ink.Text, maxLines = 3) }
}

/** Nút cộng trừ, giữ tay thì chạy nhanh. */
@Composable
fun Stepper(value: Int, onChange: (Int) -> Unit, range: IntRange, modifier: Modifier = Modifier, step: Int = 1, text: (Int) -> String = { it.toString() }, describe: String = "") {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HoldKey(Icon.MINUS, "Bớt $describe", value > range.first) { onChange((value - step).coerceIn(range)) }
        Box(Modifier.widthIn(min = 76.dp).heightIn(min = 46.dp).steel(Cut.Pocket).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
            Digits(text(value), Type.Head, Ink.Bright)
        }
        HoldKey(Icon.PLUS, "Thêm $describe", value < range.last) { onChange((value + step).coerceIn(range)) }
    }
}

@Composable
private fun HoldKey(icon: Icon, describe: String, enabled: Boolean, onStep: () -> Unit) {
    val step by rememberUpdatedState(onStep)
    val live by rememberUpdatedState(enabled)
    val tap = LocalTap.current
    val scope = rememberCoroutineScope()
    var down by remember { mutableStateOf(false) }
    val press = animateFloatAsState(if (down) 1f else 0f, tween(if (down) 40 else 150))
    Box(
        Modifier.size(46.dp).graphicsLayer { translationY = press.value * 1.5.dp.toPx() }.keyFace(Finish.STEEL, 11.dp, { press.value }, enabled)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    if (!live) return@awaitEachGesture
                    down = true
                    val job = scope.launch {
                        delay(420)
                        var wait = 130L
                        while (live) {
                            tap(); step()
                            delay(wait)
                            wait = (wait * 9 / 10).coerceAtLeast(35)
                        }
                    }
                    val up = waitForUpOrCancellation()
                    val held = !job.isActive || job.isCompleted
                    job.cancel()
                    down = false
                    if (up != null && !held) { up.consume(); tap(); step() }
                }
            }
            .semantics { role = Role.Button; contentDescription = describe; onClick { if (live) step(); true } },
        contentAlignment = Alignment.Center,
    ) { Glyph(icon, if (enabled) Ink.Bright else Ink.Faint, 22.dp) }
}

/** Ô nhập chữ hoặc số, chìm vào thép. */
@Composable
fun Field(
    value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, hint: String = "", style: TextStyle = Type.Lead, number: Boolean = false,
    decimal: Boolean = false, singleLine: Boolean = true, minHeight: Dp = 50.dp, unit: String? = null, onDone: (() -> Unit)? = null, code: Boolean = false,
    align: TextAlign = TextAlign.Start, describe: String = hint,
) {
    BasicTextField(
        value, onChange, modifier.semantics { if (describe.isNotEmpty()) contentDescription = describe },
        textStyle = (if (code) Type.Code.copy(fontSize = 15.sp) else style).copy(color = Ink.Bright, textAlign = align),
        singleLine = singleLine, cursorBrush = SolidColor(Ink.Brass),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else if (number) KeyboardType.Number else KeyboardType.Text,
            imeAction = if (singleLine) ImeAction.Done else ImeAction.Default, autoCorrect = !code,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
    ) { inner ->
        Row(Modifier.heightIn(min = minHeight).steel(Cut.Pocket).padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top) {
            Box(Modifier.weight(1f), contentAlignment = if (align == TextAlign.Center) Alignment.Center else Alignment.CenterStart) {
                if (value.isEmpty()) Txt(hint, style.copy(fontWeight = Type.Body.fontWeight), Ink.Faint, align = align, maxLines = if (singleLine) 1 else 6)
                inner()
            }
            if (unit != null) {
                Spacer(Modifier.width(8.dp))
                Txt(unit, Type.Label, Ink.Soft)
            }
        }
    }
}

/** Nhãn nhỏ khắc trong khung chìm. */
@Composable
fun Tag(text: String, color: Color = Ink.Soft, modifier: Modifier = Modifier) {
    Box(modifier.steel(Cut.Pocket.copy(radius = 7.dp, bevel = 1.dp, depth = 2.dp)).padding(horizontal = 9.dp, vertical = 3.dp)) { CutText(text, Type.Tiny, color) }
}

/** Dòng đang bị nhấn thì sáng nhẹ lên. */
private fun DrawScope.pressed(glow: Float) {
    if (glow > 0f) drawRect(Color.White.copy(alpha = 0.055f * glow), Offset(-10.dp.toPx(), 0f), Size(size.width + 20.dp.toPx(), size.height))
}

/** Dòng cài đặt hoặc danh sách bấm được. */
@Composable
fun TapRow(onClick: () -> Unit, modifier: Modifier = Modifier, describe: String? = null, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val glow by animateFloatAsState(if (down) 1f else 0f, tween(if (down) 30 else 220))
    val tap = LocalTap.current
    Box(
        modifier.fillMaxWidth()
            .drawBehind { pressed(glow) }
            .clickable(source, null, role = Role.Button) { tap(); onClick() }
            .then(if (describe != null) Modifier.semantics { contentDescription = describe } else Modifier),
    ) { content() }
}

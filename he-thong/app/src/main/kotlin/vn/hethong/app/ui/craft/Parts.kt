package vn.hethong.app.ui.craft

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
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.hethong.app.platform.picture
import vn.hethong.core.Mark

/** Rung nhẹ khi bấm phím, do phần điện thoại cung cấp. */
val LocalTap = staticCompositionLocalOf<() -> Unit> { {} }

/** Bề ngang và bề cao màn hình tính bằng dp, để chỗ chật tự thu gọn. */
val LocalWide = staticCompositionLocalOf { 390f }
val LocalTall = staticCompositionLocalOf { 800f }

/** Chữ bên trong chỉ phóng tới [max] lần, dùng cho chỗ không có đường xuống dòng. */
@Composable
fun CapFont(max: Float, content: @Composable () -> Unit) {
    val d = LocalDensity.current
    if (d.fontScale <= max) content() else CompositionLocalProvider(LocalDensity provides Density(d.density, max), content = content)
}

/** Loại gỗ của phím. */
enum class Finish(val face: Picture, val ink: Color) {
    OAK(Picture.KEY_OAK, Color(0xFFFFF4DC)),
    GOLD(Picture.KEY_GOLD, Color(0xFF2B1804)),
    RED(Picture.KEY_RED, Color(0xFFFFECDD)),
    GREEN(Picture.KEY_GREEN, Color(0xFFF5FCE6)),
    DARK(Picture.KEY_DARK, Color(0xFFEBD9B4)),
}

/** Màu chữ trên phím đang khóa. */
private val Asleep = Color(0xFFB39F7E)

/** Bấm được: phím tự lún, không có vệt loang. */
@Composable
private fun Pressable(
    onClick: () -> Unit, modifier: Modifier, enabled: Boolean, finish: Finish, describe: String?, content: @Composable BoxScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val press = animateFloatAsState(if (down && enabled) 1f else 0f, tween(if (down) 40 else 170))
    val tap = LocalTap.current
    Box(
        modifier
            .graphicsLayer { translationY = press.value * 1.8.dp.toPx() }
            .keyFace(if (enabled) finish.face else Picture.KEY_DARK, { press.value }, if (enabled) 1f else 0.72f)
            .clickable(source, null, enabled = enabled, role = Role.Button) { tap(); onClick() }
            .then(if (describe != null) Modifier.semantics { contentDescription = describe } else Modifier),
        contentAlignment = Alignment.Center, content = content,
    )
}

@Composable
fun Key(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, finish: Finish = Finish.OAK, icon: Icon? = null, enabled: Boolean = true,
    compact: Boolean = false,
) {
    val ink = if (enabled) finish.ink else Asleep
    Pressable(onClick, modifier.heightIn(min = if (compact) 46.dp else 56.dp), enabled, finish, null) {
        Row(
            Modifier.padding(start = if (compact) 14.dp else 18.dp, end = if (compact) 14.dp else 18.dp, top = 8.dp, bottom = 11.dp), horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Glyph(icon, ink, if (compact) 19.dp else 22.dp)
            if (text.isNotEmpty()) Label(text, if (compact) Type.Label else Type.Label.copy(fontSize = 20.sp, lineHeight = 24.sp), ink, maxLines = 2)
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
fun IconKey(icon: Icon, describe: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 46.dp, finish: Finish = Finish.OAK, enabled: Boolean = true) {
    Pressable(onClick, modifier.size(size), enabled, finish, describe) { Glyph(icon, if (enabled) finish.ink else Asleep, size * 0.5f, Modifier.padding(bottom = 2.dp)) }
}

/** Tờ giấy da có tiêu đề. */
@Composable
fun Plate(
    modifier: Modifier = Modifier, title: String? = null, note: String? = null, padding: Dp = 18.dp, trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) = CompositionLocalProvider(LocalInk provides PaperInks) {
    Column(modifier.fillMaxWidth().parchment().padding(padding)) {
        if (title != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Heading(title, Type.Head, maxLines = 2)
                    if (note != null) Txt(note, Type.Small, Ink.Soft)
                }
                if (trailing != null) trailing()
            }
            Spacer(Modifier.height(10.dp))
        }
        content()
    }
}

/** Tấm da khâu chỉ. */
@Composable
fun Hide(modifier: Modifier = Modifier, padding: Dp = 20.dp, content: @Composable ColumnScope.() -> Unit) =
    CompositionLocalProvider(LocalInk provides WoodInks) { Column(modifier.fillMaxWidth().leather().padding(padding), content = content) }

/** Chỗ lõm chứa số liệu hoặc nội dung chìm. */
@Composable
fun Pocket(modifier: Modifier = Modifier, padding: Dp = 12.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.slot().padding(padding), content = content)
}

/** Nét mực ngăn hai dòng. */
@Composable
fun InkLine(modifier: Modifier = Modifier) {
    val dark = LocalInk.current.dark
    Canvas(modifier.fillMaxWidth().height(3.dp)) {
        val y = size.height / 2
        val c = if (dark) Color(0xFFE2BC86).copy(alpha = 0.34f) else Color(0xFF5A3A1C).copy(alpha = 0.42f)
        drawLine(Brush.horizontalGradient(0f to Color.Transparent, 0.06f to c, 0.94f to c, 1f to Color.Transparent), Offset(0f, y), Offset(size.width, y), 1.2.dp.toPx())
    }
}

/** Ô việc: vòng mực trống khi chưa làm, dấu sáp đóng vào khi xong. */
@Composable
fun Tick(mark: Mark, modifier: Modifier = Modifier, size: Dp = 29.dp) {
    val seals = picture(Picture.SEALS)
    val dark = LocalInk.current.dark
    val first = remember { mark }
    val pop = remember { Animatable(1f) }
    LaunchedEffect(mark) {
        if (mark != first && (mark == Mark.DONE || mark == Mark.MISSED)) {
            pop.snapTo(0f)
            pop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 420f))
        }
    }
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2
        val dye = when (mark) {
            Mark.DONE -> Dye.GREEN
            Mark.MISSED -> Dye.RED
            Mark.DEFERRED -> Dye.BLUE
            Mark.SKIPPED -> Dye.GREY
            Mark.TODO -> null
        }
        if (dye == null) {
            hollow(dark, Offset(2.dp.toPx(), 2.dp.toPx()), Size(this.size.width - 4.dp.toPx(), this.size.height - 4.dp.toPx()), r)
            return@Canvas
        }
        seal(seals, dye, center, (r - 1.dp.toPx()) * (1f + (1f - pop.value) * 0.9f))
        val g = r * 1.08f
        val icon = when (mark) {
            Mark.DONE -> Icon.CHECK
            Mark.MISSED -> Icon.CROSS
            Mark.DEFERRED -> Icon.PAUSE
            else -> Icon.SKIP
        }
        glyph(icon, dye.mark, Offset(center.x - g / 2, center.y - g / 2), g)
    }
}

/** Hình công tắc gạt: đồng xu trượt trong rãnh gỗ. Dòng chứa nó mới nhận chạm. */
@Composable
private fun Toggle(on: Boolean) {
    val seals = picture(Picture.SEALS)
    val spring by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.75f, stiffness = 700f))
    Canvas(Modifier.size(60.dp, 34.dp)) {
        // Lò xo nảy quá hai đầu một chút, màu và độ trong thì phải nằm trong khoảng 0–1.
        val slide = spring.coerceIn(0f, 1f)
        val r = size.height / 2
        val round = CornerRadius(r)
        drawRoundRect(Color(0xFF3A2413), size = size, cornerRadius = round)
        drawRoundRect(Dye.GREEN.fill.copy(alpha = 0.85f * slide), size = size, cornerRadius = round)
        drawRoundRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.55f), 0.5f to Color.Transparent), size = size, cornerRadius = round)
        drawRoundRect(Color(0xFF1E1108), size = size, cornerRadius = round, style = Stroke(1.2.dp.toPx()))
        val c = Offset(r + (size.width - 2 * r) * slide, r)
        seal(seals, Dye.IRON, c, r - 2.5.dp.toPx())
        if (slide > 0f) seal(seals, Dye.COIN, c, r - 2.5.dp.toPx(), slide)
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

/** Hàng phím chọn một: lựa chọn đang chọn thành phím vàng. */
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
    Row(
        modifier.heightIn(min = 44.dp).then(if (picked) Modifier.keyFace(Picture.KEY_GOLD, { 0f }) else Modifier.slip(alpha = if (enabled) 1f else 0.5f))
            .clickable(remember { MutableInteractionSource() }, null, enabled = enabled, role = Role.RadioButton) { tap(); onClick() }
            .semantics { selected = picked }
            .padding(start = side, end = side, top = 8.dp, bottom = if (picked) 10.dp else 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) { Label(text, Type.Label, if (picked) Finish.GOLD.ink else if (enabled) PaperInks.text else PaperInks.faint.copy(alpha = 0.7f), maxLines = 3) }
}

/** Nút cộng trừ, giữ tay thì chạy nhanh. */
@Composable
fun Stepper(value: Int, onChange: (Int) -> Unit, range: IntRange, modifier: Modifier = Modifier, step: Int = 1, text: (Int) -> String = { it.toString() }, describe: String = "") {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HoldKey(Icon.MINUS, "Bớt $describe", value > range.first) { onChange((value - step).coerceIn(range)) }
        Box(Modifier.widthIn(min = 76.dp).heightIn(min = 46.dp).slip().padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
            Digits(text(value), Type.Number, PaperInks.bright)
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
        Modifier.size(46.dp).graphicsLayer { translationY = press.value * 1.5.dp.toPx() }.keyFace(if (enabled) Picture.KEY_OAK else Picture.KEY_DARK, { press.value }, if (enabled) 1f else 0.72f)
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
    ) { Glyph(icon, if (enabled) Finish.OAK.ink else Asleep, 22.dp, Modifier.padding(bottom = 2.dp)) }
}

/** Ô nhập chữ hoặc số. */
@Composable
fun Field(
    value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, hint: String = "", style: TextStyle = Type.Lead, number: Boolean = false,
    decimal: Boolean = false, singleLine: Boolean = true, minHeight: Dp = 50.dp, unit: String? = null, onDone: (() -> Unit)? = null, code: Boolean = false,
    align: TextAlign = TextAlign.Start, describe: String = hint, enabled: Boolean = true, secret: Boolean = false, icon: Icon? = null,
    tail: (@Composable () -> Unit)? = null,
) {
    BasicTextField(
        value, onChange, modifier.semantics { if (describe.isNotEmpty()) contentDescription = describe },
        textStyle = (if (code) Type.Code.copy(fontSize = 15.sp) else style).copy(color = PaperInks.bright, textAlign = align),
        enabled = enabled, singleLine = singleLine, visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None, cursorBrush = SolidColor(PaperInks.red),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (secret) KeyboardType.Password else if (decimal) KeyboardType.Decimal else if (number) KeyboardType.Number else KeyboardType.Text,
            imeAction = if (singleLine) ImeAction.Done else ImeAction.Default, autoCorrect = !code && !secret,
        ),
        // Phím xong trên bàn phím: ô nào không có việc riêng thì cất bàn phím.
        keyboardActions = KeyboardActions(onDone = { if (onDone != null) onDone() else defaultKeyboardAction(ImeAction.Done) }),
    ) { inner ->
        Row(Modifier.heightIn(min = minHeight).slip(alpha = if (enabled) 1f else 0.5f).padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top) {
            if (icon != null) Glyph(icon, PaperInks.soft, 23.dp, Modifier.padding(end = 1.dp))
            if (icon != null) Spacer(Modifier.width(9.dp))
            Box(Modifier.weight(1f), contentAlignment = if (align == TextAlign.Center) Alignment.Center else Alignment.CenterStart) {
                if (value.isEmpty()) Txt(hint, style.copy(fontWeight = Type.Body.fontWeight), PaperInks.faint, align = align, maxLines = if (singleLine) 1 else 6)
                inner()
            }
            if (unit != null) {
                Spacer(Modifier.width(8.dp))
                Txt(unit, Type.Label, PaperInks.soft)
            }
            if (tail != null) {
                Spacer(Modifier.width(8.dp))
                tail()
            }
        }
    }
}

/** Nhãn nhỏ trong khung. */
@Composable
fun Tag(text: String, color: Color = Ink.Soft, modifier: Modifier = Modifier) {
    Box(modifier.slot(6.dp).padding(horizontal = 9.dp, vertical = 3.dp)) { Label(text, Type.Tiny, color) }
}

/** Dòng đang bị nhấn thì tối nhẹ xuống. */
private fun DrawScope.pressed(glow: Float) {
    if (glow > 0f) drawRoundRect(Color(0xFF7A4A1C).copy(alpha = 0.20f * glow), Offset(-8.dp.toPx(), 0f), Size(size.width + 16.dp.toPx(), size.height), CornerRadius(6.dp.toPx()))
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

package vn.hethong.app.ui.craft

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import vn.hethong.app.platform.picture

/** Trống quay số: các mặt giấy quay rồi dừng lần lượt. [run] = false thì đứng yên ở kết quả. */
@OptIn(ExperimentalTextApi::class)
@Composable
fun Drums(digits: List<Int>, run: Boolean, modifier: Modifier = Modifier, onStop: () -> Unit = {}) {
    val face = picture(Picture.KEY_DARK)
    val measurer = rememberTextMeasurer(cacheSize = 16)
    val stop by rememberUpdatedState(onStop)
    val turns = remember(digits) { digits.map { Animatable(if (run) 0f else 30f + it) } }
    LaunchedEffect(digits, run) {
        if (!run) return@LaunchedEffect
        turns.mapIndexed { i, t ->
            launch { t.animateTo(30f + digits[i], tween(1700 + i * 750, easing = CubicBezierEasing(0.16f, 0.62f, 0.12f, 1f))) }
        }.joinAll()
        stop()
    }
    Canvas(
        modifier.size((digits.size * 88 - 10).dp, 118.dp).semantics { contentDescription = "Quay ra số ${digits.joinToString("")}" },
    ) {
        val px = size.height / 118f
        fun fixed(v: Float) = (v * px / density / fontScale).sp
        val faces = List(10) { measurer.measure(AnnotatedString("$it"), Type.Giant.copy(fontSize = fixed(74f), lineHeight = fixed(74f))) }
        val w = 78.dp.toPx()
        val face9 = keyPieces(face, Size(w, size.height))
        turns.forEachIndexed { i, turn ->
            val x = i * 88.dp.toPx()
            translate(x, 0f) { frame(face, face9) }
            val inset = 9.dp.toPx()
            val top = inset
            val low = size.height - inset
            clipRect(x + inset, top, x + w - inset, low) {
                val h = low - top
                // Mặt trống bọc giấy, sáng ở giữa, tối dần về hai mép.
                drawRect(
                    Brush.verticalGradient(0f to Color(0xFF3B2510), 0.24f to Color(0xFFC7A870), 0.46f to Color(0xFFF3E4BD), 0.72f to Color(0xFFD9BC84), 1f to Color(0xFF3B2510), startY = top, endY = low),
                    Offset(x + inset, top), Size(w - 2 * inset, h),
                )
                val r = h * 0.56f
                val step = 1.02f
                val at = turn.value
                val base = floor(at).toInt()
                for (k in base - 1..base + 2) {
                    val a = (k - at) * step
                    if (abs(a) >= PI / 2) continue
                    val number = faces[((k % 10) + 10) % 10]
                    val cy = (top + low) / 2 + r * sin(a)
                    val shade = cos(a)
                    withTransform({
                        translate(x + (w - number.size.width) / 2, cy)
                        scale(1f, shade.coerceAtLeast(0.02f), Offset(0f, 0f))
                    }) {
                        drawText(number, Color(0xFF26160B).copy(alpha = (shade * shade).coerceIn(0f, 1f)), Offset(0f, -number.firstBaseline + 24f * px))
                    }
                }
                drawRect(
                    Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.6f), 0.2f to Color.Transparent, 0.82f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.6f), startY = top, endY = low),
                    Offset(x + inset, top), Size(w - 2 * inset, h),
                )
            }
            // Vạch chỉ số ở hai bên cửa sổ.
            val y = size.height / 2
            drawLine(Dye.RED.fill, Offset(x + 2.dp.toPx(), y), Offset(x + 7.dp.toPx(), y), 2.dp.toPx())
            drawLine(Dye.RED.fill, Offset(x + w - 7.dp.toPx(), y), Offset(x + w - 2.dp.toPx(), y), 2.dp.toPx())
        }
    }
}

/** Lá bài lật quanh trục đứng. */
@Composable
fun FlipCard(open: Boolean, modifier: Modifier = Modifier, back: @Composable BoxScope.() -> Unit, front: @Composable BoxScope.() -> Unit) {
    val turn by animateFloatAsState(if (open) 180f else 0f, tween(760, easing = FastOutSlowInEasing))
    val shown = turn >= 90f
    Box(
        modifier.graphicsLayer {
            rotationY = if (shown) turn - 180f else turn
            cameraDistance = 18f * density
        },
    ) { if (shown) front() else back() }
}

/** Con dấu sáp lớn đóng xuống giữa màn hình. */
@Composable
fun BigSeal(dye: Dye, icon: Icon, drop: Boolean, modifier: Modifier = Modifier, size: Dp = 128.dp, onHit: () -> Unit = {}) {
    val seals = picture(Picture.SEALS)
    val fall = remember { Animatable(if (drop) 0f else 1f) }
    val hit by rememberUpdatedState(onHit)
    LaunchedEffect(Unit) {
        if (!drop) return@LaunchedEffect
        fall.animateTo(1f, tween(260, easing = CubicBezierEasing(0.6f, 0f, 0.9f, 0.6f)))
        hit()
        fall.animateTo(0.97f, tween(50))
        fall.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 700f))
    }
    Canvas(modifier.size(size)) {
        val k = 1f + (1f - fall.value).coerceAtLeast(0f) * 1.1f
        val r = this.size.minDimension / 2 - 4.dp.toPx()
        withTransform({ scale(k, k, center) }) {
            seal(seals, dye, center, r, (1.6f - 0.6f * k).coerceIn(0f, 1f))
            val g = r * 0.9f
            glyph(icon, dye.mark, Offset(center.x - g / 2, center.y - g / 2), g)
        }
    }
}

/** Căn giữa một khối trong cả bề ngang. */
@Composable
fun Middle(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) = Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center, content = content)

/** Con dấu có chữ hoặc số khắc giữa: cấp chữ, số hạng. */
@OptIn(ExperimentalTextApi::class)
@Composable
fun LetterSeal(text: String, dye: Dye, size: Dp, modifier: Modifier = Modifier) {
    val seals = picture(Picture.SEALS)
    val measurer = rememberTextMeasurer(cacheSize = 2)
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2 - 1.5.dp.toPx()
        seal(seals, dye, center, r)
        val px = r * (if (text.length > 2) 0.78f else if (text.length == 2) 1f else 1.16f) / density / fontScale
        val t = measurer.measure(AnnotatedString(text), Type.Huge.copy(fontSize = px.sp, lineHeight = px.sp))
        val at = Offset(center.x - t.size.width / 2f, center.y - t.size.height / 2f - r * 0.03f)
        drawText(t, Color.Black.copy(alpha = 0.42f), at + Offset(0f, r * 0.035f))
        drawText(t, dye.mark, at)
    }
}

/** Dấu sáp nhỏ mang một hình, dùng để đánh dấu. */
@Composable
fun SealMark(dye: Dye, icon: Icon, size: Dp, modifier: Modifier = Modifier) {
    val seals = picture(Picture.SEALS)
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2 - 1.dp.toPx()
        seal(seals, dye, center, r)
        glyph(icon, dye.mark, Offset(center.x - r * 0.55f, center.y - r * 0.55f), r * 1.1f)
    }
}

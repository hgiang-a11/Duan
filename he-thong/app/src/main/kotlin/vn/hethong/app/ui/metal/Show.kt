package vn.hethong.app.ui.metal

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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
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

/** Bộ đếm cơ khí: các trống số quay rồi dừng lần lượt. [run] = false thì đứng yên ở kết quả. */
@OptIn(ExperimentalTextApi::class)
@Composable
fun Drums(digits: List<Int>, run: Boolean, modifier: Modifier = Modifier, onStop: () -> Unit = {}) {
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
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
        modifier.size((digits.size * 88 - 10).dp, 118.dp).track(place).semantics { contentDescription = "Quay ra số ${digits.joinToString("")}" },
    ) {
        val px = size.height / 118f
        fun fixed(v: Float) = (v * px / density / fontScale).sp
        val faces = List(10) { measurer.measure(AnnotatedString("$it"), Type.Giant.copy(fontSize = fixed(74f), lineHeight = fixed(74f))) }
        val w = 78.dp.toPx()
        turns.forEachIndexed { i, turn ->
            val x = i * 88.dp.toPx()
            steel(shop, light, Cut.Key.copy(alloy = Alloy.GUN, radius = 14.dp, bevel = 3.dp, depth = 5.dp), place.root, place.screen, Offset(x, 0f), Size(w, size.height))
            val inset = 9.dp.toPx()
            val top = inset
            val low = size.height - inset
            clipRect(x + inset, top, x + w - inset, low) {
                val h = low - top
                // Mặt trống: trụ thép xoay ngang, sáng ở dải hứng đèn.
                val spot = (0.34f + (light.y + 0.85f) * 0.35f).coerceIn(0.2f, 0.6f)
                drawRect(
                    Brush.verticalGradient(
                        0f to Color(0xFF020303), spot * 0.55f to Color(0xFF1B1D21), spot to Color(0xFF565B64), (spot + 0.16f) to Color(0xFF26292E),
                        0.8f to Color(0xFF101114), 1f to Color(0xFF020303), startY = top, endY = low,
                    ),
                    Offset(x + inset, top), Size(w - 2 * inset, h),
                )
                val r = h * 0.56f
                val step = 1.02f
                val at = turn.value
                val base = floor(at).toInt()
                for (k in base - 1..base + 2) {
                    val a = (k - at) * step
                    if (abs(a) >= PI / 2) continue
                    val face = faces[((k % 10) + 10) % 10]
                    val cy = (top + low) / 2 + r * sin(a)
                    val shade = cos(a)
                    withTransform({
                        translate(x + (w - face.size.width) / 2, cy)
                        scale(1f, shade.coerceAtLeast(0.02f), Offset(0f, 0f))
                    }) {
                        val o = Offset(0f, -face.firstBaseline + 26f * px)
                        drawText(face, Color.Black.copy(alpha = 0.9f), o + Offset(0f, 2.2f * px))
                        drawText(face, Color(0xFFF1F3F6).copy(alpha = (shade * shade).coerceIn(0f, 1f)), o)
                    }
                }
                drawRect(
                    Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.8f), 0.2f to Color.Transparent, 0.82f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.8f), startY = top, endY = low),
                    Offset(x + inset, top), Size(w - 2 * inset, h),
                )
            }
            // Vạch chỉ số ở hai bên cửa sổ.
            val y = size.height / 2
            drawLine(Ink.Brass, Offset(x + 2.dp.toPx(), y), Offset(x + 7.dp.toPx(), y), 2.dp.toPx())
            drawLine(Ink.Brass, Offset(x + w - 7.dp.toPx(), y), Offset(x + w - 2.dp.toPx(), y), 2.dp.toPx())
        }
    }
}

/** Tấm thẻ thép lật quanh trục đứng, có vệt sáng quét qua khi xoay. */
@Composable
fun FlipCard(open: Boolean, modifier: Modifier = Modifier, back: @Composable BoxScope.() -> Unit, front: @Composable BoxScope.() -> Unit) {
    val turn by animateFloatAsState(if (open) 180f else 0f, tween(760, easing = FastOutSlowInEasing))
    val shown = turn >= 90f
    Box(
        modifier.graphicsLayer {
            rotationY = if (shown) turn - 180f else turn
            cameraDistance = 18f * density
        }.drawWithContent {
            drawContent()
            val part = turn / 180f
            if (part > 0.01f && part < 0.99f) {
                val x = size.width * (1.6f * part - 0.3f)
                drawRect(
                    Brush.horizontalGradient(0f to Color.Transparent, 0.5f to Color.White.copy(alpha = 0.55f * sin(part * PI.toFloat())), 1f to Color.Transparent, startX = x - 60.dp.toPx(), endX = x + 60.dp.toPx()),
                    blendMode = BlendMode.Screen,
                )
            }
        },
    ) { if (shown) front() else back() }
}

/** Con dấu lớn dập xuống giữa màn hình. */
@Composable
fun BigSeal(alloy: Alloy, icon: Icon, ink: Color, drop: Boolean, modifier: Modifier = Modifier, size: Dp = 124.dp, onHit: () -> Unit = {}) {
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
    val fall = remember { Animatable(if (drop) 0f else 1f) }
    val hit by rememberUpdatedState(onHit)
    LaunchedEffect(Unit) {
        if (!drop) return@LaunchedEffect
        fall.animateTo(1f, tween(260, easing = CubicBezierEasing(0.6f, 0f, 0.9f, 0.6f)))
        hit()
        fall.animateTo(0.97f, tween(50))
        fall.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 700f))
    }
    Canvas(modifier.size(size).track(place)) {
        val p = fall.value
        val k = 1f + (1f - p).coerceAtLeast(0f) * 1.1f
        val r = (this.size.minDimension / 2 - 4.dp.toPx())
        // Càng cao thì bóng càng xa và mờ.
        roundShadow(light, center, r * (0.96f + (k - 1f) * 0.25f), (8f + 60f * (k - 1f)).dp.toPx())
        withTransform({ scale(k, k, center) }) {
            disc(shop, light, alloy, place.root, place.screen, center, r, r - 9.dp.toPx(), bevel = 1.6.dp.toPx(), teeth = 72, gloss = 0.9f)
            disc(shop, light, alloy, place.root, place.screen, center, r - 9.dp.toPx(), bevel = 3.2.dp.toPx(), gloss = 0.95f, ambient = 0.14f)
            disc(shop, light, alloy, place.root, place.screen, center, r * 0.66f, bevel = 1.6.dp.toPx(), lift = -1f, gloss = 0.7f, ambient = 0.10f)
            val g = r * 0.86f
            glyph(icon, ink, Offset(center.x - g / 2, center.y - g / 2), g)
        }
    }
}

/** Căn giữa một khối trong cả bề ngang. */
@Composable
fun Middle(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) = Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center, content = content)

package vn.hethong.app.ui.craft

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.cos
import kotlin.math.sin
import vn.hethong.core.grouped

/** Vòng tiến độ quanh một con dấu: rãnh gỗ tối, dải màu chạy theo chiều kim đồng hồ, vạch chia đều [marks] phần. */
fun DrawScope.ring(center: Offset, radius: Float, thick: Float, part: Float, dye: Dye, marks: Int) {
    drawCircle(Color.Black.copy(alpha = 0.35f), radius + thick * 0.66f, center + Offset(0f, thick * 0.22f))
    drawCircle(Color(0xFF2A1809), radius, center, style = Stroke(thick * 1.25f))
    drawCircle(Color(0xFFB07B45), radius + thick * 0.6f, center, style = Stroke(thick * 0.14f))
    drawCircle(Color(0xFFB07B45), radius - thick * 0.6f, center, style = Stroke(thick * 0.14f))
    if (part > 0.002f) {
        val box = Rect(center, radius)
        val sweep = 360f * part.coerceAtMost(1f)
        drawArc(dye.fill, -90f, sweep, false, box.topLeft, box.size, style = Stroke(thick * 0.82f))
        val inner = Rect(center, radius + thick * 0.18f)
        drawArc(Color.White.copy(alpha = 0.32f), -90f, sweep, false, inner.topLeft, inner.size, style = Stroke(thick * 0.22f))
    }
    if (marks > 1) for (i in 0 until marks) {
        val a = (2 * PI * i / marks - PI / 2).toFloat()
        val d = Offset(cos(a), sin(a))
        drawLine(Color(0xFF1C0F05), center + d * (radius - thick * 0.5f), center + d * (radius + thick * 0.5f), thick * 0.13f)
    }
}

/** Thanh ngang có rãnh gỗ và dải màu. [marks] = số đốt, 0 là không chia. */
private fun DrawScope.bar(at: Offset, size: Size, part: Float, color: Color, marks: Int = 0) {
    val round = CornerRadius(minOf(size.height / 2, 5.dp.toPx()))
    drawRoundRect(Color(0xFF2A1809), at, size, round)
    drawRoundRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.6f), 0.55f to Color.Transparent, startY = at.y, endY = at.y + size.height), at, size, round)
    val inset = 2.2.dp.toPx()
    val inner = Size((size.width - 2 * inset) * part.coerceIn(0f, 1f), size.height - 2 * inset)
    if (inner.width > 1.5.dp.toPx()) {
        val soft = CornerRadius(minOf(inner.height / 2, 3.dp.toPx()))
        drawRoundRect(color, at + Offset(inset, inset), inner, soft)
        drawRoundRect(
            Brush.verticalGradient(0f to Color.White.copy(alpha = 0.42f), 0.45f to Color.White.copy(alpha = 0.05f), 1f to Color.Black.copy(alpha = 0.3f), startY = at.y + inset, endY = at.y + inset + inner.height),
            at + Offset(inset, inset), inner, soft,
        )
    }
    for (i in 1 until marks) {
        val x = at.x + inset + (size.width - 2 * inset) * i / marks
        drawLine(Color(0xFF1C0F05).copy(alpha = 0.85f), Offset(x, at.y + inset), Offset(x, at.y + size.height - inset), 1.4.dp.toPx())
    }
    drawRoundRect(Color(0xFFB07B45).copy(alpha = 0.9f), at, size, round, style = Stroke(1.1.dp.toPx()))
}

/** Thước calo: vạch vàng là mức đủ 80%. */
@OptIn(ExperimentalTextApi::class)
@Composable
fun KcalGauge(eaten: Int, enough: Int, target: Int, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val ink = LocalInk.current
    val top = 1.2f
    val part by animateFloatAsState((eaten.toFloat() / target.coerceAtLeast(1) / top).coerceIn(0f, 1f), spring(dampingRatio = 0.8f, stiffness = 90f))
    Canvas(modifier.fillMaxWidth().height(46.dp).semantics { contentDescription = "Đã ăn $eaten trên $target kcal, đủ khi từ $enough" }) {
        val rail = 18.dp.toPx()
        bar(Offset.Zero, Size(size.width, rail), part, (if (eaten >= enough) Dye.GREEN else Dye.GOLD).fill)
        fun at(share: Float) = size.width * share / top
        for (i in 1..11) {
            val x = at(i / 10f)
            val key = i == 8 || i == 10
            val y = rail + 3.dp.toPx()
            val h = (if (key) 9.dp else if (i % 2 == 0) 5.dp else 3.5.dp).toPx()
            drawLine(if (i == 8) ink.gold else ink.soft.copy(alpha = if (key) 1f else 0.6f), Offset(x, y), Offset(x, y + h), (if (key) 2.dp else 1.1.dp).toPx(), StrokeCap.Round)
        }
        fun label(text: String, share: Float, color: Color, end: Boolean) {
            val shrink = fontScale.coerceAtLeast(1f)
            val t = measurer.measure(AnnotatedString(text), Type.Tiny.copy(fontSize = 15.sp / shrink, lineHeight = 17.sp / shrink))
            val x = at(share)
            drawText(t, color, Offset(if (end) x - t.size.width - 5.dp.toPx() else x + 5.dp.toPx(), rail + 7.dp.toPx()))
        }
        label("đủ từ ${enough.grouped()}", 0.8f, ink.gold, end = true)
        label(target.grouped(), 1f, ink.soft, end = false)
    }
}

/** Thanh tiến độ mảnh: đếm giờ, kinh nghiệm. [marks] = số đốt. */
@Composable
fun ProgressRail(part: Float, modifier: Modifier = Modifier, dye: Dye = Dye.GOLD, height: Dp = 14.dp, marks: Int = 0) {
    Canvas(modifier.fillMaxWidth().height(height)) { bar(Offset.Zero, size, part, dye.fill, marks) }
}

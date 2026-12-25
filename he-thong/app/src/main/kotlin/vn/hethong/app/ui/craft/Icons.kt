package vn.hethong.app.ui.craft

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Hình khắc trên phím, vẽ trên lưới 24 × 24. */
enum class Icon { TODAY, HOME, QUEST, USER, FRIENDS, COPY, KEY, CALENDAR, BOARD, BAG, GEAR, BACK, CLOSE, PLUS, MINUS, CHECK, CROSS, PAUSE, SKIP, SEARCH, CAMERA, CLOCK, LOCK, MEAL, BOOK, BARBELL, MOON, SCALE, CARD, GIFT, WARN, BOOKOPEN, SLEEP, NEXT, PEN, SHARE, STAR, BOLT, SHIELD, HINT, TRASH, SICK, ENGLISH, HELP, POTION, SOUND, MUTE, FLIP, ANGLE }

@Composable
fun Glyph(icon: Icon, color: Color = Ink.Text, size: Dp = 24.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { glyph(icon, color, Offset.Zero, this.size.minDimension) }
}

/** Vẽ một hình. Màu sáng (trên gỗ, trên sáp) thì có bóng nhỏ cho nổi, màu mực thì vẽ phẳng. */
fun DrawScope.glyph(icon: Icon, color: Color, at: Offset, size: Float, lift: Boolean = color.luminance() > 0.35f) {
    val k = size / 24f
    translate(at.x, at.y) {
        if (lift) translate(0f, 1.dp.toPx()) { scale(k, k, Offset.Zero) { shape(icon, Color.Black.copy(alpha = 0.6f * color.alpha)) } }
        scale(k, k, Offset.Zero) { shape(icon, color) }
    }
}

private fun DrawScope.shape(icon: Icon, c: Color) {
    val w = Stroke(1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(c, Offset(x1, y1), Offset(x2, y2), 1.9f, StrokeCap.Round)
    fun path(vararg p: Float, close: Boolean = false, fill: Boolean = false) = drawPath(
        Path().apply { moveTo(p[0], p[1]); for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1]); if (close) close() }, c, style = if (fill) Fill else w,
    )
    fun ring(x: Float, y: Float, r: Float) = drawCircle(c, r, Offset(x, y), style = w)
    fun dot(x: Float, y: Float, r: Float) = drawCircle(c, r, Offset(x, y))
    fun box(l: Float, t: Float, r: Float, b: Float, rad: Float = 2f) =
        drawRoundRect(c, Offset(l, t), Size(r - l, b - t), androidx.compose.ui.geometry.CornerRadius(rad), style = w)
    fun arc(cx: Float, cy: Float, r: Float, from: Float, sweep: Float) =
        drawArc(c, from, sweep, false, Offset(cx - r, cy - r), Size(r * 2, r * 2), style = w)
    when (icon) {
        Icon.TODAY -> { ring(12f, 12f, 9f); line(12f, 12f, 12f, 6.5f); line(12f, 12f, 15.6f, 14.2f); dot(12f, 12f, 1.3f) }
        Icon.CALENDAR -> { box(3.5f, 5f, 20.5f, 20.5f, 2.6f); line(8f, 3f, 8f, 6.6f); line(16f, 3f, 16f, 6.6f); line(3.8f, 10f, 20.2f, 10f); listOf(8f, 12f, 16f).forEach { dot(it, 14f, 1.15f) }; dot(8f, 17.4f, 1.15f); dot(12f, 17.4f, 1.15f) }
        Icon.BOARD -> { box(4f, 12f, 8f, 20.5f, 1f); box(10f, 4f, 14f, 20.5f, 1f); box(16f, 9f, 20f, 20.5f, 1f) }
        Icon.BAG -> { box(3.5f, 8f, 20.5f, 20.5f, 2.4f); path(8.5f, 8f, 8.5f, 5.2f, 15.5f, 5.2f, 15.5f, 8f); line(3.8f, 13f, 20.2f, 13f); box(10.4f, 11.4f, 13.6f, 15f, 0.8f) }
        Icon.HOME -> { path(4f, 20.5f, 4f, 7f, 6.4f, 7f, 6.4f, 9f, 8.6f, 9f, 8.6f, 7f, 11f, 7f, 11f, 11f, 13f, 11f, 13f, 7f, 15.4f, 7f, 15.4f, 9f, 17.6f, 9f, 17.6f, 7f, 20f, 7f, 20f, 20.5f, close = true); arc(12f, 17.4f, 2.4f, 180f, 180f); line(9.6f, 17.4f, 9.6f, 20.4f); line(14.4f, 17.4f, 14.4f, 20.4f); path(12f, 11f, 12f, 3f, 16f, 4.6f, 12f, 6f) }
        Icon.QUEST -> { path(7f, 6f, 7f, 17.5f); path(18f, 17f, 18f, 5.6f); arc(5.2f, 5.6f, 1.9f, 90f, 270f); line(5.2f, 3.7f, 16.2f, 3.7f); arc(16.2f, 5.6f, 1.9f, 270f, 90f); path(18.6f, 17f, 9.6f, 17f); arc(7f, 18.6f, 2f, 0f, 180f); line(7f, 20.6f, 18.4f, 20.6f); arc(18.6f, 18.8f, 1.8f, 270f, 180f); line(10f, 8.4f, 15f, 8.4f); line(10f, 12.2f, 15f, 12.2f) }
        Icon.USER -> { ring(12f, 8f, 4.1f); drawPath(Path().apply { moveTo(4f, 20.4f); cubicTo(4.4f, 12.6f, 19.6f, 12.6f, 20f, 20.4f) }, c, style = w) }
        Icon.FRIENDS -> {
            ring(8.6f, 8.2f, 3.6f); ring(17f, 9.2f, 2.8f)
            drawPath(Path().apply { moveTo(2f, 20f); cubicTo(2.3f, 12.7f, 14.9f, 12.7f, 15.2f, 20f) }, c, style = w)
            drawPath(Path().apply { moveTo(16.4f, 14.6f); cubicTo(19.6f, 14.2f, 21.8f, 16.4f, 22f, 19.4f) }, c, style = w)
        }
        Icon.COPY -> { box(8.5f, 8.5f, 20f, 20.5f, 2.2f); path(5.6f, 15.5f, 4.4f, 15.5f, 4.4f, 4f, 15.6f, 4f, 15.6f, 5.4f) }
        Icon.KEY -> { ring(8f, 8.4f, 4.4f); path(11.2f, 11.6f, 19.6f, 20f); line(16.4f, 16.8f, 18.8f, 14.4f); line(19.2f, 19.6f, 21f, 17.8f) }
        Icon.GEAR -> {
            ring(12f, 12f, 3.3f)
            val p = Path()
            for (i in 0 until 8) {
                val a = i * 45.0
                fun pt(deg: Double, r: Float) = Offset(12f + r * kotlin.math.cos(Math.toRadians(deg)).toFloat(), 12f + r * kotlin.math.sin(Math.toRadians(deg)).toFloat())
                val q = listOf(pt(a - 16, 6.8f), pt(a - 10, 9.6f), pt(a + 10, 9.6f), pt(a + 16, 6.8f))
                if (i == 0) p.moveTo(q[0].x, q[0].y) else p.lineTo(q[0].x, q[0].y)
                q.drop(1).forEach { p.lineTo(it.x, it.y) }
            }
            p.close()
            drawPath(p, c, style = w)
        }
        Icon.BACK -> path(14.5f, 5f, 7.5f, 12f, 14.5f, 19f)
        Icon.NEXT -> path(9.5f, 5f, 16.5f, 12f, 9.5f, 19f)
        Icon.CLOSE, Icon.CROSS -> { line(6f, 6f, 18f, 18f); line(18f, 6f, 6f, 18f) }
        Icon.PLUS -> { line(12f, 5f, 12f, 19f); line(5f, 12f, 19f, 12f) }
        Icon.MINUS -> line(5f, 12f, 19f, 12f)
        Icon.CHECK -> path(5f, 12.6f, 10f, 17.4f, 19f, 7f)
        Icon.PAUSE -> { line(8.5f, 6f, 8.5f, 18f); line(15.5f, 6f, 15.5f, 18f) }
        Icon.SKIP -> { path(6f, 6.5f, 13f, 12f, 6f, 17.5f, close = true); line(17f, 6.5f, 17f, 17.5f) }
        Icon.SEARCH -> { ring(10.8f, 10.8f, 6.3f); line(15.6f, 15.6f, 20f, 20f) }
        Icon.CAMERA -> { box(3f, 7f, 21f, 19.5f, 2.6f); path(8f, 7f, 9.4f, 4.6f, 14.6f, 4.6f, 16f, 7f); ring(12f, 13.2f, 3.5f) }
        Icon.CLOCK -> { ring(12f, 12f, 8.8f); path(12f, 7f, 12f, 12.3f, 15.6f, 14.4f) }
        Icon.LOCK -> { box(5f, 10.5f, 19f, 20f, 2f); drawPath(Path().apply { moveTo(8f, 10.5f); lineTo(8f, 8f); arcTo(Rect(8f, 4f, 16f, 12f), 180f, 180f, false); lineTo(16f, 10.5f) }, c, style = w) }
        Icon.MEAL -> { line(6f, 4f, 6f, 9f); line(9f, 4f, 9f, 9f); drawPath(Path().apply { moveTo(3.6f, 4f); lineTo(3.6f, 8f); quadraticBezierTo(3.6f, 11f, 6.3f, 11f); quadraticBezierTo(9f, 11f, 9f, 8f) }, c, style = w); line(6.3f, 11f, 6.3f, 20.5f); drawPath(Path().apply { moveTo(17f, 20.5f); lineTo(17f, 4f); quadraticBezierTo(13.4f, 6f, 13.4f, 13f); lineTo(17f, 13f) }, c, style = w) }
        Icon.BOOK -> { box(5f, 3.8f, 19f, 20.2f, 2f); line(9f, 4f, 9f, 20f); line(12f, 8.2f, 16f, 8.2f); line(12f, 11.6f, 16f, 11.6f) }
        Icon.BOOKOPEN -> { path(12f, 6.5f, 12f, 20f); drawPath(Path().apply { moveTo(12f, 6.5f); quadraticBezierTo(8f, 4f, 3.4f, 5f); lineTo(3.4f, 18.2f); quadraticBezierTo(8f, 17.4f, 12f, 20f); quadraticBezierTo(16f, 17.4f, 20.6f, 18.2f); lineTo(20.6f, 5f); quadraticBezierTo(16f, 4f, 12f, 6.5f) }, c, style = w) }
        Icon.BARBELL -> { line(7f, 12f, 17f, 12f); line(7f, 7f, 7f, 17f); line(17f, 7f, 17f, 17f); line(4f, 9f, 4f, 15f); line(20f, 9f, 20f, 15f) }
        Icon.MOON -> drawPath(Path().apply { moveTo(19.5f, 14.2f); cubicTo(14f, 16.5f, 7.8f, 12f, 9.4f, 4.6f); cubicTo(5f, 6.4f, 3.2f, 11.6f, 5.4f, 15.8f); cubicTo(8.2f, 21.2f, 16.2f, 21.4f, 19.5f, 14.2f); close() }, c, style = w)
        Icon.SCALE -> { box(3.5f, 4.5f, 20.5f, 20f, 3f); arc(12f, 12.4f, 4.4f, 180f, 180f); line(12f, 12f, 14f, 9.6f) }
        Icon.CARD -> { box(6f, 3.5f, 18f, 20.5f, 2f); path(12f, 8f, 15f, 12f, 12f, 16f, 9f, 12f, close = true) }
        Icon.GIFT -> { box(4f, 10f, 20f, 20.5f, 1.6f); line(3.2f, 8f, 20.8f, 8f); line(12f, 8f, 12f, 20.3f); arc(9.2f, 5.6f, 2.5f, 90f, 270f); arc(14.8f, 5.6f, 2.5f, 180f, 270f) }
        Icon.WARN -> { path(12f, 4f, 21f, 19.6f, 3f, 19.6f, close = true); line(12f, 10f, 12f, 14.2f); dot(12f, 17f, 1.1f) }
        Icon.SLEEP -> { path(5f, 8f, 11f, 8f, 5f, 16f, 11f, 16f); path(14f, 5f, 18.5f, 5f, 14f, 11f, 18.5f, 11f) }
        Icon.PEN -> { path(4.5f, 19.5f, 5.6f, 15f, 15.6f, 5f, 19f, 8.4f, 9f, 18.4f, close = true); line(13.4f, 7.2f, 16.8f, 10.6f) }
        Icon.SHARE -> { path(8f, 8f, 12f, 4f, 16f, 8f); line(12f, 4.4f, 12f, 14.5f); path(6f, 12f, 5f, 12f, 5f, 20f, 19f, 20f, 19f, 12f, 18f, 12f) }
        Icon.STAR -> {
            val p = Path()
            for (i in 0 until 10) {
                val a = Math.toRadians(-90.0 + i * 36.0); val r = if (i % 2 == 0) 8.8f else 4f
                val x = 12f + r * kotlin.math.cos(a).toFloat(); val y = 12.6f + r * kotlin.math.sin(a).toFloat()
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close(); drawPath(p, c, style = w)
        }
        Icon.BOLT -> path(13.4f, 3.4f, 6f, 13.4f, 11.4f, 13.4f, 10.4f, 20.6f, 18f, 10.4f, 12.6f, 10.4f, close = true)
        Icon.SHIELD -> drawPath(Path().apply { moveTo(12f, 3.4f); lineTo(19f, 6f); lineTo(19f, 11.4f); quadraticBezierTo(18.6f, 17.4f, 12f, 20.8f); quadraticBezierTo(5.4f, 17.4f, 5f, 11.4f); lineTo(5f, 6f); close() }, c, style = w)
        Icon.HINT -> { arc(12f, 9.8f, 6.2f, 140f, 260f); path(8.4f, 14.8f, 9.2f, 17.4f, 14.8f, 17.4f, 15.6f, 14.8f); line(10f, 20.4f, 14f, 20.4f) }
        Icon.HELP -> { drawPath(Path().apply { moveTo(7.8f, 8.6f); cubicTo(7.8f, 3.4f, 16.4f, 3.4f, 16.4f, 8.6f); cubicTo(16.4f, 11.6f, 12f, 11.8f, 12f, 15.4f) }, c, style = w); dot(12f, 19.4f, 1.3f) }
        Icon.TRASH -> { line(4.5f, 6.8f, 19.5f, 6.8f); path(6.4f, 7f, 7.4f, 20f, 16.6f, 20f, 17.6f, 7f); path(9.4f, 6.6f, 9.8f, 4f, 14.2f, 4f, 14.6f, 6.6f) }
        Icon.SICK -> { box(9.6f, 3.4f, 14.4f, 14f, 2.4f); ring(12f, 17f, 3.8f); line(12f, 8f, 12f, 15f) }
        Icon.POTION -> {
            line(8.9f, 3.6f, 15.1f, 3.6f)
            drawPath(Path().apply { moveTo(10.2f, 3.8f); lineTo(10.2f, 8.4f); cubicTo(2.4f, 11.6f, 4.4f, 20.6f, 12f, 20.6f); cubicTo(19.6f, 20.6f, 21.6f, 11.6f, 13.8f, 8.4f); lineTo(13.8f, 3.8f) }, c, style = w)
            line(6.3f, 13.8f, 17.7f, 13.8f); dot(10f, 17f, 1.1f); dot(13.9f, 16.6f, 0.95f)
        }
        Icon.ENGLISH -> { drawPath(Path().apply { moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 16f); lineTo(12f, 16f); lineTo(7.4f, 20f); lineTo(7.4f, 16f); lineTo(4f, 16f); close() }, c, style = w); line(8f, 9f, 16f, 9f); line(8f, 12.2f, 13.4f, 12.2f) }
        Icon.SOUND -> { path(4f, 9.4f, 7.4f, 9.4f, 11.8f, 5.6f, 11.8f, 18.4f, 7.4f, 14.6f, 4f, 14.6f, close = true); arc(12f, 12f, 4.2f, -48f, 96f); arc(12f, 12f, 8.2f, -48f, 96f) }
        Icon.MUTE -> { path(4f, 9.4f, 7.4f, 9.4f, 11.8f, 5.6f, 11.8f, 18.4f, 7.4f, 14.6f, 4f, 14.6f, close = true); line(15.4f, 9.4f, 20.6f, 14.6f); line(20.6f, 9.4f, 15.4f, 14.6f) }
        Icon.FLIP -> { arc(12f, 12f, 8f, 195f, 120f); path(12.6f, 5.2f, 17.7f, 6.3f, 18.4f, 1.3f); arc(12f, 12f, 8f, 15f, 120f); path(11.4f, 18.8f, 6.3f, 17.7f, 5.6f, 22.7f); dot(12f, 12f, 2.2f) }
        Icon.ANGLE -> { path(17.6f, 4.2f, 4f, 19.4f, 20.4f, 19.4f); arc(4f, 19.4f, 8.6f, -48f, 48f) }
    }
}

package vn.hethong.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import kotlin.math.atan2
import kotlin.math.hypot
import vn.hethong.app.ui.craft.PaperInks
import vn.hethong.app.ui.craft.Type
import vn.hethong.core.CamDrill
import vn.hethong.core.Part
import vn.hethong.core.Posture
import vn.hethong.core.Spot
import vn.hethong.core.posture

// Hình hướng dẫn tập, vẽ bằng nét trên lưới tính theo cm nên phóng to thu nhỏ đều rõ. Không dùng ảnh nào.

private val Skin = Color(0xFFE0B183)
private val Shirt = Color(0xFFA8402C)
private val Pants = Color(0xFF4F6478)
private val Shoe = Color(0xFF6B4526)
private val Hair = Color(0xFF3A2413)
private val Edge = Color(0xFF2E1C0E)

/** Màu ở tư thế bắt đầu và lúc đang xuống, giống màu khung xương trên màn tập. */
val ReadyInk = Color(0xFF3F7D35)
val MovingInk = Color(0xFFC4650F)

private class Bone(val from: Offset, val to: Offset, val wide: Float, val color: Color)

/** Vẽ các khúc liền nhau thành một khối có viền chung. */
private fun DrawScope.limbs(vararg bones: Bone) {
    bones.forEach { drawLine(Edge, it.from, it.to, it.wide + 3f, StrokeCap.Round) }
    bones.forEach { drawLine(it.color, it.from, it.to, it.wide, StrokeCap.Round) }
}

/** Người nhìn từ bên hông. [at] là điểm trên sàn ngay dưới mắt cá. */
private fun DrawScope.figure(p: Posture, at: Offset) {
    fun Spot.on() = Offset(at.x + x, at.y - y)
    val shoulder = p[Part.VAI].on()
    val elbow = p[Part.KHUYU].on()
    val wrist = p[Part.CO_TAY].on()
    val hip = p[Part.HONG].on()
    val knee = p[Part.GOI].on()
    val ankle = p[Part.MAT_CA].on()
    val head = p.head.on()
    limbs(Bone(p.heel.on(), p.toe.on(), 6f, Shoe))
    limbs(Bone(hip, knee, 14f, Pants), Bone(knee, ankle, 10f, Pants))
    limbs(Bone(shoulder, head, 8f, Skin))
    limbs(Bone(shoulder, hip, 17f, Shirt))
    face(head, atan2(head.y - shoulder.y, head.x - shoulder.x))
    limbs(Bone(elbow, wrist, 6.5f, Skin), Bone(wrist, wrist, 9f, Skin))
    limbs(Bone(shoulder, elbow, 8.5f, Shirt))
}

/** Đầu nhìn ngang, mặt quay về bên phải của trục [neck] (từ vai lên đỉnh đầu). */
private fun DrawScope.face(at: Offset, neck: Float) = rotate(Math.toDegrees(neck.toDouble()).toFloat() + 90f, at) {
    val r = 11f
    drawCircle(Edge, 3.4f, at + Offset(r + 0.6f, 2f))
    drawCircle(Edge, r + 1.5f, at)
    drawCircle(Skin, 2f, at + Offset(r + 0.4f, 2f))
    drawCircle(Skin, r, at)
    drawArc(Hair, 145f, 165f, false, at - Offset(r, r), Size(2 * r, 2 * r))
    drawCircle(Edge, 1.2f, at + Offset(5.5f, -1f))
}

private fun DrawScope.floor(y: Float, from: Float, to: Float) {
    drawLine(Edge.copy(alpha = 0.75f), Offset(from, y), Offset(to, y), 1.8f, StrokeCap.Round)
    var x = from + 5
    while (x < to) {
        drawLine(Edge.copy(alpha = 0.35f), Offset(x, y + 1.5f), Offset(x - 5, y + 7), 1.1f, StrokeCap.Round)
        x += 11
    }
}

/** Cung đo góc tại khớp [at], mở về phía [a] và [b]. */
private fun DrawScope.arc(at: Offset, a: Offset, b: Offset, color: Color) {
    val r = 15f
    val start = Math.toDegrees(atan2(a.y - at.y, a.x - at.x).toDouble()).toFloat()
    val sweep = ((Math.toDegrees(atan2(b.y - at.y, b.x - at.x).toDouble()).toFloat() - start + 540f) % 360f) - 180f
    drawArc(color.copy(alpha = 0.3f), start, sweep, true, at - Offset(r, r), Size(2 * r, 2 * r))
    drawArc(color, start, sweep, false, at - Offset(r, r), Size(2 * r, 2 * r), style = Stroke(2.6f, cap = StrokeCap.Round))
    drawCircle(color, 3.2f, at)
}

/** Mũi tên cong từ [a] tới [b], uốn qua [by]. */
private fun DrawScope.arrow(a: Offset, by: Offset, b: Offset, color: Color) {
    drawPath(Path().apply { moveTo(a.x, a.y); quadraticBezierTo(by.x, by.y, b.x, b.y) }, color, style = Stroke(4f, cap = StrokeCap.Round))
    val way = atan2(b.y - by.y, b.x - by.x)
    rotate(Math.toDegrees(way.toDouble()).toFloat(), b) {
        drawPath(
            Path().apply { moveTo(b.x + 6, b.y); lineTo(b.x - 7, b.y - 7.5f); lineTo(b.x - 7, b.y + 7.5f); close() }, color,
        )
    }
}

/** Viết chữ lên hình. Cỡ chữ [size] tính theo lưới của hình nên chữ không lấn vào nét vẽ. [align]: 0 trái, 0.5 giữa, 1 phải. */
@OptIn(ExperimentalTextApi::class)
private fun DrawScope.words(pen: TextMeasurer, text: String, at: Offset, size: Float, color: Color, bold: Boolean = false, align: Float = 0f) {
    // Đo ở cỡ lớn rồi thu lại, để chữ trên lưới nhỏ không bị làm tròn.
    val k = 10f
    val style: TextStyle = (if (bold) Type.Strong else Type.Body).copy(color = color, fontSize = (size * k / density / fontScale).sp, lineHeight = (size * k * 1.15f / density / fontScale).sp)
    val done = pen.measure(AnnotatedString(text), style)
    translate(at.x - done.size.width / k * align, at.y) { scale(1 / k, 1 / k, Offset.Zero) { drawText(done) } }
}

/** Khổ hình: vẽ trên lưới [wide] × [tall], tự co giãn theo bề ngang được cho. */
@Composable
private fun Sketch(wide: Float, tall: Float, describe: String, modifier: Modifier, draw: DrawScope.() -> Unit) =
    Canvas(modifier.aspectRatio(wide / tall).semantics { contentDescription = describe }) {
        scale(size.width / wide, size.width / wide, Offset.Zero, draw)
    }

private val CamDrill.joint: Part get() = if (this == CamDrill.HIT_DAT) Part.KHUYU else Part.GOI
private val CamDrill.ends: Pair<Part, Part> get() = if (this == CamDrill.HIT_DAT) Part.VAI to Part.CO_TAY else Part.HONG to Part.MAT_CA
/** Tên góc chính của bài. */
val CamDrill.jointLabel: String get() = if (this == CamDrill.HIT_DAT) "Khuỷu tay" else "Gối"

/** Hai tư thế của một cái và vòng mũi tên nối chúng lại. [words] = false là hình nhỏ ở góc màn tập, không có chữ. */
@Composable
fun CycleArt(drill: CamDrill, modifier: Modifier = Modifier, words: Boolean = true) {
    val pen = rememberTextMeasurer()
    val open = "${drill.jointLabel.lowercase()} trên ${drill.open}°"
    val deep = "${drill.jointLabel.lowercase()} dưới ${drill.deep}°"
    val describe = "Bắt đầu: $open. Thấp nhất: $deep. Xuống rồi lên lại là 1 cái."
    val soft = PaperInks.soft
    val ink = PaperInks.bright
    fun DrawScope.mark(p: Posture, at: Offset, color: Color) {
        fun Part.on() = p[this].let { Offset(at.x + it.x, at.y - it.y) }
        arc(drill.joint.on(), drill.ends.first.on(), drill.ends.second.on(), color)
    }
    if (drill == CamDrill.HIT_DAT) {
        Sketch(250f, 206f, describe, modifier) {
            val top = Offset(40f, 96f)
            val low = Offset(40f, 190f)
            listOf(top to 0f, low to 1f).forEach { (at, depth) ->
                floor(at.y, 14f, 226f)
                figure(posture(drill, depth), at)
                mark(posture(drill, depth), at, if (depth == 0f) ReadyInk else MovingInk)
            }
            arrow(Offset(212f, 28f), Offset(252f, 76f), Offset(226f, 137f), MovingInk)
            arrow(Offset(20f, 172f), Offset(-4f, 128f), Offset(17f, 82f), ReadyInk)
            if (words) {
                words(pen, "Bắt đầu", Offset(26f, 10f), 13f, ink, bold = true)
                words(pen, open, Offset(26f, 24f), 11.5f, soft)
                words(pen, "Thấp nhất", Offset(38f, 116f), 13f, ink, bold = true)
                words(pen, deep, Offset(38f, 130f), 11.5f, soft)
                words(pen, "xuống", Offset(229f, 105f), 11.5f, MovingInk, bold = true, align = 1f)
                words(pen, "lên", Offset(12f, 107f), 11.5f, ReadyInk, bold = true)
            }
        }
    } else {
        Sketch(262f, 226f, describe, modifier) {
            floor(196f, 10f, 252f)
            val up = Offset(34f, 196f)
            val down = Offset(158f, 196f)
            listOf(up to 0f, down to 1f).forEach { (at, depth) ->
                figure(posture(drill, depth), at)
                mark(posture(drill, depth), at, if (depth == 0f) ReadyInk else MovingInk)
            }
            arrow(Offset(56f, 22f), Offset(150f, 0f), Offset(180f, 48f), MovingInk)
            arrow(Offset(152f, 210f), Offset(96f, 226f), Offset(46f, 210f), ReadyInk)
            if (words) {
                words(pen, "Bắt đầu", Offset(58f, 92f), 13f, ink, bold = true)
                words(pen, open, Offset(58f, 106f), 11.5f, soft)
                words(pen, "Thấp nhất", Offset(196f, 118f), 13f, ink, bold = true)
                words(pen, deep, Offset(196f, 132f), 11.5f, soft)
                words(pen, "xuống", Offset(112f, 24f), 11.5f, MovingInk, bold = true)
                words(pen, "lên", Offset(97f, 203f), 11.5f, ReadyInk, bold = true, align = 0.5f)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Cách đặt máy
// ---------------------------------------------------------------------------

private val Sight = Color(0xFFE3A72B)
private val Metal = Color(0xFF3B3F45)

/** Vùng máy nhìn thấy: từ camera [eye] tỏa ra tới hai mép [a], [b]. */
private fun DrawScope.sight(eye: Offset, a: Offset, b: Offset) {
    val reach = maxOf(hypot(a.x - eye.x, a.y - eye.y), hypot(b.x - eye.x, b.y - eye.y))
    drawPath(
        Path().apply { moveTo(eye.x, eye.y); lineTo(a.x, a.y); lineTo(b.x, b.y); close() },
        Brush.radialGradient(0f to Sight.copy(alpha = 0.6f), 1f to Sight.copy(alpha = 0.18f), center = eye, radius = reach),
    )
}

/** Điện thoại nhìn từ cạnh, dài [long], dựng nghiêng [tilt] độ, chân ở [foot]. */
private fun DrawScope.thinPhone(foot: Offset, long: Float, tilt: Float) = rotate(tilt, foot) {
    drawRoundRect(Edge, foot - Offset(3.4f, long + 0.8f), Size(6.8f, long + 1.6f), CornerRadius(3f))
    drawRoundRect(Metal, foot - Offset(2.2f, long - 0.4f), Size(4.4f, long - 0.8f), CornerRadius(2f))
}

/** Đường ghi khoảng cách giữa [a] và [b]. */
private fun DrawScope.span(a: Offset, b: Offset) {
    drawLine(PaperInks.soft, a, b, 1.4f)
    val way = Math.toDegrees(atan2(b.y - a.y, b.x - a.x).toDouble()).toFloat()
    listOf(a to way, b to way + 180f).forEach { (at, turn) ->
        rotate(turn, at) { drawPath(Path().apply { moveTo(at.x, at.y); lineTo(at.x + 6, at.y - 3.4f); lineTo(at.x + 6, at.y + 3.4f); close() }, PaperInks.soft) }
    }
}

/** Màn điện thoại lúc đặt đúng: thấy trọn người. Hít đất thì máy nằm ngang, squat thì máy dựng đứng. */
@Composable
fun SightArt(drill: CamDrill, modifier: Modifier = Modifier) {
    val lying = drill == CamDrill.HIT_DAT
    val wide = if (lying) 236f else 132f
    val tall = if (lying) 126f else 224f
    Sketch(wide, tall, if (lying) "Điện thoại nằm ngang, trên màn thấy trọn người từ đầu tới chân" else "Điện thoại dựng đứng, trên màn thấy trọn người từ đầu tới chân", modifier) {
        drawRoundRect(Edge, Offset(1f, 1f), Size(wide - 2, tall - 2), CornerRadius(15f))
        drawRoundRect(Metal, Offset(3f, 3f), Size(wide - 6, tall - 6), CornerRadius(13f))
        val screen = Rect(8f, 8f, wide - 8, tall - 8)
        drawRoundRect(Color(0xFFF3E4C1), screen.topLeft, screen.size, CornerRadius(8f))
        val ground = if (lying) 104f else 200f
        drawRoundRect(Color(0xFFD5B683), Offset(screen.left, ground), Size(screen.width, screen.bottom - ground), CornerRadius(8f))
        drawRect(Color(0xFFD5B683), Offset(screen.left, ground), Size(screen.width, 8f))
        figure(posture(drill, 0f), Offset(if (lying) 36f else 46f, ground + 1))
        drawCircle(Color(0xFF14161A), 2.2f, if (lying) Offset(5.4f, tall / 2) else Offset(wide / 2, 5.4f))
    }
}

/** Chỗ đặt máy: bên trái nhìn ngang (độ cao), bên phải nhìn từ trên xuống (hướng). */
@OptIn(ExperimentalTextApi::class)
@Composable
fun PlaceArt(drill: CamDrill, modifier: Modifier = Modifier) {
    val pen = rememberTextMeasurer()
    val lying = drill == CamDrill.HIT_DAT
    val far = if (lying) "2 m" else "2,5 m"
    val describe = if (lying) "Máy sát sàn, bên hông người tập, cách khoảng $far" else "Máy trên ghế, cao ngang hông, bên hông người tập, cách khoảng $far"
    Sketch(320f, 138f, describe, modifier.fillMaxWidth()) {
        val soft = PaperInks.soft
        words(pen, "Nhìn ngang", Offset(76f, 0f), 12.5f, PaperInks.bright, bold = true, align = 0.5f)
        words(pen, "Nhìn từ trên", Offset(242f, 0f), 12.5f, PaperInks.bright, bold = true, align = 0.5f)

        // Nhìn ngang.
        val ground = 110f
        val eye = if (lying) Offset(20f, ground - 12) else Offset(24f, ground - 50)
        sight(eye, Offset(146f, if (lying) 52f else 14f), Offset(146f, ground))
        floor(ground, 4f, 150f)
        if (lying) {
            // Chồng sách sau lưng máy.
            listOf(Shirt, Pants, Shoe).forEachIndexed { i, c -> drawRect(Edge, Offset(3f, ground - 7 * (i + 1)), Size(11f, 7f)); drawRect(c, Offset(4f, ground - 7 * (i + 1) + 1), Size(9f, 5f)) }
            thinPhone(Offset(19f, ground), 20f, -7f)
        } else {
            // Ghế.
            drawRect(Edge, Offset(8f, ground - 35), Size(28f, 5f))
            listOf(11f, 33f).forEach { drawLine(Edge, Offset(it, ground - 32), Offset(it, ground), 3.4f, StrokeCap.Round) }
            thinPhone(Offset(23f, ground - 35), 26f, -7f)
        }
        front(lying, Offset(118f, ground))
        span(Offset(24f, ground + 13), Offset(118f, ground + 13))
        words(pen, far, Offset(72f, ground + 14), 12f, soft, bold = true, align = 0.5f)

        // Nhìn từ trên: máy ở dưới, người ở trên, hông quay về phía máy.
        val lens = Offset(242f, 118f)
        sight(lens, Offset(178f, 22f), Offset(306f, 22f))
        above(lying, Offset(242f, 38f))
        drawRoundRect(Edge, lens - Offset(if (lying) 15f else 9f, 1f), Size(if (lying) 30f else 18f, 7f), CornerRadius(3f))
        drawRoundRect(Metal, lens - Offset(if (lying) 13.6f else 7.6f, -0.4f), Size(if (lying) 27.2f else 15.2f, 4.2f), CornerRadius(2f))
        span(Offset(196f, 114f), Offset(196f, if (lying) 46f else 52f))
        words(pen, far, Offset(192f, 80f), 12f, soft, bold = true, align = 1f)
    }
}

/** Người nhìn từ phía đầu (hít đất) hoặc từ phía trước (squat), chân chạm sàn tại [at]. */
private fun DrawScope.front(lying: Boolean, at: Offset) {
    fun p(x: Float, y: Float) = Offset(at.x + x, at.y - y)
    if (lying) {
        limbs(Bone(p(-7f, 30f), p(7f, 30f), 17f, Shirt))
        listOf(-1f, 1f).forEach { s -> limbs(Bone(p(13f * s, 33f), p(16f * s, 18f), 6f, Shirt), Bone(p(16f * s, 18f), p(15f * s, 3f), 5f, Skin)) }
        drawCircle(Edge, 9.4f, p(0f, 40f))
        drawCircle(Hair, 8f, p(0f, 40f))
    } else {
        listOf(-1f, 1f).forEach { s -> limbs(Bone(p(5f * s, 42f), p(6f * s, 4f), 8f, Pants), Bone(p(6f * s, 2.4f), p(8f * s, 2.4f), 4f, Shoe)) }
        listOf(-1f, 1f).forEach { s -> limbs(Bone(p(11f * s, 70f), p(15f * s, 44f), 4.6f, Skin)) }
        limbs(Bone(p(-5f, 66f), p(5f, 66f), 14f, Shirt), Bone(p(-3f, 48f), p(3f, 48f), 14f, Shirt), Bone(p(0f, 64f), p(0f, 50f), 16f, Shirt))
        drawCircle(Edge, 8.4f, p(0f, 86f))
        drawCircle(Skin, 7f, p(0f, 86f))
        drawArc(Hair, 180f, 180f, false, p(0f, 86f) - Offset(7f, 7f), Size(14f, 14f))
    }
}

/** Người nhìn từ trên xuống, đầu hoặc mặt hướng sang phải. */
private fun DrawScope.above(lying: Boolean, at: Offset) {
    fun p(x: Float, y: Float) = at + Offset(x, y)
    if (lying) {
        listOf(-1f, 1f).forEach { s -> limbs(Bone(p(-8f, 4f * s), p(-46f, 5f * s), 7f, Pants), Bone(p(-46f, 5f * s), p(-50f, 5f * s), 5f, Shoe)) }
        listOf(-1f, 1f).forEach { s -> limbs(Bone(p(22f, 8f * s), p(24f, 17f * s), 5.4f, Skin)) }
        limbs(Bone(p(-8f, 0f), p(20f, 0f), 16f, Shirt))
        drawCircle(Edge, 8.6f, p(38f, 0f))
        drawCircle(Hair, 7.2f, p(38f, 0f))
    } else {
        listOf(-1f, 1f).forEach { s -> limbs(Bone(p(0f, 12f * s), p(24f, 12f * s), 5.4f, Skin)) }
        limbs(Bone(p(0f, -11f), p(0f, 11f), 12f, Shirt))
        drawCircle(Edge, 3f, p(8.6f, 0f))
        drawCircle(Edge, 8.6f, at)
        drawCircle(Skin, 1.8f, p(8.2f, 0f))
        drawCircle(Hair, 7.2f, at)
    }
}

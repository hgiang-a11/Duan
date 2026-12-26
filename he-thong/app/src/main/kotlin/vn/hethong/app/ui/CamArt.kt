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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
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
import vn.hethong.core.Aim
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

/** Màu ở tư thế bắt đầu và lúc đang làm, giống màu khung xương trên màn tập. */
val ReadyInk = Color(0xFF3F7D35)
val MovingInk = Color(0xFFC4650F)

private class Bone(val from: Offset, val to: Offset, val wide: Float, val color: Color)

/** Vẽ các khúc liền nhau thành một khối có viền chung. */
private fun DrawScope.limbs(vararg bones: Bone) {
    bones.forEach { drawLine(Edge, it.from, it.to, it.wide + 3f, StrokeCap.Round) }
    bones.forEach { drawLine(it.color, it.from, it.to, it.wide, StrokeCap.Round) }
}

/** Khối thân người nhìn thẳng: hình bốn góc [corners], bo tròn thêm nửa bề dày [round]. */
private fun DrawScope.slab(color: Color, round: Float, corners: List<Offset>) {
    val path = Path().apply { corners.forEachIndexed { i, c -> if (i == 0) moveTo(c.x, c.y) else lineTo(c.x, c.y) }; close() }
    listOf(Edge to round + 3f, color to round).forEach { (ink, wide) ->
        drawPath(path, ink)
        drawPath(path, ink, style = Stroke(wide, join = StrokeJoin.Round))
    }
}

// ---------------------------------------------------------------------------
// Người
// ---------------------------------------------------------------------------

/** Người ở dáng [p]. [at] là gốc của dáng trên mặt sàn. */
private fun DrawScope.figure(drill: CamDrill, p: Posture, at: Offset) = when {
    !drill.aim.front -> aside(p, at)
    drill.aim == Aim.NGUC -> standing(p, at)
    else -> pushing(p, at)
}

/** Nhìn từ bên hông. Chân bên kia mà không trùng với chân bên này thì vẽ sẫm hơn. */
private fun DrawScope.aside(p: Posture, at: Offset) {
    fun Spot.on() = Offset(at.x + x, at.y - y)
    fun leg(side: Map<Part, Spot>, foot: Pair<Spot, Spot>, dark: Float) {
        fun ink(c: Color) = lerp(c, Edge, dark)
        val knee = side.getValue(Part.GOI).on()
        limbs(Bone(foot.first.on(), foot.second.on(), 6f, ink(Shoe)))
        limbs(Bone(side.getValue(Part.HONG).on(), knee, 14f, ink(Pants)), Bone(knee, side.getValue(Part.MAT_CA).on(), 10f, ink(Pants)))
    }
    val shoulder = p[Part.VAI].on()
    val elbow = p[Part.KHUYU].on()
    val wrist = p[Part.CO_TAY].on()
    val head = p.head.on()
    if (p.far != p.near) leg(p.far, p.feet.second, 0.38f)
    leg(p.near, p.feet.first, 0f)
    limbs(Bone(shoulder, head, 8f, Skin))
    limbs(Bone(shoulder, p[Part.HONG].on(), 17f, Shirt))
    face(head, atan2(head.y - shoulder.y, head.x - shoulder.x))
    limbs(Bone(elbow, wrist, 6.5f, Skin), Bone(wrist, wrist, 9f, Skin))
    limbs(Bone(shoulder, elbow, 8.5f, Shirt))
}

/** Đứng, nhìn từ trước mặt. */
private fun DrawScope.standing(p: Posture, at: Offset) {
    fun Spot.on() = Offset(at.x + x, at.y - y)
    fun flat(x: Float, y: Float) = Spot(x, y).on()
    listOf(p.near to p.feet.first, p.far to p.feet.second).forEach { (side, foot) ->
        val knee = side.getValue(Part.GOI).on()
        limbs(Bone(foot.first.on(), foot.second.on(), 7f, Shoe))
        limbs(Bone(side.getValue(Part.HONG).on(), knee, 15f, Pants), Bone(knee, side.getValue(Part.MAT_CA).on(), 11f, Pants))
    }
    val top = p[Part.VAI].y
    limbs(Bone(flat(0f, top), p.head.on(), 9f, Skin))
    slab(Shirt, 14f, listOf(flat(12f, top - 3), flat(9f, p[Part.HONG].y + 4), flat(-9f, p[Part.HONG].y + 4), flat(-12f, top - 3)))
    arms(p, at)
    front(p.head.on())
}

/** Hít đất, nhìn từ phía đầu: thân và chân ở xa máy nên nhỏ lại, nằm sau hai vai. */
private fun DrawScope.pushing(p: Posture, at: Offset) {
    fun Spot.on() = Offset(at.x + x, at.y - y)
    fun flat(x: Float, y: Float) = Spot(x, y).on()
    listOf(p.near to p.feet.first, p.far to p.feet.second).forEach { (side, foot) ->
        limbs(Bone(foot.first.on(), foot.second.on(), 5f, lerp(Shoe, Edge, 0.25f)))
        limbs(Bone(side.getValue(Part.HONG).on(), side.getValue(Part.MAT_CA).on(), 8f, lerp(Pants, Edge, 0.25f)))
    }
    val top = p[Part.VAI].y
    val hip = p[Part.HONG]
    slab(lerp(Shirt, Edge, 0.22f), 9f, listOf(flat(12f, top - 5), flat(hip.x, hip.y), flat(-hip.x, hip.y), flat(-12f, top - 5)))
    slab(Shirt, 13f, listOf(flat(12.5f, top - 1), flat(9f, top - 8), flat(-9f, top - 8), flat(-12.5f, top - 1)))
    arms(p, at)
    front(p.head.on())
}

/** Hai tay của người nhìn thẳng. */
private fun DrawScope.arms(p: Posture, at: Offset) {
    fun Spot.on() = Offset(at.x + x, at.y - y)
    listOf(p.near, p.far).forEach { side ->
        val (shoulder, elbow, wrist) = Triple(side.getValue(Part.VAI).on(), side.getValue(Part.KHUYU).on(), side.getValue(Part.CO_TAY).on())
        limbs(Bone(elbow, wrist, 7f, Skin), Bone(wrist, wrist, 10f, Skin))
        limbs(Bone(shoulder, elbow, 9.5f, Shirt))
    }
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

/** Đầu nhìn thẳng. */
private fun DrawScope.front(at: Offset) {
    val r = 11f
    listOf(-1f, 1f).forEach { drawCircle(Edge, 3.6f, at + Offset(it * (r + 0.4f), 1.5f)); drawCircle(Skin, 2.2f, at + Offset(it * (r + 0.2f), 1.5f)) }
    drawCircle(Edge, r + 1.5f, at)
    drawCircle(Skin, r, at)
    drawArc(Hair, 198f, 144f, false, at - Offset(r, r), Size(2 * r, 2 * r))
    listOf(-1f, 1f).forEach { drawCircle(Edge, 1.3f, at + Offset(it * 4.2f, 0.8f)) }
    drawArc(Edge, 35f, 110f, false, at - Offset(4f, 2.2f), Size(8f, 8f), style = Stroke(1.1f, cap = StrokeCap.Round))
}

private fun DrawScope.floor(y: Float, from: Float, to: Float) {
    drawLine(Edge.copy(alpha = 0.75f), Offset(from, y), Offset(to, y), 1.8f, StrokeCap.Round)
    var x = from + 5
    while (x < to) {
        drawLine(Edge.copy(alpha = 0.35f), Offset(x, y + 1.5f), Offset(x - 5, y + 7), 1.1f, StrokeCap.Round)
        x += 11
    }
}

// ---------------------------------------------------------------------------
// Góc đo, mũi tên, chữ
// ---------------------------------------------------------------------------

/** Cung đo góc tại khớp [at], mở về phía [a] và [b]. */
private fun DrawScope.arc(at: Offset, a: Offset, b: Offset, color: Color) {
    val r = 15f
    val start = Math.toDegrees(atan2(a.y - at.y, a.x - at.x).toDouble()).toFloat()
    val sweep = ((Math.toDegrees(atan2(b.y - at.y, b.x - at.x).toDouble()).toFloat() - start + 540f) % 360f) - 180f
    drawArc(color.copy(alpha = 0.3f), start, sweep, true, at - Offset(r, r), Size(2 * r, 2 * r))
    drawArc(color, start, sweep, false, at - Offset(r, r), Size(2 * r, 2 * r), style = Stroke(2.6f, cap = StrokeCap.Round))
    drawCircle(color, 3.2f, at)
}

/** Chỗ camera đo, tô màu [color]: góc ở khớp, hoặc cả hai cánh tay khi nhìn thẳng (góc khuỷu lúc đó không vẽ được trên hình phẳng). */
private fun DrawScope.measured(drill: CamDrill, p: Posture, at: Offset, color: Color) {
    fun Spot.on() = Offset(at.x + x, at.y - y)
    fun corner(side: Map<Part, Spot>, joint: Part, a: Part, b: Part) = arc(side.getValue(joint).on(), side.getValue(a).on(), side.getValue(b).on(), color)
    when (drill) {
        CamDrill.BAY_VAI -> listOf(p.near, p.far).forEach { side ->
            val shoulder = side.getValue(Part.VAI)
            arc(shoulder.on(), side.getValue(Part.KHUYU).on(), Spot(shoulder.x, shoulder.y - 40).on(), color)
        }
        CamDrill.HIT_DAT, CamDrill.HIT_RONG, CamDrill.HIT_HEP -> {
            val line = listOf(p.far to Part.CO_TAY, p.far to Part.KHUYU, p.far to Part.VAI, p.near to Part.VAI, p.near to Part.KHUYU, p.near to Part.CO_TAY)
                .map { (side, part) -> side.getValue(part).on() }
            line.zipWithNext { a, b -> drawLine(color, a, b, 3.2f, StrokeCap.Round) }
            line.forEach { drawCircle(color, 3.6f, it) }
        }
        CamDrill.HIT_MONG -> corner(p.near, Part.KHUYU, Part.VAI, Part.CO_TAY)
        CamDrill.SQUAT -> corner(p.near, Part.GOI, Part.HONG, Part.MAT_CA)
        CamDrill.LUNGE -> listOf(p.far, p.near).forEach { corner(it, Part.GOI, Part.HONG, Part.MAT_CA) }
        CamDrill.GAP_BUNG -> corner(p.near, Part.HONG, Part.VAI, Part.GOI)
        CamDrill.NANG_CHAN, CamDrill.PLANK -> corner(p.near, Part.HONG, Part.VAI, Part.MAT_CA)
    }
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

// ---------------------------------------------------------------------------
// Một vòng của một cái
// ---------------------------------------------------------------------------

/** Góc phải có ở tư thế bắt đầu, và ở cuối đường đi. */
val CamDrill.openText: String get() = "${joint.lowercase()} ${if (open < deep) "dưới" else "trên"} $open°"
val CamDrill.deepText: String
    get() = when (this) {
        CamDrill.BAY_VAI -> "${joint.lowercase()} $deep–${keep!!.last}°"
        CamDrill.LUNGE -> "hai gối 80–$deep°"
        else -> "${joint.lowercase()} dưới $deep°"
    }

/** Cuối đường đi nằm ở trên cao hay dưới thấp. */
private val CamDrill.upward: Boolean get() = this == CamDrill.BAY_VAI || this == CamDrill.GAP_BUNG || this == CamDrill.NANG_CHAN
private val CamDrill.endName: String get() = if (upward) "Cao nhất" else "Thấp nhất"
private val CamDrill.goName: String
    get() = when (this) {
        CamDrill.BAY_VAI -> "nâng tay"
        CamDrill.GAP_BUNG -> "gập lên"
        CamDrill.NANG_CHAN -> "nâng chân"
        else -> "xuống"
    }
private val CamDrill.backName: String
    get() = when (this) {
        CamDrill.BAY_VAI -> "hạ tay"
        CamDrill.GAP_BUNG -> "nằm xuống"
        CamDrill.NANG_CHAN -> "hạ chân"
        else -> "lên"
    }

/** Câu ghi dưới hình. */
val CamDrill.loopText: String
    get() = when {
        timed -> "Thẳng người thì đồng hồ mới chạy."
        this == CamDrill.LUNGE -> "Đi hết 1 vòng này tính 1 cái cho chân bước lên trước."
        else -> "Đi hết 1 vòng này tính 1 cái."
    }

/** Hai người đứng cạnh nhau: bề ngang của hình, chỗ đứng của từng người, nửa bề ngang mặt sàn dưới chân họ, và độ cao của hình. */
private class Duo(val wide: Float, val first: Float, val second: Float, val tall: Float)

private fun rowOf(drill: CamDrill) = when (drill) {
    CamDrill.BAY_VAI -> Duo(250f, 42f, 164f, 184f)
    CamDrill.HIT_RONG -> Duo(256f, 64f, 190f, 92f)
    CamDrill.HIT_DAT -> Duo(240f, 60f, 178f, 92f)
    CamDrill.HIT_HEP -> Duo(230f, 58f, 172f, 92f)
    CamDrill.HIT_MONG -> Duo(302f, 12f, 162f, 96f)
    CamDrill.SQUAT -> Duo(262f, 32f, 164f, 184f)
    else -> Duo(232f, 42f, 160f, 184f)
}

/** Hai tư thế của một cái và vòng mũi tên nối chúng lại. [words] = false là hình nhỏ ở góc màn tập, không có chữ. */
@Composable
fun CycleArt(drill: CamDrill, modifier: Modifier = Modifier, words: Boolean = true) = when (drill) {
    CamDrill.PLANK -> HoldArt(drill, modifier, words)
    CamDrill.GAP_BUNG, CamDrill.NANG_CHAN -> StackArt(drill, modifier, words)
    else -> RowArt(drill, modifier, words)
}

private val CamDrill.told: String get() = "Bắt đầu: $openText. $endName: $deepText. $loopText"

/** Hai người cạnh nhau, mũi tên đi ở trên đầu, mũi tên về ở dưới sàn. */
@Composable
private fun RowArt(drill: CamDrill, modifier: Modifier, words: Boolean) {
    val pen = rememberTextMeasurer()
    val row = rowOf(drill)
    val ground = 24f + row.tall
    Sketch(row.wide, ground + if (words) 60f else 32f, drill.told, modifier) {
        val poses = listOf(posture(drill, 0f), posture(drill, 1f))
        val spots = listOf(row.first, row.second)
        val heads = poses.mapIndexed { i, p -> Offset(spots[i] + p.head.x, ground - maxOf(p.head.y, p[Part.HONG].y - 3) - 12) }
        val bodies = poses.mapIndexed { i, p -> (p.near.values + p.far.values + p.feet.toList().flatMap { it.toList() } + p.head).let { all -> (spots[i] + all.minOf { it.x }) to (spots[i] + all.maxOf { it.x }) } }
        poses.forEachIndexed { i, p ->
            floor(ground, (bodies[i].first - 12).coerceAtLeast(3f), (bodies[i].second + 12).coerceAtMost(row.wide - 3))
            figure(drill, p, Offset(spots[i], ground))
            measured(drill, p, Offset(spots[i], ground), if (i == 0) ReadyInk else MovingInk)
        }
        val centers = bodies.map { (it.first + it.second) / 2 }
        val (from, to) = heads
        val peak = minOf(from.y, to.y)
        val middle = (from.x + to.x) / 2
        arrow(Offset(from.x + 15, from.y + 5), Offset(middle + 6, peak * 2 - (from.y + to.y) / 2 - 24), Offset(to.x - 1, to.y - 8), MovingInk)
        arrow(Offset(centers[1] - 22, ground + 13), Offset((centers[0] + centers[1]) / 2, ground + 36), Offset(centers[0] + 24, ground + 13), ReadyInk)
        if (words) {
            words(pen, drill.goName, Offset(middle + 3, peak + 1), 11.5f, MovingInk, bold = true, align = 0.5f)
            words(pen, drill.backName, Offset((centers[0] + centers[1]) / 2, ground + 6), 11.5f, ReadyInk, bold = true, align = 0.5f)
            listOf("Bắt đầu" to drill.openText, drill.endName to drill.deepText).forEachIndexed { i, (name, angle) ->
                words(pen, name, Offset(centers[i], ground + 29), 13f, PaperInks.bright, bold = true, align = 0.5f)
                words(pen, angle, Offset(centers[i], ground + 44), 11.5f, PaperInks.soft, align = 0.5f)
            }
        }
    }
}

/** Người nằm: hai tư thế xếp trên dưới, mũi tên đi ở bên phải, mũi tên về ở bên trái. */
@Composable
private fun StackArt(drill: CamDrill, modifier: Modifier, words: Boolean) {
    val pen = rememberTextMeasurer()
    val legs = drill == CamDrill.NANG_CHAN
    val high = if (legs) 116f else 96f
    val first = 64f
    val second = first + 14 + high
    Sketch(246f, second + 14, drill.told, modifier) {
        val x = if (legs) 116f else 122f
        listOf(first to 0f, second to 1f).forEach { (y, depth) ->
            floor(y, 26f, 222f)
            figure(drill, posture(drill, depth), Offset(x, y))
            measured(drill, posture(drill, depth), Offset(x, y), if (depth == 0f) ReadyInk else MovingInk)
        }
        arrow(Offset(218f, first - 26), Offset(258f, first + 36), Offset(222f, second - 30), MovingInk)
        arrow(Offset(28f, second - 24), Offset(-8f, first + 44), Offset(24f, first - 26), ReadyInk)
        if (words) {
            words(pen, "Bắt đầu", Offset(38f, 2f), 13f, PaperInks.bright, bold = true)
            words(pen, drill.openText, Offset(38f, 17f), 11.5f, PaperInks.soft)
            val end = if (legs) Offset(148f, second - 92) else Offset(136f, second - 80)
            words(pen, drill.endName, end, 13f, PaperInks.bright, bold = true)
            words(pen, drill.deepText, end + Offset(0f, 15f), 11.5f, PaperInks.soft)
            words(pen, drill.goName, Offset(224f, first + 11), 11.5f, MovingInk, bold = true, align = 1f)
            words(pen, drill.backName, Offset(20f, first + 14), 11.5f, ReadyInk, bold = true)
        }
    }
}

/** Bài giữ yên: dáng đúng thì đồng hồ chạy, võng lưng thì đồng hồ dừng. */
@Composable
private fun HoldArt(drill: CamDrill, modifier: Modifier, words: Boolean) {
    val pen = rememberTextMeasurer()
    val angle = "góc ở ${drill.joint.lowercase()} từ ${drill.open}°"
    Sketch(212f, 190f, "Đúng: $angle thì đồng hồ chạy. Sai: võng lưng hoặc nhổng mông thì đồng hồ dừng.", modifier) {
        listOf(76f to 0f, 168f to 1f).forEach { (y, sag) ->
            val at = Offset(20f, y)
            val p = posture(drill, sag)
            val color = if (sag == 0f) ReadyInk else MovingInk
            floor(y, 6f, 206f)
            figure(drill, p, at)
            measured(drill, p, at, color)
            listOf(Part.VAI, Part.HONG, Part.MAT_CA).map { Offset(at.x + p[it].x, at.y - p[it].y) }.zipWithNext { a, b -> drawLine(color, a, b, 3f, StrokeCap.Round) }
        }
        if (words) {
            words(pen, "Đúng: đồng hồ chạy", Offset(8f, 4f), 13f, ReadyInk, bold = true)
            words(pen, angle, Offset(8f, 19f), 11.5f, PaperInks.soft)
            words(pen, "Sai: đồng hồ dừng", Offset(8f, 98f), 13f, MovingInk, bold = true)
            words(pen, "võng lưng hoặc nhổng mông", Offset(8f, 113f), 11.5f, PaperInks.soft)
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

/** Tư thế choán chỗ nhiều nhất của bài, để biết phải thấy tới đâu. */
private val CamDrill.widest: Float get() = if (this == CamDrill.BAY_VAI || this == CamDrill.LUNGE || this == CamDrill.NANG_CHAN) 1f else 0f

/** Màn điện thoại lúc đặt đúng: thấy trọn những chỗ phải thấy. */
@Composable
fun SightArt(drill: CamDrill, modifier: Modifier = Modifier) {
    val lying = drill.aim.lying
    val wide = if (lying) 236f else 132f
    val tall = if (lying) 126f else 224f
    Sketch(wide, tall, "Điện thoại ${if (lying) "nằm ngang" else "dựng đứng"}, ${drill.aim.seen}", modifier) {
        drawRoundRect(Edge, Offset(1f, 1f), Size(wide - 2, tall - 2), CornerRadius(15f))
        drawRoundRect(Metal, Offset(3f, 3f), Size(wide - 6, tall - 6), CornerRadius(13f))
        val screen = Rect(8f, 8f, wide - 8, tall - 8)
        drawRoundRect(Color(0xFFF3E4C1), screen.topLeft, screen.size, CornerRadius(8f))
        val ground = if (lying) 104f else if (drill.aim == Aim.SAN_TRUOC) 162f else 194f
        drawRoundRect(Color(0xFFD5B683), Offset(screen.left, ground), Size(screen.width, screen.bottom - ground), CornerRadius(8f))
        drawRect(Color(0xFFD5B683), Offset(screen.left, ground), Size(screen.width, 8f))
        val p = posture(drill, drill.widest)
        val all = p.near.values + p.far.values + p.feet.toList().flatMap { it.toList() }
        val left = minOf(all.minOf { it.x }, p.head.x - 12) - 7
        val right = maxOf(all.maxOf { it.x }, p.head.x + 12) + 7
        val top = maxOf(all.maxOf { it.y } + 7, p.head.y + 13)
        val k = minOf((screen.width - 8) / (right - left), (ground - screen.top - 8) / top, 1.15f)
        withTransform({ translate(screen.center.x - (left + right) / 2 * k, ground + 1); scale(k, k, Offset.Zero) }) { figure(drill, p, Offset.Zero) }
        drawCircle(Color(0xFF14161A), 2.2f, if (lying) Offset(5.4f, tall / 2) else Offset(wide / 2, 5.4f))
    }
}

/** Trên màn phải thấy tới đâu. */
val Aim.seen: String
    get() = when (this) {
        Aim.NGUC -> "trên màn thấy trọn người, hai tay dang ra vẫn nằm trong hình"
        Aim.SAN_TRUOC -> "trên màn thấy đầu, hai vai và trọn hai tay"
        Aim.HONG, Aim.SAN_BEN -> "trên màn thấy trọn người, từ đầu tới chân"
    }

/** Đặt máy ở đâu, quay hướng nào. */
val Aim.placeText: String
    get() = when (this) {
        Aim.NGUC -> "Dựng máy đứng trên kệ hoặc chồng đồ, cao ngang ngực, tựa cho gần thẳng đứng. Đứng quay mặt về phía máy."
        Aim.SAN_TRUOC -> "Dựng máy đứng sát sàn, ở ngay trước mặt, tựa vào chồng sách cho gần thẳng đứng. Đầu hướng về phía máy."
        Aim.HONG -> "Dựng máy đứng trên ghế, cao ngang hông, tựa cho gần thẳng đứng. Quay hông về phía máy."
        Aim.SAN_BEN -> "Đặt máy nằm ngang, sát sàn, tựa vào chồng sách cho gần thẳng đứng. Quay hông về phía máy."
    }

/** Chỗ đặt máy: bên trái nhìn ngang (độ cao), bên phải nhìn từ trên xuống (hướng). */
@OptIn(ExperimentalTextApi::class)
@Composable
fun PlaceArt(drill: CamDrill, modifier: Modifier = Modifier) {
    val pen = rememberTextMeasurer()
    val aim = drill.aim
    val describe = when (aim) {
        Aim.NGUC -> "Máy cao ngang ngực, trước mặt người tập"
        Aim.SAN_TRUOC -> "Máy sát sàn, trước mặt người tập"
        Aim.HONG -> "Máy trên ghế, cao ngang hông, bên hông người tập"
        Aim.SAN_BEN -> "Máy sát sàn, bên hông người tập"
    } + ", cách khoảng ${aim.far}"
    Sketch(320f, 138f, describe, modifier.fillMaxWidth()) {
        words(pen, "Nhìn ngang", Offset(76f, 0f), 12.5f, PaperInks.bright, bold = true, align = 0.5f)
        words(pen, "Nhìn từ trên", Offset(242f, 0f), 12.5f, PaperInks.bright, bold = true, align = 0.5f)
        level(aim, drill, 110f)
        val near = if (aim == Aim.SAN_TRUOC) 74f else 118f
        span(Offset(24f, 123f), Offset(near, 123f))
        words(pen, aim.far, Offset((24 + near) / 2, 124f), 12f, PaperInks.soft, bold = true, align = 0.5f)
        val from = overhead(aim, drill)
        span(Offset(196f, 114f), Offset(196f, from))
        words(pen, aim.far, Offset(192f, (114 + from) / 2 - 7), 12f, PaperInks.soft, bold = true, align = 1f)
    }
}

/** Nhìn ngang: máy cao tới đâu. Mặt sàn ở [ground]. */
private fun DrawScope.level(aim: Aim, drill: CamDrill, ground: Float) {
    fun books() = listOf(Shirt, Pants, Shoe).forEachIndexed { i, c -> drawRect(Edge, Offset(3f, ground - 7 * (i + 1)), Size(11f, 7f)); drawRect(c, Offset(4f, ground - 7 * (i + 1) + 1), Size(9f, 5f)) }
    /** Người thu nhỏ, quay mặt sang trái về phía máy. */
    fun small(p: Posture, x: Float, k: Float) = withTransform({ translate(x, ground); scale(-k, k, Offset.Zero) }) { aside(p, Offset.Zero) }
    when (aim) {
        Aim.NGUC -> {
            sight(Offset(24f, ground - 62), Offset(146f, 14f), Offset(146f, ground))
            floor(ground, 4f, 150f)
            // Kệ.
            drawRect(Edge, Offset(6f, ground - 50), Size(28f, 50f))
            drawRect(Shoe, Offset(8f, ground - 48), Size(24f, 48f))
            listOf(16f, 32f).forEach { drawLine(Edge, Offset(8f, ground - it), Offset(32f, ground - it), 1.6f) }
            thinPhone(Offset(22f, ground - 50), 25f, -4f)
            val stand = posture(CamDrill.SQUAT, 0f)
            val shoulder = stand[Part.VAI]
            val hang = stand.near + mapOf(Part.KHUYU to Spot(shoulder.x - 2, shoulder.y - 28), Part.CO_TAY to Spot(shoulder.x + 1, shoulder.y - 53))
            small(Posture(hang, hang, stand.head, stand.feet), 119f, 0.5f)
        }
        Aim.SAN_TRUOC -> {
            sight(Offset(21f, ground - 21), Offset(148f, 44f), Offset(148f, ground))
            floor(ground, 4f, 152f)
            books()
            thinPhone(Offset(19f, ground), 26f, -5f)
            // Chống tay thẳng, nhìn từ bên hông.
            val ankle = Spot(0f, 12f)
            val shoulder = Spot(125f, 62f)
            val hip = Spot(80f, 45f)
            val push = mapOf(Part.VAI to shoulder, Part.KHUYU to Spot(127f, 33f), Part.CO_TAY to Spot(128f, 5f), Part.HONG to hip, Part.GOI to Spot(40f, 28f), Part.MAT_CA to ankle)
            val foot = Spot(-5f, 14f) to Spot(8f, 1f)
            small(Posture(push, push, Spot(147f, 71f), foot to foot), 140f, 0.52f)
        }
        Aim.HONG -> {
            sight(Offset(24f, ground - 50), Offset(146f, 14f), Offset(146f, ground))
            floor(ground, 4f, 150f)
            // Ghế.
            drawRect(Edge, Offset(8f, ground - 35), Size(28f, 5f))
            listOf(11f, 33f).forEach { drawLine(Edge, Offset(it, ground - 32), Offset(it, ground), 3.4f, StrokeCap.Round) }
            thinPhone(Offset(23f, ground - 35), 26f, -7f)
            val p = posture(CamDrill.BAY_VAI, 0f)
            withTransform({ translate(118f, ground); scale(0.5f, 0.5f, Offset.Zero) }) { standing(p, Offset.Zero) }
        }
        Aim.SAN_BEN -> {
            sight(Offset(20f, ground - 12), Offset(146f, 48f), Offset(146f, ground))
            floor(ground, 4f, 150f)
            books()
            thinPhone(Offset(19f, ground), 20f, -7f)
            endOn(drill, Offset(118f, ground))
        }
    }
}

/** Người nằm hoặc chống tay, nhìn từ phía đầu, chạm sàn tại [at]. */
private fun DrawScope.endOn(drill: CamDrill, at: Offset) {
    fun p(x: Float, y: Float) = Offset(at.x + x, at.y - y)
    val sides = listOf(-1f, 1f)
    when (drill) {
        CamDrill.GAP_BUNG, CamDrill.NANG_CHAN -> {
            // Nằm ngửa: chân ở phía sau, đầu ở phía trước.
            val knee = if (drill == CamDrill.GAP_BUNG) 32f else 54f
            sides.forEach { s -> limbs(Bone(p(5f * s, 10f), p(6f * s, knee), 8f, Pants)) }
            limbs(Bone(p(-8f, 9f), p(8f, 9f), 15f, Shirt))
            sides.forEach { s -> limbs(Bone(p(16f * s, 5f), p(18f * s, 4f), 6f, Skin)) }
            drawCircle(Edge, 9.4f, p(0f, 10f))
            drawCircle(Hair, 8f, p(0f, 10f))
        }
        else -> {
            val high = if (drill == CamDrill.PLANK) 20f else 30f
            if (drill == CamDrill.HIT_MONG) limbs(Bone(p(-5f, 50f), p(5f, 50f), 14f, Pants), Bone(p(0f, 36f), p(0f, 48f), 19f, Shirt))
            limbs(Bone(p(-7f, high), p(7f, high), 16f, Shirt))
            sides.forEach { s ->
                val elbow = if (drill == CamDrill.PLANK) p(14f * s, 4f) else p(16f * s, high * 0.55f)
                limbs(Bone(p(13f * s, high + 2), elbow, 6f, Shirt), Bone(elbow, p(15f * s, 3f), 5f, Skin))
            }
            drawCircle(Edge, 9.4f, p(0f, high + if (drill == CamDrill.HIT_MONG) -4f else 8f))
            drawCircle(Hair, 8f, p(0f, high + if (drill == CamDrill.HIT_MONG) -4f else 8f))
        }
    }
}

/** Nhìn từ trên: máy ở dưới, người ở trên. Trả về mép người gần máy nhất, để ghi khoảng cách. */
private fun DrawScope.overhead(aim: Aim, drill: CamDrill): Float {
    val lens = Offset(242f, 118f)
    val at = Offset(242f, 42f)
    val face = drill == CamDrill.GAP_BUNG || drill == CamDrill.NANG_CHAN
    sight(lens, Offset(178f, 22f), Offset(306f, 22f))
    when (aim) {
        Aim.NGUC -> rotate(90f, at) { upright(at) }
        // Đầu gần máy nhất, chân xa nhất.
        Aim.SAN_TRUOC -> withTransform({ translate(242f, 52f); rotate(90f, Offset.Zero); scale(0.6f, 0.6f, Offset.Zero) }) { stretched(Offset.Zero, face = false) }
        Aim.HONG -> upright(at)
        Aim.SAN_BEN -> stretched(at, face)
    }
    val wide = if (aim.lying) 15f else 9f
    drawRoundRect(Edge, lens - Offset(wide, 1f), Size(wide * 2, 7f), CornerRadius(3f))
    drawRoundRect(Metal, lens - Offset(wide - 1.4f, -0.4f), Size(wide * 2 - 2.8f, 4.2f), CornerRadius(2f))
    return when (aim) { Aim.SAN_TRUOC -> 83f; Aim.SAN_BEN -> 62f; else -> 60f }
}

/** Người đứng nhìn từ trên xuống, mặt hướng sang phải. */
private fun DrawScope.upright(at: Offset) {
    fun p(x: Float, y: Float) = at + Offset(x, y)
    listOf(-1f, 1f).forEach { s -> limbs(Bone(p(0f, 12f * s), p(11f, 14f * s), 5.4f, Skin)) }
    limbs(Bone(p(0f, -11f), p(0f, 11f), 12f, Shirt))
    drawCircle(Edge, 3f, p(8.6f, 0f))
    drawCircle(Edge, 8.6f, at)
    drawCircle(Skin, 1.8f, p(8.2f, 0f))
    drawCircle(Hair, 7.2f, at)
}

/** Người nằm hoặc chống tay nhìn từ trên xuống, đầu ở bên phải. [face] là nằm ngửa, thấy mặt. */
private fun DrawScope.stretched(at: Offset, face: Boolean) {
    fun p(x: Float, y: Float) = at + Offset(x, y)
    listOf(-1f, 1f).forEach { s -> limbs(Bone(p(-8f, 4f * s), p(-46f, 5f * s), 7f, Pants), Bone(p(-46f, 5f * s), p(-50f, 5f * s), 5f, Shoe)) }
    listOf(-1f, 1f).forEach { s -> limbs(if (face) Bone(p(18f, 11f * s), p(-4f, 13f * s), 5.4f, Skin) else Bone(p(22f, 8f * s), p(24f, 17f * s), 5.4f, Skin)) }
    limbs(Bone(p(-8f, 0f), p(20f, 0f), 16f, Shirt))
    drawCircle(Edge, 8.6f, p(38f, 0f))
    drawCircle(if (face) Skin else Hair, 7.2f, p(38f, 0f))
    if (face) {
        drawArc(Hair, -70f, 140f, false, p(38f, 0f) - Offset(7.2f, 7.2f), Size(14.4f, 14.4f))
        listOf(-1f, 1f).forEach { s -> drawCircle(Edge, 0.9f, p(38f, 2.6f * s)) }
    }
}

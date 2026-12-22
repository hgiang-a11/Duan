package vn.hethong.app.ui.metal

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import vn.hethong.app.platform.bitmapOf

/**
 * Cách vẽ kim loại cho máy chạy Android 8 đến 12, không nạp được chương trình tô điểm ảnh.
 * Vẫn dùng đúng công thức ánh sáng trong [Programs], nhưng chỉ tính ở vài chục điểm rồi nối bằng dải màu.
 */
internal object Fallback {
    private class Vec(val x: Float, val y: Float, val z: Float) {
        fun unit(): Vec = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-5f).let { Vec(x / it, y / it, z / it) }
        operator fun minus(o: Vec) = Vec(x - o.x, y - o.y, z - o.z)
        operator fun plus(o: Vec) = Vec(x + o.x, y + o.y, z + o.z)
    }

    private fun lampVec(light: Light) = Vec(0.5f + light.x * 1.1f, 0.95f + light.y * 1.1f, 1.25f)

    private fun halfway(light: Light, x: Float, y: Float, screen: Float): Vec {
        val p = Vec(x / screen, y / screen, 0f)
        return ((Vec(0.5f, 0.95f, 2.4f) - p).unit() + (lampVec(light) - p).unit()).unit()
    }

    /** Hướng từ đèn đổ xuống, trên mặt màn hình. */
    private fun away(light: Light, x: Float, y: Float, screen: Float): Offset {
        val l = (lampVec(light) - Vec(x / screen, y / screen, 0f)).unit()
        val n = sqrt(l.x * l.x + l.y * l.y).coerceAtLeast(1e-4f)
        return Offset(-l.x / n, -l.y / n)
    }

    private fun screenColor(r: Float, g: Float, b: Float, alpha: Float = 1f): Color {
        val k = 1f + max(r, max(g, b)).coerceAtLeast(0f) * 0.18f
        fun c(v: Float) = (v.coerceAtLeast(0f) / k).pow(0.4545f).coerceIn(0f, 1f)
        return Color(c(r), c(g), c(b), alpha)
    }

    private fun face(alloy: Alloy, light: Light, x: Float, y: Float, screen: Float, gloss: Float, ambient: Float, dim: Float = 1f): Color {
        val h = halfway(light, x, y, screen)
        val band = exp(-(h.x * h.x) / 0.0132f - (h.y * h.y) / 0.36f)
        val sheen = exp(-(h.x * h.x) / 0.12f - h.y * h.y)
        val f = (band * 0.62f + sheen * 0.15f) * gloss
        fun c(t: Float) = (t * ambient + (t * 0.80f + 0.028f) * f) * dim
        return screenColor(c(alloy.r), c(alloy.g), c(alloy.b))
    }

    /** Màu mép vát có hướng quay ra ngoài là ([nx], [ny]). */
    private fun edge(alloy: Alloy, light: Light, x: Float, y: Float, screen: Float, nx: Float, ny: Float): Color {
        val a = away(light, x, y, screen)
        val toward = -(nx * a.x + ny * a.y)
        val room = ((toward + 0.55f) / 1.5f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        val glint = toward.coerceAtLeast(0f).pow(3) * 0.36f
        fun c(t: Float) = t * (0.012f + 0.95f * room * room) + 0.03f * room * room * room + (t * 0.9f + 0.17f) * glint
        return screenColor(c(alloy.r), c(alloy.g), c(alloy.b))
    }

    /**
     * Số đoạn của dải màu ngang. Tới 8 đoạn thì chip đồ họa nội suy ngay lúc tô; nhiều hơn thì Android 9 đến 12
     * phải dựng riêng một ảnh dải màu cho từng tấm, ở từng khung hình khi cuộn. Lệch so với công thức gốc chưa tới 2/255.
     */
    private const val STOPS = 8

    fun ink(light: Light, alloy: Alloy, origin: Offset, screen: Float, size: Size, ambient: Float): Brush {
        val y = origin.y + size.height / 2
        val colors = List(STOPS + 1) { i -> face(alloy, light, origin.x + size.width * i / STOPS, y, screen, 1f, ambient) }
        return Brush.horizontalGradient(colors, 0f, size.width.coerceAtLeast(1f))
    }

    fun DrawScope.plate(shop: Workshop, light: Light, cut: Cut, at: Offset, screen: Float, topLeft: Offset, size: Size) {
        if (size.width <= 0f || size.height <= 0f) return
        val mid = Offset(at.x + size.width / 2, at.y + size.height / 2)
        val away = away(light, mid.x, mid.y, screen)
        val radius = minOf(cut.radius.toPx(), size.minDimension / 2)
        val corner = CornerRadius(radius)
        val depth = cut.depth.toPx()
        if (cut.lift > 0f && cut.shadow > 0f) {
            for (i in 5 downTo 1) {
                val grow = depth * 0.42f * (i - 1)
                val off = away * (depth * (0.35f + 0.28f * i))
                drawRoundRect(
                    Color.Black.copy(alpha = 0.17f * cut.shadow), Offset(topLeft.x - grow + off.x, topLeft.y - grow + off.y),
                    Size(size.width + grow * 2, size.height + grow * 2), CornerRadius(radius + grow),
                )
            }
        }
        val dim = if (cut.lift < 0f) 0.62f else 1f
        val across = List(STOPS + 1) { i -> face(cut.alloy, light, at.x + size.width * i / STOPS, mid.y, screen, cut.gloss, cut.ambient, dim) }
        drawRoundRect(Brush.horizontalGradient(across, topLeft.x, topLeft.x + size.width), topLeft, size, corner)
        if (size.height > screen * 0.5f) {
            // Tấm cao: thêm độ tối dần theo chiều dọc.
            fun level(y: Float) = face(cut.alloy, light, at.x + size.width * 0.45f, y, screen, cut.gloss, cut.ambient).red
            val levels = List(9) { level(at.y + size.height * it / 8) }
            val base = level(mid.y).coerceAtLeast(0.01f)
            drawRoundRect(Brush.verticalGradient(levels.map { l -> if (l < base) Color.Black.copy(alpha = (1 - l / base) * 0.85f) else Color.White.copy(alpha = ((l - base) * 0.5f).coerceIn(0f, 0.2f)) }, topLeft.y, topLeft.y + size.height), topLeft, size, corner)
        }
        if (cut.streak > 0f) {
            val texture = ShaderBrush(ImageShader(shop.scratches, TileMode.Repeated, TileMode.Repeated))
            drawRoundRect(texture, topLeft, size, corner, alpha = (0.55f * cut.streak).coerceAtMost(1f))
        }
        if (cut.lift == 0f) return
        val bevel = cut.bevel.toPx()
        if (cut.lift < 0f) {
            // Thành hốc che đèn: bóng đổ xuống đáy ở phía gần đèn.
            val clip = Path().apply { addRoundRect(RoundRect(Rect(topLeft, size), corner)) }
            clipPath(clip) {
                val reach = depth * 2.6f
                drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.34f), Color.Transparent), topLeft.y, topLeft.y + reach), topLeft, Size(size.width, reach))
                if (away.x > 0.15f) drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), topLeft.x, topLeft.x + reach * away.x), topLeft, Size(reach * away.x, size.height))
                if (away.x < -0.15f) {
                    val r = topLeft.x + size.width
                    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)), r + reach * away.x, r), Offset(r + reach * away.x, topLeft.y), Size(-reach * away.x, size.height))
                }
            }
        }
        // Mép vát: sáng ở phía quay về đèn, tối ở phía khuất.
        val sign = if (cut.lift > 0f) 1f else -1f
        val half = Offset(size.width / 2, size.height / 2)
        val reach = abs(away.x) * half.x + abs(away.y) * half.y
        val c = Offset(topLeft.x + half.x, topLeft.y + half.y)
        val rim = List(7) { i ->
            val t = 1f - i / 3f
            edge(cut.alloy, light, mid.x, mid.y, screen, -away.x * t * sign, -away.y * t * sign)
        }
        val frame = Path().apply {
            fillType = PathFillType.EvenOdd
            addRoundRect(RoundRect(Rect(topLeft, size), corner))
            addRoundRect(RoundRect(Rect(topLeft, size).deflate(bevel), CornerRadius((radius - bevel).coerceAtLeast(0f))))
        }
        drawPath(frame, Brush.linearGradient(rim, Offset(c.x - away.x * reach, c.y - away.y * reach), Offset(c.x + away.x * reach, c.y + away.y * reach)))
    }

    fun DrawScope.disc(
        light: Light, alloy: Alloy, at: Offset, screen: Float, center: Offset, outer: Float, inner: Float, bevel: Float,
        lift: Float, gloss: Float, teeth: Int, ambient: Float,
    ) {
        if (outer <= 0f) return
        val h = halfway(light, at.x, at.y, screen)
        val len = sqrt(h.x * h.x + h.y * h.y).coerceAtLeast(1e-4f)
        val k = (len * 1.5f).coerceIn(0.30f, 0.55f) / len
        val hx = h.x * k
        val hy = h.y * k
        fun faceAt(angle: Float): Color {
            val dx = cos(angle)
            val dy = sin(angle)
            val across = -hx * dy + hy * dx
            val side = hx * dx + hy * dy
            val f = exp(-(across * across) / 0.0064f) * (0.86f + 0.5f * side) * 0.72f + exp(-(across * across) / 0.045f) * (0.9f + 0.7f * side) * 0.20f
            fun c(t: Float) = t * ambient + (t * 0.84f + 0.030f) * f * gloss
            return screenColor(c(alloy.r), c(alloy.g), c(alloy.b))
        }
        fun rimAt(angle: Float, sign: Float) = edge(alloy, light, at.x, at.y, screen, cos(angle) * sign, sin(angle) * sign)
        fun sweep(count: Int, color: (Float) -> Color) = Brush.sweepGradient(List(count + 1) { i -> color((2 * PI * i / count).toFloat()) }, center)

        if (teeth > 0) {
            // Khía nhám: mỗi răng có một sườn hứng đèn, một sườn khuất.
            val a = away(light, at.x, at.y, screen)
            val brush = sweep(teeth * 4) { angle ->
                val phase = ((angle * teeth / (2 * PI)) % 1.0).toFloat()
                val tilt = if (phase < 0.5f) 0.9f else -0.9f
                val nx = -sin(angle) * tilt
                val ny = cos(angle) * tilt
                val lit = (-(nx * a.x + ny * a.y)).coerceIn(-1f, 1f)
                val v = (0.03f + 0.55f * ((lit + 0.5f) / 1.5f).coerceIn(0f, 1f).pow(2))
                screenColor(alloy.r * v, alloy.g * v, alloy.b * v)
            }
            drawCircle(brush, (outer + inner) / 2, center, style = Stroke(outer - inner))
            return
        }
        val faceBrush = sweep(48) { faceAt(it) }
        if (inner > 0f) drawCircle(faceBrush, (outer + inner) / 2, center, style = Stroke(outer - inner)) else drawCircle(faceBrush, outer, center)
        // Vết tiện: các vòng đồng tâm mảnh.
        val rnd = Random(7)
        var r = inner + bevel + rnd.nextFloat() * 3
        while (r < outer - bevel) {
            val v = rnd.nextFloat()
            drawCircle((if (v > 0.5f) Color.White else Color.Black).copy(alpha = abs(v - 0.5f) * 0.16f), r, center, style = Stroke(1f))
            r += 1.6f.dp.toPx() * (0.4f + rnd.nextFloat())
        }
        if (bevel > 0f) {
            drawCircle(sweep(24) { rimAt(it, lift) }, outer - bevel / 2, center, style = Stroke(bevel))
            if (inner > 0f) drawCircle(sweep(24) { rimAt(it, -lift) }, inner + bevel / 2, center, style = Stroke(bevel))
        }
    }

    /** Vết xước ngang 512 × 256 điểm, nền trong suốt. */
    fun scratchBitmap(): ImageBitmap {
        val w = 512
        val h = 256
        val rnd = Random(33)
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            val row = rnd.nextFloat() - 0.5f
            var a = rnd.nextFloat() - 0.5f
            var b = rnd.nextFloat() - 0.5f
            val first = a
            for (x in 0 until w) {
                val cell = x % 64
                if (cell == 0 && x > 0) {
                    a = b
                    b = if (x + 64 >= w) first else rnd.nextFloat() - 0.5f
                }
                val t = cell / 64f
                val v = (row * 0.55f + (a + (b - a) * t * t * (3 - 2 * t)) * 0.75f)
                val alpha = (abs(v) * 0.20f * 255).toInt().coerceIn(0, 60)
                // Màu đã nhân sẵn độ trong suốt.
                pixels[y * w + x] = if (v > 0) (alpha shl 24) or (alpha shl 16) or (alpha shl 8) or alpha else alpha shl 24
            }
        }
        return bitmapOf(w, h, pixels)
    }
}

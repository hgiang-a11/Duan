package vn.hethong.app.ui.craft

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import vn.hethong.app.platform.photoOf
import vn.hethong.app.platform.picture
import vn.hethong.core.Face

/** Chất liệu theo thứ hạng: vàng, bạc, đồng, từ hạng 4 là gỗ. Dùng cho biển tên và khung ảnh đại diện. */
enum class Metal(
    val plate: Picture,
    /** Ba sắc của viền khung ảnh. */
    val light: Color, val mid: Color, val dark: Color,
    /** Lòng chữ khắc, từ mép trên xuống mép dưới. */
    val cut: Color, val cutLow: Color,
    /** Hai mép vết khắc: mép trên khuất sáng, mép dưới hắt sáng. */
    val shade: Color, val lip: Color,
    /** Mực của các dòng chữ nhỏ. */
    val inks: Inks,
) {
    GOLD(
        Picture.PLATE_GOLD, Color(0xFFFFF3B0), Color(0xFFDDA92C), Color(0xFF6E4506), Color(0xFF241302), Color(0xFF603C06), Color(0x805A3A04), Color(0xF2FFF8D0),
        Inks(false, Color(0xFF241403), Color(0xFF33200A), Color(0xFF452C08), Color(0xFF543709), Color(0xFF12430C), Color(0xFF5A3A04), Color(0xFF7C1008), Color(0xFF16345A)),
    ),
    SILVER(
        Picture.PLATE_SILVER, Color(0xFFFFFFFF), Color(0xFFAEB8C1), Color(0xFF464E56), Color(0xFF101418), Color(0xFF454E57), Color(0x80343C44), Color(0xF2FFFFFF),
        Inks(false, Color(0xFF12161A), Color(0xFF1E242A), Color(0xFF2C343B), Color(0xFF39424A), Color(0xFF12430C), Color(0xFF5A3A04), Color(0xFF7C1008), Color(0xFF16345A)),
    ),
    BRONZE(
        Picture.PLATE_BRONZE, Color(0xFFFFDDB8), Color(0xFFBE7440), Color(0xFF4E2410), Color(0xFF1C0A02), Color(0xFF572610), Color(0x80461C08), Color(0xE0FFE2C4),
        Inks(false, Color(0xFF1F0C03), Color(0xFF2A1206), Color(0xFF361807), Color(0xFF45210C), Color(0xFF0C3407), Color(0xFF4A2503), Color(0xFF6A0A04), Color(0xFF10294A)),
    ),
    OAK(
        Picture.PLATE_OAK, Color(0xFFB98A56), Color(0xFF6E4A28), Color(0xFF2B1809), Color(0xFFCDB383), Color(0xFFFFF4D8), Color(0xE60C0502), Color(0x59E0B27A),
        WoodInks,
    );

    companion object {
        fun of(place: Int): Metal = when (place) {
            1 -> GOLD
            2 -> SILVER
            3 -> BRONZE
            else -> OAK
        }
    }
}

/**
 * Chữ khắc chìm vào mặt biển. [done] chạy từ 0 tới 1 thì chữ được khắc dần từ trái sang phải, có tia lửa ở mũi đục;
 * để yên thì chữ có sẵn.
 */
@OptIn(ExperimentalTextApi::class)
@Composable
fun Carved(text: String, style: TextStyle, metal: Metal, modifier: Modifier = Modifier, done: () -> Float = { 1f }) {
    var laid by remember { mutableStateOf<TextLayoutResult?>(null) }
    val ink = remember(metal) { Brush.verticalGradient(0.15f to metal.cut, 0.95f to metal.cutLow) }
    BasicText(
        text,
        modifier.drawWithContent {
            val words = laid ?: return@drawWithContent
            val p = done()
            if (p <= 0f) return@drawWithContent
            val tip = words.getLineRight(0) * p.coerceAtMost(1f)
            val room = 4.dp.toPx()
            clipRect(-room, -room, if (p >= 1f) size.width + room else tip, size.height + room) {
                drawText(words, metal.lip, Offset(0f, 1.15.dp.toPx()))
                drawText(words, metal.shade, Offset(0f, -0.95.dp.toPx()))
                this@drawWithContent.drawContent()
            }
            if (p < 1f) sparks(Offset(tip, size.height * 0.56f), p)
        },
        // Phải ghi rõ độ đậm: bút vẽ chữ dùng chung với hai nét mép ở trên, không ghi thì giữ lại độ nhạt của nét vừa vẽ.
        style.copy(brush = ink, alpha = 1f), maxLines = 1, overflow = TextOverflow.Ellipsis, onTextLayout = { laid = it },
    )
}

/** Tia lửa ở mũi đục, đổi hướng theo [turn]. */
private fun DrawScope.sparks(at: Offset, turn: Float) {
    val r = 13.dp.toPx()
    drawCircle(Brush.radialGradient(0f to Color(0xFFFFFBE6), 0.22f to Color(0xD9FFDD7A), 1f to Color(0x00FF9A2E), center = at, radius = r), r, at)
    for (i in 0 until 5) {
        val a = turn * 47f + i * 1.32f
        val far = r * (0.75f + 0.55f * ((turn * 23f + i * 0.37f) % 1f))
        val way = Offset(cos(a), sin(a) - 0.35f)
        drawLine(Color(0xFFFFE08A), at + way * (far * 0.45f), at + way * far, 1.3.dp.toPx(), StrokeCap.Round)
    }
}

/** Mặt biển tên. [sweep] chạy từ 0 tới 1 thì có một vệt sáng lướt qua mặt kim loại. */
fun Modifier.nameplate(metal: Metal, press: () -> Float, sweep: () -> Float): Modifier = keyFace(metal.plate, press).drawWithContent {
    drawContent()
    val p = sweep()
    if (p <= 0f || p >= 1f || metal == Metal.OAK) return@drawWithContent
    val band = size.height * 1.1f
    val x = -band + (size.width + 2 * band) * p
    val edge = 3.dp.toPx()
    clipRect(edge, edge, size.width - edge, size.height - edge) {
        drawRect(
            Brush.linearGradient(
                0f to Color.Transparent, 0.42f to Color.White.copy(alpha = 0.30f), 0.5f to Color.White.copy(alpha = 0.72f), 0.58f to Color.White.copy(alpha = 0.30f), 1f to Color.Transparent,
                start = Offset(x - band / 2, 0f), end = Offset(x + band / 2, size.height * 0.45f),
            ),
            blendMode = BlendMode.Screen,
        )
    }
}

/** Viền sáng quanh biển của chính mình. */
fun Modifier.halo(): Modifier = drawWithContent {
    for (i in 3 downTo 1) {
        val out = i * 1.6.dp.toPx()
        drawRoundRect(
            Color(0xFFFFD86A).copy(alpha = if (i == 1) 0.95f else 0.34f / i), Offset(-out, -out), Size(size.width + 2 * out, size.height + 2 * out), CornerRadius(5.dp.toPx() + out),
            style = Stroke(1.8.dp.toPx()),
        )
    }
    drawContent()
}

/** Ảnh đại diện nằm trong khung [metal]: [photo] là ảnh tự tải lên, không có thì dùng hình vẽ 24 × 24 điểm. */
@Composable
fun Portrait(face: Face, size: Dp, modifier: Modifier = Modifier, metal: Metal = Metal.OAK, photo: String? = null) {
    val faces = picture(Picture.FACES)
    val own = remember(photo) { photo?.let(::photoOf) }
    Canvas(modifier.size(size)) {
        val rim = (this.size.minDimension * 0.05f).coerceAtLeast(2.6.dp.toPx())
        // Phóng số nguyên lần để điểm ảnh vuông đều, khung ôm sát ảnh.
        val room = this.size.minDimension - 2 * rim
        val side = if (own != null) room.toInt().toFloat() else (room / CELL).toInt().coerceAtLeast(1) * CELL.toFloat()
        val whole = Size(side + 2 * rim, side + 2 * rim)
        val at = Offset(((this.size.width - whole.width) / 2).roundToInt().toFloat(), ((this.size.height - whole.height) / 2).roundToInt().toFloat())
        val round = CornerRadius(rim * 0.9f)
        val line = 1.dp.toPx()
        drawRoundRect(Color.Black.copy(alpha = 0.42f), at + Offset(0f, rim * 0.5f), whole, round)
        drawRoundRect(Brush.linearGradient(0f to metal.light, 0.3f to metal.mid, 0.55f to metal.dark, 0.78f to metal.mid, 1f to metal.light, start = at, end = at + Offset(whole.width, whole.height)), at, whole, round)
        drawRoundRect(metal.dark, at + Offset(line / 2, line / 2), Size(whole.width - line, whole.height - line), round, style = Stroke(line))
        drawRect(Color(0xFF150B05), at + Offset(rim - line, rim - line), Size(side + 2 * line, side + 2 * line))
        val spot = IntOffset((at.x + rim).roundToInt(), (at.y + rim).roundToInt())
        val fit = IntSize(side.toInt(), side.toInt())
        if (own != null) drawImage(own, IntOffset.Zero, IntSize(own.width, own.height), spot, fit, filterQuality = FilterQuality.Medium)
        else drawImage(faces, IntOffset(face.ordinal * CELL, 0), IntSize(CELL, CELL), spot, fit, filterQuality = FilterQuality.None)
    }
}

private const val CELL = 24

/** Tấm bảng gỗ treo trên vách bằng hai sợi xích, trên đỉnh có miếng đồng ghi [sign]. */
@Composable
fun HangingBoard(sign: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(30.dp)) {
            listOf(0.17f, 0.83f).forEach { chain(size.width * it, 5.dp.toPx(), size.height + 3.dp.toPx()) }
        }
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().board().padding(start = 22.dp, end = 22.dp, top = 40.dp, bottom = 24.dp), Arrangement.spacedBy(9.dp), content = content)
            Box(Modifier.align(Alignment.TopCenter).offset(y = (-12).dp).keyFace(Picture.PLATE_BRONZE, { 0f }).padding(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 9.dp)) {
                CapFont(1.3f) { Carved(sign, Type.Head, Metal.BRONZE) }
            }
        }
    }
}

/** Sợi xích thẳng đứng, đầu trên móc vào một cái đinh. */
private fun DrawScope.chain(x: Float, top: Float, bottom: Float) {
    val tall = 11.dp.toPx()
    val step = 7.4.dp.toPx()
    val wide = 7.dp.toPx()
    val wire = 2.1.dp.toPx()
    fun links(shift: Offset, iron: Color, lit: Color?) {
        var y = top
        var i = 0
        while (y < bottom) {
            if (i % 2 == 0) {
                drawOval(iron, Offset(x - wide / 2, y) + shift, Size(wide, tall), style = Stroke(wire))
                if (lit != null) drawArc(lit, 150f, 120f, false, Offset(x - wide / 2, y) + shift, Size(wide, tall), style = Stroke(wire * 0.45f, cap = StrokeCap.Round))
            } else {
                drawLine(iron, Offset(x, y + wire * 0.4f) + shift, Offset(x, y + tall - wire * 0.4f) + shift, wire * 1.25f, StrokeCap.Round)
                if (lit != null) drawLine(lit, Offset(x - wire * 0.25f, y + wire) + shift, Offset(x - wire * 0.25f, y + tall * 0.6f) + shift, wire * 0.45f, StrokeCap.Round)
            }
            y += step
            i++
        }
    }
    links(Offset(1.6.dp.toPx(), 2.dp.toPx()), Color.Black.copy(alpha = 0.45f), null)
    links(Offset.Zero, Color(0xFF5B544C), Color(0xFFD6CCBE))
    nail(Offset(x, top + 1.dp.toPx()), 4.4.dp.toPx())
}

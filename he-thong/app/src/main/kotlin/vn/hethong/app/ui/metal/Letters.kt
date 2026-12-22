package vn.hethong.app.ui.metal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt

/** Hướng bóng đổ trên mặt máy, dùng chung cho chữ và chi tiết nhỏ. */
fun Light.away(): Offset {
    val n = sqrt(x * x + y * y).coerceAtLeast(0.001f)
    return Offset(-x / n, -y / n)
}

/** Chữ thép nổi: bóng đổ, viền hứng đèn, rồi mặt chữ bằng thép xước. */
@OptIn(ExperimentalTextApi::class)
fun DrawScope.emboss(
    shop: Workshop, light: Light, text: TextLayoutResult, at: Offset, root: Offset, screen: Float, alloy: Alloy = Alloy.LETTER,
    height: Dp = 1.4.dp, ambient: Float = 0.36f,
) {
    val a = light.away()
    val h = height.toPx()
    val size = Size(text.size.width.toFloat(), text.size.height.toFloat())
    drawText(text, Color.Black.copy(alpha = 0.38f), at + a * (h * 2.6f))
    drawText(text, Color.Black.copy(alpha = 0.55f), at + a * (h * 1.7f))
    drawText(text, Color.Black.copy(alpha = 0.95f), at + a * (h * 0.8f))
    drawText(text, Color(1f, 1f, 1f, 0.80f), at - a * (h * 0.55f))
    drawText(text, steelInk(shop, light, alloy, root + at, screen, size, ambient), at)
}

/** Chữ khắc chìm có tô màu: mép trên tối, mép dưới hứng sáng. */
@OptIn(ExperimentalTextApi::class)
fun DrawScope.engrave(light: Light, text: TextLayoutResult, at: Offset, color: Color, depth: Dp = 0.9.dp) {
    val a = light.away() * depth.toPx()
    drawText(text, Color.Black.copy(alpha = 0.85f * color.alpha), at - a)
    drawText(text, Color.White.copy(alpha = 0.13f * color.alpha), at + a)
    drawText(text, color, at)
}

@OptIn(ExperimentalTextApi::class)
@Composable
private fun Letters(text: String, style: TextStyle, modifier: Modifier, maxLines: Int, draw: DrawScope.(TextLayoutResult) -> Unit) {
    val measurer = rememberTextMeasurer()
    var result by remember { mutableStateOf<TextLayoutResult?>(null) }
    Layout(
        content = {},
        modifier = modifier.semantics { this.text = AnnotatedString(text) }.drawBehind { result?.let { draw(it) } },
    ) { _, limits ->
        val r = measurer.measure(AnnotatedString(text), style, TextOverflow.Ellipsis, maxLines = maxLines, constraints = Constraints(maxWidth = limits.maxWidth))
        result = r
        layout(r.size.width.coerceAtLeast(limits.minWidth), r.size.height.coerceAtLeast(limits.minHeight)) {}
    }
}

/** Chữ thép nổi trên mặt máy. */
@Composable
fun MetalText(text: String, style: TextStyle = Type.Title, modifier: Modifier = Modifier, alloy: Alloy = Alloy.LETTER, height: Dp = 1.1.dp, maxLines: Int = 1, ambient: Float = 0.36f) {
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
    Letters(text, style, modifier.track(place), maxLines) { r -> emboss(shop, light, r, Offset.Zero, place.root, place.screen, alloy, height, ambient) }
}

/** Chữ khắc chìm, dùng cho nhãn trên phím và tiêu đề tấm. */
@Composable
fun CutText(text: String, style: TextStyle = Type.Label, color: Color = Ink.Text, modifier: Modifier = Modifier, maxLines: Int = 1, depth: Dp = 0.9.dp) {
    val light = LocalLight.current
    Letters(text, style, modifier, maxLines) { r -> engrave(light, r, Offset.Zero, color, depth) }
}

/** Số có bề ngang cố định cho từng chữ số, để đồng hồ đếm không bị giật. */
@OptIn(ExperimentalTextApi::class)
@Composable
fun Digits(text: String, style: TextStyle = Type.Number, color: Color = Ink.Text, modifier: Modifier = Modifier, alloy: Alloy? = null, height: Dp = 1.2.dp) {
    val measurer = rememberTextMeasurer()
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
    var cells by remember { mutableStateOf<List<Pair<TextLayoutResult, Offset>>>(emptyList()) }
    Layout(
        content = {},
        modifier = modifier.track(place).semantics { this.text = AnnotatedString(text) }.drawBehind {
            cells.forEach { (r, at) ->
                if (alloy != null) emboss(shop, light, r, at, place.root, place.screen, alloy, height) else engrave(light, r, at, color)
            }
        },
    ) { _, _ ->
        fun glyph(c: Char) = measurer.measure(AnnotatedString(c.toString()), style, softWrap = false, maxLines = 1)
        val wide = ('0'..'9').maxOf { glyph(it).size.width }
        var x = 0f
        var high = 0
        cells = text.map { c ->
            val r = glyph(c)
            val cell = if (c.isDigit()) wide else r.size.width
            val at = Offset(x + (cell - r.size.width) / 2f, 0f)
            x += cell
            high = maxOf(high, r.size.height)
            r to at
        }
        layout(x.toInt() + 1, high) {}
    }
}

package vn.hethong.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import kotlin.math.ceil
import kotlin.math.max
import vn.hethong.app.ui.metal.Ink
import vn.hethong.app.ui.metal.Pocket
import vn.hethong.app.ui.metal.Txt
import vn.hethong.app.ui.metal.Type
import vn.hethong.app.ui.metal.dressed
import vn.hethong.core.MathMarkup
import vn.hethong.core.MathNode

/** Một mảnh đã đo: bề ngang, phần trên và phần dưới đường chân chữ. */
private class Piece(val w: Float, val up: Float, val down: Float, val paint: DrawScope.(Float, Float) -> Unit)

/** Dàn chữ và công thức thành từng dòng. Tự viết vì không có thư viện công thức nào đủ nhẹ cho việc này. */
@OptIn(ExperimentalTextApi::class)
private class Setter(private val measurer: TextMeasurer, private val style: TextStyle, private val ink: Color, private val density: Density) {
    private val em = with(density) { style.fontSize.toPx() }
    private val plain = style.copy(lineHeight = TextUnit.Unspecified)

    private fun text(s: String, k: Float): Piece {
        val t = measurer.measure(dressed(s), plain.copy(fontSize = plain.fontSize * k), softWrap = false, maxLines = 1)
        return Piece(t.size.width.toFloat(), 0.80f * em * k, 0.24f * em * k) { x, y -> drawText(t, ink, Offset(x, y - t.firstBaseline)) }
    }

    private fun small(k: Float) = max(k * 0.68f, 0.56f)

    fun node(n: MathNode, k: Float): Piece = when (n) {
        is MathNode.Text -> text(n.text, k)
        is MathNode.Row -> row(n.items, k)
        is MathNode.Fraction -> fraction(node(n.top, max(k * 0.9f, 0.66f)), node(n.bottom, max(k * 0.9f, 0.66f)), k)
        is MathNode.Sup, is MathNode.Sub -> row(listOf(n), k)
        is MathNode.Root -> root(node(n.inner, k), k)
        is MathNode.Limit -> limit(node(n.under, small(k)), k)
        is MathNode.Integral -> integral(node(n.low, small(k)), node(n.high, small(k)), k)
        is MathNode.Grid -> grid(n.rows.map { r -> r.map { node(it, k) } }, n.fence, k)
    }

    private fun row(items: List<MathNode>, k: Float): Piece {
        class Put(val x: Float, val dy: Float, val piece: Piece)
        val put = mutableListOf<Put>()
        var x = 0f
        var up = 0.80f * em * k
        var down = 0.24f * em * k
        var baseUp = up
        var baseDown = down
        var scriptAt: Float? = null
        items.forEach { item ->
            if (item is MathNode.Sup || item is MathNode.Sub) {
                val piece = node(if (item is MathNode.Sup) item.text else (item as MathNode.Sub).text, small(k))
                // Mũ và chỉ số của cùng một ký hiệu đứng chồng nhau.
                val at = scriptAt ?: (x + 0.03f * em * k)
                val dy = if (item is MathNode.Sup) -max(0.40f * em * k, baseUp - 0.40f * em * k) else max(0.18f * em * k, baseDown - 0.06f * em * k)
                put += Put(at, dy, piece)
                x = max(x, at + piece.w + 0.04f * em * k)
                up = max(up, piece.up - dy)
                down = max(down, piece.down + dy)
                scriptAt = at
            } else {
                val piece = node(item, k)
                put += Put(x, 0f, piece)
                x += piece.w
                up = max(up, piece.up)
                down = max(down, piece.down)
                baseUp = piece.up
                baseDown = piece.down
                scriptAt = null
            }
        }
        return Piece(x, up, down) { px, py -> put.forEach { p -> p.piece.paint(this, px + p.x, py + p.dy) } }
    }

    private fun fraction(top: Piece, bottom: Piece, k: Float): Piece {
        val axis = 0.29f * em * k
        val gap = 0.13f * em * k
        val line = max(1f, 0.058f * em * k)
        val pad = 0.12f * em * k
        val w = max(top.w, bottom.w) + pad * 2
        return Piece(w + pad, axis + gap + top.down + top.up, bottom.up + bottom.down + gap - axis) { x, y ->
            val l = x + pad * 0.5f
            drawLine(ink, Offset(l, y - axis), Offset(l + w, y - axis), line)
            top.paint(this, l + (w - top.w) / 2, y - axis - gap - top.down)
            bottom.paint(this, l + (w - bottom.w) / 2, y - axis + gap + bottom.up)
        }
    }

    private fun root(inner: Piece, k: Float): Piece {
        val hook = 0.52f * em * k
        val roof = 0.14f * em * k
        val line = max(1f, 0.062f * em * k)
        return Piece(hook + inner.w + 0.12f * em * k, inner.up + roof + line, inner.down + 0.05f * em * k) { x, y ->
            val top = y - inner.up - roof
            val low = y + inner.down * 0.75f
            val mid = y - inner.up * 0.42f
            val path = Path().apply {
                moveTo(x + hook * 0.06f, mid + hook * 0.12f)
                lineTo(x + hook * 0.26f, mid)
                lineTo(x + hook * 0.55f, low)
                lineTo(x + hook * 0.94f, top)
                lineTo(x + hook + inner.w + 0.08f * em * k, top)
            }
            drawPath(path, ink, style = Stroke(line, cap = StrokeCap.Round, join = StrokeJoin.Round))
            inner.paint(this, x + hook, y)
        }
    }

    private fun limit(under: Piece, k: Float): Piece {
        val word = text("lim", k)
        val w = max(word.w, under.w)
        val drop = 0.26f * em * k + under.up
        return Piece(w + 0.22f * em * k, word.up, drop + under.down) { x, y ->
            word.paint(this, x + (w - word.w) / 2, y)
            under.paint(this, x + (w - under.w) / 2, y + drop)
        }
    }

    private fun integral(low: Piece, high: Piece, k: Float): Piece {
        val axis = 0.29f * em * k
        val half = 1.06f * em * k
        val body = 0.62f * em * k
        val w = body + max(low.w, high.w * 1f) + 0.16f * em * k
        val lowY = half - axis + low.down * 0.1f
        val highY = -(axis + half) + high.up * 0.72f
        return Piece(w, max(axis + half, -highY + high.up), max(half - axis, lowY + low.down)) { x, y ->
            val t = y - axis - half
            val b = y - axis + half
            val path = Path().apply {
                moveTo(x + body * 0.98f, t + half * 0.16f)
                cubicTo(x + body * 0.90f, t - half * 0.07f, x + body * 0.62f, t - half * 0.02f, x + body * 0.57f, t + half * 0.42f)
                lineTo(x + body * 0.43f, b - half * 0.42f)
                cubicTo(x + body * 0.38f, b + half * 0.02f, x + body * 0.10f, b + half * 0.07f, x + body * 0.02f, b - half * 0.16f)
            }
            drawPath(path, ink, style = Stroke(max(1f, 0.085f * em * k), cap = StrokeCap.Round, join = StrokeJoin.Round))
            high.paint(this, x + body * 1.02f, y + highY)
            low.paint(this, x + body * 0.72f, y + lowY)
        }
    }

    private fun grid(rows: List<List<Piece>>, fence: Char, k: Float): Piece {
        val left = fence == '{'
        val cols = rows.maxOf { it.size }
        val widths = List(cols) { c -> rows.maxOf { it.getOrNull(c)?.w ?: 0f } }
        val colGap = 0.85f * em * k
        val rowGap = 0.30f * em * k
        val ups = rows.map { r -> r.maxOf { it.up } }
        val downs = rows.map { r -> r.maxOf { it.down } }
        val tall = ups.sum() + downs.sum() + rowGap * (rows.size - 1)
        val inner = widths.sum() + colGap * (cols - 1)
        val side = 0.40f * em * k
        val axis = 0.29f * em * k
        val pad = 0.14f * em * k
        return Piece(inner + side + (if (left) 0.05f * em * k else side) + 0.1f * em * k, tall / 2 + axis + pad, tall / 2 - axis + pad) { x, y ->
            val top = y - axis - tall / 2 - pad
            val low = y - axis + tall / 2 + pad
            val line = Stroke(max(1f, 0.062f * em * k), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val l = x + 0.10f * em * k
            val r = x + side * 2 + inner - 0.06f * em * k
            val tick = 0.16f * em * k
            when (fence) {
                '[' -> {
                    drawPath(Path().apply { moveTo(l + tick, top); lineTo(l, top); lineTo(l, low); lineTo(l + tick, low) }, ink, style = line)
                    drawPath(Path().apply { moveTo(r - tick, top); lineTo(r, top); lineTo(r, low); lineTo(r - tick, low) }, ink, style = line)
                }
                '|' -> {
                    drawLine(ink, Offset(l, top), Offset(l, low), line.width)
                    drawLine(ink, Offset(r, top), Offset(r, low), line.width)
                }
                else -> {
                    val mid = (top + low) / 2
                    val a = 0.13f * em * k
                    drawPath(
                        Path().apply {
                            moveTo(l + a * 1.9f, top)
                            cubicTo(l + a * 0.4f, top, l + a * 1.6f, mid - a, l, mid)
                            cubicTo(l + a * 1.6f, mid + a, l + a * 0.4f, low, l + a * 1.9f, low)
                        },
                        ink, style = line,
                    )
                }
            }
            var yy = top + pad
            rows.forEachIndexed { i, cells ->
                yy += ups[i]
                var xx = x + side
                cells.forEachIndexed { c, cell ->
                    cell.paint(this, if (left) xx else xx + (widths[c] - cell.w) / 2, yy)
                    xx += widths[c] + colGap
                }
                yy += downs[i] + rowGap
            }
        }
    }

    /** Xếp cả đề thành các dòng vừa bề ngang [maxWidth]. Công thức quá dài thì thu nhỏ lại cho vừa. */
    fun flow(prompt: String, maxWidth: Float): Sheet {
        val space = measurer.measure(AnnotatedString("n n"), plain).size.width - measurer.measure(AnnotatedString("nn"), plain).size.width
        val groups = mutableListOf<MutableList<Piece>?>()
        var open = false
        fun add(piece: Piece) {
            if (!open || groups.lastOrNull() == null) groups += mutableListOf<Piece>()
            groups.last()!!.add(piece)
            open = true
        }
        MathMarkup.split(prompt).forEach { (math, part) ->
            if (math) {
                val tree = MathMarkup.parse(part)
                val full = node(tree, 1f)
                add(if (full.w <= maxWidth) full else node(tree, (maxWidth / full.w * 0.98f).coerceAtLeast(0.6f)))
            } else {
                var word = StringBuilder()
                fun flush() {
                    if (word.isNotEmpty()) add(text(word.toString(), 1f))
                    word = StringBuilder()
                }
                part.forEach { c ->
                    when (c) {
                        ' ' -> { flush(); open = false }
                        '\n' -> { flush(); open = false; groups += null }
                        else -> word.append(c)
                    }
                }
                flush()
            }
        }
        class Line { val put = mutableListOf<Pair<Float, Piece>>(); var x = 0f }
        val lines = mutableListOf(Line())
        groups.forEach { group ->
            if (group == null) {
                lines += Line()
                return@forEach
            }
            val w = group.sumOf { it.w.toDouble() }.toFloat()
            var line = lines.last()
            if (line.put.isNotEmpty() && line.x + space + w > maxWidth) line = Line().also { lines += it }
            if (line.put.isNotEmpty()) line.x += space
            group.forEach { line.put += line.x to it; line.x += it.w }
        }
        val minUp = 0.98f * em
        val minDown = 0.30f * em
        val gap = 0.24f * em
        var y = 0f
        val placed = mutableListOf<Triple<Float, Float, Piece>>()
        lines.forEachIndexed { i, line ->
            val up = max(minUp, line.put.maxOfOrNull { it.second.up } ?: 0f)
            val down = max(minDown, line.put.maxOfOrNull { it.second.down } ?: 0f)
            if (i > 0) y += gap
            y += up
            line.put.forEach { (x, p) -> placed += Triple(x, y, p) }
            y += down
        }
        return Sheet(lines.maxOf { it.x }, y, placed)
    }

    class Sheet(val w: Float, val h: Float, private val placed: List<Triple<Float, Float, Piece>>) {
        fun paint(scope: DrawScope) = placed.forEach { (x, y, p) -> p.paint(scope, x, y) }
    }
}

/** Đề bài: chữ thường lẫn công thức. */
@OptIn(ExperimentalTextApi::class)
@Composable
fun Prompt(text: String, modifier: Modifier = Modifier, style: TextStyle = Type.Lead, color: Color = Ink.Bright) {
    if (MathMarkup.OPEN !in text) {
        Txt(text, style, color, modifier)
        return
    }
    val measurer = rememberTextMeasurer(cacheSize = 96)
    val density = LocalDensity.current
    val setter = remember(measurer, style, color, density) { Setter(measurer, style, color, density) }
    val hold = remember(setter, text) { arrayOfNulls<Setter.Sheet>(1) }
    Spacer(
        modifier.fillMaxWidth().semantics { contentDescription = MathMarkup.plain(text) }
            .layout { m, c ->
                val sheet = setter.flow(text, c.maxWidth.toFloat())
                hold[0] = sheet
                val p = m.measure(Constraints.fixed(c.maxWidth, ceil(sheet.h).toInt()))
                layout(p.width, p.height) { p.place(0, 0) }
            }
            .drawBehind { hold[0]?.paint(this) },
    )
}

private val KEYWORDS = Regex(
    "//[^\\n]*|#[^\\n]*|\"[^\"\\n]*\"|'[^'\\n]*'|\\b(int|long|double|float|char|bool|void|string|vector|using|namespace|std|include|for|while|do|if|else|return|break|continue|" +
        "def|in|range|print|elif|and|or|not|len|cout|cin|endl|printf|scanf|True|False|true|false)\\b|\\b\\d+(\\.\\d+)?\\b",
)

/** Đoạn mã khắc chìm, kéo ngang được khi dòng dài. */
@Composable
fun CodeBlock(code: String, modifier: Modifier = Modifier) {
    val text = remember(code) {
        AnnotatedString.Builder(code).apply {
            KEYWORDS.findAll(code).forEach { m ->
                val c = m.value[0]
                val ink = when {
                    m.value.startsWith("//") || (c == '#' && !m.value.startsWith("#include")) -> Ink.Faint
                    c == '"' || c == '\'' -> Ink.Ok
                    c.isDigit() -> Ink.Blue
                    else -> Ink.Brass
                }
                addStyle(SpanStyle(color = ink), m.range.first, m.range.last + 1)
            }
        }.toAnnotatedString()
    }
    Pocket(modifier.fillMaxWidth()) {
        Txt(text, Type.Code, Ink.Text, Modifier.horizontalScroll(rememberScrollState()), softWrap = false)
    }
}

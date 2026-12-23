package vn.hethong.app.ui.craft

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import vn.hethong.app.platform.picture

/** Ảnh chất liệu của app: gỗ, giấy da, da thuộc, phím gỗ, con dấu, vật phẩm, biển tên, khung bảng, chân dung. */
enum class Picture {
    WOOD, PAPER, PAPER_EDGE, LEATHER, LEATHER_EDGE, KEY_OAK, KEY_GOLD, KEY_RED, KEY_GREEN, KEY_DARK, SEALS, THINGS,
    PLATE_GOLD, PLATE_SILVER, PLATE_BRONZE, PLATE_OAK, BOARD_EDGE, FACES,
}

/** Ảnh vẽ theo tỉ lệ 3 điểm ảnh ứng với 1 dp. */
private const val PER_DP = 3f

// ---------------------------------------------------------------------------
// Vân lặp
// ---------------------------------------------------------------------------

/** Vân lặp cả hai chiều. Lật gương ở mỗi lần lặp nên hai mép luôn khớp, không thấy đường ghép. */
@Composable
private fun grain(which: Picture): Brush {
    val image = picture(which)
    return remember(image) { ShaderBrush(ImageShader(image, TileMode.Mirror, TileMode.Mirror)) }
}

private fun DrawScope.lay(grain: Brush, at: Offset, size: Size, radius: Float = 0f) {
    val k = density / PER_DP
    withTransform({ translate(at.x, at.y); scale(k, k, Offset.Zero) }) { drawRoundRect(grain, Offset.Zero, Size(size.width / k, size.height / k), CornerRadius(radius / k)) }
}

// ---------------------------------------------------------------------------
// Khung 9 mảnh
// ---------------------------------------------------------------------------

/** Khung cắt 9 mảnh: 4 góc giữ nguyên cỡ, cạnh lặp lại cho khít. [out] là phần bóng nằm ngoài mép, [corner] là cạnh ô góc. */
private enum class Frame(val out: Int, val corner: Int, val hollow: Boolean) { PAPER(24, 84, true), LEATHER(15, 96, true), KEY(12, 54, false), BOARD(24, 132, true) }

internal class Piece(val from: IntOffset, val cut: IntSize, val to: IntOffset, val size: IntSize)

private fun Density.pieces(image: ImageBitmap, frame: Frame, size: Size): List<Piece> {
    val k = density / PER_DP
    val out = frame.out * k
    val wide = size.width + 2 * out
    val high = size.height + 2 * out
    // Khung nhỏ hơn hai góc cộng lại thì thu góc cho vừa.
    val corner = minOf(frame.corner * k, wide / 2, high / 2)

    /** Các đoạn theo một chiều: đầu, giữa lặp n lần, cuối. */
    fun cuts(total: Float, whole: Int, repeat: Boolean): List<IntArray> {
        val middle = whole - 2 * frame.corner
        val room = total - 2 * corner
        val n = if (room < 1f) 0 else if (repeat) maxOf(1, (room / (middle * k)).roundToInt()) else 1
        val edges = listOf(0f) + List(n + 1) { corner + if (n == 0) 0f else room * it / n } + total
        return edges.zipWithNext().mapIndexed { i, (a, b) ->
            val first = i == 0
            val last = i == edges.size - 2
            val x = (a - out).roundToInt()
            intArrayOf(if (first) 0 else if (last) whole - frame.corner else frame.corner, if (first || last) frame.corner else middle, x, (b - out).roundToInt() - x)
        }
    }

    val columns = cuts(wide, image.width, true)
    val rows = cuts(high, image.height, frame.hollow)
    return buildList {
        rows.forEachIndexed { j, r ->
            columns.forEachIndexed { i, c ->
                val inside = i > 0 && i < columns.lastIndex && j > 0 && j < rows.lastIndex
                if (!(inside && frame.hollow) && c[3] > 0 && r[3] > 0) add(Piece(IntOffset(c[0], r[0]), IntSize(c[1], r[1]), IntOffset(c[2], r[2]), IntSize(c[3], r[3])))
            }
        }
    }
}

/** Các mảnh của một mặt phím cỡ [size], cho chỗ tự vẽ. */
internal fun Density.keyPieces(image: ImageBitmap, size: Size): List<Piece> = pieces(image, Frame.KEY, size)

internal fun DrawScope.frame(image: ImageBitmap, pieces: List<Piece>, alpha: Float = 1f) =
    pieces.forEach { drawImage(image, it.from, it.cut, it.to, it.size, alpha, filterQuality = FilterQuality.Low) }

// ---------------------------------------------------------------------------
// Các mặt
// ---------------------------------------------------------------------------

/** Vách ván gỗ sau mọi màn, tối dần ở hai đầu. */
fun Modifier.planks(): Modifier = composed {
    val wood = grain(Picture.WOOD)
    drawBehind {
        lay(wood, Offset.Zero, size)
        drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.5f), 0.16f to Color.Transparent, 0.8f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f)))
    }
}

/** Thanh gỗ đóng ngang: đáy màn, hàng phím. Có gờ sáng và đinh ở mép trên. */
fun Modifier.beam(nails: Boolean = true): Modifier = composed {
    val wood = grain(Picture.WOOD)
    drawBehind {
        val lip = 3.dp.toPx()
        for (i in 1..5) drawRect(Color.Black.copy(alpha = 0.12f), Offset(0f, -i * 2.dp.toPx()), Size(size.width, size.height))
        lay(wood, Offset.Zero, size)
        drawRect(Color(0xFF8A5A30).copy(alpha = 0.34f))
        drawRect(Brush.verticalGradient(0f to Color(0xFFD9A468).copy(alpha = 0.55f), 1f to Color.Transparent, endY = lip * 2.4f), size = Size(size.width, lip * 2.4f))
        drawRect(Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.5f)))
        drawLine(Color(0xFFF1C88F).copy(alpha = 0.7f), Offset(0f, 0.6.dp.toPx()), Offset(size.width, 0.6.dp.toPx()), 1.2.dp.toPx())
        if (nails) listOf(12.dp.toPx(), size.width - 12.dp.toPx()).forEach { nail(Offset(it, 13.dp.toPx()), 3.2.dp.toPx()) }
    }
}

/** Đầu đinh sắt. */
fun DrawScope.nail(at: Offset, radius: Float) {
    drawCircle(Color.Black.copy(alpha = 0.55f), radius * 1.25f, at + Offset(0f, radius * 0.35f))
    drawCircle(Brush.radialGradient(0f to Color(0xFFB9B2A8), 0.55f to Color(0xFF6A635B), 1f to Color(0xFF332E29), center = at - Offset(radius * 0.35f, radius * 0.4f), radius = radius * 1.5f), radius, at)
}

/** Tờ giấy da mép rách. */
fun Modifier.parchment(): Modifier = composed {
    val paper = grain(Picture.PAPER)
    val edge = picture(Picture.PAPER_EDGE)
    drawWithCache {
        val rim = pieces(edge, Frame.PAPER, size)
        val inset = 4.7.dp.toPx()
        onDrawBehind {
            lay(paper, Offset(inset, inset), Size((size.width - 2 * inset).coerceAtLeast(0f), (size.height - 2 * inset).coerceAtLeast(0f)), 2.dp.toPx())
            frame(edge, rim)
        }
    }
}

/** Tấm da có đường khâu. */
fun Modifier.leather(): Modifier = composed {
    val hide = grain(Picture.LEATHER)
    val edge = picture(Picture.LEATHER_EDGE)
    drawWithCache {
        val rim = pieces(edge, Frame.LEATHER, size)
        onDrawBehind {
            lay(hide, Offset.Zero, size, 14.dp.toPx())
            frame(edge, rim)
        }
    }
}

/** Tấm bảng: lòng gỗ sơn đỏ, khung gỗ sáng ốp góc sắt. */
fun Modifier.board(): Modifier = composed {
    val wood = grain(Picture.WOOD)
    val edge = picture(Picture.BOARD_EDGE)
    drawWithCache {
        val rim = pieces(edge, Frame.BOARD, size)
        val inset = 13.dp.toPx()
        val room = Size((size.width - 2 * inset).coerceAtLeast(0f), (size.height - 2 * inset).coerceAtLeast(0f))
        onDrawBehind {
            lay(wood, Offset(inset, inset), room)
            drawRect(Color(0xFF8C1D12).copy(alpha = 0.42f), Offset(inset, inset), room)
            frame(edge, rim)
        }
    }
}

/** Mặt phím gỗ, biển tên. [press] = độ lún 0..1. */
fun Modifier.keyFace(which: Picture, press: () -> Float, alpha: Float = 1f): Modifier = composed {
    val image = picture(which)
    drawWithCache {
        val face = pieces(image, Frame.KEY, size)
        val round = CornerRadius(7.dp.toPx())
        onDrawBehind {
            frame(image, face, alpha)
            val p = press()
            if (p > 0f) drawRoundRect(Color.Black.copy(alpha = 0.26f * p), size = size, cornerRadius = round)
        }
    }
}

/** Chỗ lõm: tối hơn mặt chung quanh, mép trên có bóng. */
fun Modifier.slot(radius: Dp = 9.dp): Modifier = composed {
    val dark = LocalInk.current.dark
    drawBehind { hollow(dark, Offset.Zero, size, radius.toPx()) }
}

fun DrawScope.hollow(dark: Boolean, at: Offset, size: Size, radius: Float) {
    val round = CornerRadius(radius)
    val line = 1.dp.toPx()
    drawRoundRect(if (dark) Color.Black.copy(alpha = 0.38f) else Color(0xFF6B4520).copy(alpha = 0.13f), at, size, round)
    drawRoundRect(
        Brush.verticalGradient(0f to Color(0xFF2B1505).copy(alpha = if (dark) 0.6f else 0.3f), 1f to Color.Transparent, startY = at.y, endY = at.y + minOf(size.height * 0.4f, 9.dp.toPx())),
        at, size, round,
    )
    drawRoundRect(if (dark) Color(0xFFE2BC86).copy(alpha = 0.28f) else Color(0xFF4A2C12).copy(alpha = 0.5f), at + Offset(line / 2, line / 2), Size(size.width - line, size.height - line), round, style = Stroke(line))
}

/** Mẩu giấy phẳng viền mực: ô nhập chữ, lựa chọn chưa chọn. */
fun Modifier.slip(radius: Dp = 8.dp, alpha: Float = 1f): Modifier = drawBehind {
    val line = 1.2.dp.toPx()
    val round = CornerRadius(radius.toPx())
    drawRoundRect(Color(0xFFF6EACB).copy(alpha = 0.94f * alpha), size = size, cornerRadius = round)
    drawRoundRect(Brush.verticalGradient(0f to Color(0xFF7A5426).copy(alpha = 0.26f * alpha), 1f to Color.Transparent, endY = 7.dp.toPx()), size = size, cornerRadius = round)
    drawRoundRect(Color(0xFF5A3A1C).copy(alpha = 0.75f * alpha), Offset(line / 2, line / 2), Size(size.width - line, size.height - line), round, style = Stroke(line))
}

// ---------------------------------------------------------------------------
// Con dấu và vật phẩm
// ---------------------------------------------------------------------------

private const val SEAL_CELL = 384
private const val SEAL_RADIUS = 160

/** Vẽ một con dấu sáp hoặc đồng xu, bán kính [radius] kể từ [center]. */
fun DrawScope.seal(seals: ImageBitmap, dye: Dye, center: Offset, radius: Float, alpha: Float = 1f) {
    val side = radius * SEAL_CELL / SEAL_RADIUS
    drawImage(
        seals, IntOffset(dye.ordinal % 5 * SEAL_CELL, dye.ordinal / 5 * SEAL_CELL), IntSize(SEAL_CELL, SEAL_CELL),
        IntOffset((center.x - side / 2).roundToInt(), (center.y - side / 2).roundToInt()), IntSize(side.roundToInt(), side.roundToInt()), alpha.coerceIn(0f, 1f),
        filterQuality = FilterQuality.Medium,
    )
}

/** Hình vật phẩm 16 × 16 điểm, theo đúng thứ tự trong ảnh. */
enum class Thing { DEFER, PARDON, CHALLENGE, HINT, WAIT, BALL, BOOK, PADLOCK, QUILL, BROOM, CHEST, CLOTH, HIDE, CHAIN, PLATE, GILDED, DRAGON }

@Composable
fun ThingView(thing: Thing, size: Dp, modifier: Modifier = Modifier, alpha: Float = 1f) {
    val image = picture(Picture.THINGS)
    Canvas(modifier.size(size)) {
        // Phóng theo số nguyên lần để điểm ảnh vuông đều.
        val k = (this.size.minDimension / 16f).toInt().coerceAtLeast(1)
        val side = k * 16
        val at = ((this.size.minDimension - side) / 2).roundToInt()
        drawImage(image, IntOffset(thing.ordinal * 16, 0), IntSize(16, 16), IntOffset(at, at), IntSize(side, side), alpha, filterQuality = FilterQuality.None)
    }
}

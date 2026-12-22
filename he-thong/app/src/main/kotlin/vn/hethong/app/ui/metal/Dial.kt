package vn.hethong.app.ui.metal

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import vn.hethong.core.Rank
import vn.hethong.core.grouped
import vn.hethong.core.xpForLevel

/** Đĩa cấp độ: vành khía nhám, rãnh XP có dải kim loại của cấp bậc, đĩa tiện mang số cấp. */
@OptIn(ExperimentalTextApi::class)
@Composable
fun LevelDial(level: Int, rank: Rank, xp: Int, modifier: Modifier = Modifier, size: Dp = 184.dp) {
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
    val measurer = rememberTextMeasurer()
    val from = xpForLevel(level)
    val to = xpForLevel(level + 1)
    val part by animateFloatAsState(((xp - from).toFloat() / (to - from)).coerceIn(0f, 1f), spring(dampingRatio = 0.8f, stiffness = 60f))
    // Chữ trên mặt đĩa vẽ theo cỡ đĩa, không theo cỡ chữ của máy, để không tràn ra vành.
    Canvas(
        modifier.size(size).track(place).semantics { contentDescription = "Cấp $level, cấp bậc ${rank.letter}, $xp trên $to XP" },
    ) {
        val r = this.size.minDimension / 2
        val root = place.root
        val w = place.screen
        roundShadow(light, center, r, 7.dp.toPx())
        disc(shop, light, Alloy.KEY, root, w, center, r, r - 9.dp.toPx(), bevel = 1.5.dp.toPx(), teeth = 96)
        // Vành phẳng khắc vạch.
        val ringOut = r - 9.dp.toPx()
        val grooveOut = r - 21.dp.toPx()
        val grooveIn = r - 30.dp.toPx()
        disc(shop, light, Alloy.GUN, root, w, center, ringOut, grooveOut, bevel = 1.2.dp.toPx(), gloss = 0.8f)
        for (i in 0 until 60) {
            val a = (2 * PI * i / 60).toFloat() - PI.toFloat() / 2
            val long = i % 5 == 0
            val d = Offset(cos(a), sin(a))
            val o = center + d * (ringOut - 3.dp.toPx())
            val e = center + d * (ringOut - (if (long) 9.dp else 6.dp).toPx())
            drawLine(Color.White.copy(alpha = if (long) 0.62f else 0.24f), o, e, (if (long) 1.4.dp else 1.dp).toPx(), StrokeCap.Round)
        }
        // Rãnh XP.
        drawCircle(Color(0xFF060708), (grooveOut + grooveIn) / 2, center, style = Stroke(grooveOut - grooveIn))
        drawCircle(Color.White.copy(alpha = 0.10f), grooveOut - 0.5f, center, style = Stroke(1.dp.toPx()))
        val sweep = 360f * part
        if (sweep > 0.4f) {
            val box = Rect(center, r)
            val wedge = Path().apply {
                moveTo(center.x, center.y)
                arcTo(box, -90f, sweep.coerceAtMost(359.9f), false)
                close()
            }
            clipPath(wedge) {
                disc(shop, light, rank.alloy, root, w, center, grooveOut - 1.dp.toPx(), grooveIn + 1.dp.toPx(), bevel = 1.8.dp.toPx(), gloss = 1f, ambient = 0.42f)
            }
            // Đầu dải.
            val a = ((sweep - 90f) * PI / 180).toFloat()
            val d = Offset(cos(a), sin(a))
            drawLine(Color.White.copy(alpha = 0.9f), center + d * (grooveIn + 1.dp.toPx()), center + d * (grooveOut - 1.dp.toPx()), 1.6.dp.toPx())
        }
        // Đĩa giữa.
        val hub = grooveIn - 2.dp.toPx()
        disc(shop, light, Alloy.KEY, root, w, center, hub, bevel = 2.6.dp.toPx(), gloss = 0.95f)
        disc(shop, light, Alloy.GUN, root, w, center, hub * 0.78f, bevel = 1.4.dp.toPx(), lift = -1f, gloss = 0.7f)
        val px = this.size.minDimension / 184f
        fun fixed(value: Float) = (value * px / density / fontScale).sp
        val cap = measurer.measure(AnnotatedString("CẤP"), Type.Label.copy(fontSize = fixed(15f), lineHeight = fixed(18f)))
        val num = measurer.measure(AnnotatedString(level.toString()), Type.Giant.copy(fontSize = fixed(62f), lineHeight = fixed(62f)))
        val sum = measurer.measure(AnnotatedString("${xp.grouped()} / ${to.grouped()}"), Type.Number.copy(fontSize = fixed(15.5f), lineHeight = fixed(18f)))
        // Canh theo chân chữ, vì khung chữ của phông có khoảng thừa cho dấu tiếng Việt.
        fun foot(t: TextLayoutResult, y: Float) = Offset(center.x - t.size.width / 2f, center.y + y * px - t.firstBaseline)
        engrave(light, cap, foot(cap, -28f), Ink.Soft)
        emboss(shop, light, num, foot(num, 20f), root, w, Alloy.LETTER, 1.5.dp, 0.46f)
        engrave(light, sum, foot(sum, 39f), Ink.Text)
    }
}

/** Bóng mềm dưới chi tiết tròn. */
fun DrawScope.roundShadow(light: Light, center: Offset, radius: Float, height: Float) {
    val a = light.away()
    for (i in 6 downTo 1) drawCircle(Color.Black.copy(alpha = 0.16f), radius + height * 0.28f * (i - 2), center + a * (height * 0.22f * i))
}

/** Trạng thái của một lỗ trong bàn 21 ngày. */
enum class Hole(val label: String) {
    FUTURE("chưa tới"),
    TODAY("hôm nay"),
    PERFECT("hoàn hảo"),
    CLEAN("không lỗi"),
    FAULTY("có lỗi"),
    OPEN("chưa tổng kết"),
    /** Chơi ở dự án chat trước khi chuyển sang app: không có chi tiết. */
    PASSED("đã qua"),
}

/** Bàn 21 lỗ khoan, 3 hàng × 7. Ngày xong thì đóng một đinh tán. */
@OptIn(ExperimentalTextApi::class)
@Composable
fun CycleBoard(holes: List<Hole>, modifier: Modifier = Modifier, onPick: ((Int) -> Unit)? = null) {
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val measurer = rememberTextMeasurer()
    val tap = LocalTap.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        holes.chunked(7).forEachIndexed { row, week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEachIndexed { col, hole ->
                    val day = row * 7 + col + 1
                    val place = rememberPlace()
                    val cell = Modifier.weight(1f).height(48.dp).track(place).semantics { contentDescription = "Ngày $day: ${hole.label}" }
                    Canvas(
                        if (onPick != null) cell.clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { tap(); onPick(day) } else cell,
                    ) {
                        val r = 14.dp.toPx()
                        val c = Offset(center.x, r + 1.dp.toPx())
                        val box = Offset(c.x - r, c.y - r)
                        steel(shop, light, Cut.Pocket.copy(radius = 14.dp, bevel = 1.6.dp, depth = 3.dp), place.root, place.screen, box, Size(r * 2, r * 2))
                        val alloy = when (hole) {
                            Hole.PERFECT -> Alloy.GOLD
                            Hole.CLEAN -> Alloy.SILVER
                            Hole.FAULTY -> Alloy.RUST
                            Hole.PASSED -> Alloy.IRON
                            else -> null
                        }
                        if (alloy != null) disc(shop, light, alloy, place.root, place.screen, c, r - 2.2.dp.toPx(), bevel = 1.8.dp.toPx(), gloss = 0.75f)
                        val g = r * 1.05f
                        val at = Offset(c.x - g / 2, c.y - g / 2)
                        when (hole) {
                            Hole.PERFECT -> glyph(Icon.STAR, Color(0xFF2A1C04), at, g, sunk = false)
                            Hole.CLEAN -> glyph(Icon.CHECK, Color(0xFF17191C), at, g, sunk = false)
                            Hole.FAULTY -> glyph(Icon.CROSS, Color.White, at, g)
                            Hole.OPEN -> glyph(Icon.WARN, Ink.Brass, at, g)
                            Hole.TODAY -> {
                                drawCircle(Ink.Brass, r + 1.5.dp.toPx(), c, style = Stroke(1.6.dp.toPx()))
                                disc(shop, light, Alloy.BRASS, place.root, place.screen, c, 4.5.dp.toPx(), bevel = 1.dp.toPx(), ambient = 0.5f)
                            }
                            Hole.FUTURE, Hole.PASSED -> Unit
                        }
                        val label = measurer.measure(AnnotatedString("$day"), Type.Tiny.copy(fontSize = 13.sp / fontScale.coerceAtLeast(1f)))
                        val color = if (hole == Hole.TODAY) Ink.Brass else if (hole == Hole.FUTURE) Ink.Faint else Ink.Text
                        drawText(label, color, Offset(c.x - label.size.width / 2f, c.y + r + 1.dp.toPx()))
                    }
                }
            }
        }
    }
}

/** Thước kẹp calo: thanh trượt trong rãnh, vạch đồng thau là mức đủ 80%. */
@OptIn(ExperimentalTextApi::class)
@Composable
fun KcalGauge(eaten: Int, enough: Int, target: Int, modifier: Modifier = Modifier) {
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
    val measurer = rememberTextMeasurer()
    val top = 1.2f
    val part by animateFloatAsState((eaten.toFloat() / target.coerceAtLeast(1) / top).coerceIn(0f, 1f), spring(dampingRatio = 0.8f, stiffness = 90f))
    Canvas(
        modifier.fillMaxWidth().height(46.dp).track(place)
            .semantics { contentDescription = "Đã ăn $eaten trên $target kcal, đủ khi từ $enough" },
    ) {
        val rail = 17.dp.toPx()
        steel(shop, light, Cut.Pocket.copy(radius = 8.dp, depth = 3.dp), place.root, place.screen, Offset.Zero, Size(size.width, rail))
        val inset = 3.dp.toPx()
        val inner = size.width - inset * 2
        val w = inner * part
        val alloy = if (eaten >= enough) Alloy.PATINA else Alloy.SILVER
        if (w > 3.dp.toPx()) {
            steel(shop, light, Cut(alloy, 1f, 5.dp, 1.6.dp, 2.dp, gloss = 0.7f, shadow = 0f, ambient = 0.30f), place.root, place.screen, Offset(inset, inset), Size(w, rail - inset * 2))
        }
        fun at(share: Float) = inset + inner * share / top
        for (i in 0..12) {
            val x = at(i / 10f)
            val key = i == 8 || i == 10
            val y = rail + 3.dp.toPx()
            val h = (if (key) 8.dp else if (i % 2 == 0) 5.dp else 3.5.dp).toPx()
            drawLine(if (i == 8) Ink.Brass else Color.White.copy(alpha = if (key) 0.8f else 0.32f), Offset(x, y), Offset(x, y + h), (if (key) 1.8.dp else 1.1.dp).toPx(), StrokeCap.Round)
        }
        fun label(text: String, share: Float, color: Color, end: Boolean) {
            val t = measurer.measure(AnnotatedString(text), Type.Tiny.copy(fontSize = 13.sp / fontScale.coerceAtLeast(1f), lineHeight = 15.sp / fontScale.coerceAtLeast(1f)))
            val x = at(share)
            drawText(t, color, Offset(if (end) x - t.size.width - 5.dp.toPx() else x + 5.dp.toPx(), rail + 8.dp.toPx()))
        }
        label("đủ từ ${enough.grouped()}", 0.8f, Ink.Brass, end = true)
        label(target.grouped(), 1f, Ink.Soft, end = false)
    }
}

/** Thanh tiến độ mảnh dùng cho đếm giờ. */
@Composable
fun ProgressRail(part: Float, modifier: Modifier = Modifier, alloy: Alloy = Alloy.BRASS, height: Dp = 13.dp) {
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
    Canvas(modifier.fillMaxWidth().height(height).track(place)) {
        steel(shop, light, Cut.Pocket.copy(radius = height / 2, depth = 2.5.dp), place.root, place.screen)
        val inset = 2.6.dp.toPx()
        val w = (size.width - inset * 2) * part.coerceIn(0f, 1f)
        if (w > 2.dp.toPx()) {
            steel(shop, light, Cut(alloy, 1f, height / 2, 1.4.dp, 2.dp, gloss = 0.7f, shadow = 0f, ambient = 0.32f), place.root, place.screen, Offset(inset, inset), Size(w, size.height - inset * 2))
        }
    }
}

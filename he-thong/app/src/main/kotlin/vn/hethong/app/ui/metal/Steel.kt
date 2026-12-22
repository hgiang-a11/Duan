package vn.hethong.app.ui.metal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.random.Random
import vn.hethong.app.platform.bitmapOf
import vn.hethong.app.platform.pixelProgram

/** Một chương trình tô điểm ảnh đã nạp vào máy. */
interface PixelProgram {
    fun set(name: String, vararg values: Float)
    fun brush(): Brush
}

/** Màu của kim loại, độ sáng tuyến tính (0..1). */
@Immutable
data class Alloy(val r: Float, val g: Float, val b: Float) {
    companion object {
        /** Thép đen: nền của cả máy. */
        val BLACK = Alloy(0.030f, 0.032f, 0.036f)
        /** Thép đen sáng hơn một chút: tấm nổi. */
        val GUN = Alloy(0.058f, 0.061f, 0.068f)
        /** Đáy hốc phay. */
        val PIT = Alloy(0.026f, 0.028f, 0.032f)
        /** Phím bấm, vành đĩa. */
        val KEY = Alloy(0.112f, 0.118f, 0.131f)
        /** Thép sáng: đĩa tiện, chữ nổi. */
        val STEEL = Alloy(0.36f, 0.375f, 0.40f)
        val IRON = Alloy(0.30f, 0.30f, 0.31f)
        val BRONZE = Alloy(0.50f, 0.27f, 0.13f)
        val SILVER = Alloy(0.62f, 0.64f, 0.67f)
        val GOLD = Alloy(0.78f, 0.53f, 0.17f)
        val PLATINUM = Alloy(0.72f, 0.71f, 0.66f)
        val TITANIUM = Alloy(0.33f, 0.36f, 0.56f)
        val BRASS = Alloy(0.60f, 0.42f, 0.17f)
        val RUST = Alloy(0.52f, 0.15f, 0.07f)
        val PATINA = Alloy(0.18f, 0.42f, 0.33f)
        /** Đồng thau và gỉ sắt pha tối, để chữ trên phím dễ đọc. */
        val BRASS_KEY = Alloy(0.40f, 0.265f, 0.095f)
        val RUST_KEY = Alloy(0.36f, 0.095f, 0.045f)
        val PATINA_KEY = Alloy(0.095f, 0.25f, 0.19f)
        /** Mặt chữ nổi: thép đánh bóng, sáng hơn hẳn nền để dễ đọc. */
        val LETTER = Alloy(0.60f, 0.63f, 0.68f)
    }
}

/** Bộ đồ nghề dùng chung: ảnh nhiễu và hai chương trình. null = máy không chạy được, dùng cách thay thế. */
@Immutable
class Workshop(val noise: ImageBitmap, val plate: PixelProgram?, val disc: PixelProgram?) {
    /** Tấm ảnh vết xước ngang cho cách vẽ thay thế. */
    val scratches: ImageBitmap by lazy { Fallback.scratchBitmap() }

    /** Cùng đồ nghề nhưng vẽ kiểu nhẹ. */
    fun plain() = if (plate == null && disc == null) this else Workshop(noise, null, null)

    companion object {
        const val NOISE = 256

        fun open(allowPrograms: Boolean = true): Workshop {
            val rnd = Random(21)
            val pixels = IntArray(NOISE * NOISE) { (0xFF shl 24) or (rnd.nextInt(256) shl 16) or (rnd.nextInt(256) shl 8) or rnd.nextInt(256) }
            val noise = bitmapOf(NOISE, NOISE, pixels)
            return Workshop(
                noise,
                if (allowPrograms) pixelProgram(Programs.PLATE, noise) else null,
                if (allowPrograms) pixelProgram(Programs.DISC, noise) else null,
            )
        }
    }
}

val LocalWorkshop = staticCompositionLocalOf<Workshop> { error("Chưa mở xưởng kim loại") }

/** Kiểu gia công một tấm thép. */
@Immutable
data class Cut(
    val alloy: Alloy = Alloy.GUN,
    /** 1 nổi, −1 chìm, 0 phẳng. */
    val lift: Float = 1f,
    val radius: Dp = 14.dp,
    val bevel: Dp = 2.2.dp,
    val depth: Dp = 5.dp,
    val gloss: Float = 1f,
    val streak: Float = 1f,
    val shadow: Float = 1f,
    val ambient: Float = 0.10f,
) {
    companion object {
        val Body = Cut(alloy = Alloy.BLACK, lift = 0f, radius = 0.dp, gloss = 0.62f)
        val Plate = Cut(gloss = 0.60f)
        val Pocket = Cut(alloy = Alloy.PIT, lift = -1f, radius = 10.dp, bevel = 1.4.dp, depth = 4.dp)
        val Key = Cut(alloy = Alloy.KEY, radius = 12.dp, bevel = 2.6.dp, depth = 4.dp)
    }
}

/** Vẽ một tấm thép kín vùng [size] tại [topLeft]. */
fun DrawScope.steel(shop: Workshop, light: Light, cut: Cut, root: Offset, screenWidth: Float, topLeft: Offset = Offset.Zero, size: Size = this.size) {
    if (size.width < 1f || size.height < 1f) return
    val program = shop.plate ?: return with(Fallback) { plate(shop, light, cut, root + topLeft, screenWidth, topLeft, size) }
    val margin = if (cut.lift > 0f && cut.shadow > 0f) cut.depth.toPx() * 5f else 1f
    program.set("uSize", size.width, size.height)
    program.set("uOrigin", root.x + topLeft.x - margin, root.y + topLeft.y - margin)
    program.set("uScreen", screenWidth)
    program.set("uLight", light.x, light.y)
    program.set("uDp", density)
    program.set("uAmbient", cut.ambient)
    program.set("uBox", margin, margin, size.width, size.height)
    program.set("uRadius", minOf(cut.radius.toPx(), size.minDimension / 2f))
    program.set("uBevel", cut.bevel.toPx())
    program.set("uLift", cut.lift)
    program.set("uTint", cut.alloy.r, cut.alloy.g, cut.alloy.b)
    program.set("uGloss", cut.gloss)
    program.set("uStreak", cut.streak)
    program.set("uShadow", cut.shadow)
    program.set("uDepth", cut.depth.toPx())
    val brush = program.brush()
    drawContext.canvas.save()
    drawContext.canvas.translate(topLeft.x - margin, topLeft.y - margin)
    drawRect(brush, Offset.Zero, Size(size.width + margin * 2, size.height + margin * 2))
    drawContext.canvas.restore()
}

/** Đĩa thép tiện tròn, hoặc vành khăn nếu [inner] > 0. */
fun DrawScope.disc(
    shop: Workshop, light: Light, alloy: Alloy, root: Offset, screenWidth: Float, center: Offset, outer: Float, inner: Float = 0f,
    bevel: Float = 2.dp.toPx(), lift: Float = 1f, gloss: Float = 1f, streak: Float = 1f, teeth: Int = 0, ambient: Float = 0.095f,
) {
    if (outer <= inner || outer < 1f) return
    val program = shop.disc
        ?: return with(Fallback) { disc(light, alloy, root + center, screenWidth, center, outer, inner, bevel, lift, gloss, teeth, ambient) }
    val corner = Offset(center.x - outer - 1f, center.y - outer - 1f)
    program.set("uSize", outer * 2 + 2, outer * 2 + 2)
    program.set("uOrigin", root.x + corner.x, root.y + corner.y)
    program.set("uScreen", screenWidth)
    program.set("uLight", light.x, light.y)
    program.set("uDp", density)
    program.set("uAmbient", ambient)
    program.set("uCenter", outer + 1f, outer + 1f)
    program.set("uOuter", outer)
    program.set("uInner", inner)
    program.set("uBevel", bevel)
    program.set("uLift", lift)
    program.set("uTint", alloy.r, alloy.g, alloy.b)
    program.set("uGloss", gloss)
    program.set("uStreak", streak)
    program.set("uTeeth", teeth.toFloat())
    val brush = program.brush()
    drawContext.canvas.save()
    drawContext.canvas.translate(corner.x, corner.y)
    drawRect(brush, Offset.Zero, Size(outer * 2 + 2, outer * 2 + 2))
    drawContext.canvas.restore()
}

/**
 * Vị trí của một khối trên màn hình. Chỉ đọc lúc vẽ: cuộn trang thì đèn đứng yên còn tấm thép trôi qua,
 * nên vệt sáng trượt trên mặt thép như thật.
 */
@Stable
class Place {
    var root by mutableStateOf(Offset.Zero)
    var screen by mutableFloatStateOf(1f)
}

@Composable
fun rememberPlace(): Place = remember { Place() }

fun Modifier.track(place: Place): Modifier = onGloballyPositioned { c ->
    place.root = c.positionInRoot()
    var top = c
    while (true) top = top.parentLayoutCoordinates ?: break
    place.screen = top.size.width.toFloat().coerceAtLeast(1f)
}

/** Chất thép tô lên chữ: cùng vết xước và vệt sáng với tấm nền, tính theo vị trí [origin] trên màn hình. */
fun DrawScope.steelInk(shop: Workshop, light: Light, alloy: Alloy, origin: Offset, screenWidth: Float, size: Size, ambient: Float = 0.36f): Brush {
    val program = shop.plate ?: return Fallback.ink(light, alloy, origin, screenWidth, size, ambient)
    program.set("uSize", size.width, size.height)
    program.set("uOrigin", origin.x, origin.y)
    program.set("uScreen", screenWidth)
    program.set("uLight", light.x, light.y)
    program.set("uDp", density)
    program.set("uAmbient", ambient)
    program.set("uBox", 0f, 0f, size.width, size.height)
    program.set("uRadius", 0f)
    program.set("uBevel", 1f)
    program.set("uLift", 0f)
    program.set("uTint", alloy.r, alloy.g, alloy.b)
    program.set("uGloss", 1f)
    program.set("uStreak", 1.5f)
    program.set("uShadow", 0f)
    program.set("uDepth", 1f)
    return program.brush()
}

/** Phủ thép lên nền của một khối. */
fun Modifier.steel(cut: Cut): Modifier = composed {
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
    track(place).drawBehind { steel(shop, light, cut, place.root, place.screen) }
}

package vn.hethong.app

import java.time.LocalDate
import kotlin.math.hypot
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.hethong.core.Game
import vn.hethong.core.GameState
import vn.hethong.core.Moment
import vn.hethong.core.isKnownPhoto

/** Hai ảnh trùng nhau phải bị nhận ra (mục 10), hai ảnh khác nhau thì không. */
class LookTest {
    /** Ảnh giả: nền chuyển sáng và 14 mảng sáng tối, [seed] khác nhau thì ảnh khác nhau. */
    private fun picture(w: Int, h: Int, seed: Int, noise: Int = 0): IntArray {
        val rnd = Random(seed)
        val slope = rnd.nextDouble(-60.0, 60.0)
        class Patch(val x: Double, val y: Double, val r: Double, val v: Double)
        val patches = List(14) { Patch(rnd.nextDouble(), rnd.nextDouble(), rnd.nextDouble(0.10, 0.30), rnd.nextDouble(-90.0, 90.0)) }
        return IntArray(w * h) { i ->
            val x = (i % w + 0.5) / w
            val y = (i / w + 0.5) / h
            var v = 128 + slope * (x - 0.5) + patches.sumOf { p -> if (hypot(x - p.x, y - p.y) < p.r) p.v else 0.0 }
            if (noise > 0) v += i * 7919 % (noise * 2 + 1) - noise
            val g = v.toInt().coerceIn(0, 255)
            (0xFF shl 24) or (g shl 16) or (g shl 8) or g
        }
    }

    private fun print(w: Int, h: Int, seed: Int, noise: Int = 0): String {
        val p = picture(w, h, seed, noise)
        return Look.print("$w $h $seed $noise".toByteArray(), Look.shrink(w, h, p))
    }

    private fun known(first: String, second: String): Boolean {
        val day = LocalDate.parse("2026-12-22")
        return Game(GameState.fresh(day).copy(photoPrints = listOf(first)), Moment.at(day, "09:00")).isKnownPhoto(second)
    }

    @Test
    fun `cùng ảnh nhưng đổi cỡ và nén lại vẫn nhận ra`() {
        for (seed in 1..20) assertTrue("ảnh $seed", known(print(480, 360, seed), print(320, 240, seed, noise = 4)))
    }

    @Test
    fun `ảnh khác nhau thì không bị coi là trùng`() {
        for (a in 1..20) for (b in 1..20) if (a != b) assertFalse("$a và $b", known(print(480, 360, a), print(480, 360, b)))
    }

    @Test
    fun `trang giấy trắng chỉ tính trùng khi đúng cùng một file`() {
        val white = IntArray(480 * 360) { -1 }
        fun of(name: String) = Look.print(name.toByteArray(), Look.shrink(480, 360, white))
        assertFalse(known(of("ảnh 1"), of("ảnh 2")))
        assertTrue(known(of("ảnh 1"), of("ảnh 1")))
    }

    @Test
    fun `đọc ngày chụp trong ảnh`() {
        assertEquals(LocalDate.parse("2026-12-11"), PhotoReader.exifDay("2026:12:11 09:20:31"))
        assertNull(PhotoReader.exifDay("0000:00:00 00:00:00"))
        assertNull(PhotoReader.exifDay("1970:01:01 00:00:00"))
        assertNull(PhotoReader.exifDay(null))
    }
}

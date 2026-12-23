package vn.hethong.app

import androidx.compose.ui.geometry.Offset
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.hethong.app.ui.Cut

/** Chọn vùng vuông của ảnh đại diện. Ảnh thử rộng 800, cao 600, khung trên màn rộng 300. */
class AvatarTest {
    private fun Cut.go(at: Offset = Offset(150f, 150f), pan: Offset = Offset.Zero, zoom: Float = 1f) = moved(800, 600, 300f, at, pan, zoom)

    @Test
    fun `mở ra thì lấy ô vuông lớn nhất ở giữa ảnh`() {
        assertEquals(Cut(100f, 0f, 600f), Cut.middle(800, 600))
        assertEquals(Cut(0f, 100f, 600f), Cut.middle(600, 800))
        assertEquals(Cut(0f, 0f, 500f), Cut.middle(500, 500))
    }

    @Test
    fun `kéo ảnh sang phải thì vùng chọn lùi về bên trái, chạm mép thì dừng`() {
        // Khung 300 hiện 600 điểm ảnh nên kéo 30 là 60 điểm.
        assertEquals(Cut(40f, 0f, 600f), Cut.middle(800, 600).go(pan = Offset(30f, 50f)))
        assertEquals(Cut(0f, 0f, 600f), Cut.middle(800, 600).go(pan = Offset(900f, 0f)))
        assertEquals(Cut(200f, 0f, 600f), Cut.middle(800, 600).go(pan = Offset(-900f, 0f)))
    }

    @Test
    fun `phóng to thì điểm dưới ngón tay đứng yên, tối đa 4 lần`() {
        val from = Cut.middle(800, 600)
        val at = Offset(75f, 225f)
        val near = from.go(at, zoom = 2f)
        assertEquals(300f, near.side, 0.01f)
        assertEquals(from.x + at.x * from.side / 300f, near.x + at.x * near.side / 300f, 0.01f)
        assertEquals(from.y + at.y * from.side / 300f, near.y + at.y * near.side / 300f, 0.01f)
        assertEquals(150f, near.go(zoom = 100f).side, 0.01f)
        assertEquals(600f, near.go(zoom = 0.001f).side, 0.01f)
    }

    @Test
    fun `kéo phóng lung tung vẫn không ra ngoài ảnh`() {
        val r = Random(7)
        repeat(200) {
            val wide = r.nextInt(1, 2000)
            val tall = r.nextInt(1, 2000)
            var cut = Cut.middle(wide, tall)
            repeat(50) {
                cut = cut.moved(wide, tall, 300f, Offset(r.nextFloat() * 300, r.nextFloat() * 300), Offset(r.nextInt(-400, 400).toFloat(), r.nextInt(-400, 400).toFloat()), r.nextFloat() * 2 + 0.3f)
                assertTrue("$cut trong $wide × $tall", cut.x >= 0 && cut.y >= 0 && cut.side > 0 && cut.x + cut.side <= wide + 0.01f && cut.y + cut.side <= tall + 0.01f)
            }
        }
    }
}

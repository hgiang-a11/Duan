package vn.hethong.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Khi nào thì app tự chuyển sang mặt thép kiểu nhẹ. */
class SlowMeterTest {
    private val ms = 1_000_000L

    private class Run(val meter: SlowMeter) {
        var at = 1_000_000_000L
    }

    /** Vẽ [count] hình cách nhau [gap] mili giây. Trả về true nếu có lúc bị coi là máy chậm. */
    private fun Run.draw(count: Int, gap: Double, total: Double, drawing: Double): Boolean {
        var slow = false
        repeat(count) {
            at += (gap * ms).toLong()
            if (meter.add(at, (total * ms).toLong(), (drawing * ms).toLong())) slow = true
        }
        return slow
    }

    @Test
    fun `may ve kip thi giu mat thep chi tiet`() {
        val run = Run(SlowMeter())
        assertFalse(run.draw(600, 16.7, 14.0, 9.0))
        assertFalse(run.draw(600, 8.3, 20.0, 7.0))
        // 45 hình mỗi giây vẫn mượt.
        assertFalse(run.draw(400, 22.0, 40.0, 21.0))
    }

    @Test
    fun `cuon trang chi duoc 20 hinh moi giay thi chuyen sang kieu nhe`() {
        val run = Run(SlowMeter())
        assertFalse(run.draw(30, 50.0, 110.0, 48.0))
        assertTrue(run.draw(20, 50.0, 110.0, 48.0))
    }

    @Test
    fun `chip do hoa qua cham thi vai hinh la biet`() {
        val run = Run(SlowMeter())
        assertTrue(run.draw(6, 600.0, 1300.0, 590.0))
    }

    @Test
    fun `dong ho moi giay ve lai mot lan khong tinh la cham`() {
        assertFalse(Run(SlowMeter()).draw(500, 1000.0, 60.0, 45.0))
        // Nghiêng máy: 25 lần mỗi giây, chip chạy nhàn nên mỗi hình lâu hơn nhưng vẫn xong trước hình sau.
        assertFalse(Run(SlowMeter()).draw(500, 40.0, 33.0, 25.0))
    }

    @Test
    fun `khung lai luc nap chuong trinh hoac mo trang nang khong bi tinh`() {
        val run = Run(SlowMeter())
        repeat(20) {
            assertFalse(run.draw(3, 180.0, 400.0, 170.0))
            assertFalse(run.draw(60, 16.7, 14.0, 9.0))
        }
        // Dựng trang nặng ở phần tính toán, chip đồ họa vẫn nhàn.
        assertFalse(run.draw(60, 60.0, 90.0, 8.0))
    }
}

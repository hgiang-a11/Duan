package vn.hethong.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.hethong.app.ui.Bite
import vn.hethong.app.ui.MealDraft
import vn.hethong.app.ui.ReadDish
import vn.hethong.app.ui.bite

/** Bữa đang ghi dở: món chọn trong Menu và món Claude đo cùng nằm trong một danh sách. */
class MealDraftTest {
    @Test
    fun `chọn thêm món đã có thì cộng dồn, món đo sẵn theo gam thì nằm riêng`() {
        val rice = Bite("Cơm trắng", "chén", 200, false)
        val meat = Bite("Thịt kho", "", 390, true, fixed = "150 g", measured = true)
        val d = MealDraft()
        listOf(rice.copy(count = 2.0), Bite("Trứng gà", "quả", 75, true), rice, meat, meat).forEach(d::put)
        assertEquals(listOf("Cơm trắng 3 chén", "Trứng gà 1 quả", "Thịt kho 150 g", "Thịt kho 150 g"), d.bites.map { it.text })
        assertEquals(600 + 75 + 390 * 2, d.kcal)
        d.at = 700
        d.clear()
        assertTrue(d.bites.isEmpty())
        assertNull(d.at)
    }

    @Test
    fun `món Claude đo đếm được thì thêm bớt được, món cân thì giữ nguyên`() {
        assertEquals(Bite("Trứng luộc", "quả", 80, true, 2.0, measured = true), ReadDish("Trứng luộc", "2 quả (luộc)", 160, true).bite())
        assertEquals(Bite("Phở bò", "tô", 480, true, 1.0, measured = true), ReadDish("Phở bò", "1 tô", 480, true).bite())
        assertEquals("150 g", ReadDish("Thịt kho", "150 g", 390, true).bite().fixed)
        assertEquals("khoảng 1 đĩa", ReadDish("Rau xào", "khoảng 1 đĩa", 90, false).bite().fixed)
        val plain = ReadDish("Cơm phần", "", 700, true).bite()
        assertEquals("Cơm phần", plain.text)
        assertEquals(700, plain.kcal)
    }
}

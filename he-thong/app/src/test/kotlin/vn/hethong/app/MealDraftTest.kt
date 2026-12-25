package vn.hethong.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.hethong.app.ui.Bite
import vn.hethong.app.ui.MealDraft
import vn.hethong.app.ui.ReadDish
import vn.hethong.app.ui.bite
import vn.hethong.core.SavedDish

/** Bữa đang ghi dở: món đếm được thì vào thẳng, món mỗi nơi nấu một khác thì chờ Claude đo. */
class MealDraftTest {
    private fun typed(text: String, saved: List<SavedDish> = emptyList()) = MealDraft().apply { typed = text; take(saved) }

    @Test
    fun `gõ món đếm được thì vào bữa, gõ thêm thì cộng dồn`() {
        val d = typed("2 chén cơm, nửa trứng chiên")
        assertEquals(listOf("Cơm trắng 2 chén", "Trứng chiên ½ quả"), d.bites.map { it.text })
        d.typed = "1 chén cơm"
        assertTrue(d.ready)
        d.take(emptyList())
        assertEquals("Cơm trắng 3 chén", d.bites[0].text)
        assertEquals(600, d.bites[0].kcal)
        assertEquals("", d.typed)
    }

    @Test
    fun `món chung chung phải đo, trừ khi đã là món quen hoặc ghi rõ mấy gam`() {
        val d = typed("1 tô bún bò, 1 chén cơm")
        assertEquals(listOf("Cơm trắng"), d.bites.map { it.name })
        assertEquals("Bún bò", d.unsure.single().name)
        assertFalse(d.ready)
        d.put(d.unsure.single().guess!!)
        d.unsure.clear()
        assertTrue(d.ready)

        val known = typed("2 tô bún bò", listOf(SavedDish("Bún bò", 520, true, unit = "tô")))
        assertTrue(known.unsure.isEmpty())
        assertEquals("Bún bò 2 tô", known.bites.single().text)
        assertEquals(1040, known.bites.single().kcal)

        val weighed = typed("200 g thịt heo").bites.single()
        assertEquals("200 g", weighed.fixed)
        assertEquals(480, weighed.kcal)
        assertNull(typed("món lạ hoắc").unsure.single().guess)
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

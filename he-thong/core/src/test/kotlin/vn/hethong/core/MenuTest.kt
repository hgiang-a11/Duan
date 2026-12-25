package vn.hethong.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Menu lúc ghi bữa: chỉ có món đếm được, gọi bằng "1 chén cơm", "1 trứng gà". */
class MenuTest {
    @Test
    fun `moi mon trong menu deu noi ro so luong`() {
        assertTrue(Foods.MENU.size > 50)
        Foods.MENU.forEach { assertTrue(it.name, Regex("(1|40 g|100 g) .+").matches(it.one!!)) }
        assertEquals(Foods.MENU.size, Foods.MENU.map { it.one }.toSet().size)
        val by = Foods.MENU.associate { it.one to it.kcal }
        assertEquals(200, by["1 chén cơm"])
        assertEquals(80, by["1 trứng gà"])
        assertEquals(275, by["1 ổ bánh mì không"])
        // Đơn vị phải khớp với cách gọi: "100 g thịt heo" là đúng calo của 100 g.
        Foods.MENU.filter { it.one!!.startsWith("100 g") }.forEach { assertEquals(it.name, it.per100, it.kcal) }
    }

    @Test
    fun `mon chung chung khong nam trong menu`() {
        val menu = Foods.MENU.map { it.name }.toSet()
        listOf("Phở bò", "Bún bò", "Hủ tiếu", "Mì xào bò", "Xôi", "Cháo thịt", "Cơm tấm sườn", "Cơm phần (mặn, rau, canh)", "Bánh mì thịt", "Pizza", "Chè").forEach { assertTrue(it, it !in menu) }
        assertEquals("phở", listOf("Phở bò"), Foods.parse("1 tô phở").portions.map { it.name })
    }

    @Test
    fun `cau go tay giu dung so luong`() {
        val (rice, egg, meat) = Foods.parse("2 chén cơm, nửa trứng chiên, 200 g thịt heo").portions
        assertEquals(2.0, rice.count, 0.0)
        assertEquals(0.5, egg.count, 0.0)
        assertEquals("200 g", meat.amount)
        assertEquals(480, meat.kcal)
    }

    @Test
    fun `nhat ky tren man hinh khong con chu check`() {
        fun shown(text: String) = LogEntry("2026-12-21", 420, text).shown
        assertEquals("vận động · đi bộ 15 phút · đạt", shown("check vận động | đi bộ 15 phút | đạt"))
        assertEquals("xóa ghi nhận ăn sáng · ghi nhầm", shown("xóa check ăn sáng | ghi nhầm"))
        assertEquals("khai gian · ảnh trùng · 2 lỗi", shown("check giả | ảnh trùng | 2 lỗi"))
        assertEquals("ăn tối · Cơm trắng 2 chén ~400/550 calo · thiếu", shown("ăn tối | Cơm trắng 2 chén ~400/550 kcal | thiếu"))
        // Bản sao chép ra ngoài giữ nguyên mẫu của file luật.
        assertEquals("21/12 07:00 | check tiếng anh | trên app", LogEntry("2026-12-21", 420, "check tiếng anh | trên app").line)
    }

    @Test
    fun `mon quen nho ca don vi`() {
        val play = Play(GameState.fresh(java.time.LocalDate.parse("2026-12-21")))
        play.at("2026-12-21", "07:00") { saveDish("Phở bò tái", 480, true, "tô") }
        val dish = play.state.dishes.single()
        assertEquals("1 tô phở bò tái", dish.one)
        val eaten = Foods.parse("2 phở bò tái", play.state.dishes).portions.single()
        assertEquals("2 tô", eaten.amount)
        assertEquals(960, eaten.kcal)
        assertTrue(eaten.mine)
        // Món lưu từ bản cũ không có đơn vị.
        assertEquals("Cơm mẹ nấu", SavedDish("Cơm mẹ nấu", 720).one)
        assertEquals(dish, StateCodec.decode(StateCodec.encode(play.state)).dishes.single())
    }
}

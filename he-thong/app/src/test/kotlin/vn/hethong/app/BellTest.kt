package vn.hethong.app

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.hethong.core.GameState
import vn.hethong.core.Moment

class BellTest {
    private val day = LocalDate.parse("2026-12-21") // thứ 2
    private val state = GameState.fresh(day)
    private fun ms(time: String) = Moment.at(day, time).epochMs
    private fun titles(last: String, now: String) = Bell.due(state, ms(last), ms(now)).map { it.title }

    @Test
    fun `chỉ hiện lời nhắc vừa tới giờ`() {
        assertEquals(listOf("Ăn trưa"), titles("10:59", "11:00"))
        assertTrue(titles("11:00", "11:10").isEmpty())
    }

    @Test
    fun `cùng một việc có hai lời nhắc thì chỉ lấy lời mới nhất`() {
        val list = titles("21:59", "22:30").filter { "Tổng kết cuối ngày" in it || "tổng kết" in it }
        assertEquals(listOf("Tổng kết cuối ngày"), list)
        assertEquals(listOf("Còn 40 phút để tổng kết"), titles("22:50", "23:25"))
    }

    @Test
    fun `máy tắt cả buổi thì không dồn lời nhắc cũ`() {
        val list = titles("05:00", "18:01")
        assertTrue("Ăn tối" in list)
        assertTrue(list.none { it == "Ăn sáng" || it == "Ăn trưa" })
    }

    @Test
    fun `giờ máy bị vặn lùi thì không hiện lại lời nhắc`() {
        assertTrue(titles("11:30", "11:00").isEmpty())
    }
}

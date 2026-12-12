package com.dgnl.taskflow.widget

import com.dgnl.taskflow.data.Board
import com.dgnl.taskflow.data.Task
import com.dgnl.taskflow.data.TaskStatus
import com.dgnl.taskflow.data.accentArgb
import com.dgnl.taskflow.data.blendArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class WidgetModelTest {

    /** Thu Bay 12/12/2026. */
    private val today = LocalDate.of(2026, 12, 12).toEpochDay()
    private val monday = LocalDate.of(2026, 12, 7).toEpochDay()

    @Test
    fun agendaDayLabels() {
        assertEquals("Hôm nay · T7 12/12", agendaDayLabel(today, today))
        assertEquals("Ngày mai · CN 13/12", agendaDayLabel(today + 1, today))
        assertEquals("T2 14/12", agendaDayLabel(today + 2, today))
    }

    @Test
    fun agendaAlwaysShowsTodayAndSkipsEmptyDays() {
        val rows = buildAgenda(emptyList(), today, days = 10)
        assertEquals(2, rows.size)
        val header = rows[0] as AgendaRow.DayHeader
        assertTrue(header.isToday)
        assertEquals(0, header.count)
        assertTrue(rows[1] is AgendaRow.Empty)

        val board = Board(
            name = "Lịch học",
            tasks = listOf(Task(title = "Toán", startDate = today + 3, startMinute = 9 * 60, endMinute = 10 * 60 + 30))
        )
        val withClass = buildAgenda(listOf(board), today, days = 10)
        // Hom nay (trong) + ngay co lop; cac ngay trong o giua bi bo qua.
        assertEquals(listOf(today, today, today + 3, today + 3), withClass.map { it.day })
        val item = withClass.last() as AgendaRow.Item
        assertEquals("9:00–10:30", item.time)
        assertEquals("Lịch học", item.boardName)
        assertFalse(item.deadline)
    }

    @Test
    fun agendaPutsDeadlinesFirstAndHandlesDailyBoards() {
        val daily = Board(
            name = "Buổi sáng",
            repeatDaily = true,
            tasks = listOf(Task(title = "Thể dục", startDate = today - 5, startMinute = 6 * 60, status = TaskStatus.DONE))
        )
        val work = Board(
            name = "Việc",
            tasks = listOf(
                Task(title = "Nộp báo cáo", startDate = today - 2, dueDate = today),
                Task(title = "Họp", startDate = today, startMinute = 8 * 60, endMinute = 9 * 60)
            )
        )
        val rows = buildAgenda(listOf(work, daily), today, days = 2)
        val todayItems = rows.filterIsInstance<AgendaRow.Item>().filter { it.day == today }
        assertEquals(listOf("Nộp báo cáo", "Thể dục", "Họp"), todayItems.map { it.title })
        assertTrue(todayItems[0].deadline)
        assertEquals("Hạn chót", todayItems[0].time)
        assertEquals("6:00", todayItems[1].time) // khong co gio ket thuc
        assertTrue(todayItems[1].done) // hom nay da tick xong

        // Ngay mai: viec lap lai moi ngay quay ve chua lam.
        val tomorrow = rows.filterIsInstance<AgendaRow.Item>().filter { it.day == today + 1 }
        assertEquals(listOf("Thể dục"), tomorrow.map { it.title })
        assertFalse(tomorrow[0].done)
        val header = rows.first { it is AgendaRow.DayHeader && it.day == today } as AgendaRow.DayHeader
        assertEquals(3, header.count)
    }

    @Test
    fun weekGridShowsBlocksAcrossHourRows() {
        val school = Board(
            name = "Lịch học",
            accent = 0,
            tasks = listOf(
                Task(
                    title = "Mỹ thuật cơ bản",
                    note = "Mã: MUL13149 · Nhóm: 02 · Phòng: 2A08",
                    startDate = monday,
                    startMinute = 7 * 60,
                    endMinute = 9 * 60 + 30
                ),
                Task(title = "Toán", startDate = monday + 2, startMinute = 7 * 60 + 30, endMinute = 8 * 60 + 15)
            )
        )
        val grid = buildWeekGrid(listOf(school), monday, today)
        assertEquals((0..6).map { monday + it }, grid.days)
        assertEquals(5, grid.todayIndex) // thu Bay
        assertEquals(6, grid.window.first)
        assertEquals(22, grid.window.last)
        assertEquals(16, grid.rows.size) // khong co viec den han -> khong co hang "Hạn"
        assertEquals("6h", grid.rows.first().label)

        fun row(hour: Int) = grid.rows.first { it.hour == hour }
        val start = row(7).cells[0]
        assertEquals(CellKind.START, start.kind)
        assertEquals("Mỹ thuật cơ bản", start.text)
        assertEquals(CellKind.CONTINUE, row(8).cells[0].kind)
        assertEquals("7:00–9:30", row(8).cells[0].text)
        assertEquals("Phòng: 2A08", row(9).cells[0].text)
        assertEquals(CellKind.EMPTY, row(10).cells[0].kind)

        // Bat dau luc 7:30 van nam o hang 7h, va keo sang hang 8h.
        assertEquals(CellKind.START, row(7).cells[2].kind)
        assertEquals(CellKind.CONTINUE, row(8).cells[2].kind)
        assertEquals(CellKind.EMPTY, row(9).cells[2].kind)
    }

    @Test
    fun weekGridAddsDeadlineRowAndMarksOverlaps() {
        val board = Board(
            name = "B",
            tasks = listOf(
                Task(title = "Báo cáo", startDate = monday, dueDate = monday + 4),
                Task(title = "Lớp A", startDate = monday + 1, startMinute = 13 * 60, endMinute = 15 * 60),
                Task(title = "Lớp B", startDate = monday + 1, startMinute = 13 * 60 + 30, endMinute = 14 * 60),
                Task(title = "Lớp C", startDate = monday + 1, startMinute = 14 * 60 + 15, endMinute = 14 * 60 + 45)
            )
        )
        val grid = buildWeekGrid(listOf(board), monday, today)
        val deadlineRow = grid.rows.first()
        assertEquals(null, deadlineRow.hour)
        assertEquals("Hạn", deadlineRow.label)
        assertEquals(CellKind.DEADLINE, deadlineRow.cells[4].kind)
        assertEquals("Báo cáo", deadlineRow.cells[4].text)
        assertEquals(CellKind.EMPTY, deadlineRow.cells[0].kind)

        val cell = grid.rows.first { it.hour == 13 }.cells[1]
        assertEquals(CellKind.START, cell.kind)
        assertEquals("Lớp A", cell.text)
        assertEquals(1, cell.more) // Lop B cung bat dau trong 13h nen bi an

        // 14h: Lop C bat dau, Lop A van dang dien ra (da hien o hang tren) nen khong tinh "+1".
        val next = grid.rows.first { it.hour == 14 }.cells[1]
        assertEquals(CellKind.START, next.kind)
        assertEquals("Lớp C", next.text)
        assertEquals(0, next.more)
    }

    @Test
    fun weekGridWindowGrowsForEarlyAndLateItems() {
        val board = Board(
            name = "B",
            tasks = listOf(
                Task(title = "Sớm", startDate = monday, startMinute = 5 * 60, endMinute = 5 * 60 + 30),
                Task(title = "Muộn", startDate = monday + 6, startMinute = 22 * 60 + 15, endMinute = 23 * 60)
            )
        )
        val grid = buildWeekGrid(listOf(board), monday, today)
        assertEquals(5, grid.window.first)
        assertEquals(23, grid.window.last)
        assertEquals("5h", grid.rows.first().label)
        assertEquals("22h", grid.rows.last().label)
        assertEquals(CellKind.START, grid.rows.last().cells[6].kind)
    }

    @Test
    fun noteSnippetPrefersRoom() {
        assertEquals("Phòng: 2A08", noteSnippet("Mã: MUL13149 · Nhóm: 02 · Phòng: 2A08"))
        assertEquals("Thư viện tầng 2", noteSnippet("Thư viện tầng 2\nmang laptop"))
        assertEquals("", noteSnippet("  "))
    }

    @Test
    fun blendMatchesStartCellDrawables() {
        assertEquals(0xFF808080.toInt(), blendArgb(0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0.5f))
        // Mau nen cua o "dau viec" trong file XML phai trung voi mau ma ma nguon to cho cac o tiep theo.
        val res = File("src/main/res/drawable")
        if (!res.isDirectory) return // chay o thu muc khac: bo qua phan doc file
        val colors = Regex("android:color=\"#([0-9A-Fa-f]{8})\"")
        for (i in 0..6) {
            val xml = File(res, "widget_cell_start_$i.xml").readText()
            val found = colors.findAll(xml).map { it.groupValues[1].toLong(16).toInt() }.toList()
            assertEquals("vach mau o tren (mau $i)", accentArgb(i), found[0])
            assertEquals("nen (mau $i)", blendArgb(accentArgb(i), 0xFF0C0F15.toInt(), 0.30f), found[1])
        }
    }
}

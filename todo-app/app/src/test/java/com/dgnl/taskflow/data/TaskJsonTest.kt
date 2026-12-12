package com.dgnl.taskflow.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TaskJsonTest {

    private val today = LocalDate.of(2026, 3, 2).toEpochDay()

    @Test
    fun roundTripKeepsAllFields() {
        val task = Task(
            title = "Mỹ thuật cơ bản",
            note = "Phòng: 2A08 · Nhóm: 02",
            status = TaskStatus.DOING,
            priority = Priority.HIGH,
            startDate = today,
            dueDate = today + 7,
            createdAt = 1000L,
            updatedAt = 2000L,
            startMinute = 420,
            endMinute = 570,
            remindBefore = 15
        )
        val board = Board(
            name = "Lịch học",
            accent = 3,
            layout = BoardLayout.ROWS,
            createdAt = 500L,
            tasks = listOf(task),
            repeatDaily = true,
            lastResetDay = today
        )
        val decoded = TaskJson.decode(TaskJson.encode(listOf(board)), today, 0L)
        assertEquals(listOf(board), decoded)
    }

    @Test
    fun readsOldFilesWithoutNewFields() {
        // Dinh dang cua ban 1.0 (chua co gio, nhac nho, lap lai).
        val old = """
            {"version":1,"boards":[{"id":"b1","name":"Việc nhà","accent":2,"layout":"columns","createdAt":10,
              "tasks":[{"id":"t1","title":"Rửa bát","note":"","status":"done","priority":"normal",
                        "startDate":$today,"createdAt":10,"updatedAt":20,"completedAt":20}]}]}
        """.trimIndent()
        val board = TaskJson.decode(old, today, 0L).single()
        assertEquals("Việc nhà", board.name)
        assertEquals(false, board.repeatDaily)
        val task = board.tasks.single()
        assertEquals(TaskStatus.DONE, task.status)
        assertNull(task.startMinute)
        assertNull(task.endMinute)
        assertNull(task.remindBefore)
    }

    @Test
    fun fixesInvalidTimesAndBlankIds() {
        val text = """
            {"boards":[{"id":"","name":"A","tasks":[
              {"id":"","title":"x","startDate":$today,"startMinute":600,"endMinute":30,"remindBefore":-5}
            ]}]}
        """.trimIndent()
        val board = TaskJson.decode(text, today, 0L).single()
        assertTrue(board.id.isNotBlank())
        val task = board.tasks.single()
        assertTrue(task.id.isNotBlank())
        assertEquals(600, task.startMinute)
        assertNull(task.endMinute)
        assertNull(task.remindBefore)
    }

    @Test
    fun emptyTextGivesNoBoards() {
        assertEquals(emptyList<Board>(), TaskJson.decode("", today, 0L))
        assertEquals(emptyList<Board>(), TaskJson.decode("{}", today, 0L))
    }
}

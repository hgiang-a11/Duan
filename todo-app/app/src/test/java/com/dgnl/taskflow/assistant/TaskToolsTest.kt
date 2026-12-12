package com.dgnl.taskflow.assistant

import com.dgnl.taskflow.data.Board
import com.dgnl.taskflow.data.Priority
import com.dgnl.taskflow.data.Task
import com.dgnl.taskflow.data.TaskStatus
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TaskToolsTest {

    private val today = LocalDate.of(2026, 3, 2).toEpochDay()
    private val now = 1_772_400_000_000L

    private fun run(name: String, input: Map<String, Any?>, boards: List<Board>): ToolOutcome =
        TaskTools.execute(name, input, boards, today, now)

    @Test
    fun createBoardThenAddTasksByName() {
        val created = run(TaskTools.CREATE_BOARD, mapOf("name" to "Lịch học", "repeat_daily" to false, "color" to 1), emptyList())
        assertFalse(created.result, created.isError)
        assertEquals("Lịch học", created.boards.single().name)
        assertEquals(1, created.boards.single().accent)

        val added = run(
            TaskTools.ADD_TASKS,
            mapOf(
                "board_id" to "lịch học",
                "tasks" to listOf(
                    mapOf(
                        "title" to "Mỹ thuật cơ bản",
                        "start_date" to "2026-03-02",
                        "start_time" to "07:00",
                        "end_time" to "09:30",
                        "remind_before_minutes" to 15,
                        "note" to "Phòng: 2A08"
                    ),
                    mapOf("title" to "Toán", "start_date" to "03/03/2026", "status" to "đã làm", "priority" to "cao")
                )
            ),
            created.boards
        )
        assertFalse(added.result, added.isError)
        val tasks = added.boards.single().tasks
        assertEquals(2, tasks.size)
        val art = tasks.first { it.title == "Mỹ thuật cơ bản" }
        assertEquals(420, art.startMinute)
        assertEquals(570, art.endMinute)
        assertEquals(15, art.remindBefore)
        assertEquals(today, art.startDate)
        assertEquals("Phòng: 2A08", art.note)
        val math = tasks.first { it.title == "Toán" }
        assertEquals(TaskStatus.DONE, math.status)
        assertEquals(Priority.HIGH, math.priority)
        assertEquals(today + 1, math.startDate)
        assertEquals(now + 1, math.completedAt)
        // Viec chua lam dung truoc viec da lam.
        assertEquals(listOf(TaskStatus.TODO, TaskStatus.DONE), tasks.map { it.status })
        assertEquals(1, added.notes.size)
        assertEquals(2, JSONObject(added.result).getJSONArray("created").length())
    }

    @Test
    fun addTasksIsAllOrNothing() {
        val board = Board(name = "A")
        val input = mapOf(
            "board_id" to board.id,
            "tasks" to listOf(
                mapOf("title" to "đúng", "start_time" to "08:00"),
                mapOf("title" to "sai", "start_time" to "10:00", "end_time" to "09:00")
            )
        )
        val out = run(TaskTools.ADD_TASKS, input, listOf(board))
        assertTrue(out.isError)
        assertTrue(JSONObject(out.result).getString("error").contains("#2"))
        assertSame(board, out.boards.single())
    }

    @Test
    fun remindWithoutStartTimeIsRejected() {
        val board = Board(name = "A")
        val out = run(
            TaskTools.ADD_TASKS,
            mapOf("board_id" to board.id, "tasks" to listOf(mapOf("title" to "x", "remind_before_minutes" to 5))),
            listOf(board)
        )
        assertTrue(out.isError)
    }

    @Test
    fun updateTaskChangesFieldsAndMovesBoards() {
        val task = Task(title = "Học bài", startDate = today, startMinute = 600, endMinute = 660, remindBefore = 10)
        val other = Task(title = "Khác", status = TaskStatus.DONE)
        val a = Board(name = "A", tasks = listOf(task))
        val b = Board(name = "B", tasks = listOf(other))

        val shortId = task.id.take(8)
        val out = run(
            TaskTools.UPDATE_TASK,
            mapOf(
                "task_id" to shortId,
                "title" to "Học bài Toán",
                "start_time" to "13:00",
                "end_time" to "14:30",
                "remind_before_minutes" to null,
                "move_to_board_id" to "B"
            ),
            listOf(a, b)
        )
        assertFalse(out.result, out.isError)
        assertTrue(out.boards[0].tasks.isEmpty())
        val moved = out.boards[1].tasks.first { it.id == task.id }
        assertEquals("Học bài Toán", moved.title)
        assertEquals(780, moved.startMinute)
        assertEquals(870, moved.endMinute)
        assertNull(moved.remindBefore)
        assertEquals(now, moved.updatedAt)
        // Viec chua lam xep truoc viec da lam cua danh sach moi.
        assertEquals(task.id, out.boards[1].tasks.first().id)
        assertEquals(out.boards[1].id, out.notes.single().boardId)
    }

    @Test
    fun clearingStartTimeClearsReminder() {
        val task = Task(title = "x", startMinute = 600, endMinute = 660, remindBefore = 10)
        val board = Board(name = "A", tasks = listOf(task))
        val out = run(TaskTools.UPDATE_TASK, mapOf("task_id" to task.id, "start_time" to null), listOf(board))
        assertFalse(out.result, out.isError)
        val updated = out.boards.single().tasks.single()
        assertNull(updated.startMinute)
        assertNull(updated.endMinute)
        assertNull(updated.remindBefore)
    }

    @Test
    fun statusChangeMovesTaskToEndOfNewGroup() {
        val t1 = Task(title = "1")
        val t2 = Task(title = "2", status = TaskStatus.DOING)
        val t3 = Task(title = "3", status = TaskStatus.DOING)
        val board = Board(name = "A", tasks = listOf(t1, t2, t3))
        val out = run(TaskTools.UPDATE_TASK, mapOf("task_id" to t1.id, "status" to "đang làm"), listOf(board))
        assertEquals(listOf("2", "3", "1"), out.boards.single().tasks.map { it.title })
        assertEquals(TaskStatus.DOING, out.boards.single().tasks.last().status)
    }

    @Test
    fun deleteAndListTasks() {
        val keep = Task(title = "Giữ", startDate = today, note = "phòng 2A08")
        val drop = Task(title = "Bỏ", startDate = today + 3)
        val board = Board(name = "A", tasks = listOf(keep, drop))

        val listed = run(TaskTools.LIST_TASKS, mapOf("query" to "2a08"), listOf(board))
        val array = JSONObject(listed.result).getJSONArray("tasks")
        assertEquals(1, array.length())
        assertEquals("Giữ", array.getJSONObject(0).getString("title"))

        val inRange = run(TaskTools.LIST_TASKS, mapOf("from_date" to "2026-03-04", "to_date" to "2026-03-06"), listOf(board))
        assertEquals(1, JSONObject(inRange.result).getInt("total"))

        val deleted = run(TaskTools.DELETE_TASKS, mapOf("task_ids" to listOf(drop.id.take(8))), listOf(board))
        assertFalse(deleted.result, deleted.isError)
        assertEquals(listOf("Giữ"), deleted.boards.single().tasks.map { it.title })
    }

    @Test
    fun unknownIdsAndToolsGiveErrorsWithoutChanges() {
        val board = Board(name = "A")
        val boards = listOf(board)
        assertTrue(run(TaskTools.UPDATE_TASK, mapOf("task_id" to "khong-co"), boards).isError)
        assertTrue(run(TaskTools.DELETE_BOARD, mapOf("board_id" to "Không có"), boards).isError)
        val unknown = run("lam_gi_do", emptyMap(), boards)
        assertTrue(unknown.isError)
        assertSame(boards, unknown.boards)
        assertFalse(TaskTools.isMutating(TaskTools.LIST_BOARDS))
        assertTrue(TaskTools.isMutating(TaskTools.ADD_TASKS))
    }

    @Test
    fun updateBoardTogglesDailyRepeat() {
        val board = Board(name = "Buổi sáng", lastResetDay = today - 10)
        val out = run(TaskTools.UPDATE_BOARD, mapOf("board_id" to "buổi sáng", "repeat_daily" to true), listOf(board))
        assertFalse(out.result, out.isError)
        assertTrue(out.boards.single().repeatDaily)
        assertEquals(today, out.boards.single().lastResetDay)
    }

    @Test
    fun specsAreValidSchemas() {
        val names = TaskTools.specs.map { it.name }
        assertEquals(names.toSet().size, names.size)
        TaskTools.specs.forEach { spec ->
            assertTrue(spec.description.isNotBlank())
            spec.required.forEach { assertTrue("${spec.name}.$it", spec.properties.containsKey(it)) }
        }
    }
}

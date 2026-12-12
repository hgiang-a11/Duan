package com.dgnl.taskflow.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

/**
 * Chuyen du lieu sang chuoi JSON de ghi file va doc nguoc lai.
 *
 * Phien ban 2 them: gio bat dau/ket thuc, nhac nho cua viec va che do lap lai moi ngay
 * cua danh sach. File cua phien ban 1 van doc duoc binh thuong (cac truong moi lay mac dinh).
 */
object TaskJson {

    const val SCHEMA_VERSION = 2

    fun encode(boards: List<Board>): String {
        val root = JSONObject()
        root.put("version", SCHEMA_VERSION)
        val boardArray = JSONArray()
        boards.forEach { board ->
            val bo = JSONObject()
            bo.put("id", board.id)
            bo.put("name", board.name)
            bo.put("accent", board.accent)
            bo.put("layout", board.layout.id)
            bo.put("createdAt", board.createdAt)
            bo.put("repeatDaily", board.repeatDaily)
            bo.put("lastResetDay", board.lastResetDay)
            val taskArray = JSONArray()
            board.tasks.forEach { task ->
                val to = JSONObject()
                to.put("id", task.id)
                to.put("title", task.title)
                to.put("note", task.note)
                to.put("status", task.status.id)
                to.put("priority", task.priority.id)
                to.put("startDate", task.startDate)
                task.dueDate?.let { to.put("dueDate", it) }
                to.put("createdAt", task.createdAt)
                to.put("updatedAt", task.updatedAt)
                task.completedAt?.let { to.put("completedAt", it) }
                task.startMinute?.let { to.put("startMinute", it) }
                task.endMinute?.let { to.put("endMinute", it) }
                task.remindBefore?.let { to.put("remindBefore", it) }
                taskArray.put(to)
            }
            bo.put("tasks", taskArray)
            boardArray.put(bo)
        }
        root.put("boards", boardArray)
        return root.toString()
    }

    fun decode(
        text: String,
        today: Long = LocalDate.now().toEpochDay(),
        nowMillis: Long = System.currentTimeMillis()
    ): List<Board> {
        if (text.isBlank()) return emptyList()
        val root = JSONObject(text)
        val boardArray = root.optJSONArray("boards") ?: return emptyList()
        val boards = ArrayList<Board>(boardArray.length())
        for (i in 0 until boardArray.length()) {
            val bo = boardArray.optJSONObject(i) ?: continue
            val taskArray = bo.optJSONArray("tasks") ?: JSONArray()
            val tasks = ArrayList<Task>(taskArray.length())
            for (j in 0 until taskArray.length()) {
                val to = taskArray.optJSONObject(j) ?: continue
                val created = to.optLong("createdAt", nowMillis)
                tasks.add(
                    Task(
                        id = to.optString("id", "").ifBlank { UUID.randomUUID().toString() },
                        title = to.optString("title"),
                        note = to.optString("note", ""),
                        status = TaskStatus.from(to.optString("status")),
                        priority = Priority.from(to.optString("priority")),
                        startDate = to.optLong("startDate", today),
                        dueDate = to.longOrNull("dueDate"),
                        createdAt = created,
                        updatedAt = to.optLong("updatedAt", created),
                        completedAt = to.longOrNull("completedAt"),
                        startMinute = to.intOrNull("startMinute"),
                        endMinute = to.intOrNull("endMinute"),
                        remindBefore = to.intOrNull("remindBefore")
                    ).normalizedTimes()
                )
            }
            boards.add(
                Board(
                    id = bo.optString("id", "").ifBlank { UUID.randomUUID().toString() },
                    name = bo.optString("name", "Danh sách"),
                    accent = bo.optInt("accent", 0),
                    layout = BoardLayout.from(bo.optString("layout")),
                    createdAt = bo.optLong("createdAt", nowMillis),
                    tasks = tasks,
                    repeatDaily = bo.optBoolean("repeatDaily", false),
                    lastResetDay = bo.optLong("lastResetDay", today)
                )
            )
        }
        return boards
    }

    private fun JSONObject.longOrNull(key: String): Long? =
        if (has(key) && !isNull(key)) optLong(key) else null

    private fun JSONObject.intOrNull(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null
}

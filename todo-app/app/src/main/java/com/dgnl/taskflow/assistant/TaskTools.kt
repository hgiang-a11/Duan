package com.dgnl.taskflow.assistant

import com.dgnl.taskflow.data.Board
import com.dgnl.taskflow.data.MINUTES_PER_DAY
import com.dgnl.taskflow.data.Priority
import com.dgnl.taskflow.data.Task
import com.dgnl.taskflow.data.TaskStatus
import com.dgnl.taskflow.data.formatMinuteOfDay
import com.dgnl.taskflow.data.normalizedTimes
import com.dgnl.taskflow.data.parseMinuteOfDay
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

/** Mot dong ghi lai viec Claude da lam, hien trong khung chat. */
data class ActionNote(val text: String, val boardId: String? = null, val taskId: String? = null)

/** Ket qua mot lan Claude dung cong cu. */
data class ToolOutcome(
    /** Du lieu sau khi chay (cung doi tuong voi dau vao neu chi doc, khong doi gi). */
    val boards: List<Board>,
    /** Noi dung tra lai cho Claude (chuoi JSON). */
    val result: String,
    val isError: Boolean = false,
    val notes: List<ActionNote> = emptyList()
)

/** Mo ta mot cong cu de gui cho Claude (ten, mo ta, luoc do tham so JSON). */
data class ToolSpec(
    val name: String,
    val description: String,
    val properties: Map<String, Any>,
    val required: List<String> = emptyList()
)

/**
 * Cac cong cu giup Claude doc va sua du lieu cua app.
 * Phan nay khong phu thuoc vao thu vien Anthropic nen kiem thu duoc tren may tinh.
 */
object TaskTools {

    const val LIST_BOARDS = "list_boards"
    const val LIST_TASKS = "list_tasks"
    const val CREATE_BOARD = "create_board"
    const val UPDATE_BOARD = "update_board"
    const val DELETE_BOARD = "delete_board"
    const val ADD_TASKS = "add_tasks"
    const val UPDATE_TASK = "update_task"
    const val DELETE_TASKS = "delete_tasks"

    private const val MAX_LISTED = 300
    private val ISO = DateTimeFormatter.ISO_LOCAL_DATE

    private fun prop(type: String, description: String, extra: Map<String, Any> = emptyMap()): Map<String, Any> =
        mapOf("type" to type, "description" to description) + extra

    private val STATUS_PROP = prop(
        "string", "Trạng thái: todo = chưa làm, doing = đang làm, done = đã làm.",
        mapOf("enum" to listOf("todo", "doing", "done"))
    )
    private val PRIORITY_PROP = prop(
        "string", "Mức ưu tiên.",
        mapOf("enum" to listOf("low", "normal", "high", "urgent"))
    )

    private fun taskFieldProps(forUpdate: Boolean): Map<String, Any> {
        val clear = if (forUpdate) " Gửi null để xoá." else ""
        return linkedMapOf(
            "title" to prop("string", "Tên việc (tối đa 140 ký tự)."),
            "note" to prop("string", "Ghi chú / mô tả, ví dụ phòng học, nhóm."),
            "status" to STATUS_PROP,
            "priority" to PRIORITY_PROP,
            "start_date" to prop(
                "string",
                "Ngày diễn ra / ngày bắt đầu, dạng YYYY-MM-DD. Mặc định hôm nay. " +
                    "Với danh sách lặp lại mỗi ngày: ngày bắt đầu lặp."
            ),
            "due_date" to prop(
                listOrNull(forUpdate),
                "Ngày đến hạn YYYY-MM-DD. Với danh sách lặp lại mỗi ngày: ngày cuối cùng còn lặp.$clear"
            ),
            "start_time" to prop(
                listOrNull(forUpdate),
                "Giờ bắt đầu HH:MM (24 giờ). Việc có giờ sẽ hiện trên lịch tuần.$clear"
            ),
            "end_time" to prop(listOrNull(forUpdate), "Giờ kết thúc HH:MM, phải sau giờ bắt đầu.$clear"),
            "remind_before_minutes" to prop(
                if (forUpdate) "integer|null" else "integer",
                "Nhắc trước giờ bắt đầu bao nhiêu phút (0 = đúng giờ). Cần có start_time.$clear"
            )
        ).mapValues { (_, v) -> fixNullableType(v) }
    }

    private fun listOrNull(nullable: Boolean) = if (nullable) "string|null" else "string"

    /** "string|null" -> ["string","null"] cho dung chuan JSON Schema. */
    @Suppress("UNCHECKED_CAST")
    private fun fixNullableType(spec: Any): Any {
        val map = spec as Map<String, Any>
        val type = map["type"] as? String ?: return spec
        return if (type.contains("|")) map + ("type" to type.split("|")) else spec
    }

    val specs: List<ToolSpec> = listOf(
        ToolSpec(
            LIST_BOARDS,
            "Liệt kê các danh sách việc (bảng) của người dùng: id, tên, có lặp lại mỗi ngày không, số việc mỗi trạng thái.",
            emptyMap()
        ),
        ToolSpec(
            LIST_TASKS,
            "Liệt kê việc, có thể lọc theo danh sách, trạng thái, khoảng ngày hoặc từ khoá. " +
                "Dùng trước khi sửa/xoá để lấy id chính xác.",
            linkedMapOf(
                "board_id" to prop("string", "Chỉ lấy việc của danh sách này."),
                "status" to STATUS_PROP,
                "from_date" to prop("string", "Chỉ lấy việc diễn ra/đến hạn từ ngày này (YYYY-MM-DD)."),
                "to_date" to prop("string", "Chỉ lấy việc diễn ra/đến hạn đến ngày này (YYYY-MM-DD)."),
                "query" to prop("string", "Từ khoá tìm trong tên và ghi chú.")
            )
        ),
        ToolSpec(
            CREATE_BOARD,
            "Tạo một danh sách việc mới.",
            linkedMapOf(
                "name" to prop("string", "Tên danh sách."),
                "repeat_daily" to prop(
                    "boolean",
                    "true = danh sách lặp lại mỗi ngày: đúng 0h mọi việc trong đó tự quay về \"chưa làm\"."
                ),
                "color" to prop("integer", "Màu 0-6: 0 xanh dương, 1 tím, 2 xanh lá, 3 cam, 4 đỏ, 5 xanh ngọc, 6 xám.")
            ),
            listOf("name")
        ),
        ToolSpec(
            UPDATE_BOARD,
            "Đổi tên, đổi màu hoặc bật/tắt lặp lại mỗi ngày cho một danh sách.",
            linkedMapOf(
                "board_id" to prop("string", "Id danh sách."),
                "name" to prop("string", "Tên mới."),
                "repeat_daily" to prop("boolean", "Bật/tắt lặp lại mỗi ngày."),
                "color" to prop("integer", "Màu 0-6.")
            ),
            listOf("board_id")
        ),
        ToolSpec(
            DELETE_BOARD,
            "Xoá hẳn một danh sách cùng mọi việc bên trong. Chỉ dùng khi người dùng muốn xoá rõ ràng.",
            linkedMapOf("board_id" to prop("string", "Id danh sách cần xoá.")),
            listOf("board_id")
        ),
        ToolSpec(
            ADD_TASKS,
            "Thêm một hoặc nhiều việc vào một danh sách (ví dụ cả thời khoá biểu một lần). " +
                "Nếu có việc nào sai dữ liệu thì không thêm việc nào và báo lỗi để sửa.",
            linkedMapOf(
                "board_id" to prop("string", "Id danh sách sẽ chứa các việc."),
                "tasks" to mapOf(
                    "type" to "array",
                    "description" to "Các việc cần thêm.",
                    "items" to mapOf(
                        "type" to "object",
                        "properties" to taskFieldProps(forUpdate = false),
                        "required" to listOf("title")
                    )
                )
            ),
            listOf("board_id", "tasks")
        ),
        ToolSpec(
            UPDATE_TASK,
            "Sửa một việc: chỉ gửi các trường cần đổi. Có thể chuyển sang danh sách khác bằng move_to_board_id.",
            linkedMapOf<String, Any>("task_id" to prop("string", "Id việc cần sửa.")) +
                taskFieldProps(forUpdate = true) +
                mapOf("move_to_board_id" to prop("string", "Chuyển việc sang danh sách này.")),
            listOf("task_id")
        ),
        ToolSpec(
            DELETE_TASKS,
            "Xoá một hoặc nhiều việc theo id.",
            linkedMapOf(
                "task_ids" to mapOf(
                    "type" to "array",
                    "description" to "Danh sách id việc cần xoá.",
                    "items" to mapOf("type" to "string")
                )
            ),
            listOf("task_ids")
        )
    )

    /** Viec nao lam thay doi du lieu (de biet co can nut "Hoàn tác" khong). */
    fun isMutating(name: String): Boolean = name != LIST_BOARDS && name != LIST_TASKS

    fun execute(
        name: String,
        input: Map<String, Any?>,
        boards: List<Board>,
        today: Long = LocalDate.now().toEpochDay(),
        nowMillis: Long = System.currentTimeMillis()
    ): ToolOutcome = try {
        when (name) {
            LIST_BOARDS -> listBoards(boards, today)
            LIST_TASKS -> listTasks(input, boards)
            CREATE_BOARD -> createBoard(input, boards, today, nowMillis)
            UPDATE_BOARD -> updateBoard(input, boards, today)
            DELETE_BOARD -> deleteBoard(input, boards)
            ADD_TASKS -> addTasks(input, boards, today, nowMillis)
            UPDATE_TASK -> updateTask(input, boards, nowMillis)
            DELETE_TASKS -> deleteTasks(input, boards)
            else -> error(boards, "Không có công cụ tên \"$name\".")
        }
    } catch (e: ToolInputException) {
        error(boards, e.message ?: "Dữ liệu không hợp lệ.")
    }

    // ------------------------------------------------------------------
    // Doc
    // ------------------------------------------------------------------

    private fun listBoards(boards: List<Board>, today: Long): ToolOutcome {
        val ids = boards.map { it.id }
        val array = JSONArray()
        boards.forEach { b ->
            array.put(
                JSONObject()
                    .put("id", shortId(b.id, ids))
                    .put("name", b.name)
                    .put("repeat_daily", b.repeatDaily)
                    .put("color", b.accent)
                    .put("todo", b.tasks.count { it.status == TaskStatus.TODO })
                    .put("doing", b.tasks.count { it.status == TaskStatus.DOING })
                    .put("done", b.tasks.count { it.status == TaskStatus.DONE })
            )
        }
        val result = JSONObject().put("today", iso(today)).put("boards", array)
        return ToolOutcome(boards, result.toString())
    }

    private fun listTasks(input: Map<String, Any?>, boards: List<Board>): ToolOutcome {
        val boardFilter = input.string("board_id")?.let { resolveBoard(it, boards) }
        val status = input.string("status")?.let { parseStatus(it) }
        val from = input.string("from_date")?.let { parseDate(it, "from_date") }
        val to = input.string("to_date")?.let { parseDate(it, "to_date") }
        val query = input.string("query")?.lowercase()

        val allTaskIds = boards.flatMap { b -> b.tasks.map { it.id } }
        val boardIds = boards.map { it.id }
        val matches = ArrayList<Pair<Board, Task>>()
        boards.forEach { board ->
            if (boardFilter != null && board.id != boardFilter.id) return@forEach
            board.tasks.forEach { task ->
                if (status != null && task.status != status) return@forEach
                if (query != null && !task.title.lowercase().contains(query) &&
                    !task.note.lowercase().contains(query)
                ) {
                    return@forEach
                }
                if ((from != null || to != null) && !inRange(task, board.repeatDaily, from, to)) return@forEach
                matches.add(board to task)
            }
        }
        val array = JSONArray()
        matches.take(MAX_LISTED).forEach { (board, task) ->
            array.put(taskJson(task, board, allTaskIds, boardIds))
        }
        val result = JSONObject()
            .put("total", matches.size)
            .put("tasks", array)
        if (matches.size > MAX_LISTED) result.put("truncated", true)
        return ToolOutcome(boards, result.toString())
    }

    private fun inRange(task: Task, repeatDaily: Boolean, from: Long?, to: Long?): Boolean {
        val lo = from ?: Long.MIN_VALUE
        val hi = to ?: Long.MAX_VALUE
        if (repeatDaily) {
            val end = task.dueDate ?: Long.MAX_VALUE
            return task.startDate <= hi && end >= lo
        }
        val startIn = task.startDate in lo..hi
        val dueIn = task.dueDate?.let { it in lo..hi } ?: false
        return startIn || dueIn
    }

    // ------------------------------------------------------------------
    // Danh sach
    // ------------------------------------------------------------------

    private fun createBoard(input: Map<String, Any?>, boards: List<Board>, today: Long, nowMillis: Long): ToolOutcome {
        val name = input.string("name")?.take(80) ?: throw ToolInputException("Thiếu tên danh sách (name).")
        val repeat = input.bool("repeat_daily") ?: false
        val color = input.int("color")?.also {
            if (it !in 0..6) throw ToolInputException("color phải từ 0 đến 6.")
        } ?: (boards.size % 7)
        val board = Board(
            name = name,
            accent = color,
            createdAt = nowMillis,
            repeatDaily = repeat,
            lastResetDay = today
        )
        val updated = boards + board
        val result = JSONObject().put("ok", true).put("board", JSONObject().put("id", board.id).put("name", name))
        val text = "Đã tạo danh sách “$name”" + if (repeat) " (lặp lại mỗi ngày)" else ""
        return ToolOutcome(updated, result.toString(), notes = listOf(ActionNote(text, board.id)))
    }

    private fun updateBoard(input: Map<String, Any?>, boards: List<Board>, today: Long): ToolOutcome {
        val board = resolveBoard(input.requireString("board_id"), boards)
        var next = board
        val changes = ArrayList<String>()
        input.string("name")?.take(80)?.let {
            next = next.copy(name = it)
            changes += "đổi tên thành “$it”"
        }
        input.int("color")?.let {
            if (it !in 0..6) throw ToolInputException("color phải từ 0 đến 6.")
            next = next.copy(accent = it)
            changes += "đổi màu"
        }
        input.bool("repeat_daily")?.let {
            if (it != board.repeatDaily) {
                next = next.copy(repeatDaily = it, lastResetDay = today)
                changes += if (it) "bật lặp lại mỗi ngày" else "tắt lặp lại mỗi ngày"
            }
        }
        if (changes.isEmpty()) {
            return ToolOutcome(boards, JSONObject().put("ok", true).put("changed", false).toString())
        }
        val updated = boards.map { if (it.id == board.id) next else it }
        return ToolOutcome(
            updated,
            JSONObject().put("ok", true).put("changed", true).toString(),
            notes = listOf(ActionNote("“${board.name}”: " + changes.joinToString(", "), board.id))
        )
    }

    private fun deleteBoard(input: Map<String, Any?>, boards: List<Board>): ToolOutcome {
        val board = resolveBoard(input.requireString("board_id"), boards)
        val updated = boards.filterNot { it.id == board.id }
        return ToolOutcome(
            updated,
            JSONObject().put("ok", true).put("deleted_tasks", board.tasks.size).toString(),
            notes = listOf(ActionNote("Đã xoá danh sách “${board.name}” (${board.tasks.size} việc)"))
        )
    }

    // ------------------------------------------------------------------
    // Viec
    // ------------------------------------------------------------------

    private fun addTasks(input: Map<String, Any?>, boards: List<Board>, today: Long, nowMillis: Long): ToolOutcome {
        val board = resolveBoard(input.requireString("board_id"), boards)
        val raw = input["tasks"] as? List<*> ?: throw ToolInputException("tasks phải là một mảng các việc.")
        if (raw.isEmpty()) throw ToolInputException("tasks đang rỗng.")
        if (raw.size > 200) throw ToolInputException("Mỗi lần chỉ thêm tối đa 200 việc.")

        val problems = ArrayList<String>()
        val created = ArrayList<Task>()
        raw.forEachIndexed { index, item ->
            @Suppress("UNCHECKED_CAST")
            val map = item as? Map<String, Any?>
            if (map == null) {
                problems += "Việc #${index + 1}: không phải object."
                return@forEachIndexed
            }
            try {
                created += buildTask(map, today, nowMillis + index)
            } catch (e: ToolInputException) {
                problems += "Việc #${index + 1}: ${e.message}"
            }
        }
        if (problems.isNotEmpty()) {
            throw ToolInputException("Chưa thêm việc nào. Lỗi: " + problems.joinToString(" "))
        }

        val updated = boards.map { b ->
            if (b.id == board.id) b.copy(tasks = regroup(b.tasks + created)) else b
        }
        val allIds = updated.flatMap { b -> b.tasks.map { it.id } }
        val array = JSONArray()
        created.forEach { t ->
            array.put(
                JSONObject()
                    .put("id", shortId(t.id, allIds))
                    .put("title", t.title)
                    .put("start_date", iso(t.startDate))
                    .apply { t.startMinute?.let { put("start_time", formatMinuteOfDay(it)) } }
            )
        }
        val names = created.take(4).joinToString(", ") { "“${it.title}”" } +
            if (created.size > 4) " và ${created.size - 4} việc khác" else ""
        val note = if (created.size == 1) {
            ActionNote("Đã thêm $names vào “${board.name}”", board.id, created.first().id)
        } else {
            ActionNote("Đã thêm ${created.size} việc vào “${board.name}”: $names", board.id)
        }
        return ToolOutcome(
            updated,
            JSONObject().put("ok", true).put("created", array).toString(),
            notes = listOf(note)
        )
    }

    private fun buildTask(map: Map<String, Any?>, today: Long, createdAt: Long): Task {
        val title = map.string("title") ?: throw ToolInputException("thiếu title.")
        val start = map.string("start_time")?.let { parseTime(it, "start_time") }
        val end = map.string("end_time")?.let { parseTime(it, "end_time") }
        val remind = map.int("remind_before_minutes")
        validateTimes(start, end, remind)
        val status = map.string("status")?.let { parseStatus(it) } ?: TaskStatus.TODO
        return Task(
            id = UUID.randomUUID().toString(),
            title = title.take(140),
            note = map.string("note")?.take(2000).orEmpty(),
            status = status,
            priority = map.string("priority")?.let { parsePriority(it) } ?: Priority.NORMAL,
            startDate = map.string("start_date")?.let { parseDate(it, "start_date") } ?: today,
            dueDate = map.string("due_date")?.let { parseDate(it, "due_date") },
            createdAt = createdAt,
            updatedAt = createdAt,
            completedAt = if (status == TaskStatus.DONE) createdAt else null,
            startMinute = start,
            endMinute = end,
            remindBefore = remind
        ).normalizedTimes()
    }

    private fun updateTask(input: Map<String, Any?>, boards: List<Board>, nowMillis: Long): ToolOutcome {
        val (board, task) = resolveTask(input.requireString("task_id"), boards)
        var next = task
        val changes = ArrayList<String>()

        input.string("title")?.let {
            next = next.copy(title = it.take(140))
            changes += "tên"
        }
        if (input.containsKey("note")) {
            next = next.copy(note = input.string("note")?.take(2000).orEmpty())
            changes += "ghi chú"
        }
        input.string("status")?.let {
            val status = parseStatus(it)
            if (status != task.status) {
                next = next.copy(
                    status = status,
                    completedAt = if (status == TaskStatus.DONE) task.completedAt ?: nowMillis else null
                )
                changes += "trạng thái → ${status.label.lowercase()}"
            }
        }
        input.string("priority")?.let {
            next = next.copy(priority = parsePriority(it))
            changes += "ưu tiên"
        }
        input.string("start_date")?.let {
            next = next.copy(startDate = parseDate(it, "start_date"))
            changes += "ngày"
        }
        if (input.containsKey("due_date")) {
            next = next.copy(dueDate = input.string("due_date")?.let { parseDate(it, "due_date") })
            changes += "hạn"
        }
        if (input.containsKey("start_time")) {
            val start = input.string("start_time")?.let { parseTime(it, "start_time") }
            next = if (start == null) {
                next.copy(startMinute = null, endMinute = null, remindBefore = null)
            } else {
                next.copy(startMinute = start)
            }
            changes += "giờ"
        }
        if (input.containsKey("end_time")) {
            next = next.copy(endMinute = input.string("end_time")?.let { parseTime(it, "end_time") })
            if ("giờ" !in changes) changes += "giờ"
        }
        if (input.containsKey("remind_before_minutes")) {
            next = next.copy(remindBefore = input.int("remind_before_minutes"))
            changes += "nhắc nhở"
        }
        validateTimes(next.startMinute, next.endMinute, next.remindBefore)

        val target = input.string("move_to_board_id")?.let { resolveBoard(it, boards) }
        val moving = target != null && target.id != board.id
        if (moving) changes += "chuyển sang “${target!!.name}”"

        if (changes.isEmpty()) {
            return ToolOutcome(boards, JSONObject().put("ok", true).put("changed", false).toString())
        }
        next = next.copy(updatedAt = nowMillis).normalizedTimes()

        val updated = boards.map { b ->
            when {
                moving && b.id == board.id -> b.copy(tasks = b.tasks.filterNot { it.id == task.id })
                moving && b.id == target!!.id -> b.copy(tasks = regroup(b.tasks + next))
                !moving && b.id == board.id -> {
                    val statusChanged = next.status != task.status
                    val tasks = if (statusChanged) {
                        // Doi trang thai: viec xuong cuoi nhom moi (giong khi bam vong tron trang thai).
                        regroup(b.tasks.filterNot { it.id == task.id } + next)
                    } else {
                        b.tasks.map { if (it.id == task.id) next else it }
                    }
                    b.copy(tasks = tasks)
                }
                else -> b
            }
        }
        val owner = if (moving) target!! else board
        return ToolOutcome(
            updated,
            JSONObject().put("ok", true).put("changed", true).toString(),
            notes = listOf(ActionNote("Đã sửa “${next.title}”: " + changes.joinToString(", "), owner.id, task.id))
        )
    }

    private fun deleteTasks(input: Map<String, Any?>, boards: List<Board>): ToolOutcome {
        val raw = input["task_ids"] as? List<*> ?: throw ToolInputException("task_ids phải là một mảng.")
        if (raw.isEmpty()) throw ToolInputException("task_ids đang rỗng.")
        val targets = raw.map { id ->
            resolveTask(id?.toString() ?: throw ToolInputException("Có id rỗng."), boards).second
        }
        val ids = targets.map { it.id }.toHashSet()
        val updated = boards.map { b ->
            if (b.tasks.any { it.id in ids }) b.copy(tasks = b.tasks.filterNot { it.id in ids }) else b
        }
        val names = targets.take(4).joinToString(", ") { "“${it.title}”" } +
            if (targets.size > 4) " và ${targets.size - 4} việc khác" else ""
        return ToolOutcome(
            updated,
            JSONObject().put("ok", true).put("deleted", ids.size).toString(),
            notes = listOf(ActionNote("Đã xoá ${ids.size} việc: $names"))
        )
    }

    // ------------------------------------------------------------------
    // Tien ich
    // ------------------------------------------------------------------

    private class ToolInputException(message: String) : Exception(message)

    private fun error(boards: List<Board>, message: String): ToolOutcome =
        ToolOutcome(boards, JSONObject().put("error", message).toString(), isError = true)

    /** Giu cac viec xep theo nhom trang thai (Chua lam, Dang lam, Da lam), on dinh thu tu. */
    private fun regroup(tasks: List<Task>): List<Task> = tasks.sortedBy { it.status.ordinal }

    private fun validateTimes(start: Int?, end: Int?, remind: Int?) {
        if (end != null && start == null) throw ToolInputException("end_time cần có start_time.")
        if (start != null && end != null && end <= start) {
            throw ToolInputException("end_time (${formatMinuteOfDay(end)}) phải sau start_time (${formatMinuteOfDay(start)}).")
        }
        if (remind != null) {
            if (start == null) throw ToolInputException("remind_before_minutes cần có start_time.")
            if (remind !in 0..(7 * 1440)) throw ToolInputException("remind_before_minutes phải từ 0 đến 10080.")
        }
    }

    private fun taskJson(task: Task, board: Board, allTaskIds: List<String>, boardIds: List<String>): JSONObject {
        val o = JSONObject()
            .put("id", shortId(task.id, allTaskIds))
            .put("board_id", shortId(board.id, boardIds))
            .put("board", board.name)
            .put("title", task.title)
            .put("status", task.status.id)
            .put("start_date", iso(task.startDate))
        if (task.priority != Priority.NORMAL) o.put("priority", task.priority.id)
        task.dueDate?.let { o.put("due_date", iso(it)) }
        task.startMinute?.let { o.put("start_time", formatMinuteOfDay(it)) }
        task.endMinute?.let { o.put("end_time", formatMinuteOfDay(it)) }
        task.remindBefore?.let { o.put("remind_before_minutes", it) }
        if (board.repeatDaily) o.put("repeat_daily", true)
        if (task.note.isNotBlank()) o.put("note", task.note.take(300))
        return o
    }

    /** Id rut gon 8 ky tu cho de doc; neu trung thi dung id day du. */
    private fun shortId(id: String, all: List<String>): String {
        val prefix = id.take(8)
        return if (all.count { it.startsWith(prefix) } <= 1) prefix else id
    }

    private fun resolveBoard(key: String, boards: List<Board>): Board {
        val k = key.trim()
        boards.firstOrNull { it.id == k }?.let { return it }
        if (k.length >= 6) {
            val byPrefix = boards.filter { it.id.startsWith(k) }
            if (byPrefix.size == 1) return byPrefix.first()
        }
        val byName = boards.filter { it.name.equals(k, ignoreCase = true) }
        if (byName.size == 1) return byName.first()
        throw ToolInputException("Không tìm thấy danh sách \"$k\". Hãy gọi list_boards để lấy id đúng.")
    }

    private fun resolveTask(key: String, boards: List<Board>): Pair<Board, Task> {
        val k = key.trim()
        boards.forEach { b -> b.tasks.firstOrNull { it.id == k }?.let { return b to it } }
        if (k.length >= 6) {
            val matches = boards.flatMap { b -> b.tasks.filter { it.id.startsWith(k) }.map { b to it } }
            if (matches.size == 1) return matches.first()
        }
        throw ToolInputException("Không tìm thấy việc có id \"$k\". Hãy gọi list_tasks để lấy id đúng.")
    }

    private fun iso(day: Long): String = LocalDate.ofEpochDay(day).format(ISO)

    private fun parseDate(text: String, field: String): Long {
        val t = text.trim()
        runCatching { return LocalDate.parse(t, ISO).toEpochDay() }
        // Chap nhan ca dang 22/02/2026.
        val parts = t.split("/", "-", ".")
        if (parts.size == 3) {
            val d = parts[0].toIntOrNull()
            val m = parts[1].toIntOrNull()
            val y = parts[2].toIntOrNull()
            if (d != null && m != null && y != null) {
                runCatching { return LocalDate.of(y, m, d).toEpochDay() }
            }
        }
        throw ToolInputException("$field \"$text\" không phải ngày hợp lệ (cần YYYY-MM-DD).")
    }

    private fun parseTime(text: String, field: String): Int {
        val minute = parseMinuteOfDay(text)
            ?: throw ToolInputException("$field \"$text\" không phải giờ hợp lệ (cần HH:MM).")
        return minute.coerceIn(0, MINUTES_PER_DAY - 1)
    }

    private fun parseStatus(text: String): TaskStatus = when (text.trim().lowercase()) {
        "todo", "to_do", "chưa làm", "chua lam" -> TaskStatus.TODO
        "doing", "in_progress", "đang làm", "dang lam" -> TaskStatus.DOING
        "done", "completed", "đã làm", "da lam", "xong", "đã xong" -> TaskStatus.DONE
        else -> throw ToolInputException("status \"$text\" không hợp lệ (todo, doing, done).")
    }

    private fun parsePriority(text: String): Priority = when (text.trim().lowercase()) {
        "low", "thấp" -> Priority.LOW
        "normal", "bình thường", "trung bình" -> Priority.NORMAL
        "high", "cao" -> Priority.HIGH
        "urgent", "khẩn cấp", "gấp" -> Priority.URGENT
        else -> throw ToolInputException("priority \"$text\" không hợp lệ (low, normal, high, urgent).")
    }

    private fun Map<String, Any?>.string(key: String): String? =
        (this[key] as? Any)?.toString()?.trim()?.takeIf { it.isNotEmpty() && it != "null" }

    private fun Map<String, Any?>.requireString(key: String): String =
        string(key) ?: throw ToolInputException("Thiếu $key.")

    private fun Map<String, Any?>.bool(key: String): Boolean? = when (val v = this[key]) {
        is Boolean -> v
        is String -> v.equals("true", ignoreCase = true)
        else -> null
    }

    private fun Map<String, Any?>.int(key: String): Int? = when (val v = this[key]) {
        is Number -> v.toInt()
        is String -> v.trim().toIntOrNull() ?: throw ToolInputException("$key phải là số nguyên.")
        else -> null
    }
}

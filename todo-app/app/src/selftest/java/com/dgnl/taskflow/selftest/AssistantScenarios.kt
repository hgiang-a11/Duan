package com.dgnl.taskflow.selftest

import android.content.Context
import android.net.Uri
import com.dgnl.taskflow.assistant.AssistantController
import com.dgnl.taskflow.assistant.AssistantModel
import com.dgnl.taskflow.assistant.ChatEntry
import com.dgnl.taskflow.assistant.TaskTools
import com.dgnl.taskflow.data.TaskRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Tu kiem tra tro ly Claude tu dau den cuoi bang [FakeClaudeServer]: dung that thu vien
 * anthropic-java (tao yeu cau, doc cau tra loi, vong lap cong cu, bao loi) ma khong can
 * mang hay khoa API that. Chay duoc ca tren may ao Android lan tren may tinh.
 */
class AssistantScenarios(
    private val context: Context,
    private val scope: CoroutineScope,
    private val log: (String) -> Unit,
    /** Anh gui kem o kich ban dau (null = khong gui anh). */
    private val imageUri: Uri? = null
) {

    /** Khoa gia, chi dung voi may chu gia. */
    private val apiKey = "selftest-fake-key"

    suspend fun runAll(): String {
        val started = System.currentTimeMillis()
        val details = ArrayList<String>()
        details += toolLoop()
        details += authError()
        details += refusalAndHistory()
        details += networkErrorMerges()
        details += haikuWithoutFallbacks()
        return details.joinToString("; ") + "; total=${System.currentTimeMillis() - started}ms"
    }

    // ------------------------------------------------------------------
    // Kich ban
    // ------------------------------------------------------------------

    /** Claude tao danh sach, them 2 viec, liet ke, roi tra loi. Kiem tra ca noi dung gui di. */
    private suspend fun toolLoop(): String {
        val repo = freshRepository("selftest-loop.json")
        val server = FakeClaudeServer(
            listOf(
                ok(
                    message(
                        "msg_1", "tool_use",
                        thinking("sig-1"),
                        text("Mình tạo danh sách trước nhé."),
                        toolUse("toolu_1", TaskTools.CREATE_BOARD, JSONObject().put("name", "Kiểm tra").put("repeat_daily", true))
                    )
                ),
                ok(
                    message(
                        "msg_2", "tool_use",
                        toolUse(
                            "toolu_2", TaskTools.ADD_TASKS,
                            JSONObject()
                                .put("board_id", "Kiểm tra")
                                .put(
                                    "tasks",
                                    JSONArray()
                                        .put(
                                            JSONObject()
                                                .put("title", "Học bài")
                                                .put("start_time", "07:00")
                                                .put("end_time", "08:00")
                                                .put("remind_before_minutes", 10)
                                                .put("note", "Phòng: 2A08")
                                        )
                                        .put(JSONObject().put("title", "Tập thể dục").put("start_time", "06:15").put("end_time", "06:45"))
                                )
                        ),
                        toolUse("toolu_3", TaskTools.LIST_BOARDS, JSONObject())
                    )
                ),
                ok(message("msg_3", "end_turn", text("Xong rồi! Mình đã thêm 2 việc vào danh sách **Kiểm tra**.")))
            )
        )
        server.use {
            val controller = controller(repo, server)
            controller.sendAndWait("Tạo danh sách Kiểm tra lặp lại mỗi ngày", listOfNotNull(imageUri))
            server.failure?.let { throw AssertionError("may chu gia loi", it) }

            val entries = controller.entries.value
            val errors = entries.filterIsInstance<ChatEntry.Error>()
            check(errors.isEmpty(), "co loi: ${errors.map { it.text }}")
            check(server.recorded.size == 3, "can 3 yeu cau, co ${server.recorded.size}")

            // --- Yeu cau 1 ---
            val first = server.recorded[0]
            check(first.method == "POST" && first.path.startsWith("/v1/messages"), "duong dan: ${first.method} ${first.path}")
            // Thu vien gui khoa API qua header Authorization (Bearer) hoac x-api-key.
            val keySent = first.headers["authorization"] == "Bearer $apiKey" || first.headers["x-api-key"] == apiKey
            check(keySent, "khoa API khong duoc gui kem: ${first.headers.keys}")
            check(first.headers["anthropic-version"] != null, "thieu anthropic-version")
            val beta = first.headers["anthropic-beta"].orEmpty()
            check(beta.contains("server-side-fallback-2026-07-01"), "anthropic-beta: '$beta'")
            val body1 = JSONObject(first.body)
            check(body1.getString("model") == AssistantModel.OPUS.id, "model: ${body1.opt("model")}")
            check(body1.getInt("max_tokens") == 16_000, "max_tokens")
            check(body1.getJSONObject("thinking").getString("type") == "adaptive", "thinking: ${body1.opt("thinking")}")
            check(body1.getJSONObject("output_config").getString("effort") == "medium", "effort: ${body1.opt("output_config")}")
            val fallbacks = body1.opt("fallbacks")
            check(fallbacks != null, "thieu fallbacks")
            check(body1.optString("system").contains("TaskFlow"), "thieu system prompt")
            val tools = body1.getJSONArray("tools")
            check(tools.length() == TaskTools.specs.size, "so cong cu: ${tools.length()}")
            for (i in 0 until tools.length()) {
                val tool = tools.getJSONObject(i)
                val schema = tool.getJSONObject("input_schema")
                check(schema.optString("type") == "object", "input_schema.type cua ${tool.optString("name")}: ${schema.opt("type")}")
            }
            val messages1 = body1.getJSONArray("messages")
            check(messages1.length() == 1, "so tin nhan yeu cau 1: ${messages1.length()}")
            val userContent = messages1.getJSONObject(0).getJSONArray("content")
            check(blocks(userContent).any { it.optString("type") == "text" && it.optString("text").contains("Kiểm tra") }, "thieu khoi chu")
            if (imageUri != null) {
                val image = blocks(userContent).firstOrNull { it.optString("type") == "image" }
                    ?: throw AssertionError("thieu khoi anh")
                val source = image.getJSONObject("source")
                check(source.optString("type") == "base64", "anh khong phai base64")
                check(source.optString("media_type") == "image/jpeg", "media_type: ${source.opt("media_type")}")
                check(source.optString("data").length > 100, "du lieu anh qua ngan")
            }

            // --- Yeu cau 2: gui lai khoi suy nghi + ket qua cong cu ---
            val messages2 = JSONObject(server.recorded[1].body).getJSONArray("messages")
            check(messages2.length() == 3, "so tin nhan yeu cau 2: ${messages2.length()}")
            val assistant = messages2.getJSONObject(1)
            check(assistant.getString("role") == "assistant", "tin nhan 2 khong phai assistant")
            val assistantBlocks = blocks(assistant.getJSONArray("content"))
            check(assistantBlocks.any { it.optString("type") == "thinking" && it.optString("signature") == "sig-1" }, "khong gui lai khoi suy nghi")
            check(assistantBlocks.any { it.optString("type") == "tool_use" && it.optString("id") == "toolu_1" }, "khong gui lai tool_use")
            val results2 = blocks(messages2.getJSONObject(2).getJSONArray("content"))
            check(results2.size == 1 && results2[0].optString("type") == "tool_result", "ket qua cong cu 1: $results2")
            check(results2[0].optString("tool_use_id") == "toolu_1", "tool_use_id 1")
            check(!results2[0].optBoolean("is_error", false), "create_board bi loi: ${results2[0]}")
            check(results2[0].opt("content").toString().contains("\"ok\":true"), "noi dung ket qua 1: ${results2[0].opt("content")}")

            // --- Yeu cau 3: hai ket qua trong cung mot tin nhan ---
            val messages3 = JSONObject(server.recorded[2].body).getJSONArray("messages")
            check(messages3.length() == 5, "so tin nhan yeu cau 3: ${messages3.length()}")
            val results3 = blocks(messages3.getJSONObject(4).getJSONArray("content"))
            check(results3.map { it.optString("tool_use_id") } == listOf("toolu_2", "toolu_3"), "ket qua cong cu 2,3: $results3")
            check(results3.none { it.optBoolean("is_error", false) }, "cong cu 2/3 bi loi: $results3")

            // --- Du lieu that su da doi ---
            val board = repo.state.value.boards.singleOrNull { it.name == "Kiểm tra" }
                ?: throw AssertionError("khong thay danh sach Kiem tra")
            check(board.repeatDaily, "danh sach khong lap lai moi ngay")
            check(board.tasks.size == 2, "so viec: ${board.tasks.size}")
            val study = board.tasks.first { it.title == "Học bài" }
            check(study.startMinute == 420 && study.endMinute == 480 && study.remindBefore == 10, "gio viec: $study")
            check(study.note == "Phòng: 2A08", "ghi chu: ${study.note}")

            // --- Khung chat ---
            val replies = entries.filterIsInstance<ChatEntry.Assistant>().map { it.text }
            check(replies.size == 2 && replies.last().startsWith("Xong rồi!"), "tra loi: $replies")
            check(entries.filterIsInstance<ChatEntry.Action>().size == 2, "so dong thao tac")
            val undo = controller.undo.value ?: throw AssertionError("khong co nut hoan tac")
            check(undo.changes == 2, "so thay doi: ${undo.changes}")
            check(controller.undoLastTurn(), "hoan tac that bai")
            check(repo.state.value.boards.none { it.name == "Kiểm tra" }, "hoan tac khong xoa danh sach")
            return "toolLoop ok (fallbacks=$fallbacks, beta=$beta, image=${imageUri != null})"
        }
    }

    /** Khoa sai -> bao loi de hieu bang tieng Viet. */
    private suspend fun authError(): String {
        val repo = freshRepository("selftest-auth.json")
        val server = FakeClaudeServer(
            listOf(FakeClaudeServer.Reply(401, """{"type":"error","error":{"type":"authentication_error","message":"invalid x-api-key"}}"""))
        )
        server.use {
            val controller = controller(repo, server)
            controller.sendAndWait("Xin chào")
            val last = controller.entries.value.last()
            check(last is ChatEntry.Error && last.text.startsWith("Khoá API không đúng"), "loi 401: $last")
            check(server.recorded.size == 1, "401 khong duoc thu lai, co ${server.recorded.size} yeu cau")
        }
        return "auth ok"
    }

    /** Bi tu choi -> bao ly do, va luot do bi bo khoi lich su. */
    private suspend fun refusalAndHistory(): String {
        val repo = freshRepository("selftest-refusal.json")
        val refusal = JSONObject(message("msg_r", "refusal"))
            .put("stop_details", JSONObject().put("type", "refusal").put("category", "cyber").put("explanation", "Thử nghiệm từ chối"))
            .toString()
        val server = FakeClaudeServer(listOf(ok(refusal), ok(message("msg_ok", "end_turn", text("Chào bạn!")))))
        server.use {
            val controller = controller(repo, server)
            controller.sendAndWait("Yêu cầu A")
            val last = controller.entries.value.last()
            check(last is ChatEntry.Error && last.text.contains("từ chối") && last.text.contains("Thử nghiệm từ chối"), "tu choi: $last")
            controller.sendAndWait("Yêu cầu B")
            val reply = controller.entries.value.last()
            check(reply is ChatEntry.Assistant && reply.text == "Chào bạn!", "tra loi sau tu choi: $reply")
            val messages = JSONObject(server.recorded[1].body).getJSONArray("messages")
            check(messages.length() == 1, "luot bi tu choi chua bi bo: ${messages.length()} tin nhan")
        }
        return "refusal ok"
    }

    /** Mat mang -> bao loi; tin nhan sau duoc gop vao tin nhan chua tra loi (khong co 2 tin nguoi dung lien tiep). */
    private suspend fun networkErrorMerges(): String {
        val repo = freshRepository("selftest-network.json")
        val server = FakeClaudeServer(listOf(ok(message("msg_n", "end_turn", text("Đã nhận."))))).apply { dropping = true }
        server.use {
            val controller = controller(repo, server)
            controller.sendAndWait("Tin thứ nhất")
            val error = controller.entries.value.last()
            check(error is ChatEntry.Error && error.text.startsWith("Không kết nối được"), "loi mang: $error")
            server.dropping = false
            controller.sendAndWait("Tin thứ hai")
            val reply = controller.entries.value.last()
            check(reply is ChatEntry.Assistant && reply.text == "Đã nhận.", "tra loi sau loi mang: $reply")
            val body = JSONObject(server.recorded.last().body)
            val messages = body.getJSONArray("messages")
            check(messages.length() == 1, "khong gop tin nhan: ${messages.length()}")
            val texts = blocks(messages.getJSONObject(0).getJSONArray("content")).filter { it.optString("type") == "text" }
            check(texts.size == 2, "so khoi chu sau khi gop: ${texts.size}")
        }
        return "network ok (${server.recorded.size} requests)"
    }

    /** Claude Haiku: khong gui fallbacks (may chu khong ho tro cho Haiku). */
    private suspend fun haikuWithoutFallbacks(): String {
        val repo = freshRepository("selftest-haiku.json")
        val server = FakeClaudeServer(listOf(ok(message("msg_h", "end_turn", text("OK")))))
        server.use {
            val controller = controller(repo, server)
            controller.setModel(AssistantModel.HAIKU)
            controller.sendAndWait("Chào")
            val request = server.recorded.single()
            val body = JSONObject(request.body)
            check(body.getString("model") == AssistantModel.HAIKU.id, "model haiku: ${body.opt("model")}")
            check(!body.has("fallbacks"), "Haiku khong duoc gui fallbacks")
            check(request.headers["anthropic-beta"]?.contains("server-side-fallback") != true, "Haiku khong duoc gui beta fallback")
            val reply = controller.entries.value.last()
            check(reply is ChatEntry.Assistant && reply.text == "OK", "tra loi haiku: $reply")
        }
        return "haiku ok"
    }

    // ------------------------------------------------------------------
    // Tien ich
    // ------------------------------------------------------------------

    private suspend fun freshRepository(name: String): TaskRepository {
        File(context.filesDir, name).delete()
        val repo = TaskRepository(context, scope, name)
        withTimeout(10_000) { repo.awaitLoaded() }
        return repo
    }

    private fun controller(repo: TaskRepository, server: FakeClaudeServer): AssistantController =
        AssistantController(context, repo, scope, baseUrlOverride = server.baseUrl, store = null).also {
            it.testApiKey = apiKey
        }

    private suspend fun AssistantController.sendAndWait(text: String, images: List<Uri> = emptyList()) {
        log("send: $text")
        send(text, images)
        withTimeout(120_000) { busy.first { !it } }
    }

    private fun check(condition: Boolean, message: String) {
        if (!condition) throw AssertionError(message)
    }

    private fun blocks(array: JSONArray): List<JSONObject> = (0 until array.length()).map { array.getJSONObject(it) }

    private fun ok(body: String) = FakeClaudeServer.Reply(200, body)

    private fun message(id: String, stopReason: String, vararg content: JSONObject): String {
        val array = JSONArray()
        content.forEach { array.put(it) }
        return JSONObject()
            .put("id", id)
            .put("type", "message")
            .put("role", "assistant")
            .put("model", AssistantModel.OPUS.id)
            .put("content", array)
            .put("stop_reason", stopReason)
            .put("stop_sequence", JSONObject.NULL)
            .put("usage", JSONObject().put("input_tokens", 12).put("output_tokens", 34))
            .toString()
    }

    private fun text(value: String) = JSONObject().put("type", "text").put("text", value)

    private fun thinking(signature: String) =
        JSONObject().put("type", "thinking").put("thinking", "").put("signature", signature)

    private fun toolUse(id: String, name: String, input: JSONObject) =
        JSONObject().put("type", "tool_use").put("id", id).put("name", name).put("input", input)
}

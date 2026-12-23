package vn.hethong.app

import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.hethong.app.ui.ReadDish
import vn.hethong.core.Served

/** Hỏi một máy chủ giả đặt ngay trên máy, không gọi ra ngoài và không cần khóa thật. */
class ClaudeDeskTest {
    private val socket = ServerSocket(0, 8, InetAddress.getLoopbackAddress())
    private val asked = CopyOnWriteArrayList<String>()
    private var status = "200 OK"
    private var body = ""

    private val server = thread(isDaemon = true) {
        while (!socket.isClosed) {
            val link = runCatching { socket.accept() }.getOrNull() ?: break
            link.use {
                val input = it.getInputStream()
                val head = StringBuilder()
                while (!head.endsWith("\r\n\r\n")) head.append(input.read().toChar())
                val size = Regex("(?i)content-length: (\\d+)").find(head)?.groupValues?.get(1)?.toInt() ?: 0
                asked += head.toString() + String(input.readNBytes(size))
                val bytes = body.toByteArray()
                it.getOutputStream().apply { write("HTTP/1.1 $status\r\ncontent-type: application/json\r\ncontent-length: ${bytes.size}\r\nconnection: close\r\n\r\n".toByteArray()); write(bytes); flush() }
            }
        }
    }

    @After
    fun close() = socket.close()

    private fun desk() = ClaudeDesk("khoa-gia", "http://127.0.0.1:${socket.localPort}")
    private fun said(word: String, got: Served<*>) = (got as Served.No).why.let { assertTrue("cần có chữ \"$word\" nhưng nhận được: $it", word in it) }

    private fun reply(text: String, stop: String = "end_turn") {
        val quoted = text.replace("\"", "\\\"")
        body = """{"id":"msg_1","type":"message","role":"assistant","model":"claude-haiku-5-5","content":[{"type":"thinking","thinking":"","signature":"x"},{"type":"text","text":"$quoted"}],""" +
            """"stop_reason":"$stop","stop_sequence":null,"usage":{"input_tokens":10,"output_tokens":5}}"""
    }

    private fun model(id: String, name: String, day: String) =
        """{"type":"model","id":"$id","display_name":"$name","created_at":"${day}T00:00:00Z"}"""

    @Test
    fun `chọn Haiku mới nhất mà khóa dùng được`() {
        body = """{"data":[${model("claude-opus-5-6", "Claude Opus 5.6", "2026-12-01")},${model("claude-haiku-4-5", "Claude Haiku 4.5", "2025-10-01")},${model("claude-haiku-5-5", "Claude Haiku 5.5", "2026-09-01")}],"has_more":false,"first_id":"a","last_id":"b"}"""
        val got = desk().newest() as Served.Yes
        assertEquals("claude-haiku-5-5", got.value.id())
        assertEquals("Claude Haiku 5.5", got.value.displayName())
        assertTrue(asked.single(), "khoa-gia" in asked.single())
    }

    @Test
    fun `đọc ảnh và lời kể thành danh sách món`() {
        reply("""{"mon":[{"ten":"Cơm trắng","luong":"2 chén","kcal":400,"co_dam":false},{"ten":"Trứng chiên","luong":"1 quả","kcal":95,"co_dam":true}]}""")
        val got = desk().readMeal(ClaudeDesk.HAIKU, "ăn thêm trứng", listOf(byteArrayOf(1, 2, 3)))
        assertEquals(Served.Yes(listOf(ReadDish("Cơm trắng", "2 chén", 400, false), ReadDish("Trứng chiên", "1 quả", 95, true))), got)
        val sent = asked.single()
        listOf("POST /v1/messages", "\"claude-haiku-5-5\"", "image/jpeg", "\"AQID\"", "ăn thêm trứng", "json_schema", "\"effort\":\"low\"", "\"additionalProperties\":false").forEach { assertTrue(it, it in sent) }
    }

    @Test
    fun `trả lời hỏng thì nói rõ lý do`() {
        reply("""{"mon":[]}""")
        said("Không thấy món", desk().readMeal(ClaudeDesk.HAIKU, "x", emptyList()))
        reply("xin lỗi")
        said("sai mẫu", desk().readMeal(ClaudeDesk.HAIKU, "x", emptyList()))
        reply("", "refusal")
        said("từ chối", desk().readMeal(ClaudeDesk.HAIKU, "x", emptyList()))
        reply("{", "max_tokens")
        said("dở dang", desk().readMeal(ClaudeDesk.HAIKU, "x", emptyList()))
    }

    @Test
    fun `khóa sai, hết tiền và mất mạng`() {
        fun fail(code: String, type: String, text: String) { status = code; body = """{"type":"error","error":{"type":"$type","message":"$text"}}""" }
        fail("401 Unauthorized", "authentication_error", "invalid x-api-key")
        said("Khóa không đúng", desk().newest())
        fail("400 Bad Request", "invalid_request_error", "Your credit balance is too low to access the Claude API")
        said("hết tiền", desk().newest())
        fail("404 Not Found", "not_found_error", "model")
        said("mô hình", desk().readMeal("claude-x", "x", emptyList()))
        val lost = desk()
        // Vừa đóng xong thì máy chủ giả vẫn có thể kịp trả lời thêm một lần, phải chờ nó dừng hẳn mới đúng là mất mạng.
        socket.close()
        server.join()
        said("mạng", lost.newest())
    }
}

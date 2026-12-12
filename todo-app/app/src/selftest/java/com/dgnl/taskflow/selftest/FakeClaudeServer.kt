package com.dgnl.taskflow.selftest

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import java.util.Locale

/**
 * May chu gia lap API cua Claude, chi nghe tren 127.0.0.1 (khong ra mang ngoai).
 * Tra lan luot cac cau tra loi soan san va ghi lai moi yeu cau de kiem tra.
 */
class FakeClaudeServer(responses: List<Reply>) : Closeable {

    /** [status] = -1: dong ket noi ma khong tra loi (gia lap mat mang). */
    data class Reply(val status: Int, val body: String = "")

    data class Recorded(val method: String, val path: String, val headers: Map<String, String>, val body: String)

    private val queue = ArrayDeque(responses)
    private val server = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))

    val recorded: MutableList<Recorded> = Collections.synchronizedList(ArrayList())
    val baseUrl: String get() = "http://127.0.0.1:${server.localPort}"

    @Volatile
    var failure: Throwable? = null
        private set

    /** Khi bat: moi yeu cau deu bi dong ket noi ngay (gia lap mat mang), khong dung cau tra loi nao. */
    @Volatile
    var dropping: Boolean = false

    private val worker = Thread({ loop() }, "fake-claude").apply {
        isDaemon = true
        start()
    }

    private fun loop() {
        while (!server.isClosed) {
            val socket = try {
                server.accept()
            } catch (e: IOException) {
                return
            }
            try {
                socket.use { handle(it) }
            } catch (e: Throwable) {
                failure = e
            }
        }
    }

    private fun handle(socket: Socket) {
        socket.soTimeout = 20_000
        val input = BufferedInputStream(socket.getInputStream())
        val requestLine = readLine(input) ?: return
        val headers = LinkedHashMap<String, String>()
        while (true) {
            val line = readLine(input) ?: break
            if (line.isEmpty()) break
            val colon = line.indexOf(':')
            if (colon > 0) headers[line.substring(0, colon).trim().lowercase(Locale.ROOT)] = line.substring(colon + 1).trim()
        }
        val body = if (headers["transfer-encoding"]?.contains("chunked", ignoreCase = true) == true) {
            readChunked(input)
        } else {
            readFixed(input, headers["content-length"]?.toIntOrNull() ?: 0)
        }
        val parts = requestLine.split(" ")
        recorded += Recorded(parts.getOrElse(0) { "" }, parts.getOrElse(1) { "" }, headers, String(body, Charsets.UTF_8))

        if (dropping) return // dong ket noi luon

        val reply = synchronized(queue) { queue.removeFirstOrNull() }
            ?: Reply(500, """{"type":"error","error":{"type":"api_error","message":"selftest: no more canned replies"}}""")
        if (reply.status < 0) return // dong ket noi luon

        val bytes = reply.body.toByteArray(Charsets.UTF_8)
        val reason = when (reply.status) {
            200 -> "OK"
            401 -> "Unauthorized"
            429 -> "Too Many Requests"
            else -> "Error"
        }
        val head = "HTTP/1.1 ${reply.status} $reason\r\n" +
            "Content-Type: application/json\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "request-id: req_selftest_${recorded.size}\r\n" +
            "x-should-retry: false\r\n" +
            "Connection: close\r\n\r\n"
        val out = socket.getOutputStream()
        out.write(head.toByteArray(Charsets.ISO_8859_1))
        out.write(bytes)
        out.flush()
    }

    private fun readLine(input: InputStream): String? {
        val buffer = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b < 0) return if (buffer.size() == 0) null else buffer.toString("ISO-8859-1")
            if (b == '\n'.code) {
                val text = buffer.toString("ISO-8859-1")
                return text.removeSuffix("\r")
            }
            buffer.write(b)
        }
    }

    private fun readFixed(input: InputStream, length: Int): ByteArray {
        val body = ByteArray(length)
        var read = 0
        while (read < length) {
            val n = input.read(body, read, length - read)
            if (n < 0) break
            read += n
        }
        return body
    }

    private fun readChunked(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        while (true) {
            val sizeLine = readLine(input) ?: break
            val size = sizeLine.substringBefore(';').trim().toIntOrNull(16) ?: break
            if (size == 0) {
                // Bo qua cac dong trailer cho toi dong trong.
                while (true) {
                    val trailer = readLine(input) ?: break
                    if (trailer.isEmpty()) break
                }
                break
            }
            out.write(readFixed(input, size))
            readLine(input) // CRLF sau moi khoi
        }
        return out.toByteArray()
    }

    override fun close() {
        runCatching { server.close() }
        runCatching { worker.join(2_000) }
    }
}

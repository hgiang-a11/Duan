package com.dgnl.taskflow.assistant

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.BadRequestException
import com.anthropic.errors.InternalServerException
import com.anthropic.errors.NotFoundException
import com.anthropic.errors.OverloadedException
import com.anthropic.errors.PermissionDeniedException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.models.beta.AnthropicBeta
import com.anthropic.models.beta.messages.BetaBase64ImageSource
import com.anthropic.models.beta.messages.BetaContentBlockParam
import com.anthropic.models.beta.messages.BetaImageBlockParam
import com.anthropic.models.beta.messages.BetaMessage
import com.anthropic.models.beta.messages.BetaMessageParam
import com.anthropic.models.beta.messages.BetaOutputConfig
import com.anthropic.models.beta.messages.BetaStopReason
import com.anthropic.models.beta.messages.BetaThinkingConfigAdaptive
import com.anthropic.models.beta.messages.BetaTool
import com.anthropic.models.beta.messages.BetaToolResultBlockParam
import com.anthropic.models.beta.messages.MessageCreateParams
import com.dgnl.taskflow.data.Board
import com.dgnl.taskflow.data.TaskRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.cancellation.CancellationException

/** Cac mau Claude nguoi dung co the chon (mac dinh: Opus 5.5). */
enum class AssistantModel(val id: String, val label: String, val hint: String, val serverFallbacks: Boolean) {
    OPUS("claude-opus-5-5", "Claude Opus 5.5", "Thông minh nhất (mặc định)", true),
    SONNET("claude-sonnet-5-5", "Claude Sonnet 5.5", "Nhanh hơn, rẻ hơn", true),
    HAIKU("claude-haiku-5-5", "Claude Haiku 5.5", "Nhanh và rẻ nhất", false);

    companion object {
        fun from(id: String?): AssistantModel = entries.firstOrNull { it.id == id } ?: OPUS
    }
}

/** Mot dong trong khung chat. */
sealed interface ChatEntry {
    val id: Long

    data class User(override val id: Long, val text: String, val images: List<Uri>) : ChatEntry
    data class Assistant(override val id: Long, val text: String) : ChatEntry
    data class Action(override val id: Long, val note: ActionNote) : ChatEntry
    data class Error(override val id: Long, val text: String) : ChatEntry
    data class Notice(override val id: Long, val text: String) : ChatEntry
}

/** Nut "Hoàn tác" cho luot gan nhat: tra du lieu ve nhu truoc luot do. */
data class UndoPoint(val before: List<Board>, val after: List<Board>, val changes: Int)

/**
 * Bo dieu khien tro ly Claude: giu cuoc tro chuyen, goi API cua Anthropic (qua thu vien
 * chinh thuc anthropic-java) va chay cac cong cu sua du lieu trong [TaskTools].
 *
 * Song cung app (khong mat khi chuyen man hinh), chi mat khi app bi tat han.
 */
class AssistantController(
    context: Context,
    private val repository: TaskRepository,
    private val scope: CoroutineScope,
    private val baseUrlOverride: String? = null,
    private val store: SecureStore? = SecureStore(context)
) {
    private val appContext = context.applicationContext
    private val ids = AtomicLong(1)

    private val _entries = MutableStateFlow<List<ChatEntry>>(emptyList())
    val entries: StateFlow<List<ChatEntry>> = _entries.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _hasKey = MutableStateFlow(store?.hasApiKey() == true)
    val hasKey: StateFlow<Boolean> = _hasKey.asStateFlow()

    private val _model = MutableStateFlow(AssistantModel.from(store?.readString("model")))
    val model: StateFlow<AssistantModel> = _model.asStateFlow()

    private val _undo = MutableStateFlow<UndoPoint?>(null)
    val undo: StateFlow<UndoPoint?> = _undo.asStateFlow()

    /** Lich su gui cho Claude (bao gom ca cac khoi "suy nghi" va goi cong cu). */
    private val history = ArrayList<BetaMessageParam>()
    private var pendingSystemNote: String? = null
    private var job: Job? = null

    @Volatile
    private var client: AnthropicClient? = null
    private var clientKey: String? = null

    /** Khoa API dung cho tu kiem tra (khong luu). */
    var testApiKey: String? = null

    fun saveApiKey(key: String): Boolean {
        val ok = runCatching { store?.saveApiKey(key) }.isSuccess
        if (ok) {
            _hasKey.value = true
        } else {
            append { ChatEntry.Error(it, "Không lưu được khoá trên máy này. Thử lại hoặc khởi động lại máy.") }
        }
        closeClient()
        return ok
    }

    fun clearApiKey() {
        store?.clearApiKey()
        _hasKey.value = false
        closeClient()
    }

    fun setModel(model: AssistantModel) {
        _model.value = model
        store?.writeString("model", model.id)
    }

    /** Bat dau cuoc tro chuyen moi. */
    fun reset() {
        job?.cancel()
        synchronized(history) { history.clear() }
        pendingSystemNote = null
        _entries.value = emptyList()
        _undo.value = null
        _busy.value = false
    }

    fun cancel() {
        job?.cancel()
    }

    /** Tra du lieu ve nhu truoc luot vua roi (chi khi chua ai sua them gi). */
    fun undoLastTurn(): Boolean {
        val point = _undo.value ?: return false
        val ok = repository.replaceBoardsIf(expected = point.after, replacement = point.before)
        _undo.value = null
        if (ok) {
            append { ChatEntry.Notice(it, "Đã hoàn tác ${point.changes} thay đổi của lượt vừa rồi.") }
            pendingSystemNote = "(Ghi chú của app: người dùng đã bấm Hoàn tác, mọi thay đổi ở lượt trước đã bị huỷ.)"
        } else {
            append { ChatEntry.Notice(it, "Không hoàn tác được vì dữ liệu đã được sửa thêm sau đó.") }
        }
        return ok
    }

    fun send(text: String, images: List<Uri> = emptyList()) {
        val clean = text.trim()
        if ((clean.isEmpty() && images.isEmpty()) || _busy.value) return
        append { ChatEntry.User(it, clean, images) }
        _undo.value = null
        _busy.value = true
        job = scope.launch {
            try {
                repository.awaitLoaded()
                val blocks = ArrayList<BetaContentBlockParam>()
                images.forEach { uri ->
                    val encoded = withContext(Dispatchers.IO) { encodeImage(uri) }
                    if (encoded != null) {
                        blocks += BetaContentBlockParam.ofImage(
                            BetaImageBlockParam.builder()
                                .source(
                                    BetaBase64ImageSource.builder()
                                        .data(encoded)
                                        .mediaType(BetaBase64ImageSource.MediaType.IMAGE_JPEG)
                                        .build()
                                )
                                .build()
                        )
                    } else {
                        append { ChatEntry.Notice(it, "Không đọc được một ảnh nên đã bỏ qua ảnh đó.") }
                    }
                }
                val note = pendingSystemNote
                pendingSystemNote = null
                val body = buildString {
                    if (note != null) append(note).append("\n\n")
                    append(clean.ifEmpty { "(Người dùng gửi ảnh, không kèm lời nhắn.)" })
                }
                blocks += BetaContentBlockParam.ofText(body)
                val turnStart = synchronized(history) {
                    val start = history.size
                    appendUserBlocks(blocks)
                    start
                }
                runTurn(turnStart)
            } catch (e: CancellationException) {
                append { ChatEntry.Notice(it, "Đã dừng.") }
                dropDanglingToolUse()
            } catch (e: Throwable) {
                append { ChatEntry.Error(it, describeError(e)) }
                dropDanglingToolUse()
            } finally {
                _busy.value = false
            }
        }
    }

    /**
     * Them noi dung cua nguoi dung vao lich su. Neu tin nhan cuoi cung dang la cua nguoi dung
     * (luot truoc bi loi mang giua chung) thi gop vao do, de khong co hai tin nhan nguoi dung
     * lien tiep va Claude van nho cac buoc da lam.
     */
    private fun appendUserBlocks(blocks: List<BetaContentBlockParam>) {
        val last = history.lastOrNull()
        if (last != null && last.isUser()) {
            val content = last.user().get().content()
            val merged = ArrayList<BetaContentBlockParam>()
            if (content.isString()) {
                merged += BetaContentBlockParam.ofText(content.asString())
            } else if (content.isContentBlockParams()) {
                merged += content.asContentBlockParams()
            }
            merged += blocks
            history[history.lastIndex] = BetaMessageParam.ofUserOfContentBlockParams(merged)
        } else {
            history += BetaMessageParam.ofUserOfContentBlockParams(blocks)
        }
    }

    /** Vong lap: goi Claude, chay cong cu Claude yeu cau, gui ket qua, lap lai den khi xong. */
    private suspend fun runTurn(turnStart: Int) {
        val before = repository.state.value.boards
        var changes = 0
        var rounds = 0
        while (true) {
            rounds++
            if (rounds > 25) {
                append { ChatEntry.Notice(it, "Claude đã làm nhiều bước liên tiếp nên app tạm dừng lại. Bạn có thể nhắn \"tiếp tục\".") }
                break
            }
            val response = callClaude()
            synchronized(history) { history += response.toParam() }

            val stop = response.stopReason().orElse(null)
            // Luon kiem tra ly do dung truoc khi doc noi dung.
            if (stop == BetaStopReason.REFUSAL) {
                val reason = response.stopDetails().flatMap { it.explanation() }.orElse(null)
                append {
                    ChatEntry.Error(
                        it,
                        "Claude từ chối yêu cầu này." + if (reason != null) " Lý do: $reason" else ""
                    )
                }
                // Bo ca luot bi tu choi khoi lich su de lan hoi sau khong bi anh huong.
                synchronized(history) {
                    while (history.size > turnStart) history.removeAt(history.lastIndex)
                }
                break
            }

            val toolResults = ArrayList<BetaContentBlockParam>()
            response.content().forEach { block ->
                when {
                    block.isText() -> {
                        val text = block.text().get().text().trim()
                        if (text.isNotEmpty()) append { ChatEntry.Assistant(it, text) }
                    }
                    block.isToolUse() -> {
                        val use = block.toolUse().get()
                        @Suppress("UNCHECKED_CAST")
                        val input = runCatching { use._input().convert(Map::class.java) as Map<String, Any?> }
                            .getOrNull() ?: emptyMap()
                        // Ham cong cu la ham thuan: neu bi goi lai (du lieu vua doi) thi chi lay ket qua cuoi.
                        var outcome: ToolOutcome? = null
                        repository.transformBoards { boards ->
                            val result = TaskTools.execute(use.name(), input, boards)
                            outcome = result
                            result.boards
                        }
                        val done = outcome ?: ToolOutcome(before, "{\"error\":\"internal\"}", isError = true)
                        if (!done.isError && TaskTools.isMutating(use.name())) changes++
                        done.notes.forEach { note -> append { ChatEntry.Action(it, note) } }
                        toolResults += BetaContentBlockParam.ofToolResult(
                            BetaToolResultBlockParam.builder()
                                .toolUseId(use.id())
                                .content(done.result)
                                .isError(done.isError)
                                .build()
                        )
                    }
                }
            }

            when (stop) {
                BetaStopReason.TOOL_USE -> {
                    if (toolResults.isEmpty()) break
                    // Moi ket qua cong cu gui chung trong MOT tin nhan cua nguoi dung.
                    synchronized(history) { history += BetaMessageParam.ofUserOfContentBlockParams(toolResults) }
                }
                // May chu tam dung giua chung: gui lai de Claude lam tiep.
                BetaStopReason.PAUSE_TURN -> continue
                BetaStopReason.MAX_TOKENS -> {
                    if (toolResults.isNotEmpty()) {
                        synchronized(history) { history += BetaMessageParam.ofUserOfContentBlockParams(toolResults) }
                        continue
                    }
                    append { ChatEntry.Notice(it, "Câu trả lời dài quá nên bị cắt bớt. Nhắn \"tiếp tục\" để Claude nói tiếp.") }
                    break
                }
                else -> {
                    if (toolResults.isNotEmpty()) {
                        synchronized(history) { history += BetaMessageParam.ofUserOfContentBlockParams(toolResults) }
                        continue
                    }
                    break
                }
            }
        }
        if (changes > 0) {
            _undo.value = UndoPoint(before, repository.state.value.boards, changes)
        }
    }

    private suspend fun callClaude(): BetaMessage {
        val key = testApiKey ?: store?.readApiKey()
        if (key == null) {
            // Khoa hong (vi du sau khi khoi phuc may) thi xoa di de nguoi dung nhap lai.
            store?.let { s -> if (s.hasApiKey()) runCatching { s.clearApiKey() } }
            _hasKey.value = false
            throw IllegalStateException("Chưa có khoá API hoặc khoá đã hỏng. Bấm nút cài đặt để nhập lại khoá.")
        }
        val activeClient = clientFor(key)
        val model = _model.value
        val builder = MessageCreateParams.builder()
            .model(model.id)
            .maxTokens(16_000L)
            .system(systemPrompt())
            .thinking(BetaThinkingConfigAdaptive.builder().build())
            .outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.MEDIUM).build())
            .messages(synchronized(history) { ArrayList(history) })
        tools.forEach { builder.addTool(it) }
        if (model.serverFallbacks) {
            // Neu bi tu choi vi bo loc an toan, may chu tu chuyen sang mau du phong phu hop.
            builder.fallbacksDefault().addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
        }
        val params = builder.build()
        return withContext(Dispatchers.IO) {
            runInterruptible { activeClient.beta().messages().create(params) }
        }
    }

    private fun clientFor(key: String): AnthropicClient {
        client?.let { if (clientKey == key) return it }
        closeClient()
        val built = AnthropicOkHttpClient.builder()
            .apiKey(key)
            .timeout(Duration.ofMinutes(5))
            .maxRetries(2)
            .apply { baseUrlOverride?.let { baseUrl(it) } }
            .build()
        client = built
        clientKey = key
        return built
    }

    private fun closeClient() {
        val old = client
        client = null
        clientKey = null
        old?.let { scope.launch(Dispatchers.IO) { runCatching { it.close() } } }
    }

    /**
     * Neu luot bi dung giua chung (loi mang, bam Dung) ngay khi Claude vua yeu cau cong cu
     * ma chua co ket qua, thi bo yeu cau do khoi lich su de lan gui sau van hop le.
     * Cac ket qua cong cu da co thi giu lai, de Claude biet viec nao da lam roi.
     */
    private fun dropDanglingToolUse() {
        synchronized(history) {
            val last = history.lastOrNull() ?: return
            if (last.isAssistant()) {
                val content = last.assistant().get().content()
                val hasToolUse = content.isContentBlockParams() && content.asContentBlockParams().any { it.isToolUse() }
                if (hasToolUse) history.removeAt(history.lastIndex)
            }
        }
    }

    private fun append(make: (Long) -> ChatEntry) {
        val entry = make(ids.getAndIncrement())
        _entries.update { it + entry }
    }

    private fun systemPrompt(): String {
        val zone = ZoneId.systemDefault()
        val now = LocalTime.now(zone)
        val today = LocalDate.now(zone)
        val weekday = listOf("Thứ hai", "Thứ ba", "Thứ tư", "Thứ năm", "Thứ sáu", "Thứ bảy", "Chủ nhật")[today.dayOfWeek.value - 1]
        val date = today.format(DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT))
        return """
You are the assistant built into TaskFlow, a Vietnamese to-do app on the user's phone. You can read and change the user's data with the tools provided.

Today is $weekday, $date (${today}), local time ${"%02d:%02d".format(now.hour, now.minute)}, time zone ${zone.id}.

How TaskFlow data works:
- The user has lists ("danh sách"). Each list holds tasks ("việc") in three states: todo (chưa làm), doing (đang làm), done (đã làm). Priority: low, normal, high, urgent.
- A task has a start date (the day it happens; defaults to today), an optional due date, an optional start time and end time (HH:MM, same day), and an optional reminder N minutes before the start time. Tasks with a start time appear on the app's weekly calendar.
- A list can be "repeat daily" (repeat_daily): at 00:00 every day all its tasks go back to todo. Its timed tasks show on the calendar and remind every day from the start date until the due date (if any). Good for daily routines and habits.
- There is no weekly recurrence. For something that repeats weekly (for example a class every Monday), create one task per date when the user wants it for several weeks.

How to work:
- Reply in Vietnamese, in short, simple, friendly sentences. Avoid English technical words; if one is unavoidable, explain it briefly in parentheses. The chat shows plain text: no tables or headings, at most simple "-" bullet lines.
- When the request is clear, do it directly with the tools, then summarize in one or two sentences what changed. Ask a short question only when something essential is missing or ambiguous.
- Call list_boards / list_tasks first when you need ids or need to know what already exists. Avoid creating duplicates of tasks that already exist.
- Interpret relative dates ("mai", "thứ 2 tuần sau", "cuối tuần") from today's date above.
- Before deleting a whole list or many tasks, make sure the user really asked for it.
- Timetable or schedule screenshots: create one task per session with the exact date, start and end time; put details such as room, group, teacher or course code in the note (for example "Phòng: 2A08 · Nhóm: 02"). If the image shows class periods ("Tiết") without clock times, ask the user for the period times (or state clearly which times you assumed). If no suitable list exists, create one (for example "Lịch học").
- Screenshots of another to-do app: recreate the lists and tasks with the same names and states.
""".trimIndent()
    }

    private fun describeError(e: Throwable): String = when (e) {
        is UnauthorizedException -> "Khoá API không đúng hoặc đã bị thu hồi. Hãy kiểm tra lại trong phần cài đặt."
        is PermissionDeniedException -> "Khoá API này không có quyền dùng mẫu Claude đã chọn."
        is NotFoundException -> "Không tìm thấy mẫu Claude đã chọn. Thử chọn mẫu khác trong cài đặt."
        is RateLimitException -> "Bạn đang hỏi quá nhanh hoặc đã hết hạn mức. Đợi một lát rồi thử lại."
        is OverloadedException -> "Máy chủ Claude đang quá tải. Thử lại sau ít phút nhé."
        is InternalServerException -> "Máy chủ Claude đang gặp lỗi. Thử lại sau ít phút nhé."
        is BadRequestException -> "Yêu cầu bị từ chối: " + (e.apiMessage().orElse(null) ?: e.message.orEmpty())
        is AnthropicServiceException -> "Lỗi từ máy chủ (mã ${e.statusCode()}): " + (e.apiMessage().orElse(null) ?: e.message.orEmpty())
        is AnthropicIoException -> "Không kết nối được tới Claude. Kiểm tra mạng rồi thử lại."
        is IllegalStateException -> e.message ?: "Có lỗi xảy ra."
        else -> "Có lỗi xảy ra: ${e.message ?: e.javaClass.simpleName}"
    }

    /** Thu nho anh (canh dai toi da 1568px), xoay dung chieu, nen JPEG roi doi sang base64. */
    private fun encodeImage(uri: Uri): String? = runCatching {
        val resolver = appContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_IMAGE_SIDE) sample *= 2
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val rotation = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
        val longest = maxOf(decoded.width, decoded.height)
        val scale = if (longest > MAX_IMAGE_SIDE) MAX_IMAGE_SIDE.toFloat() / longest else 1f
        val matrix = Matrix().apply {
            if (scale < 1f) postScale(scale, scale)
            if (rotation != 0f) postRotate(rotation)
        }
        val finalBitmap = if (scale < 1f || rotation != 0f) {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        } else {
            decoded
        }
        val out = ByteArrayOutputStream()
        finalBitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }.getOrNull()

    private companion object {
        const val MAX_IMAGE_SIDE = 1568

        /** Chuyen ToolSpec (thuan Kotlin) sang dinh nghia cong cu cua thu vien Anthropic. */
        val tools: List<BetaTool> by lazy {
            TaskTools.specs.map { spec ->
                val schema = BetaTool.InputSchema.builder()
                    .properties(
                        BetaTool.InputSchema.Properties.builder()
                            .putAllAdditionalProperties(spec.properties.mapValues { (_, v) -> JsonValue.from(v) })
                            .build()
                    )
                    .required(spec.required)
                    .build()
                BetaTool.builder()
                    .name(spec.name)
                    .description(spec.description)
                    .inputSchema(schema)
                    .build()
            }
        }
    }
}

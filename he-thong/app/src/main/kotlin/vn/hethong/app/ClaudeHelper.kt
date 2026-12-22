package vn.hethong.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.concurrent.Executors
import vn.hethong.app.ui.Helper
import vn.hethong.app.ui.Photo
import vn.hethong.app.ui.ReadDish
import vn.hethong.core.Reply
import vn.hethong.core.Served
import vn.hethong.core.Tone

/** Giữ khóa Claude của người chơi và hỏi Claude ở luồng riêng, trả lời về luồng giao diện. */
class ClaudeHelper(app: HeThongApp) : Helper {
    private val safe = Safe(app, "khoa-claude")
    private val memory = app.getSharedPreferences("may", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private val line = Executors.newSingleThreadExecutor { Thread(it, "hoi-claude") }
    private val tell: (Reply) -> Unit = { app.model.tell(it) }

    private var key: String? = null
    override var keyTail by mutableStateOf<String?>(null)
        private set
    override var busy by mutableStateOf(false)
        private set

    init {
        line.execute { safe.read()?.let { found -> main.post { if (key == null) hold(found) } } }
    }

    private fun hold(value: String?) {
        key = value
        keyTail = value?.takeLast(4)
    }

    override fun keep(key: String) {
        hold(key)
        line.execute {
            if (!safe.write(key)) main.post { tell(Reply(Tone.WARN, "Máy không cất được khóa", "Khóa vẫn dùng được tới khi tắt app. Lần sau mở app phải nhập lại.")) }
        }
    }

    override fun forget() {
        hold(null)
        memory.edit().remove(MODEL).apply()
        line.execute { safe.clear() }
    }

    override fun check(done: (Served<String>) -> Unit) = ask(done) { desk ->
        when (val got = desk.newest()) {
            is Served.No -> got
            is Served.Yes -> {
                memory.edit().putString(MODEL, got.value.id()).apply()
                Served.Yes(got.value.displayName())
            }
        }
    }

    override fun readMeal(text: String, photos: List<Photo>, done: (Served<List<ReadDish>>) -> Unit) = ask(done) { desk ->
        desk.readMeal(memory.getString(MODEL, null) ?: ClaudeDesk.HAIKU, text, photos.mapNotNull { it.small })
    }

    private fun <T> ask(done: (Served<T>) -> Unit, question: (ClaudeDesk) -> Served<T>) {
        val mine = key ?: return done(Served.No("Chưa có khóa Claude. Nhập khóa trong Cài đặt."))
        // Dán nhầm chữ khác thì báo ngay, khỏi gửi đi.
        if (mine.any { it.code !in 33..126 }) return done(Served.No("Khóa không đúng. Khóa bắt đầu bằng sk-ant- và không có dấu cách."))
        if (busy) return
        busy = true
        line.execute {
            val got = try {
                ClaudeDesk(mine).use(question)
            } catch (_: Throwable) {
                Served.No("Máy này không gọi được Claude.")
            }
            main.post {
                busy = false
                done(got)
            }
        }
    }

    private companion object {
        const val MODEL = "mo-hinh-claude"
    }
}

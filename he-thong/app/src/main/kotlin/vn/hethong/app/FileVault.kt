package vn.hethong.app

import java.io.File
import java.io.FileOutputStream
import java.net.URLDecoder
import java.net.URLEncoder
import java.time.LocalDate
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import vn.hethong.app.ui.Backup
import vn.hethong.app.ui.Vault
import vn.hethong.core.GameState
import vn.hethong.core.Moment
import vn.hethong.core.StateCodec
import vn.hethong.core.clockText
import vn.hethong.core.dayMonth

/**
 * Cất dữ liệu trong bộ nhớ riêng của app. Ghi ra file tạm rồi mới thay file chính, nên máy tắt nguồn giữa chừng
 * cũng không hỏng dữ liệu. File chính mà hỏng thì lấy bản của lần mở trước, rồi tới bản sao lưu gần nhất.
 */
class FileVault(private val dir: File, private val clock: () -> Long = System::currentTimeMillis) : Vault {
    private val disk = Executors.newSingleThreadExecutor { Thread(it, "cat-du-lieu") }
    private val waiting = AtomicBoolean(false)
    private val main = File(dir, "he-thong.json")
    private val spare = File(dir, "he-thong-lan-truoc.json")
    private val shelf = File(dir, "sao-luu")

    /** Bản mới nhất, kể cả khi chưa ghi xong ra bộ nhớ. */
    @Volatile
    var latest: GameState? = null
        private set

    /** File chính hỏng và đã phải lấy bản cũ hơn. */
    var rescued = false
        private set

    /** Chạy trên luồng ghi, sau mỗi lần lưu xong. */
    var onSaved: (GameState) -> Unit = {}

    @Synchronized
    fun load(): GameState? {
        latest?.let { return it }
        val good = decode(main)
        if (good != null) {
            runCatching { main.copyTo(spare, overwrite = true) }
            latest = good
            return good
        }
        if (!main.exists() && !spare.exists()) return null
        rescued = true
        // Giữ file hỏng lại, biết đâu còn cứu được bằng tay.
        if (main.exists()) main.renameTo(File(dir, "he-thong-hong.json"))
        latest = decode(spare) ?: files().firstNotNullOfOrNull(::decode)
        latest?.let { runCatching { write(main, it) } }
        return latest
    }

    override fun save(state: GameState) {
        latest = state
        // Đang có một lượt ghi chờ sẵn thì lượt đó sẽ lấy bản mới nhất.
        if (waiting.getAndSet(true)) return
        disk.execute {
            waiting.set(false)
            val now = latest ?: return@execute
            runCatching { write(main, now) }
            runCatching { onSaved(now) }
        }
    }

    /** Chờ ghi xong mọi thứ, gọi khi app rời màn hình. */
    fun flush() {
        runCatching { disk.submit {}.get(3, TimeUnit.SECONDS) }
    }

    override fun backup(state: GameState, label: String) {
        val moment = Moment(clock())
        val time = clockText(moment.minute).replace(':', '-')
        // Tên file chỉ dùng chữ không dấu: lý do sao lưu được mã hóa trong tên.
        val reason = URLEncoder.encode(label, "UTF-8")
        // Chờ ghi xong mới trả về: bản sao phải nằm chắc trên máy trước khi reset hay khôi phục.
        runCatching {
            disk.submit {
                shelf.mkdirs()
                write(File(shelf, "${moment.date}_${time}_${moment.epochMs}~$reason.json"), state)
                files().drop(KEEP).forEach { it.delete() }
            }.get(5, TimeUnit.SECONDS)
        }
    }

    /** Mỗi ngày một bản, lúc mở app lần đầu trong ngày. */
    fun daily(state: GameState, today: LocalDate) {
        if (files().none { it.name.startsWith("${today}_") && labelOf(it) == DAILY }) backup(state, DAILY)
    }

    override fun backups(): List<Backup> = files().mapNotNull { f ->
        val stamp = f.name.substringBefore('~')
        val moment = stamp.substringAfterLast('_').toLongOrNull()?.let(::Moment) ?: return@mapNotNull null
        Backup(f.name, labelOf(f), "${clockText(moment.minute)} ${moment.date.dayMonth()}")
    }

    override fun read(name: String): GameState? = decode(File(shelf, File(name).name))

    private fun labelOf(file: File): String = URLDecoder.decode(file.name.substringAfter('~').removeSuffix(".json"), "UTF-8")

    /** Bản mới nhất đứng đầu. */
    private fun files(): List<File> =
        shelf.listFiles { f -> f.name.endsWith(".json") && '~' in f.name }.orEmpty()
            .sortedByDescending { it.name.substringBefore('~').substringAfterLast('_').toLongOrNull() ?: 0L }

    private fun decode(file: File): GameState? = if (!file.isFile) null else runCatching { StateCodec.decode(file.readText()) }.getOrNull()

    private fun write(target: File, state: GameState) {
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, "${target.name}.tam")
        FileOutputStream(temp).use { out ->
            out.write(StateCodec.encode(state).toByteArray())
            out.flush()
            out.fd.sync()
        }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
    }

    private companion object {
        const val DAILY = "đầu ngày"
        const val KEEP = 40
    }
}

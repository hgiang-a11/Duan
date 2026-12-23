package vn.hethong.app.ui

import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.ImageBitmap
import java.time.LocalDate
import vn.hethong.core.GameState
import vn.hethong.core.Served

/** Ảnh vừa chụp hoặc vừa chọn. App chỉ nhớ dấu vân [print] để phát hiện ảnh trùng, không giữ ảnh gốc. */
@Stable
class Photo(
    val print: String,
    val thumb: ImageBitmap,
    /** Ngày chụp ghi trong ảnh, null nếu ảnh không ghi. */
    val takenOn: LocalDate? = null,
    /** Bản thu nhỏ để gửi Claude đọc hoặc để cắt ảnh đại diện, chỉ nằm trong bộ nhớ tạm. */
    val small: ByteArray? = null,
)

enum class Buzz { TICK, STAMP, WARN }

/** Những việc chỉ điện thoại làm được. Bản xem thử thay bằng bản rỗng. */
interface Device {
    val version: String
    /** Người dùng tắt hiệu ứng chuyển động trong cài đặt máy. */
    val calm: Boolean

    /** Hãng máy hay tự tắt app chạy nền, làm mất lời nhắc nếu người chơi không cho phép. */
    val stopsApps: Boolean

    fun buzz(kind: Buzz)
    /** Ảnh chụp xong được gửi về [AppModel.photoArrived] với đúng [slot]. */
    fun camera(slot: String)
    fun gallery(slot: String)
    fun share(title: String, text: String)
    fun copy(text: String)
    fun paste(): String?
    fun saveFile(name: String, text: String)
    /** Nội dung file được gửi về [AppModel.fileArrived]. */
    fun openFile()
    fun notificationsAllowed(): Boolean
    fun askNotifications()
    fun keepAwake(on: Boolean)
}

/** Một bản sao lưu nằm trên máy. */
class Backup(val name: String, val label: String, val savedAt: String)

/** Nơi cất dữ liệu trên máy. */
interface Vault {
    fun save(state: GameState)
    fun backup(state: GameState, label: String)
    fun backups(): List<Backup>
    fun read(name: String): GameState?
}

/** Một món Claude đọc được từ ảnh hoặc lời kể. [amount] là lượng, ví dụ "1 tô" hoặc "150 g". [protein] = có món đạm. */
data class ReadDish(val name: String, val amount: String, val kcal: Int, val protein: Boolean)

/**
 * Trợ lý Claude. Khóa do người chơi tự nhập và chỉ cất trong máy này. Câu trả lời về sau vài giây,
 * luôn gọi lại trên luồng giao diện.
 */
interface Helper {
    /** 4 ký tự cuối của khóa đang cất, null là chưa có khóa. */
    val keyTail: String?
    /** Đang chờ Claude trả lời. */
    val busy: Boolean

    fun keep(key: String)
    fun forget()
    /** Thử khóa, không tốn tiền. Trả về tên mô hình sẽ dùng. */
    fun check(done: (Served<String>) -> Unit)
    fun readMeal(text: String, photos: List<Photo>, done: (Served<List<ReadDish>>) -> Unit)
}

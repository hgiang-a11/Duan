package vn.hethong.app.ui

import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.ImageBitmap
import java.time.LocalDate
import vn.hethong.core.GameState

/** Ảnh vừa chụp hoặc vừa chọn. App chỉ nhớ dấu vân [print] để phát hiện ảnh trùng, không giữ ảnh gốc. */
@Stable
class Photo(
    val print: String,
    val thumb: ImageBitmap,
    /** Ngày chụp ghi trong ảnh, null nếu ảnh không ghi. */
    val takenOn: LocalDate? = null,
)

enum class Buzz { TICK, STAMP, WARN }

/** Những việc chỉ điện thoại làm được. Bản xem thử thay bằng bản rỗng. */
interface Device {
    val version: String
    /** Người dùng tắt hiệu ứng chuyển động trong cài đặt máy. */
    val calm: Boolean
    /** Máy vẽ được kim loại bằng chip đồ họa (Android 13 trở lên). */
    val fullMetal: Boolean
    /** Đang vẽ mặt thép chi tiết. Tắt thì vẽ kiểu nhẹ như trên máy đời cũ. */
    var fineSteel: Boolean
    val hasTilt: Boolean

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

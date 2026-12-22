package vn.hethong.app

import android.app.Application
import android.os.SystemClock
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import vn.hethong.app.ui.AppModel
import vn.hethong.core.AccountDesk
import vn.hethong.core.Moment
import vn.hethong.core.Reply
import vn.hethong.core.Tone

/** Những thứ sống suốt đời app, không mất khi xoay màn hình. */
class HeThongApp : Application() {
    val background: ExecutorService by lazy { Executors.newSingleThreadExecutor { Thread(it, "viec-nen") } }
    val vault by lazy { FileVault(filesDir).also { v -> v.onSaved = { state -> Bell.tick(this, state) } } }
    val device by lazy { PhoneDevice(this) }
    val helper by lazy { ClaudeHelper(this) }

    /** Đăng nhập đang khóa: chưa có máy chủ nên không truyền gì vào, mọi thao tác trả về câu "đang khóa". */
    val desk by lazy { AccountDesk(SafeAccounts(Safe(this, "tai-khoan"))) }

    val model by lazy {
        val state = vault.load()
        AppModel(state, vault, device, helper, desk, ::moment).also { m ->
            if (vault.rescued) {
                m.tell(
                    if (state == null) Reply(Tone.BAD, "File dữ liệu bị hỏng", "Không còn bản sao nào đọc được. Nếu có file sao lưu, hãy mở file đó.")
                    else Reply(Tone.WARN, "File dữ liệu bị hỏng", "Đã lấy bản lưu gần nhất. Xem lại các việc vừa check."),
                )
            }
        }
    }

    companion object {
        fun moment() = Moment(System.currentTimeMillis(), SystemClock.elapsedRealtime())
    }
}

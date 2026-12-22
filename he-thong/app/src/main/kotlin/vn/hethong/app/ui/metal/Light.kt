package vn.hethong.app.ui.metal

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Ngọn đèn duy nhất của cả app. Mọi tấm thép, đĩa, chữ khắc đều lấy sáng từ đây nên ánh sáng luôn khớp nhau.
 * [x], [y] là vị trí đèn so với giữa màn hình (−1..1, y âm là phía trên). Chỉ đọc lúc vẽ, nên đèn di chuyển
 * thì chỉ vẽ lại chứ không dựng lại màn hình.
 */
@Stable
class Light(x: Float = REST_X, y: Float = REST_Y) {
    /** Vị trí theo độ nghiêng của điện thoại. */
    private var tiltX by mutableFloatStateOf(x)
    private var tiltY by mutableFloatStateOf(y)

    /** Độ lệch thêm khi quét một vệt sáng qua màn hình vừa mở. */
    var sweep by mutableFloatStateOf(0f)

    val x: Float get() = tiltX + sweep
    val y: Float get() = tiltY

    /** Đèn luôn ở nửa trên màn hình, để bóng đổ không bị lộn ngược. */
    fun tilt(toX: Float, toY: Float) {
        tiltX = toX.coerceIn(-1.15f, 1.15f)
        tiltY = toY.coerceIn(-1.15f, -0.42f)
    }

    fun rest() = tilt(REST_X, REST_Y)

    companion object {
        /** Đèn để yên: chếch trên bên trái. */
        const val REST_X = -0.30f
        const val REST_Y = -0.85f
    }
}

val LocalLight = staticCompositionLocalOf { Light() }

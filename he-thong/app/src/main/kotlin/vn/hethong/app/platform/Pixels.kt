package vn.hethong.app.platform

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import vn.hethong.app.ui.metal.PixelProgram

/**
 * Chương trình tô điểm ảnh chạy trên chip đồ họa. Mỗi lần vẽ, Android chụp lại giá trị lúc đó của các
 * biến, nên dùng chung một chương trình cho mọi tấm thép được.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class ShaderProgram(source: String, noise: ImageBitmap) : PixelProgram {
    private val shader = RuntimeShader(source).apply {
        setInputShader(
            "uNoise",
            BitmapShader(noise.asAndroidBitmap(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR },
        )
    }
    private val brush = ShaderBrush(shader)

    /** Android báo lỗi khi đặt biến không có trong chương trình, nên lọc trước. */
    private val names = Regex("uniform\\s+(?!shader)\\w+\\s+(\\w+)\\s*;").findAll(source).map { it.groupValues[1] }.toSet()

    override fun set(name: String, vararg values: Float) {
        if (name in names) shader.setFloatUniform(name, values)
    }

    override fun brush(): Brush = brush
}

/** null khi máy đời cũ (trước Android 13) hoặc chip đồ họa không dịch được: app tự dùng cách vẽ thay thế. */
fun pixelProgram(source: String, noise: ImageBitmap): PixelProgram? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    return try {
        ShaderProgram(source, noise)
    } catch (e: RuntimeException) {
        Log.w("HeThong", "Chip đồ họa không chạy được chương trình tô thép, dùng cách vẽ thay thế", e)
        null
    }
}

fun bitmapOf(width: Int, height: Int, argb: IntArray): ImageBitmap =
    Bitmap.createBitmap(argb, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()

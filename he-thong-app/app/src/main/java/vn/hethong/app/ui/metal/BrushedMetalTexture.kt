package vn.hethong.app.ui.metal

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Color
import android.graphics.Shader
import java.util.Random

/**
 * Generates cached procedural anisotropic brushed black-titanium micro-grain texture.
 * Looks like real CNC-finished watch case / Leica dark metal rather than flat grey fills.
 */
object BrushedMetalTexture {
    private var cachedBitmap: Bitmap? = null
    private var cachedFineBitmap: Bitmap? = null

    fun getBrushedShader(): BitmapShader {
        val bmp = cachedBitmap ?: generateHorizontalBrush(256, 256, 18).also { cachedBitmap = it }
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    fun getFineGrainShader(): BitmapShader {
        val bmp = cachedFineBitmap ?: generateHorizontalBrush(192, 192, 11).also { cachedFineBitmap = it }
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    private fun generateHorizontalBrush(w: Int, h: Int, alphaAmp: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        val rng = Random(20261128L)

        for (y in 0 until h) {
            val rowTone = rng.nextFloat()
            val isBrightStreak = rowTone > 0.72f
            val isDarkStreak = rowTone < 0.25f
            val rowBaseAlpha = when {
                isBrightStreak -> (alphaAmp * (0.55f + rng.nextFloat() * 0.45f)).toInt()
                isDarkStreak -> (alphaAmp * (0.35f + rng.nextFloat() * 0.45f)).toInt()
                else -> (alphaAmp * rng.nextFloat() * 0.40f).toInt()
            }
            var phase = rng.nextFloat() * 6.283f
            val freq = 0.04f + rng.nextFloat() * 0.08f
            for (x in 0 until w) {
                val wave = 0.65f + 0.35f * kotlin.math.sin(x * freq + phase)
                val micro = (rng.nextFloat() - 0.5f) * 0.32f
                val a = (rowBaseAlpha * (wave + micro)).toInt().coerceIn(0, 42)
                pixels[y * w + x] = if (isDarkStreak) {
                    Color.argb(a, 0, 0, 0)
                } else {
                    Color.argb(a, 215, 222, 232)
                }
            }
        }
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
        return bmp
    }
}

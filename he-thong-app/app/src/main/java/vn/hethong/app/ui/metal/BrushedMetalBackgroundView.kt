package vn.hethong.app.ui.metal

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import vn.hethong.app.HeThongApp
import vn.hethong.app.ui.theme.MetalPalette

/**
 * Full-bleed obsidian black anodized titanium backdrop with subtle overhead studio softbox
 * reflection gliding smoothly with device tilt.
 */
class BrushedMetalBackgroundView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs), MetallicLightEngine.Listener {

    private val grainPaint = Paint().apply {
        shader = BrushedMetalTexture.getBrushedShader()
        alpha = 190
    }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var lx = -0.35f
    private var ly = -0.55f

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        HeThongApp.lightEngine.addListener(this)
    }

    override fun onDetachedFromWindow() {
        HeThongApp.lightEngine.removeListener(this)
        super.onDetachedFromWindow()
    }

    override fun onLightChanged(lx: Float, ly: Float, specularPhase: Float) {
        if (kotlin.math.abs(lx - this.lx) > 0.008f || kotlin.math.abs(ly - this.ly) > 0.008f) {
            this.lx = lx
            this.ly = ly
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // Deep obsidian directional base gradient
        val baseShader = LinearGradient(
            w * (0.5f + lx * 0.4f), 0f,
            w * (0.5f - lx * 0.4f), h,
            intArrayOf(
                Color.parseColor("#111317"),
                MetalPalette.OBSIDIAN_BG,
                MetalPalette.OBSIDIAN_DEEP
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        sheenPaint.shader = baseShader
        canvas.drawRect(0f, 0f, w, h, sheenPaint)

        // Overhead moving softbox glow reflected on dark brushed titanium
        val spotX = w * (0.5f + lx * 0.38f)
        val spotY = h * (0.22f + ly * 0.20f)
        val spotRadius = maxOf(w, h) * 0.72f
        val spotShader = RadialGradient(
            spotX, spotY, spotRadius,
            intArrayOf(
                Color.argb(46, 200, 210, 224),
                Color.argb(14, 140, 150, 165),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP
        )
        sheenPaint.shader = spotShader
        canvas.drawRect(0f, 0f, w, h, sheenPaint)

        // Fine brushed horizontal grain
        canvas.drawRect(0f, 0f, w, h, grainPaint)

        // Subtle dark corner vignette
        val vig = RadialGradient(
            w * 0.5f, h * 0.45f, maxOf(w, h) * 0.85f,
            intArrayOf(Color.TRANSPARENT, Color.argb(120, 0, 0, 0)),
            floatArrayOf(0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        vignettePaint.shader = vig
        canvas.drawRect(0f, 0f, w, h, vignettePaint)
    }
}

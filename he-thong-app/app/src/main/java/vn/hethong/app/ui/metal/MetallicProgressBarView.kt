package vn.hethong.app.ui.metal

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import vn.hethong.app.HeThongApp
import vn.hethong.app.ui.theme.MetalPalette

/**
 * Recessed machined track groove with brushed liquid-metal specular progress bar.
 */
class MetallicProgressBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs), MetallicLightEngine.Listener {

    var progress: Float = 0f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }

    var fillBright: Int = MetalPalette.BRASS_BRIGHT
        set(value) { field = value; invalidate() }
    var fillMid: Int = MetalPalette.BRASS_MID
        set(value) { field = value; invalidate() }
    var fillDark: Int = MetalPalette.BRASS_DARK
        set(value) { field = value; invalidate() }

    private var lx = -0.35f
    private val rect = RectF()
    private val fillRect = RectF()
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        HeThongApp.lightEngine.addListener(this)
    }

    override fun onDetachedFromWindow() {
        HeThongApp.lightEngine.removeListener(this)
        super.onDetachedFromWindow()
    }

    override fun onLightChanged(lx: Float, ly: Float, specularPhase: Float) {
        if (kotlin.math.abs(lx - this.lx) > 0.02f) {
            this.lx = lx
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 4f || h <= 2f) return

        val r = h / 2f
        rect.set(0.5f, 0.5f, w - 0.5f, h - 0.5f)
        trackPaint.color = MetalPalette.WELL_DARK
        canvas.drawRoundRect(rect, r, r, trackPaint)

        rimPaint.strokeWidth = MetalPalette.dp(context, 0.8f)
        rimPaint.color = Color.argb(65, 195, 205, 220)
        canvas.drawRoundRect(rect, r, r, rimPaint)

        if (progress > 0f) {
            val fillW = (w - 3f) * progress
            fillRect.set(1.5f, 1.5f, (1.5f + fillW).coerceAtLeast(h * 0.9f).coerceAtMost(w - 1.5f), h - 1.5f)
            val cx = w * (0.5f + lx * 0.45f)
            fillPaint.shader = LinearGradient(
                cx - w * 0.4f, 0f, cx + w * 0.4f, h,
                intArrayOf(fillDark, fillMid, fillBright, fillMid, fillDark),
                floatArrayOf(0f, 0.28f, 0.50f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(fillRect, r, r, fillPaint)
        }
    }
}

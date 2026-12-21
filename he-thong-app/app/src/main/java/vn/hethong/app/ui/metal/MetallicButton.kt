package vn.hethong.app.ui.metal

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import androidx.appcompat.widget.AppCompatTextView
import vn.hethong.app.HeThongApp
import vn.hethong.app.ui.theme.MetalPalette

/**
 * Physical CNC-milled push button with raised chamfered metal rim,
 * dynamic directional specular reflection, press-down travel, and haptic click.
 */
class MetallicButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatTextView(context, attrs), MetallicLightEngine.Listener {

    enum class Style {
        STEEL,          // Raised brushed titanium
        BRASS_PRIMARY,  // Warm champagne brass metallic plaque (dark engraved text!)
        SAGE,           // Anodized green-steel confirm
        CRIMSON,        // Anodized oxide crimson danger
        GHOST           // Subtle recessed outline plate
    }

    var buttonStyle: Style = Style.STEEL
        set(value) {
            field = value
            applyTextColor()
            invalidate()
        }

    var cornerRadiusDp: Float = 12f
        set(value) { field = value; invalidate() }

    private var lx = -0.35f
    private var ly = -0.55f
    private var isDown = false

    private val rect = RectF()
    private val clipPath = Path()
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = BrushedMetalTexture.getFineGrainShader()
        alpha = 135
    }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    init {
        gravity = Gravity.CENTER
        typeface = MetalPalette.FONT_BOLD
        letterSpacing = 0.04f
        textSize = 13.5f
        val hp = MetalPalette.dpi(context, 16f)
        val vp = MetalPalette.dpi(context, 11f)
        setPadding(hp, vp, hp, vp)
        isClickable = true
        isFocusable = true
        applyTextColor()
    }

    private fun applyTextColor() {
        setTextColor(
            when (buttonStyle) {
                Style.BRASS_PRIMARY -> Color.parseColor("#14110B")
                Style.CRIMSON -> Color.parseColor("#F5DFDF")
                Style.SAGE -> Color.parseColor("#E3F2EA")
                Style.GHOST -> MetalPalette.TEXT_SECONDARY
                Style.STEEL -> MetalPalette.TEXT_PRIMARY
            }
        )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        HeThongApp.lightEngine.addListener(this)
    }

    override fun onDetachedFromWindow() {
        HeThongApp.lightEngine.removeListener(this)
        super.onDetachedFromWindow()
    }

    override fun onLightChanged(lx: Float, ly: Float, specularPhase: Float) {
        if (kotlin.math.abs(lx - this.lx) > 0.015f || kotlin.math.abs(ly - this.ly) > 0.015f) {
            this.lx = lx
            this.ly = ly
            invalidate()
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isDown = true
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                animate().scaleX(0.97f).scaleY(0.97f).translationY(MetalPalette.dp(context, 1.5f)).setDuration(70).start()
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDown = false
                animate().scaleX(1f).scaleY(1f).translationY(0f).setDuration(140).start()
                invalidate()
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 2f || h <= 2f) {
            super.onDraw(canvas)
            return
        }
        val pad = MetalPalette.dp(context, 1f)
        val r = MetalPalette.dp(context, cornerRadiusDp)
        rect.set(pad, pad, w - pad, h - pad)

        val sx = w * (0.5f + lx * 0.5f)
        val sy = h * (0.5f + ly * 0.5f)
        val ex = w - sx
        val ey = h - sy

        val colors = when (buttonStyle) {
            Style.BRASS_PRIMARY -> if (isDown) {
                intArrayOf(Color.parseColor("#9B7E47"), Color.parseColor("#C2A060"), Color.parseColor("#8C6F3B"))
            } else {
                intArrayOf(Color.parseColor("#F5E4BE"), Color.parseColor("#C9A86A"), Color.parseColor("#8E723C"))
            }
            Style.SAGE -> intArrayOf(
                Color.parseColor("#2E5340"), Color.parseColor("#1D3529"), Color.parseColor("#13231B")
            )
            Style.CRIMSON -> intArrayOf(
                Color.parseColor("#5C2525"), Color.parseColor("#3B1717"), Color.parseColor("#240E0E")
            )
            Style.GHOST -> intArrayOf(
                Color.parseColor("#14171B"), Color.parseColor("#0D0F12"), Color.parseColor("#0A0B0E")
            )
            Style.STEEL -> if (isDown) {
                intArrayOf(Color.parseColor("#16191D"), Color.parseColor("#22262D"), Color.parseColor("#181B20"))
            } else {
                intArrayOf(Color.parseColor("#363C45"), Color.parseColor("#20242A"), Color.parseColor("#13161A"))
            }
        }
        bodyPaint.shader = LinearGradient(
            if (isDown) ex else sx,
            if (isDown) ey else sy,
            if (isDown) sx else ex,
            if (isDown) sy else ey,
            colors,
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, r, r, bodyPaint)

        // Brushed finish + subtle diagonal specular highlight
        canvas.save()
        clipPath.reset()
        clipPath.addRoundRect(rect, r, r, Path.Direction.CW)
        canvas.clipPath(clipPath)
        canvas.drawRect(rect, grainPaint)

        val bandX = w * (0.5f + lx * 0.45f)
        val glare = if (buttonStyle == Style.BRASS_PRIMARY) Color.argb(65, 255, 252, 240) else Color.argb(38, 235, 240, 248)
        sheenPaint.shader = LinearGradient(
            bandX - w * 0.4f, 0f, bandX + w * 0.4f, h,
            intArrayOf(Color.TRANSPARENT, glare, Color.TRANSPARENT),
            floatArrayOf(0.25f, 0.5f, 0.75f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(rect, sheenPaint)
        canvas.restore()

        // Specular bevel rim
        rimPaint.strokeWidth = MetalPalette.dp(context, 1.1f)
        val hi = when (buttonStyle) {
            Style.BRASS_PRIMARY -> Color.argb(235, 255, 248, 224)
            Style.SAGE -> Color.argb(185, 130, 200, 160)
            Style.CRIMSON -> Color.argb(185, 222, 120, 120)
            Style.GHOST -> Color.argb(85, 165, 175, 188)
            Style.STEEL -> Color.argb(185, 222, 230, 240)
        }
        rimPaint.shader = LinearGradient(
            sx, sy, ex, ey,
            intArrayOf(hi, Color.argb(65, 95, 102, 112), Color.argb(180, 12, 14, 17)),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, r, r, rimPaint)

        super.onDraw(canvas)
    }
}

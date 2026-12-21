package vn.hethong.app.ui.metal

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import vn.hethong.app.HeThongApp
import vn.hethong.app.ui.theme.MetalPalette

/**
 * Genuine 3D Y-axis rotating titanium card for Penalty draws & Perfect Day card spins.
 */
class MetallicFlipCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs), MetallicLightEngine.Listener {

    var showFront: Boolean = false
        set(value) { field = value; invalidate() }

    var frontHeader: String = "THẺ VẬT PHẨM"
    var frontTitle: String = "—"
    var frontSubtitle: String = ""
    var frontAccentColor: Int = MetalPalette.BRASS_MID
    var backLabel: String = "HỆ THỐNG"

    private var lx = -0.35f
    private var ly = -0.55f
    private val rect = RectF()
    private val clipPath = Path()
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = BrushedMetalTexture.getFineGrainShader()
        alpha = 155
    }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }

    init {
        cameraDistance = context.resources.displayMetrics.density * 3200f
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
        if (kotlin.math.abs(lx - this.lx) > 0.02f || kotlin.math.abs(ly - this.ly) > 0.02f) {
            this.lx = lx
            this.ly = ly
            invalidate()
        }
    }

    fun flipToFront(onDone: (() -> Unit)? = null) {
        showFront = false
        rotationY = 0f
        val half1 = ObjectAnimator.ofFloat(this, View.ROTATION_Y, 0f, 90f).apply {
            duration = 260L
            interpolator = AccelerateDecelerateInterpolator()
        }
        val half2 = ObjectAnimator.ofFloat(this, View.ROTATION_Y, -90f, 0f).apply {
            duration = 340L
            interpolator = AccelerateDecelerateInterpolator()
        }
        half1.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                showFront = true
                half2.start()
            }
        })
        half2.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                onDone?.invoke()
            }
        })
        half1.start()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 4f || h <= 4f) return
        val pad = MetalPalette.dp(context, 3f)
        val r = MetalPalette.dp(context, 18f)
        rect.set(pad, pad, w - pad, h - pad)

        val sx = w * (0.5f + lx * 0.5f)
        val sy = h * (0.5f + ly * 0.5f)
        val ex = w - sx
        val ey = h - sy

        bodyPaint.shader = LinearGradient(
            sx, sy, ex, ey,
            if (showFront) intArrayOf(Color.parseColor("#2A261E"), Color.parseColor("#141518"), Color.parseColor("#0B0C0E"))
            else intArrayOf(Color.parseColor("#252931"), Color.parseColor("#14171B"), Color.parseColor("#0A0B0D")),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, r, r, bodyPaint)

        canvas.save()
        clipPath.reset()
        clipPath.addRoundRect(rect, r, r, Path.Direction.CW)
        canvas.clipPath(clipPath)
        canvas.drawRect(rect, grainPaint)

        val glarePos = w * (0.5f + lx * 0.5f) + rotationY * 2.2f
        sheenPaint.shader = LinearGradient(
            glarePos - w * 0.45f, 0f, glarePos + w * 0.45f, h,
            intArrayOf(Color.TRANSPARENT, Color.argb(65, 248, 240, 224), Color.TRANSPARENT),
            floatArrayOf(0.32f, 0.5f, 0.68f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(rect, sheenPaint)
        canvas.restore()

        // Outer beveled border
        rimPaint.strokeWidth = MetalPalette.dp(context, 2f)
        rimPaint.shader = LinearGradient(
            sx, sy, ex, ey,
            intArrayOf(
                if (showFront) frontAccentColor else MetalPalette.TITANIUM_BRIGHT,
                Color.argb(70, 80, 86, 98),
                Color.argb(230, 12, 13, 16)
            ),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, r, r, rimPaint)

        // Inner engraved frame
        val inset = MetalPalette.dp(context, 10f)
        val inner = RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset)
        rimPaint.strokeWidth = MetalPalette.dp(context, 0.9f)
        rimPaint.shader = null
        rimPaint.color = if (showFront) Color.argb(120, Color.red(frontAccentColor), Color.green(frontAccentColor), Color.blue(frontAccentColor))
        else Color.argb(65, 195, 205, 220)
        canvas.drawRoundRect(inner, r - inset * 0.6f, r - inset * 0.6f, rimPaint)

        val cx = w / 2f
        if (!showFront) {
            textPaint.typeface = MetalPalette.FONT_CONDENSED_BOLD
            textPaint.textSize = MetalPalette.dp(context, 38f)
            textPaint.color = Color.argb(190, 205, 212, 222)
            canvas.drawText("◈", cx, h * 0.48f, textPaint)
            textPaint.typeface = MetalPalette.FONT_BOLD
            textPaint.textSize = MetalPalette.dp(context, 13f)
            textPaint.letterSpacing = 0.22f
            textPaint.color = MetalPalette.TEXT_SECONDARY
            canvas.drawText(backLabel, cx, h * 0.62f, textPaint)
        } else {
            textPaint.letterSpacing = 0.16f
            textPaint.typeface = MetalPalette.FONT_BOLD
            textPaint.textSize = MetalPalette.dp(context, 11f)
            textPaint.color = frontAccentColor
            canvas.drawText(frontHeader, cx, h * 0.26f, textPaint)

            textPaint.letterSpacing = 0.02f
            textPaint.typeface = MetalPalette.FONT_CONDENSED_BOLD
            textPaint.textSize = MetalPalette.dp(context, 22f)
            textPaint.color = MetalPalette.TEXT_PRIMARY
            val maxW = (w - MetalPalette.dp(context, 36f)).toInt().coerceAtLeast(80)
            textPaint.textAlign = Paint.Align.LEFT
            val titleLayout = StaticLayout.Builder.obtain(frontTitle, 0, frontTitle.length, textPaint, maxW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(3)
                .build()
            canvas.save()
            canvas.translate((w - maxW) / 2f, h * 0.36f)
            titleLayout.draw(canvas)
            canvas.restore()

            if (frontSubtitle.isNotEmpty()) {
                textPaint.typeface = MetalPalette.FONT_SANS
                textPaint.textSize = MetalPalette.dp(context, 12.5f)
                textPaint.color = MetalPalette.TEXT_SECONDARY
                val subLayout = StaticLayout.Builder.obtain(frontSubtitle, 0, frontSubtitle.length, textPaint, maxW)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setMaxLines(3)
                    .build()
                canvas.save()
                canvas.translate((w - maxW) / 2f, h * 0.65f)
                subLayout.draw(canvas)
                canvas.restore()
            }
            textPaint.textAlign = Paint.Align.CENTER
        }
    }
}

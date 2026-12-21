package vn.hethong.app.ui.metal

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.util.AttributeSet
import android.view.View
import vn.hethong.app.HeThongApp
import vn.hethong.app.ui.theme.MetalPalette
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Luxury Swiss-chronograph style circular XP / Calorie gauge.
 * Engraved outer bezel, 60 milled tick marks, recessed track slot,
 * specular champagne-brass / titanium arc, and moving glare bead.
 */
class MetallicProgressRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs), MetallicLightEngine.Listener {

    var progress: Float = 0.4f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }

    var centerTitle: String = "E"
        set(value) { field = value; invalidate() }

    var centerSubtitle: String = "CẤP 1"
        set(value) { field = value; invalidate() }

    var accentColor: Int = MetalPalette.BRASS_MID
        set(value) { field = value; invalidate() }

    var accentBright: Int = MetalPalette.BRASS_BRIGHT
        set(value) { field = value; invalidate() }

    var accentDark: Int = MetalPalette.BRASS_DARK
        set(value) { field = value; invalidate() }

    var showTicks: Boolean = true

    private var lx = -0.35f
    private var ly = -0.55f

    private val arcRect = RectF()
    private val bezelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = BrushedMetalTexture.getFineGrainShader()
        alpha = 140
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val progPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = MetalPalette.FONT_CONDENSED_BOLD
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = MetalPalette.FONT_BOLD
        letterSpacing = 0.14f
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
        if (kotlin.math.abs(lx - this.lx) > 0.01f || kotlin.math.abs(ly - this.ly) > 0.01f) {
            this.lx = lx
            this.ly = ly
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val size = min(w, h)
        if (size <= 10f) return

        val cx = w / 2f
        val cy = h / 2f
        val outerR = size / 2f - MetalPalette.dp(context, 4f)
        val strokeW = size * 0.068f

        // 1. Machined outer bezel ring (rotating chrome sheen!)
        val sx = cx + lx * outerR
        val sy = cy + ly * outerR
        val ex = cx - lx * outerR
        val ey = cy - ly * outerR

        bezelPaint.strokeWidth = MetalPalette.dp(context, 2.2f)
        bezelPaint.shader = LinearGradient(
            sx, sy, ex, ey,
            intArrayOf(
                Color.argb(215, 232, 238, 246),
                Color.argb(80, 90, 96, 108),
                Color.argb(220, 14, 16, 19),
                Color.argb(135, 168, 178, 190)
            ),
            floatArrayOf(0f, 0.36f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, outerR, bezelPaint)

        // 2. Recessed watch dial face
        val faceR = outerR - strokeW * 1.15f
        facePaint.shader = RadialGradient(
            cx + lx * faceR * 0.35f, cy + ly * faceR * 0.35f, faceR * 1.35f,
            intArrayOf(Color.parseColor("#1D2026"), Color.parseColor("#0D0F13"), Color.parseColor("#060708")),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, faceR, facePaint)
        canvas.drawCircle(cx, cy, faceR, grainPaint)

        // 3. Recessed track groove
        val trackR = outerR - strokeW * 0.72f
        trackPaint.strokeWidth = strokeW
        trackPaint.color = Color.parseColor("#060708")
        canvas.drawCircle(cx, cy, trackR, trackPaint)

        // Subtle inner rim catch
        bezelPaint.strokeWidth = MetalPalette.dp(context, 0.9f)
        bezelPaint.shader = LinearGradient(
            ex, ey, sx, sy,
            intArrayOf(Color.argb(75, 220, 228, 240), Color.argb(20, 0, 0, 0)),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, faceR, bezelPaint)

        // 4. Laser-etched chronograph ticks
        if (showTicks) {
            val tickInner = faceR - size * 0.045f
            val tickOuter = faceR - size * 0.012f
            for (i in 0 until 36) {
                val angle = Math.toRadians(i * 10.0 - 90.0)
                val major = i % 9 == 0
                val inner = if (major) tickInner - size * 0.025f else tickInner
                tickPaint.strokeWidth = MetalPalette.dp(context, if (major) 1.5f else 0.8f)
                tickPaint.color = if (major) Color.argb(145, 210, 216, 224) else Color.argb(58, 175, 184, 196)
                canvas.drawLine(
                    (cx + cos(angle) * inner).toFloat(),
                    (cy + sin(angle) * inner).toFloat(),
                    (cx + cos(angle) * tickOuter).toFloat(),
                    (cy + sin(angle) * tickOuter).toFloat(),
                    tickPaint
                )
            }
        }

        // 5. Specular metallic progress arc
        arcRect.set(cx - trackR, cy - trackR, cx + trackR, cy + trackR)
        val sweep = (progress * 360f).coerceAtLeast(if (progress > 0f) 4f else 0f)
        if (sweep > 0f) {
            progPaint.strokeWidth = strokeW * 0.78f
            progPaint.shader = LinearGradient(
                sx, sy, ex, ey,
                intArrayOf(accentBright, accentColor, accentDark, accentColor),
                floatArrayOf(0f, 0.35f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawArc(arcRect, -90f, sweep, false, progPaint)

            // Tip specular catch bead
            val tipRad = Math.toRadians((-90f + sweep).toDouble())
            val tx = (cx + cos(tipRad) * trackR).toFloat()
            val ty = (cy + sin(tipRad) * trackR).toFloat()
            glintPaint.shader = RadialGradient(
                tx, ty, strokeW * 0.65f,
                intArrayOf(Color.argb(220, 255, 252, 240), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(tx, ty, strokeW * 0.65f, glintPaint)
        }

        // 6. Subtle moving reflection glaze across glass crystal
        glintPaint.shader = SweepGradient(
            cx, cy,
            intArrayOf(
                Color.TRANSPARENT,
                Color.argb(20, 255, 255, 255),
                Color.TRANSPARENT,
                Color.argb(12, 255, 255, 255),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.14f + lx * 0.06f, 0.32f, 0.66f, 1f)
        )
        canvas.drawCircle(cx, cy, faceR * 0.96f, glintPaint)

        // 7. Engraved metallic center text
        titlePaint.textSize = size * 0.30f
        titlePaint.shader = LinearGradient(
            cx, cy - size * 0.2f, cx, cy + size * 0.1f,
            intArrayOf(Color.parseColor("#FFFFFF"), accentBright, accentColor),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        val titleBaseline = cy + size * 0.04f
        canvas.drawText(centerTitle, cx, titleBaseline, titlePaint)

        subPaint.textSize = size * 0.088f
        subPaint.shader = null
        subPaint.color = MetalPalette.TEXT_SECONDARY
        canvas.drawText(centerSubtitle, cx, cy + size * 0.21f, subPaint)
    }
}

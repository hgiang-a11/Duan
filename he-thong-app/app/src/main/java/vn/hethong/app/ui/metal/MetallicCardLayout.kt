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
import android.view.MotionEvent
import android.widget.FrameLayout
import vn.hethong.app.HeThongApp
import vn.hethong.app.ui.theme.MetalPalette

/**
 * CNC-machined 3D beveled black titanium plate container.
 * Features:
 * - Procedural brushed metal grain texture
 * - Real-time specular sheen gliding with gyroscope / touch light vector
 * - Multi-stop chamfered rim catchlight (bright facing light, deep shadow opposite)
 * - Recessed inner shadow groove for tangible 3D machined depth
 * - Optional interactive 3D perspective tilt when touched!
 */
class MetallicCardLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs), MetallicLightEngine.Listener {

    enum class Finish {
        TITANIUM,       // Classic brushed dark gunmetal + chrome rim
        BRASS,          // Subtle champagne brass bevel highlight (hero / level-up / rare)
        PATINA_SAGE,    // Muted green-steel accent (done / Đạt)
        SLATE_BRONZE,   // Muted bronze warning (Gần đạt / pending)
        OXIDE_CRIMSON,  // Muted anodized dark crimson (penalty / reset warning)
        RECESSED_WELL   // Carved-in matte obsidian groove
    }

    var finish: Finish = Finish.TITANIUM
        set(value) { field = value; invalidate() }

    var cornerRadiusDp: Float = 16f
        set(value) { field = value; invalidate() }

    var enable3DTilt: Boolean = false

    private var lx = -0.35f
    private var ly = -0.55f

    private val rect = RectF()
    private val innerRect = RectF()
    private val clipPath = Path()

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = BrushedMetalTexture.getFineGrainShader()
        alpha = 155
    }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    init {
        setWillNotDraw(false)
        cameraDistance = context.resources.displayMetrics.density * 2800f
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

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val w = width.toFloat().coerceAtLeast(1f)
        val h = height.toFloat().coerceAtLeast(1f)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                val nx = (ev.x / w).coerceIn(0f, 1f)
                val ny = (ev.y / h).coerceIn(0f, 1f)
                HeThongApp.lightEngine.pulseTouch(nx, ny)
                if (enable3DTilt) {
                    val rotY = (nx - 0.5f) * 9f
                    val rotX = -(ny - 0.5f) * 9f
                    rotationX = rotX
                    rotationY = rotY
                    scaleX = 0.992f
                    scaleY = 0.992f
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (enable3DTilt) {
                    animate().rotationX(0f).rotationY(0f).scaleX(1f).scaleY(1f)
                        .setDuration(240L).start()
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 2f || h <= 2f) return

        val pad = MetalPalette.dp(context, 1.5f)
        val r = MetalPalette.dp(context, cornerRadiusDp)
        rect.set(pad, pad, w - pad, h - pad)

        val isRecessed = finish == Finish.RECESSED_WELL

        // Subtle grounded drop shadow beneath raised metal plates
        if (!isRecessed) {
            shadowPaint.color = Color.argb(120, 0, 0, 0)
            canvas.drawRoundRect(pad, pad + MetalPalette.dp(context, 2f), w - pad, h, r, r, shadowPaint)
        }

        // Dynamic light axis across card
        val sx = w * (0.5f + lx * 0.55f)
        val sy = h * (0.5f + ly * 0.55f)
        val ex = w - sx
        val ey = h - sy

        // 1. Base Metallic Body Gradient
        val bodyColors = when (finish) {
            Finish.TITANIUM -> intArrayOf(
                Color.parseColor("#23272E"),
                Color.parseColor("#14171B"),
                Color.parseColor("#0C0E11")
            )
            Finish.BRASS -> intArrayOf(
                Color.parseColor("#26221B"),
                Color.parseColor("#161411"),
                Color.parseColor("#0D0C0A")
            )
            Finish.PATINA_SAGE -> intArrayOf(
                Color.parseColor("#18241E"),
                Color.parseColor("#101714"),
                Color.parseColor("#0B0F0D")
            )
            Finish.SLATE_BRONZE -> intArrayOf(
                Color.parseColor("#261E16"),
                Color.parseColor("#16120E"),
                Color.parseColor("#0E0B09")
            )
            Finish.OXIDE_CRIMSON -> intArrayOf(
                Color.parseColor("#271617"),
                Color.parseColor("#170E0F"),
                Color.parseColor("#0E0909")
            )
            Finish.RECESSED_WELL -> intArrayOf(
                Color.parseColor("#050607"),
                Color.parseColor("#090B0E"),
                Color.parseColor("#0E1014")
            )
        }
        basePaint.shader = LinearGradient(
            if (isRecessed) 0f else sx,
            if (isRecessed) 0f else sy,
            if (isRecessed) w else ex,
            if (isRecessed) h else ey,
            bodyColors,
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, r, r, basePaint)

        // 2. Clipped brushed grain & moving diagonal specular band
        canvas.save()
        clipPath.reset()
        clipPath.addRoundRect(rect, r, r, Path.Direction.CW)
        canvas.clipPath(clipPath)

        canvas.drawRect(rect, grainPaint)

        if (!isRecessed) {
            val bandShift = (lx * 0.48f + ly * 0.25f)
            val cx = w * (0.5f + bandShift)
            val sheenAlpha = when (finish) {
                Finish.BRASS -> 36
                Finish.OXIDE_CRIMSON -> 28
                else -> 32
            }
            val sheenTint = when (finish) {
                Finish.BRASS -> Color.argb(sheenAlpha, 241, 223, 182)
                Finish.PATINA_SAGE -> Color.argb(sheenAlpha, 165, 220, 190)
                Finish.SLATE_BRONZE -> Color.argb(sheenAlpha, 232, 190, 138)
                Finish.OXIDE_CRIMSON -> Color.argb(sheenAlpha, 235, 145, 145)
                else -> Color.argb(sheenAlpha, 226, 232, 240)
            }
            sheenPaint.shader = LinearGradient(
                cx - w * 0.55f, 0f,
                cx + w * 0.55f, h,
                intArrayOf(Color.TRANSPARENT, sheenTint, Color.TRANSPARENT),
                floatArrayOf(0.28f, 0.50f, 0.72f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(rect, sheenPaint)
        }
        canvas.restore()

        // 3. Machined Inner Recessed Groove (depth catch)
        val inset = MetalPalette.dp(context, 2.5f)
        innerRect.set(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset)
        groovePaint.strokeWidth = MetalPalette.dp(context, 0.8f)
        groovePaint.shader = null
        groovePaint.color = if (isRecessed) Color.argb(70, 255, 255, 255) else Color.argb(95, 0, 0, 0)
        canvas.drawRoundRect(innerRect, (r - inset).coerceAtLeast(2f), (r - inset).coerceAtLeast(2f), groovePaint)

        // 4. Outer Chamfered Specular Bevel Rim (rotates dynamically with light vector!)
        rimPaint.strokeWidth = MetalPalette.dp(context, if (finish == Finish.BRASS) 1.35f else 1.15f)
        val rimHighlight = when (finish) {
            Finish.BRASS -> Color.argb(215, 241, 223, 182)
            Finish.PATINA_SAGE -> Color.argb(185, 125, 196, 156)
            Finish.SLATE_BRONZE -> Color.argb(185, 214, 168, 112)
            Finish.OXIDE_CRIMSON -> Color.argb(190, 214, 108, 108)
            Finish.RECESSED_WELL -> Color.argb(65, 180, 190, 204)
            Finish.TITANIUM -> Color.argb(175, 215, 222, 232)
        }
        val rimMid = when (finish) {
            Finish.BRASS -> Color.argb(95, 185, 150, 92)
            Finish.PATINA_SAGE -> Color.argb(70, 74, 128, 98)
            Finish.SLATE_BRONZE -> Color.argb(75, 148, 108, 62)
            Finish.OXIDE_CRIMSON -> Color.argb(80, 138, 62, 62)
            Finish.RECESSED_WELL -> Color.argb(30, 60, 66, 76)
            Finish.TITANIUM -> Color.argb(65, 92, 100, 112)
        }
        val rimShadow = Color.argb(220, 10, 12, 15)
        val rimTail = when (finish) {
            Finish.BRASS -> Color.argb(110, 201, 168, 106)
            else -> Color.argb(85, 150, 160, 174)
        }
        rimPaint.shader = LinearGradient(
            if (isRecessed) w else sx,
            if (isRecessed) h else sy,
            if (isRecessed) 0f else ex,
            if (isRecessed) 0f else ey,
            intArrayOf(rimHighlight, rimMid, rimShadow, rimTail),
            floatArrayOf(0f, 0.36f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, r, r, rimPaint)
    }
}

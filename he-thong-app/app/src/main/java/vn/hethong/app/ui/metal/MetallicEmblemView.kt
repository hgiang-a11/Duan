package vn.hethong.app.ui.metal

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import vn.hethong.app.HeThongApp
import vn.hethong.app.ui.theme.MetalPalette
import kotlin.math.min

/**
 * Faceted 3D octagonal titanium shield emblem.
 * Each chamfered facet calculates real directional shading from the live light vector (lx, ly),
 * giving unmistakable physical 3D machined metal relief.
 */
class MetallicEmblemView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs), MetallicLightEngine.Listener {

    var emblemText: String = "E"
        set(value) { field = value; invalidate() }

    var isGoldTier: Boolean = false
        set(value) { field = value; invalidate() }

    private var lx = -0.35f
    private var ly = -0.55f

    private val path = Path()
    private val facetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = MetalPalette.FONT_CONDENSED_BOLD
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

    private fun shadeFacet(nx: Float, ny: Float): Int {
        // Simple Phong-inspired metallic diffuse + specular highlight
        val dot = (nx * lx + ny * ly + 0.65f * 0.72f).coerceIn(0f, 1f)
        val spec = Math.pow(dot.toDouble(), 5.0).toFloat()
        return if (isGoldTier) {
            val r = (48 + dot * 135 + spec * 72).toInt().coerceIn(0, 255)
            val g = (38 + dot * 108 + spec * 68).toInt().coerceIn(0, 255)
            val b = (22 + dot * 56 + spec * 44).toInt().coerceIn(0, 255)
            Color.rgb(r, g, b)
        } else {
            val r = (34 + dot * 112 + spec * 88).toInt().coerceIn(0, 255)
            val g = (38 + dot * 118 + spec * 90).toInt().coerceIn(0, 255)
            val b = (44 + dot * 124 + spec * 96).toInt().coerceIn(0, 255)
            Color.rgb(r, g, b)
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val s = min(w, h)
        if (s <= 10f) return
        val cx = w / 2f
        val cy = h / 2f
        val rOut = s * 0.46f
        val rIn = s * 0.34f

        // 6 vertices of pointed shield
        val outer = arrayOf(
            cx to (cy - rOut),
            (cx + rOut * 0.85f) to (cy - rOut * 0.42f),
            (cx + rOut * 0.78f) to (cy + rOut * 0.35f),
            cx to (cy + rOut),
            (cx - rOut * 0.78f) to (cy + rOut * 0.35f),
            (cx - rOut * 0.85f) to (cy - rOut * 0.42f)
        )
        val inner = arrayOf(
            cx to (cy - rIn),
            (cx + rIn * 0.85f) to (cy - rIn * 0.42f),
            (cx + rIn * 0.78f) to (cy + rIn * 0.35f),
            cx to (cy + rIn),
            (cx - rIn * 0.78f) to (cy + rIn * 0.35f),
            (cx - rIn * 0.85f) to (cy - rIn * 0.42f)
        )
        // Outward bevel normals for each of the 6 trapezoidal facets
        val normals = arrayOf(
            0.45f to -0.85f,
            0.95f to -0.10f,
            0.55f to 0.82f,
            -0.55f to 0.82f,
            -0.95f to -0.10f,
            -0.45f to -0.85f
        )

        for (i in 0 until 6) {
            val j = (i + 1) % 6
            path.reset()
            path.moveTo(outer[i].first, outer[i].second)
            path.lineTo(outer[j].first, outer[j].second)
            path.lineTo(inner[j].first, inner[j].second)
            path.lineTo(inner[i].first, inner[i].second)
            path.close()
            facetPaint.color = shadeFacet(normals[i].first, normals[i].second)
            canvas.drawPath(path, facetPaint)
        }

        // Recessed inner core
        path.reset()
        path.moveTo(inner[0].first, inner[0].second)
        for (i in 1 until 6) path.lineTo(inner[i].first, inner[i].second)
        path.close()
        facetPaint.shader = LinearGradient(
            cx - rIn, cy - rIn, cx + rIn, cy + rIn,
            intArrayOf(Color.parseColor("#1B1E23"), Color.parseColor("#0B0D10")),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, facetPaint)
        facetPaint.shader = null

        strokePaint.strokeWidth = MetalPalette.dp(context, 0.9f)
        strokePaint.color = if (isGoldTier) Color.argb(140, 241, 223, 182) else Color.argb(110, 210, 218, 228)
        canvas.drawPath(path, strokePaint)

        // Engraved letter
        textPaint.textSize = s * 0.34f
        textPaint.shader = LinearGradient(
            cx, cy - s * 0.16f, cx, cy + s * 0.16f,
            if (isGoldTier) intArrayOf(Color.parseColor("#FFF4D6"), MetalPalette.BRASS_MID, MetalPalette.BRASS_DARK)
            else intArrayOf(Color.parseColor("#FFFFFF"), MetalPalette.TITANIUM_BRIGHT, MetalPalette.TITANIUM_MID),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        val baseline = cy - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(emblemText, cx, baseline, textPaint)
    }
}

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
import vn.hethong.app.data.WeightEntry
import vn.hethong.app.engine.TimeUtils
import vn.hethong.app.ui.theme.MetalPalette

/**
 * Brushed metal engraved sparkline chart for Sunday weight tracking.
 */
class MetallicSparklineView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var entries: List<WeightEntry> = emptyList()
        set(value) { field = value; invalidate() }

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(45, 175, 185, 198)
        strokeWidth = 1.2f
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MetalPalette.TEXT_MUTED
        typeface = MetalPalette.FONT_SANS
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 20f || h <= 20f || entries.isEmpty()) return

        val padL = MetalPalette.dp(context, 42f)
        val padR = MetalPalette.dp(context, 16f)
        val padT = MetalPalette.dp(context, 16f)
        val padB = MetalPalette.dp(context, 24f)
        val chartW = (w - padL - padR).coerceAtLeast(10f)
        val chartH = (h - padT - padB).coerceAtLeast(10f)

        val minKg = (entries.minOf { it.kg } - 0.6).coerceAtLeast(30.0)
        val maxKg = (entries.maxOf { it.kg } + 0.8).coerceAtLeast(minKg + 1.5)
        val range = (maxKg - minKg).coerceAtLeast(0.5)

        textPaint.textSize = MetalPalette.dp(context, 10f)
        for (i in 0..2) {
            val frac = i / 2f
            val y = padT + chartH * (1f - frac)
            canvas.drawLine(padL, y, w - padR, y, gridPaint)
            val valKg = minKg + range * frac
            canvas.drawText(TimeUtils.formatWeight(valKg), MetalPalette.dp(context, 4f), y + MetalPalette.dp(context, 3.5f), textPaint)
        }

        val pts = entries.mapIndexed { idx, e ->
            val x = if (entries.size == 1) padL + chartW / 2f else padL + chartW * idx / (entries.size - 1)
            val y = padT + chartH * (1f - ((e.kg - minKg) / range).toFloat())
            x to y
        }

        if (pts.size >= 2) {
            val path = Path()
            val fill = Path()
            path.moveTo(pts[0].first, pts[0].second)
            fill.moveTo(pts[0].first, padT + chartH)
            fill.lineTo(pts[0].first, pts[0].second)
            for (i in 1 until pts.size) {
                path.lineTo(pts[i].first, pts[i].second)
                fill.lineTo(pts[i].first, pts[i].second)
            }
            fill.lineTo(pts.last().first, padT + chartH)
            fill.close()

            fillPaint.shader = LinearGradient(
                0f, padT, 0f, padT + chartH,
                intArrayOf(Color.argb(68, 201, 168, 106), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawPath(fill, fillPaint)

            linePaint.strokeWidth = MetalPalette.dp(context, 2.2f)
            linePaint.shader = LinearGradient(
                padL, 0f, w - padR, 0f,
                intArrayOf(MetalPalette.TITANIUM_MID, MetalPalette.BRASS_BRIGHT, MetalPalette.BRASS_MID),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawPath(path, linePaint)
        }

        pts.forEachIndexed { idx, (x, y) ->
            dotPaint.color = MetalPalette.OBSIDIAN_DEEP
            canvas.drawCircle(x, y, MetalPalette.dp(context, 5.5f), dotPaint)
            dotPaint.color = if (idx == pts.lastIndex) MetalPalette.BRASS_BRIGHT else MetalPalette.TITANIUM_BRIGHT
            canvas.drawCircle(x, y, MetalPalette.dp(context, 3.6f), dotPaint)
            if (idx == 0 || idx == pts.lastIndex || entries.size <= 5) {
                val lbl = TimeUtils.formatShort(TimeUtils.parseIso(entries[idx].dateIso))
                textPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(lbl, x, h - MetalPalette.dp(context, 6f), textPaint)
                textPaint.textAlign = Paint.Align.LEFT
            }
        }
    }
}

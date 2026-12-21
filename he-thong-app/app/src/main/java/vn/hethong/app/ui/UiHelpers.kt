package vn.hethong.app.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import vn.hethong.app.ui.metal.MetallicButton
import vn.hethong.app.ui.metal.MetallicCardLayout
import vn.hethong.app.ui.theme.MetalPalette

object UiHelpers {

    fun lpMatchWrap(topMarginDp: Float = 0f, bottomMarginDp: Float = 0f, ctx: Context? = null): LinearLayout.LayoutParams {
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        if (ctx != null) {
            lp.topMargin = MetalPalette.dpi(ctx, topMarginDp)
            lp.bottomMargin = MetalPalette.dpi(ctx, bottomMarginDp)
        }
        return lp
    }

    fun makeCard(
        ctx: Context,
        finish: MetallicCardLayout.Finish = MetallicCardLayout.Finish.TITANIUM,
        padDp: Float = 16f,
        cornerDp: Float = 16f,
        tilt: Boolean = false
    ): Pair<MetallicCardLayout, LinearLayout> {
        val card = MetallicCardLayout(ctx).apply {
            this.finish = finish
            this.cornerRadiusDp = cornerDp
            this.enable3DTilt = tilt
        }
        val inner = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            val p = MetalPalette.dpi(ctx, padDp)
            setPadding(p, p, p, p)
        }
        card.addView(inner, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return card to inner
    }

    fun sectionHeader(ctx: Context, title: String, rightText: String = ""): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(MetalPalette.dpi(ctx, 2f), MetalPalette.dpi(ctx, 14f), MetalPalette.dpi(ctx, 2f), MetalPalette.dpi(ctx, 6f))
        }
        val tv = TextView(ctx).apply {
            text = title.uppercase()
            textSize = 11.5f
            typeface = MetalPalette.FONT_BOLD
            letterSpacing = 0.14f
            setTextColor(MetalPalette.TITANIUM_BRIGHT)
        }
        row.addView(tv, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (rightText.isNotEmpty()) {
            val rv = TextView(ctx).apply {
                text = rightText
                textSize = 11f
                typeface = MetalPalette.FONT_MEDIUM
                setTextColor(MetalPalette.TEXT_MUTED)
            }
            row.addView(rv)
        }
        return row
    }

    fun text(
        ctx: Context,
        content: String,
        sizeSp: Float = 13.5f,
        color: Int = MetalPalette.TEXT_PRIMARY,
        bold: Boolean = false,
        condensed: Boolean = false
    ): TextView = TextView(ctx).apply {
        text = content
        textSize = sizeSp
        setTextColor(color)
        typeface = when {
            condensed -> MetalPalette.FONT_CONDENSED_BOLD
            bold -> MetalPalette.FONT_BOLD
            else -> MetalPalette.FONT_SANS
        }
        fontFeatureSettings = "tnum"
    }

    fun badge(ctx: Context, label: String, textColor: Int, bgColor: Int, strokeColor: Int): TextView {
        return TextView(ctx).apply {
            text = label
            textSize = 10.5f
            typeface = MetalPalette.FONT_BOLD
            letterSpacing = 0.06f
            setTextColor(textColor)
            val hp = MetalPalette.dpi(ctx, 8f)
            val vp = MetalPalette.dpi(ctx, 3f)
            setPadding(hp, vp, hp, vp)
            background = GradientDrawable().apply {
                cornerRadius = MetalPalette.dp(ctx, 6f)
                setColor(bgColor)
                setStroke(MetalPalette.dpi(ctx, 0.8f), strokeColor)
            }
        }
    }

    fun divider(ctx: Context, topDp: Float = 8f, bottomDp: Float = 8f): View {
        return View(ctx).apply {
            setBackgroundColor(Color.argb(42, 200, 210, 224))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                MetalPalette.dpi(ctx, 0.8f)
            ).apply {
                topMargin = MetalPalette.dpi(ctx, topDp)
                bottomMargin = MetalPalette.dpi(ctx, bottomDp)
            }
        }
    }

    fun button(
        ctx: Context,
        label: String,
        style: MetallicButton.Style = MetallicButton.Style.STEEL,
        onClick: () -> Unit
    ): MetallicButton = MetallicButton(ctx).apply {
        text = label
        buttonStyle = style
        setOnClickListener { onClick() }
    }

    fun input(
        ctx: Context,
        hint: String,
        number: Boolean = false,
        decimal: Boolean = false,
        multiLine: Boolean = false,
        initial: String = ""
    ): EditText = EditText(ctx).apply {
        this.hint = hint
        setText(initial)
        setHintTextColor(MetalPalette.TEXT_MUTED)
        setTextColor(MetalPalette.TEXT_PRIMARY)
        textSize = 14f
        typeface = MetalPalette.FONT_SANS
        val p = MetalPalette.dpi(ctx, 12f)
        setPadding(p, p, p, p)
        background = GradientDrawable().apply {
            cornerRadius = MetalPalette.dp(ctx, 10f)
            setColor(MetalPalette.WELL_DARK)
            setStroke(MetalPalette.dpi(ctx, 1f), Color.argb(95, 165, 175, 188))
        }
        inputType = when {
            multiLine -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            decimal -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            number -> InputType.TYPE_CLASS_NUMBER
            else -> InputType.TYPE_CLASS_TEXT
        }
        if (multiLine) {
            minLines = 3
            gravity = Gravity.TOP or Gravity.START
        }
    }
}

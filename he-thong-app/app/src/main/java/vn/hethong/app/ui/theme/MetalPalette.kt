package vn.hethong.app.ui.theme

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.util.TypedValue

/**
 * Luxury dark mechanical hardware palette:
 * anodized black titanium, brushed gunmetal steel, satin chrome bevels,
 * warm champagne brass accents (NO sci-fi cyan/blue hologram glows!).
 */
object MetalPalette {
    // Core Obsidian & Gunmetal surfaces
    val OBSIDIAN_DEEP = Color.parseColor("#050607")
    val OBSIDIAN_BG = Color.parseColor("#090A0C")
    val PLATE_TOP = Color.parseColor("#1D2025")
    val PLATE_MID = Color.parseColor("#13161A")
    val PLATE_BOT = Color.parseColor("#0C0E11")
    val WELL_DARK = Color.parseColor("#060709")
    val WELL_MID = Color.parseColor("#0A0B0E")

    // Titanium & Chrome Specular Highlights
    val CHROME_WHITE = Color.parseColor("#F4F6F8")
    val TITANIUM_BRIGHT = Color.parseColor("#CFD5DC")
    val TITANIUM_MID = Color.parseColor("#7D8590")
    val STEEL_DARK = Color.parseColor("#2B3038")
    val STEEL_HAIRLINE = Color.parseColor("#3B414B")

    // Typography
    val TEXT_PRIMARY = Color.parseColor("#F2F4F7")
    val TEXT_SECONDARY = Color.parseColor("#A4ABB5")
    val TEXT_MUTED = Color.parseColor("#676E79")

    // Physical Metal Accents (restrained, high-craft)
    val BRASS_BRIGHT = Color.parseColor("#F1DFB6")
    val BRASS_MID = Color.parseColor("#C9A86A")
    val BRASS_DARK = Color.parseColor("#765E32")

    // Status anodized metals (muted, machined feel)
    val PATINA_SAGE = Color.parseColor("#63A67F")
    val PATINA_SAGE_DARK = Color.parseColor("#264433")
    val SLATE_BRONZE = Color.parseColor("#C49052")
    val SLATE_BRONZE_DARK = Color.parseColor("#4A341C")
    val OXIDE_CRIMSON = Color.parseColor("#C45656")
    val OXIDE_CRIMSON_DARK = Color.parseColor("#4A1D1D")

    // Special Rarity Metal Finishes (for collectible cards)
    val RARITY_COMMON = Color.parseColor("#9DA6B2")      // Brushed Steel
    val RARITY_RARE = Color.parseColor("#C9A86A")        // Champagne Brass
    val RARITY_LEGENDARY = Color.parseColor("#E6D2A2")   // Mirror Gold-Platinum

    val FONT_SANS: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    val FONT_MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    val FONT_BOLD: Typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    val FONT_CONDENSED_BOLD: Typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    val FONT_MONO: Typeface = Typeface.create("monospace", Typeface.NORMAL)

    fun dp(ctx: Context, v: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics)

    fun dpi(ctx: Context, v: Float): Int = dp(ctx, v).toInt()
}

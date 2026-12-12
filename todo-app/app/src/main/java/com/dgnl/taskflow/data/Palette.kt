package com.dgnl.taskflow.data

/*
 * Bang mau nhan cua cac danh sach, dang so ARGB.
 * Dung chung cho giao dien (Compose), thong bao va tien ich man hinh chinh.
 */

val ACCENT_ARGB: IntArray = intArrayOf(
    0xFF4C8DFF.toInt(), // xanh duong
    0xFF8B5CF6.toInt(), // tim
    0xFF2ECC8F.toInt(), // xanh la
    0xFFF5A524.toInt(), // cam
    0xFFFF5470.toInt(), // hong
    0xFF22C1DC.toInt(), // xanh ngoc
    0xFFE2E8F0.toInt()  // bac
)

/** Mau nhan thu [index] (tu quay vong neu vuot qua so mau). */
fun accentArgb(index: Int): Int = ACCENT_ARGB[index.mod(ACCENT_ARGB.size)]

/** Chi so mau hop le (0..6) cua [index]. */
fun accentIndex(index: Int): Int = index.mod(ACCENT_ARGB.size)

/** Tron mau [top] len nen [bottom] voi do dam [amount] (0..1), ket qua la mau dac. */
fun blendArgb(top: Int, bottom: Int, amount: Float): Int {
    val a = amount.coerceIn(0f, 1f)
    fun ch(shift: Int): Int {
        val t = (top ushr shift) and 0xFF
        val b = (bottom ushr shift) and 0xFF
        return Math.round(b + (t - b) * a).coerceIn(0, 255)
    }
    return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

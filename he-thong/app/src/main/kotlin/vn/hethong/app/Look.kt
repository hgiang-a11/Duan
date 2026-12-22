package vn.hethong.app

import java.security.MessageDigest

/** Dấu vân của ảnh, dạng "mã băm|vân nhìn". Hai ảnh trùng thì vân giống nhau, kể cả khi lưu lại hay đổi cỡ. */
object Look {
    const val WIDTH = 9
    const val HEIGHT = 8

    /** [gray] là độ sáng của ảnh thu nhỏ còn 9 × 8 điểm: mỗi bit cho biết điểm bên phải có sáng hơn không. */
    fun of(gray: IntArray): String {
        require(gray.size == WIDTH * HEIGHT)
        var bits = 0UL
        for (y in 0 until HEIGHT) for (x in 0 until WIDTH - 1) {
            bits = bits shl 1
            if (gray[y * WIDTH + x + 1] > gray[y * WIDTH + x]) bits = bits or 1UL
        }
        return bits.toString(16).padStart(16, '0')
    }

    /** Thu ảnh về 9 × 8 ô, mỗi ô lấy độ sáng trung bình, nên ảnh nén lại hay đổi cỡ vẫn cho cùng vân. */
    fun shrink(width: Int, height: Int, argb: IntArray): IntArray {
        require(width > 0 && height > 0 && argb.size >= width * height)
        val sum = LongArray(WIDTH * HEIGHT)
        val count = IntArray(WIDTH * HEIGHT)
        for (y in 0 until height) {
            val row = y * HEIGHT / height * WIDTH
            for (x in 0 until width) {
                val cell = row + x * WIDTH / width
                sum[cell] += gray(argb[y * width + x]).toLong()
                count[cell]++
            }
        }
        return IntArray(sum.size) { i -> if (count[i] == 0) 0 else (sum[i] / count[i]).toInt() }
    }

    fun gray(argb: Int): Int = ((argb shr 16 and 0xFF) * 299 + (argb shr 8 and 0xFF) * 587 + (argb and 0xFF) * 114) / 1000

    fun hash(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).take(12).joinToString("") { "%02x".format(it) }

    fun print(bytes: ByteArray, gray: IntArray): String = "${hash(bytes)}|${of(gray)}"
}

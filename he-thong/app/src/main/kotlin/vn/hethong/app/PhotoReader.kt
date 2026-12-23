package vn.hethong.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.LocalDate
import vn.hethong.app.ui.Photo
import vn.hethong.core.Moment

/** Đọc ảnh vừa chụp hoặc vừa chọn: lấy dấu vân, ảnh nhỏ để hiện và ngày chụp. Ảnh gốc không được giữ lại. */
object PhotoReader {
    private const val LIMIT = 60 * 1024 * 1024
    private const val THUMB = 200
    private const val SENT = 1024

    /** [fresh] = vừa chụp bằng máy ảnh trong app, khỏi cần xem ngày chụp. [keepSmall] = làm thêm bản thu nhỏ, để gửi Claude đọc hoặc để cắt ảnh đại diện. */
    fun read(context: Context, uri: Uri, fresh: Boolean, keepSmall: Boolean = false): Photo? {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readUpTo(LIMIT) } ?: return null
        val exif = runCatching { ExifInterface(ByteArrayInputStream(bytes)) }.getOrNull()
        val picture = decode(bytes)?.let { turn(it, exif) } ?: return null
        val small = shrunk(picture, 480)
        val pixels = IntArray(small.width * small.height).also { small.getPixels(it, 0, small.width, 0, 0, small.width, small.height) }
        return Photo(Look.print(bytes, Look.shrink(small.width, small.height, pixels)), thumb(picture).asImageBitmap(), if (fresh) null else takenOn(context, uri, exif), if (keepSmall) jpeg(picture) else null)
    }

    private fun InputStream.readUpTo(limit: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = read(buffer)
            if (n < 0) return out.toByteArray()
            if (out.size() + n > limit) return null
            out.write(buffer, 0, n)
        }
    }

    private fun decode(bytes: ByteArray): Bitmap? {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, size)
        if (size.outWidth <= 0 || size.outHeight <= 0) return null
        var sample = 1
        while (minOf(size.outWidth, size.outHeight) / (sample * 2) >= THUMB * 2) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun turn(bitmap: Bitmap, exif: ExifInterface?): Bitmap {
        val angle = when (exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(angle) }, true)
    }

    /** Thu cạnh dài về nhiều nhất [side] điểm. */
    private fun shrunk(bitmap: Bitmap, side: Int): Bitmap {
        val long = maxOf(bitmap.width, bitmap.height)
        if (long <= side) return bitmap
        return Bitmap.createScaledBitmap(bitmap, (bitmap.width * side / long).coerceAtLeast(1), (bitmap.height * side / long).coerceAtLeast(1), true)
    }

    /** Bản gửi đi được nén lại nên không còn nơi chụp, ngày giờ hay tên máy ghi trong ảnh gốc. */
    private fun jpeg(bitmap: Bitmap): ByteArray = ByteArrayOutputStream().also { shrunk(bitmap, SENT).compress(Bitmap.CompressFormat.JPEG, 82, it) }.toByteArray()

    private fun thumb(bitmap: Bitmap): Bitmap {
        val side = minOf(bitmap.width, bitmap.height)
        val square = Bitmap.createBitmap(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side)
        return Bitmap.createScaledBitmap(square, THUMB, THUMB, true)
    }

    /** Ngày chụp ghi trong ảnh ("2026:12:11 09:20:31"), không có thì hỏi thư viện ảnh của máy. */
    private fun takenOn(context: Context, uri: Uri, exif: ExifInterface?): LocalDate? {
        exifDay(exif?.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))?.let { return it }
        return runCatching {
            context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATE_TAKEN), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0).takeIf { it > 0 }?.let { Moment(it).date } else null
            }
        }.getOrNull()
    }

    internal fun exifDay(text: String?): LocalDate? {
        val m = Regex("^(\\d{4}):(\\d{2}):(\\d{2})").find(text.orEmpty()) ?: return null
        val (y, mo, d) = m.destructured
        return runCatching { LocalDate.of(y.toInt(), mo.toInt(), d.toInt()) }.getOrNull()?.takeIf { it.year >= 2000 }
    }
}

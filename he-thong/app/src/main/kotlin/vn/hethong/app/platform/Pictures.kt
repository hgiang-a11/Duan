package vn.hethong.app.platform

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import java.util.EnumMap
import vn.hethong.app.R
import vn.hethong.app.ui.craft.Picture

private val loaded = EnumMap<Picture, ImageBitmap>(Picture::class.java)

private val Picture.id: Int
    get() = when (this) {
        Picture.WOOD -> R.drawable.go
        Picture.PAPER -> R.drawable.giay
        Picture.PAPER_EDGE -> R.drawable.mep_giay
        Picture.LEATHER -> R.drawable.da
        Picture.LEATHER_EDGE -> R.drawable.mep_da
        Picture.KEY_OAK -> R.drawable.phim_go
        Picture.KEY_GOLD -> R.drawable.phim_vang
        Picture.KEY_RED -> R.drawable.phim_do
        Picture.KEY_GREEN -> R.drawable.phim_xanh
        Picture.KEY_DARK -> R.drawable.phim_toi
        Picture.SEALS -> R.drawable.dau
        Picture.THINGS -> R.drawable.vat_pham
        Picture.PLATE_GOLD -> R.drawable.bien_vang
        Picture.PLATE_SILVER -> R.drawable.bien_bac
        Picture.PLATE_BRONZE -> R.drawable.bien_dong
        Picture.PLATE_OAK -> R.drawable.bien_go
        Picture.BOARD_EDGE -> R.drawable.khung_bang
        Picture.FACES -> R.drawable.chan_dung
    }

/** Ảnh chất liệu, mỗi ảnh chỉ giải nén một lần rồi dùng chung cho mọi màn. */
@Composable
fun picture(which: Picture): ImageBitmap {
    val resources = LocalContext.current.applicationContext.resources
    return loaded.getOrPut(which) { BitmapFactory.decodeResource(resources, which.id, BitmapFactory.Options().apply { inScaled = false }).asImageBitmap() }
}

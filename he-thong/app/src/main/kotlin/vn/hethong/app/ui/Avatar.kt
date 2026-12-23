package vn.hethong.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.util.Base64
import vn.hethong.app.platform.cutSquare
import vn.hethong.app.platform.decoded
import vn.hethong.app.ui.craft.*
import vn.hethong.core.Reply
import vn.hethong.core.Tone

/** Tên mục ảnh của ảnh đại diện, xem [AppModel.photoArrived]. */
const val AVATAR = "anh-dai-dien"

/** Ảnh đại diện lưu ở cỡ này: vừa nét trong hồ sơ, vừa nhẹ cho file dữ liệu. */
private const val SAVED = 384

/** Vùng vuông đang chọn trên ảnh gốc, tính bằng điểm ảnh. Luôn nằm trọn trong ảnh. */
internal data class Cut(val x: Float, val y: Float, val side: Float) {
    /** Kéo đi [pan], phóng [zoom] lần quanh điểm [at]. Các số đo theo khung hiện trên màn, rộng [box]. */
    fun moved(wide: Int, tall: Int, box: Float, at: Offset, pan: Offset, zoom: Float): Cut {
        val whole = minOf(wide, tall).toFloat()
        val next = (side / zoom).coerceIn(whole / MAX_ZOOM, whole)
        // Điểm ảnh đang nằm dưới ngón tay thì đi theo ngón tay.
        val left = x + at.x * side / box - (at.x + pan.x) * next / box
        val top = y + at.y * side / box - (at.y + pan.y) * next / box
        return Cut(left.coerceIn(0f, wide - next), top.coerceIn(0f, tall - next), next)
    }

    /** Phóng quanh điểm chính giữa khung. */
    fun zoomed(wide: Int, tall: Int, zoom: Float): Cut = moved(wide, tall, 1f, Offset(0.5f, 0.5f), Offset.Zero, zoom)

    companion object {
        const val MAX_ZOOM = 4f
        fun middle(wide: Int, tall: Int): Cut = minOf(wide, tall).toFloat().let { Cut((wide - it) / 2, (tall - it) / 2, it) }
    }
}

/** Chọn vùng vuông của ảnh vừa tải lên: kéo để dời, chụm hai ngón hoặc bấm phím để phóng. */
@Composable
fun CropPage(model: AppModel, photo: Photo) {
    val image = remember(photo) { photo.small?.let(::decoded) }
    var cut by remember(photo) { mutableStateOf(image?.let { Cut.middle(it.width, it.height) }) }

    fun use() {
        val from = image ?: return
        val area = cut ?: return
        val side = area.side.toInt().coerceIn(1, minOf(from.width, from.height))
        val bytes = cutSquare(from, area.x.toInt().coerceIn(0, from.width - side), area.y.toInt().coerceIn(0, from.height - side), side, SAVED)
        model.edit { it.copy(playerPhoto = Base64.getEncoder().encodeToString(bytes)) }
        model.close(Page.Crop(photo))
        model.tell(Reply(Tone.OK, "Đã đổi ảnh đại diện"))
    }

    PageFrame(
        "Cắt ảnh", { model.back() },
        bottom = {
            KeyRow {
                Key("Ảnh khác", { model.device.gallery(AVATAR) }, icon = Icon.CAMERA, compact = true)
                Key("Dùng ảnh này", ::use, finish = Finish.GOLD, icon = Icon.CHECK, compact = true, enabled = image != null)
            }
        },
    ) {
        val area = cut
        if (image == null || area == null) {
            Empty("Không đọc được ảnh này. Chọn ảnh khác.")
            return@PageFrame
        }
        val short = minOf(image.width, image.height).toFloat()
        // Kéo trong khung là dời ảnh chứ không cuộn trang, nên khung và phím phóng phải nằm trọn trong màn, kể cả khi xoay ngang.
        val low = LocalTall.current < 480f
        val box = @Composable { side: Dp ->
            CropBox(image, area, Modifier.size(side)) { at, pan, zoom, size -> cut = cut?.moved(image.width, image.height, size, at, pan, zoom) }
        }
        val less = @Composable { IconKey(Icon.MINUS, "Thu nhỏ ảnh", { cut = area.zoomed(image.width, image.height, 0.8f) }, enabled = area.side < short - 0.5f) }
        val more = @Composable { IconKey(Icon.PLUS, "Phóng to ảnh", { cut = area.zoomed(image.width, image.height, 1.25f) }, enabled = area.side > short / Cut.MAX_ZOOM + 0.5f) }
        val much = @Composable { Txt("Phóng ${(short / area.side * 100).toInt()}%", Type.Body, Ink.Text, Modifier.width(130.dp), align = TextAlign.Center, maxLines = 1) }
        if (low) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            box((LocalTall.current - 205f - 25f * LocalDensity.current.fontScale).coerceIn(110f, 260f).dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) { more(); much(); less() }
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) { box(minOf(maxWidth, (LocalTall.current - 352f).coerceIn(150f, 360f).dp)) }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) { less(); much(); more() }
        }
        Txt("Kéo để dời ảnh, chụm hai ngón để phóng to.", Type.Small, Ink.Soft, Modifier.fillMaxWidth(), align = TextAlign.Center)
    }
}

/** Ô vuông hiện đúng phần ảnh sẽ được lấy. */
@Composable
private fun CropBox(image: ImageBitmap, cut: Cut, modifier: Modifier, onMove: (at: Offset, pan: Offset, zoom: Float, box: Float) -> Unit) {
    Canvas(
        modifier.clipToBounds().semantics { contentDescription = "Vùng ảnh đang chọn" }
            .pointerInput(image) { detectTransformGestures { at, pan, zoom, _ -> onMove(at, pan, zoom, size.width.toFloat()) } },
    ) {
        val k = size.width / cut.side
        withTransform({ scale(k, k, Offset.Zero); translate(-cut.x, -cut.y) }) {
            drawImage(image, IntOffset.Zero, IntSize(image.width, image.height), IntOffset.Zero, IntSize(image.width, image.height), filterQuality = FilterQuality.Medium)
        }
        val line = 3.dp.toPx()
        drawRect(Color(0xFF150B05), Offset(line / 2, line / 2), Size(size.width - line, size.height - line), style = Stroke(line))
        drawRect(Color(0xFFE0B04E), Offset(line, line), Size(size.width - 2 * line, size.height - 2 * line), style = Stroke(1.2.dp.toPx()))
    }
}

package vn.hethong.app.ui.metal

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import vn.hethong.app.platform.CodeFont
import vn.hethong.app.platform.TextFont
import vn.hethong.app.platform.TitleFont
import vn.hethong.core.Mark
import vn.hethong.core.Rank
import vn.hethong.core.Tone

/** Màu chữ và màu trạng thái, lấy từ màu của kim loại: gỉ đồng, gỉ sắt, đồng thau, thép tôi. */
object Ink {
    val Bright = Color(0xFFF3F5F7)
    val Text = Color(0xFFDCE0E5)
    val Soft = Color(0xFFA7ADB5)
    val Faint = Color(0xFF868D96)

    /** Gỉ đồng: xong, đạt. */
    val Ok = Color(0xFF86C9AC)
    /** Đồng thau: thưởng, cần chú ý. */
    val Brass = Color(0xFFDCB96F)
    /** Gỉ sắt: lỗi, phạt. */
    val Rust = Color(0xFFE88A6F)
    /** Thép tôi xanh: đang học, thông tin. */
    val Blue = Color(0xFF98B8D8)

    fun of(tone: Tone): Color = when (tone) {
        Tone.OK -> Ok
        Tone.INFO -> Blue
        Tone.WARN -> Brass
        Tone.BAD -> Rust
        Tone.REWARD -> Brass
    }

    fun of(mark: Mark): Color = when (mark) {
        Mark.DONE -> Ok
        Mark.MISSED -> Rust
        Mark.TODO -> Bright
        Mark.DEFERRED, Mark.SKIPPED -> Faint
    }
}

/** Kim loại của từng cấp bậc: sắt, đồng, bạc, vàng, bạch kim, titan tôi màu. */
val Rank.alloy: Alloy
    get() = when (this) {
        Rank.E -> Alloy.IRON
        Rank.D -> Alloy.BRONZE
        Rank.C -> Alloy.SILVER
        Rank.B -> Alloy.GOLD
        Rank.A -> Alloy.PLATINUM
        Rank.S -> Alloy.TITANIUM
    }

val Rank.metalName: String
    get() = when (this) {
        Rank.E -> "Sắt"
        Rank.D -> "Đồng"
        Rank.C -> "Bạc"
        Rank.B -> "Vàng"
        Rank.A -> "Bạch kim"
        Rank.S -> "Titan"
    }

/** Màu chữ hợp với kim loại của cấp bậc. */
val Rank.ink: Color
    get() = when (this) {
        Rank.E -> Color(0xFFC9CDD2)
        Rank.D -> Color(0xFFE3A277)
        Rank.C -> Color(0xFFE4E8EC)
        Rank.B -> Color(0xFFE9C46F)
        Rank.A -> Color(0xFFF0EDE2)
        Rank.S -> Color(0xFFA9B4F2)
    }

private val Trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/** Cỡ chữ. Saira cho số và tiêu đề, Be Vietnam Pro cho nội dung, JetBrains Mono cho mã lệnh. */
object Type {
    private fun title(size: Int, line: Int, weight: FontWeight = FontWeight.SemiBold) =
        TextStyle(fontFamily = TitleFont, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, lineHeightStyle = Trim, fontFeatureSettings = "tnum")

    private fun body(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
        TextStyle(fontFamily = TextFont, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, lineHeightStyle = Trim)

    val Giant = title(66, 66, FontWeight.Bold)
    val Huge = title(48, 50, FontWeight.Bold)
    val Large = title(34, 38)
    val Title = title(25, 30)
    val Head = title(20, 25)
    val Number = title(18, 22)
    val Label = title(15, 19).copy(letterSpacing = 0.02.em)
    val Tiny = title(13, 16, FontWeight.Medium).copy(letterSpacing = 0.02.em)

    val Lead = body(16, 24, FontWeight.Medium)
    val Body = body(15, 22)
    val Strong = body(15, 22, FontWeight.SemiBold)
    val Small = body(13, 19)
    val SmallStrong = body(13, 19, FontWeight.SemiBold)
    val Code = TextStyle(fontFamily = CodeFont, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 20.sp, lineHeightStyle = Trim)
}

/** Ký hiệu mà phông chữ nội dung không có, lấy từ phông mã lệnh để mọi máy hiện giống nhau. */
private const val BORROWED = "→∞πλ√∫▲"

fun dressed(text: String): AnnotatedString {
    if (text.none { it in BORROWED }) return AnnotatedString(text)
    return AnnotatedString.Builder(text).apply {
        text.forEachIndexed { i, c -> if (c in BORROWED) addStyle(SpanStyle(fontFamily = CodeFont), i, i + 1) }
    }.toAnnotatedString()
}

@Composable
fun Txt(
    text: String, style: TextStyle = Type.Body, color: Color = Ink.Text, modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start, maxLines: Int = Int.MAX_VALUE,
) = Txt(remember(text) { dressed(text) }, style, color, modifier, align, maxLines)

@Composable
fun Txt(
    text: AnnotatedString, style: TextStyle = Type.Body, color: Color = Ink.Text, modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start, maxLines: Int = Int.MAX_VALUE, softWrap: Boolean = true,
) = BasicText(
    text, modifier, style.copy(color = color, textAlign = align), maxLines = maxLines, softWrap = softWrap,
    overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
)

package vn.hethong.app.ui.craft

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import vn.hethong.app.platform.CodeFont
import vn.hethong.app.platform.TextFont
import vn.hethong.app.platform.TitleFont
import vn.hethong.core.Mark
import vn.hethong.core.Rank
import vn.hethong.core.Tone

/** Một bộ mực: viết trên giấy thì nâu đen, viết trên gỗ và da thì màu kem. */
class Inks(
    val dark: Boolean, val bright: Color, val text: Color, val soft: Color, val faint: Color,
    val ok: Color, val gold: Color, val red: Color, val blue: Color,
)

val PaperInks = Inks(
    false, Color(0xFF26160B), Color(0xFF352213), Color(0xFF5E432B), Color(0xFF6F5436),
    ok = Color(0xFF2F5E2B), gold = Color(0xFF7A4E0E), red = Color(0xFF8B2418), blue = Color(0xFF29486B),
)
val WoodInks = Inks(
    true, Color(0xFFFBEFD2), Color(0xFFEFDFBC), Color(0xFFD3BE97), Color(0xFFAE9872),
    ok = Color(0xFFAED08C), gold = Color(0xFFECC46C), red = Color(0xFFF59C85), blue = Color(0xFFAECAE4),
)

/** Mực của mặt đang viết lên. Tờ giấy, tấm da tự đổi cho nội dung bên trong. */
val LocalInk = staticCompositionLocalOf { WoodInks }

object Ink {
    val Bright: Color @Composable @ReadOnlyComposable get() = LocalInk.current.bright
    val Text: Color @Composable @ReadOnlyComposable get() = LocalInk.current.text
    val Soft: Color @Composable @ReadOnlyComposable get() = LocalInk.current.soft
    val Faint: Color @Composable @ReadOnlyComposable get() = LocalInk.current.faint
    /** Xong, đạt. */
    val Ok: Color @Composable @ReadOnlyComposable get() = LocalInk.current.ok
    /** Thưởng, cần chú ý. */
    val Gold: Color @Composable @ReadOnlyComposable get() = LocalInk.current.gold
    /** Lỗi, phạt. */
    val Red: Color @Composable @ReadOnlyComposable get() = LocalInk.current.red
    /** Đang học, thông tin. */
    val Blue: Color @Composable @ReadOnlyComposable get() = LocalInk.current.blue

    @Composable
    @ReadOnlyComposable
    fun of(tone: Tone): Color = when (tone) {
        Tone.OK -> Ok
        Tone.INFO -> Blue
        Tone.WARN, Tone.REWARD -> Gold
        Tone.BAD -> Red
    }

    @Composable
    @ReadOnlyComposable
    fun of(mark: Mark): Color = when (mark) {
        Mark.DONE -> Ok
        Mark.MISSED -> Red
        Mark.TODO -> Bright
        Mark.DEFERRED, Mark.SKIPPED -> Faint
    }
}

/** Màu sáp và màu tiền xu. Thứ tự là thứ tự ô trong ảnh con dấu: 5 dấu sáp rồi 5 đồng xu. */
enum class Dye(val onPaper: Color, val onWood: Color, val fill: Color) {
    RED(PaperInks.red, WoodInks.red, Color(0xFFB3281E)),
    GOLD(PaperInks.gold, WoodInks.gold, Color(0xFFD9A02A)),
    GREEN(PaperInks.ok, WoodInks.ok, Color(0xFF4F8C44)),
    BLUE(PaperInks.blue, WoodInks.blue, Color(0xFF3E6FA8)),
    GREY(PaperInks.soft, WoodInks.soft, Color(0xFF6B6560)),
    COIN(PaperInks.gold, WoodInks.gold, Color(0xFFD9A02A)),
    SILVER(Color(0xFF46525E), Color(0xFFDDE5EC), Color(0xFFA9B4BF)),
    BRONZE(Color(0xFF8A4414), Color(0xFFEDAE80), Color(0xFFC0703A)),
    IRON(Color(0xFF4A4642), Color(0xFFCFCBC6), Color(0xFF77736E)),
    HIDE(Color(0xFF5E3A20), Color(0xFFD9A97F), Color(0xFF7A4A28));

    val ink: Color @Composable @ReadOnlyComposable get() = if (LocalInk.current.dark) onWood else onPaper
}

/** Con dấu của từng cấp bậc: xu sắt, đồng, bạc, vàng, rồi sáp lam, sáp đỏ. */
val Rank.dye: Dye
    get() = when (this) {
        Rank.E -> Dye.IRON
        Rank.D -> Dye.BRONZE
        Rank.C -> Dye.SILVER
        Rank.B -> Dye.COIN
        Rank.A -> Dye.BLUE
        Rank.S -> Dye.RED
    }

/** Màu chữ khắc trên con dấu của cấp bậc. */
val Dye.mark: Color get() = if (this == Dye.SILVER || this == Dye.COIN || this == Dye.GOLD || this == Dye.BRONZE) Color(0xFF2A1705) else Color(0xFFFFF4DC)

private val Trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/** Cỡ chữ. Grenze Gotisch cho tiêu đề, Alegreya cho nội dung và số, JetBrains Mono cho đoạn chương trình. */
object Type {
    private fun title(size: Int, line: Int, weight: FontWeight = FontWeight.SemiBold) =
        TextStyle(fontFamily = TitleFont, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, lineHeightStyle = Trim)

    private fun body(size: Int, line: Int, weight: FontWeight = FontWeight.Medium) =
        TextStyle(fontFamily = TextFont, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, lineHeightStyle = Trim)

    val Giant = title(66, 66, FontWeight.Bold)
    val Huge = title(46, 50, FontWeight.Bold)
    val Large = title(34, 39)
    val Title = title(29, 33)
    val Head = title(23, 27)
    val Number = body(19, 23, FontWeight.Bold)
    val Label = body(17, 21, FontWeight.Bold)
    val Tiny = body(15, 18, FontWeight.Bold)

    val Lead = body(18, 25)
    val Body = body(17, 23)
    val Strong = body(17, 23, FontWeight.Bold)
    val Small = body(15, 20)
    val SmallStrong = body(15, 20, FontWeight.Bold)
    val Code = TextStyle(fontFamily = CodeFont, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 20.sp, lineHeightStyle = Trim)
}

@Composable
fun Txt(
    text: String, style: TextStyle = Type.Body, color: Color = Ink.Text, modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start, maxLines: Int = Int.MAX_VALUE,
) = BasicText(text, modifier, style.copy(color = color, textAlign = align), maxLines = maxLines, overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis)

@Composable
fun Txt(
    text: AnnotatedString, style: TextStyle = Type.Body, color: Color = Ink.Text, modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start, maxLines: Int = Int.MAX_VALUE, softWrap: Boolean = true,
) = BasicText(
    text, modifier, style.copy(color = color, textAlign = align), maxLines = maxLines, softWrap = softWrap,
    overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
)

/** Chữ sáng trên gỗ thì có bóng cho nổi, mực trên giấy thì phẳng. */
@Composable
private fun relief(color: Color): Shadow? {
    val d = LocalDensity.current.density
    return if (color.luminance() > 0.35f) Shadow(Color(0xD0000000), Offset(0f, 1.1f * d), 1.6f * d) else null
}

/** Tiêu đề viết kiểu trung cổ. Không viết hoa cả chữ vì kiểu chữ này chỉ đẹp khi hoa chữ đầu. */
@Composable
fun Heading(text: String, style: TextStyle = Type.Title, modifier: Modifier = Modifier, dye: Dye? = null, maxLines: Int = 1, align: TextAlign = TextAlign.Start) =
    Label(text, style, dye?.ink ?: Ink.Bright, modifier, maxLines, align)

/** Nhãn trên phím, tiêu đề nhỏ. */
@Composable
fun Label(text: String, style: TextStyle = Type.Label, color: Color = Ink.Text, modifier: Modifier = Modifier, maxLines: Int = 1, align: TextAlign = TextAlign.Start) =
    BasicText(text, modifier, style.copy(color = color, textAlign = align, shadow = relief(color)), overflow = TextOverflow.Ellipsis, maxLines = maxLines)

/** Số: phông đã có bề ngang chữ số bằng nhau nên đồng hồ đếm không bị giật. */
@Composable
fun Digits(text: String, style: TextStyle = Type.Number, color: Color = Ink.Text, modifier: Modifier = Modifier, dye: Dye? = null) =
    BasicText(text, modifier, style.copy(color = dye?.ink ?: color, shadow = relief(dye?.ink ?: color)), softWrap = false, maxLines = 1)

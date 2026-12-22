package vn.hethong.app.platform

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import vn.hethong.app.R

/** Chữ khắc: tiêu đề, số, nhãn phím. */
val TitleFont: FontFamily = FontFamily(
    Font(R.font.saira_condensed_500, FontWeight.Medium),
    Font(R.font.saira_condensed_600, FontWeight.SemiBold),
    Font(R.font.saira_condensed_700, FontWeight.Bold),
)

/** Chữ đọc. */
val TextFont: FontFamily = FontFamily(
    Font(R.font.be_vietnam_pro_400, FontWeight.Normal),
    Font(R.font.be_vietnam_pro_500, FontWeight.Medium),
    Font(R.font.be_vietnam_pro_600, FontWeight.SemiBold),
)

/** Đoạn chương trình trong bài lập trình, và các ký hiệu toán mà hai phông kia không có. */
val CodeFont: FontFamily = FontFamily(Font(R.font.jetbrains_mono_400, FontWeight.Normal))

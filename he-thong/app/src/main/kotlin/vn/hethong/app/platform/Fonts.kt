package vn.hethong.app.platform

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import vn.hethong.app.R

/** Chữ viết tay kiểu trung cổ: tiêu đề, số cấp. */
val TitleFont: FontFamily = FontFamily(Font(R.font.grenze_gotisch_600, FontWeight.SemiBold), Font(R.font.grenze_gotisch_700, FontWeight.Bold))

/** Chữ sách in cũ: nội dung, nhãn phím, số liệu. */
val TextFont: FontFamily = FontFamily(Font(R.font.alegreya_500, FontWeight.Medium), Font(R.font.alegreya_700, FontWeight.Bold))

/** Đoạn chương trình trong bài lập trình, mã kết bạn. */
val CodeFont: FontFamily = FontFamily(Font(R.font.jetbrains_mono_400, FontWeight.Normal))

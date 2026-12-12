package com.dgnl.taskflow.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Cac bieu tuong rieng cua app (ve bang duong cong, khong can them thu vien). */
object AppIcons {

    /** Hinh ngoi sao lap lanh: dung cho nut tro ly Claude. */
    val Sparkle: ImageVector by lazy {
        ImageVector.Builder(
            name = "Sparkle",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(10f, 2.5f)
                curveTo(10.6f, 7.4f, 13.6f, 10.4f, 18.5f, 11f)
                curveTo(13.6f, 11.6f, 10.6f, 14.6f, 10f, 19.5f)
                curveTo(9.4f, 14.6f, 6.4f, 11.6f, 1.5f, 11f)
                curveTo(6.4f, 10.4f, 9.4f, 7.4f, 10f, 2.5f)
                close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(19f, 14f)
                curveTo(19.3f, 16.2f, 20.3f, 17.2f, 22.5f, 17.5f)
                curveTo(20.3f, 17.8f, 19.3f, 18.8f, 19f, 21f)
                curveTo(18.7f, 18.8f, 17.7f, 17.8f, 15.5f, 17.5f)
                curveTo(17.7f, 17.2f, 18.7f, 16.2f, 19f, 14f)
                close()
            }
        }.build()
    }
}

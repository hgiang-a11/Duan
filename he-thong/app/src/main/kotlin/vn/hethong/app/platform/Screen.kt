package vn.hethong.app.platform

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed

/** Phần rìa bị thanh trạng thái, thanh điều hướng, tai thỏ che. */
@Composable
fun safeArea(): PaddingValues = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()

/** Nhấc nội dung lên trên bàn phím. Thanh điều hướng đã được chừa sẵn nên trừ ra. */
fun Modifier.aboveKeyboard(): Modifier = composed { windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars)) }

@Composable
fun BackPress(enabled: Boolean, onBack: () -> Unit) = BackHandler(enabled, onBack)

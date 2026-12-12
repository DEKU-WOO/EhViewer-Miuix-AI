package com.ehviewer.core.ui.liquid

import android.os.Build
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.DialogWindowProvider
import kotlin.math.roundToInt

@Composable
internal actual fun ApplyDialogWindowBlur(blurRadius: Dp) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val view = LocalView.current
    val radiusPx = with(LocalDensity.current) { blurRadius.toPx().roundToInt().coerceAtLeast(1) }
    SideEffect {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        runCatching {
            dialogWindow.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            dialogWindow.attributes = dialogWindow.attributes.apply {
                blurBehindRadius = radiusPx
            }
            dialogWindow.setBackgroundBlurRadius(radiusPx)
        }
    }
}

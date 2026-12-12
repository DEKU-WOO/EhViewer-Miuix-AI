package com.ehviewer.core.ui.liquid

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 在 Android 12+ (API 31+) 独立 Dialog 窗口上启用系统原生 SurfaceFlinger 背景模糊（`blurBehindRadius` / `backgroundBlurRadius`）。
 * 该模糊由系统合成器直接完成，完全不参与应用内 RenderNode / SkiaDisplayList 递归，100% 避免 Android 17 栈溢出。
 */
@Composable
internal expect fun ApplyDialogWindowBlur(blurRadius: Dp = 20.dp)

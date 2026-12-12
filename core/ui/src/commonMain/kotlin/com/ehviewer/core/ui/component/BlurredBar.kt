package com.ehviewer.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ehviewer.core.ui.liquid.BackdropReentryGuard
import com.ehviewer.core.ui.liquid.guarded
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 带有底色保护与平台着色器能力检测的 Backdrop 采样源。
 *
 * 1. 运行时熔断：若硬件/平台不支持 RuntimeShader (Android < API 33) 或主动禁用模糊，返回 null；
 * 2. 底色注入：在 onDraw 最底层绘制 surfaceColor，确保采样源在透明区域有不透明背景支撑，杜绝 Skia 高斯模糊边缘采样透明导致的暗黑伪影与噪点。
 *
 * @param enableBlur 是否启用模糊采样
 */
@Composable
fun rememberBlurBackdrop(enableBlur: Boolean = true): LayerBackdrop? {
    if (!enableBlur || !isRuntimeShaderSupported() || LocalRecordingBackdrops.current.size >= 2) return null
    val surfaceColor = MiuixTheme.colorScheme.surface
    val selfRef = remember { arrayOfNulls<LayerBackdrop>(1) }
    val backdrop = rememberLayerBackdrop {
        BackdropReentryGuard.withRecording(selfRef[0]) {
            drawRect(surfaceColor)
            drawContent()
        }
    }.also { selfRef[0] = it }
    return backdrop
}

/**
 * Xiaomi HyperOS / MIUIX 官方规范沉浸式顶部毛玻璃包装器。
 *
 * 采用组合包装机制包裹官方原生 TopAppBar 或 SmallTopAppBar：
 * 1. 动态尺寸自适应：使用 matchParentSize() 自动适应顶栏展开（大标题）与折叠（小标题）时的实时高度；
 * 2. 动态滚动涌现：初始停靠在页面顶部时透明度为 0，随着页面滚动在 48dp 阈值内平滑淡入毛玻璃；
 * 3. 渐进式纹理过渡：顶部状态栏区域满额模糊，沿 Y 轴按 Miuix 默认曲线线性衰减至 0（底部边缘像素级清晰）；
 * 4. 优雅降级：在不支持模糊的环境或 backdrop 为 null 时，自动降级为普通实色顶栏。
 *
 * @param backdrop 跨图层采样的 Backdrop，若为 null 则自动降级不显示毛玻璃
 * @param modifier 外部修饰符
 * @param blurEnabled 是否启用毛玻璃效果
 * @param scrollBehavior 顶栏滚动行为控制器，用于根据 contentOffset 动态驱动毛玻璃平滑淡入
 * @param content 顶栏主体内容（通常为设置了透明背景色的 TopAppBar 或 SmallTopAppBar）
 */
@Composable
fun BlurredBar(
    backdrop: Backdrop? = null,
    modifier: Modifier = Modifier,
    blurEnabled: Boolean = true,
    scrollBehavior: ScrollBehavior? = null,
    scrimExtraHeight: Dp = 8.dp,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier) {
        val density = LocalDensity.current
        var barHeightPx by remember { mutableIntStateOf(0) }
        if (backdrop != null && blurEnabled) {
            val alphaProvider: Density.() -> Float = {
                scrollBehavior?.state
                    // 停靠时保留基础磨砂层，避免顶部大面积纯透明导致内容生硬透出
                    ?.let { 0.55f + 0.45f * (-it.contentOffset / 48.dp.toPx()).coerceIn(0f, 1f) }
                    ?: 1f
            }
            // matchParentSize 让磨砂层只做绘制、不参与父容器高度测量；
            // requiredHeight 允许其向下溢出绘制缓冲带，因此不会把顶栏下方内容整体顶下去。
            Box(modifier = Modifier.matchParentSize()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .requiredHeight(with(density) { barHeightPx.toDp() } + scrimExtraHeight)
                        .graphicsLayer { alpha = alphaProvider() }
                        .progressiveTextureBlur(
                            backdrop = backdrop.guarded(),
                            shape = RectangleShape,
                            // 模糊权重从顶部满强度连续衰减到底部 0，恢复自然渐隐而非整块均匀半透
                            gradient = ProgressiveBlur.Top,
                            // 与 Miuix 默认半径 20f 对齐，过小会导致模糊不足、文字轮廓穿透
                            blurRadius = 20f,
                            colors = BlurDefaults.blurColors(
                                blendColors = listOf(
                                    BlendColorEntry(color = MiuixTheme.colorScheme.surface.copy(alpha = 0.3f)),
                                ),
                            ),
                        )
                        // 叠加有限高度内的垂直渐变着色：顶部遮挡状态栏，向下平滑归零
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to MiuixTheme.colorScheme.surface.copy(alpha = 0.92f),
                                    0.5f to MiuixTheme.colorScheme.surface.copy(alpha = 0.5f),
                                    0.85f to MiuixTheme.colorScheme.surface.copy(alpha = 0.12f),
                                    1f to Color.Transparent,
                                ),
                            ),
                        ),
                )
            }
        }
        Box(modifier = Modifier.onSizeChanged { barHeightPx = it.height }) {
            content()
        }
    }
}

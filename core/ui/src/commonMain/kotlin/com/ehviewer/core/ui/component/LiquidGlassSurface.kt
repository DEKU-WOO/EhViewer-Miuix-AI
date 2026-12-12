package com.ehviewer.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ehviewer.core.ui.liquid.guarded
import com.ehviewer.core.ui.liquid.lens
import com.ehviewer.core.ui.liquid.vibrancy
import com.ehviewer.core.ui.theme.DreamyPurplePalette
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val DarkSurfaceFallbackBase = Color(0xFF1E1624)
private val DarkSurfaceTintBase = Color(0xFF16101C)

/**
 * 通用液态玻璃材质容器 (Liquid Glass Surface)。
 * 结合超椭圆曲率、物理透镜折射、高光边缘渲染与多级优雅降级。
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = SquircleShape(24.dp),
    backdrop: Backdrop? = LocalBackdrop.current,
    containerColor: Color = MiuixTheme.colorScheme.surfaceContainer,
    elevation: Dp = 8.dp,
    refractionHeight: Dp = 16.dp,
    refractionAmount: Dp = 16.dp,
    highlight: EdgeStroke? = null,
    tintAlpha: Float? = null,
    enabled: Boolean = true,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val shaderSupported = isRuntimeShaderSupported() && backdrop != null && enabled

    // 高光随当前主题取明/暗预设，与 LiquidGlass、FloatingBottomBar 保持一致
    val specularHighlight = highlight ?: if (isDark) LiquidGlassHighlightDark else LiquidGlassHighlightLight

    // 严禁任何降级分支输出 alpha == 0f / Color.Transparent 全透明无底板
    val finalContainerColor = if (shaderSupported) {
        if (tintAlpha != null) {
            if (isDark) DarkSurfaceTintBase.copy(alpha = tintAlpha) else Color.White.copy(alpha = tintAlpha)
        } else {
            // 深浅模式统一使用极薄通透遮罩，保留底层封面与列表的真实色彩
            if (isDark) DreamyPurplePalette.DarkGlassBase.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.06f)
        }
    } else if (backdrop != null && enabled) {
        val blurBase = if (isDark) DarkSurfaceTintBase else Color.White
        val alpha = tintAlpha ?: if (isDark) 0.62f else 0.72f
        blurBase.copy(alpha = alpha)
    } else {
        if (isDark) DarkSurfaceFallbackBase.copy(alpha = 0.80f) else Color.White.copy(alpha = 0.85f)
    }

    Box(
        modifier = modifier
            .then(
                if (elevation > 0.dp && enabled) {
                    Modifier.dropShadow(
                        shape = shape,
                        shadow = Shadow(
                            radius = elevation,
                            color = Color.Black,
                            alpha = if (isDark) 0.25f else 0.1f,
                        ),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .then(
                if (backdrop != null && shaderSupported) {
                    Modifier.drawBackdrop(
                        backdrop = backdrop.guarded(),
                        shape = { shape },
                        enabled = enabled,
                        effects = {
                            padding = maxOf(padding, 40.dp.toPx())
                            vibrancy()
                            blur(3.dp.toPx(), 3.dp.toPx())
                            lens(
                                refractionHeight = refractionHeight.toPx(),
                                refractionAmount = refractionAmount.toPx(),
                                depthEffect = true,
                                chromaticAberration = 0.12f,
                            )
                        },
                        onDrawSurface = { drawRect(finalContainerColor) },
                    ).edgeStroke(shape = shape, stroke = specularHighlight)
                } else if (backdrop != null && enabled) {
                    Modifier.drawBackdrop(
                        backdrop = backdrop.guarded(),
                        shape = { shape },
                        enabled = enabled,
                        effects = {
                            blur(3.dp.toPx(), 3.dp.toPx())
                        },
                        onDrawSurface = { drawRect(finalContainerColor) },
                    ).edgeStroke(shape = shape, stroke = specularHighlight)
                } else {
                    Modifier
                        .background(finalContainerColor, shape)
                        .edgeStroke(shape = shape, stroke = specularHighlight)
                },
            ),
        contentAlignment = contentAlignment,
        content = content,
    )
}

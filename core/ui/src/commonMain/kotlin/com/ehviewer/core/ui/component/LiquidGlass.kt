package com.ehviewer.core.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.ehviewer.core.ui.liquid.ApplyDialogWindowBlur
import com.ehviewer.core.ui.liquid.SafeBackdrop
import com.ehviewer.core.ui.liquid.guarded
import com.ehviewer.core.ui.liquid.lens
import com.ehviewer.core.ui.liquid.vibrancy
import com.ehviewer.core.ui.theme.DreamyPurplePalette
import com.ehviewer.core.ui.theme.activeAccentColor
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SearchBarDefaults
import top.yukonga.miuix.kmp.basic.SnackbarData
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupVisuals
import top.yukonga.miuix.kmp.glass.glassSurface
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.Close
import top.yukonga.miuix.kmp.layout.DialogDefaults
import top.yukonga.miuix.kmp.material.EdgeLightSource
import top.yukonga.miuix.kmp.material.EdgePeak
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val DefaultBlurRadius = 20.dp
private val DefaultCornerRadius = 24.dp
private const val DEFAULT_REFRACTION_RATIO = 0.12f
private const val DEFAULT_CHROMATIC_ABERRATION = 0.15f
private const val PRESSED_SCALE = 0.96f

/** 全应用独立圆形毛玻璃高光按钮统一规格：直径严格等于主界面搜索栏高度 H_new，图标统一 17.dp。 */
val LiquidGlassCircleButtonSize: Dp = SearchBarDefaults.InputFieldMinHeight * 0.75f
val LiquidGlassCircleButtonIconSize: Dp = 17.dp

// 外轮廓玻璃高光描边：恢复 1.1.dp 自然宽度配合 1.5.dp 柔和抗锯齿过渡，消除圆角弧线锯齿毛边且不产生内部泛白。
val LiquidGlassHighlightLight = EdgeStroke(
    width = 1.1.dp,
    bevel = 1.5.dp,
    color = Color.White.copy(alpha = 0.10f),
    // 左上主高光 + 右下副反射，与底部导航栏保持同一斜向光源
    primary = EdgeLightSource(0.25f, 0.3f, -0.5f, intensity = 0.75f),
    secondary = EdgeLightSource(0.8f, 0.85f, -0.5f, intensity = 0.32f),
    peak = EdgePeak.Dual,
)

val LiquidGlassHighlightDark = EdgeStroke(
    width = 1.1.dp,
    bevel = 1.5.dp,
    color = Color.White.copy(alpha = 0.14f),
    primary = EdgeLightSource(0.25f, 0.3f, -0.5f, intensity = 1f),
    secondary = EdgeLightSource(0.8f, 0.85f, -0.45f, intensity = 0.42f),
    peak = EdgePeak.Dual,
)

/**
 * 底部悬浮导航胶囊使用的高光规范；搜索栏、独立圆形毛玻璃按钮等与导航栏保持同一顺滑外轮廓描边。
 */
val LiquidGlassNavHighlight = EdgeStroke(
    width = 1.1.dp,
    bevel = 1.5.dp,
    color = Color.White.copy(alpha = 0.14f),
    primary = EdgeLightSource(0.25f, 0.3f, -0.05f, intensity = 1.1f),
    secondary = EdgeLightSource(0.8f, 0.85f, -0.5f, intensity = 0.48f),
    peak = EdgePeak.Dual,
)

/** 弹层统一使用顺滑细腻的斜向双峰外轮廓高光描边（深色融合淡紫微光层次）。 */
val LiquidGlassOverlayHighlight = EdgeStroke(
    width = 1.1.dp,
    bevel = 1.5.dp,
    color = Color.White.copy(alpha = 0.16f),
    primary = EdgeLightSource(0.25f, 0.3f, -0.5f, intensity = 1.05f),
    secondary = EdgeLightSource(0.8f, 0.85f, -0.5f, intensity = 0.46f),
    peak = EdgePeak.Dual,
)

val LiquidGlassOverlayHighlightDark = EdgeStroke(
    width = 1.1.dp,
    bevel = 1.5.dp,
    color = Color(0xFFE6D6FF).copy(alpha = 0.11f),
    primary = EdgeLightSource(0.25f, 0.3f, -0.5f, intensity = 0.65f),
    secondary = EdgeLightSource(0.8f, 0.85f, -0.5f, intensity = 0.28f),
    peak = EdgePeak.Dual,
)

private val DarkOverlayGlassBase = Color(0xFF16101C)
private val DarkSnackbarGlassBase = Color(0xFF271D2F)
private val LightSnackbarTextColor = Color(0xFF1E1624)

/**
 * 弹窗/菜单统一的高通透玻璃材质（以阅读器设置底图通透毛玻璃为全应用唯一标杆）。
 *
 * 直接构造单层通透材质：18.dp 实时背景模糊 + 深色暗紫玻璃基底 #16101C (0.30f) / 浅色纯白 (0.28f)，
 * 配合柔和发丝级斜向双峰高光描边，确保所有锚点菜单、对话框与底部抽屉视觉通透度完全一致。
 */
@Composable
fun liquidGlassOverlayMaterial(dialog: Boolean = false): GlassMaterial {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val tint = if (isDark) DarkOverlayGlassBase else Color.White
    return GlassMaterial(
        blurRadius = 18.dp,
        first = GlassColorLayer(
            color = tint.copy(alpha = if (isDark) 0.30f else 0.28f),
            mode = GlassColorBlendMode.SrcOver,
        ),
    )
}

/**
 * 弹窗/抽屉无实时 Backdrop 模糊时的安全兜底基底色：
 * 仅在 backdrop == null 降级分支生效，使用高可读不透明度（深色 0.86f / 浅色 0.90f），
 * 严禁在无模糊时使用 30% 低不透明度导致底层文字锐利重影。
 */
@Composable
private fun frostedOverlayContainerColor(): Color {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    return if (isDark) {
        DarkOverlayGlassBase.copy(alpha = 0.86f)
    } else {
        Color.White.copy(alpha = 0.90f)
    }
}

/**
 * 独立圆形按钮与导航/搜索胶囊完全一致的清透液态玻璃材质：
 * 极轻光学模糊 (3.dp) + 低不透明度底纱 (深色 0.07f / 浅色 0.06f)，
 * 彻底去掉比主导航栏/搜索栏多出来的偏重磨砂与厚底色遮罩。
 */
@Composable
fun liquidGlassClearMaterial(): GlassMaterial {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val tint = if (isDark) DreamyPurplePalette.DarkGlassBase else Color.White
    return GlassMaterial(
        blurRadius = 3.dp,
        first = GlassColorLayer(
            color = tint.copy(alpha = if (isDark) 0.07f else 0.06f),
            mode = GlassColorBlendMode.SrcOver,
        ),
    )
}

@Composable
private fun currentOverlayHighlight(): EdgeStroke = if (MiuixTheme.colorScheme.surface.luminance() < 0.5f) {
    LiquidGlassOverlayHighlightDark
} else {
    LiquidGlassOverlayHighlight
}

@Composable
fun liquidGlassPopupVisuals(): GlassPopupVisuals = GlassPopupDefaults.visuals(
    material = liquidGlassOverlayMaterial(),
    stroke = currentOverlayHighlight(),
)

/** 全应用对话框统一入口：仅定制玻璃表面，标题、内容与交互仍由调用方原样提供。 */
@Composable
fun LiquidGlassDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    summary: String? = null,
    maxWidth: Dp = DialogDefaults.MaxWidth,
    cornerRadius: Dp? = null,
    backgroundColor: Color = Color.Unspecified,
    enableWindowDim: Boolean = true,
    content: @Composable () -> Unit,
) {
    val resolvedBackdrop = (LocalPopupBackdrop.current ?: LocalBackdrop.current).safeConsume()
    val resolvedContainerColor = if (
        backgroundColor == Color.Unspecified ||
        backgroundColor == MiuixTheme.colorScheme.surfaceContainer
    ) {
        frostedOverlayContainerColor()
    } else {
        backgroundColor.copy(alpha = backgroundColor.alpha.coerceAtLeast(0.86f))
    }
    GlassDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = resolvedBackdrop,
        modifier = modifier,
        enableWindowDim = enableWindowDim,
        title = title,
        summary = summary,
        maxWidth = maxWidth,
        cornerRadius = cornerRadius,
        material = liquidGlassOverlayMaterial(dialog = true),
        stroke = currentOverlayHighlight(),
        containerColor = resolvedContainerColor,
        content = {
            if (resolvedBackdrop == null) {
                ApplyDialogWindowBlur(blurRadius = 20.dp)
            }
            content()
        },
    )
}

/**
 * 全应用底部悬浮弹出式面板统一入口（替代贴底直角抽屉）：
 * 四周统一 28.dp 大圆角、左右与底边各留 12.dp 对称外边距（自动叠加 navigationBarsPadding），
 * 内容超高时按屏幕总高约 52% 封顶滚动（短横屏按 78% 兜底），短内容自适应包裹高度。
 */
@Composable
fun LiquidGlassBottomSheet(
    show: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    maxWidth: Dp = 560.dp,
    maxHeightFraction: Float = 0.52f,
    outsideMargin: DpSize = DpSize(12.dp, 12.dp),
    insideMargin: DpSize = DpSize(0.dp, 0.dp),
    enableWindowDim: Boolean = true,
    constrainMaxWidth: Boolean = false,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val containerSize = LocalWindowInfo.current.containerSize
    val windowWidthDp = with(density) { containerSize.width.toDp() }
    val windowHeightDp = with(density) { containerSize.height.toDp() }
    val isShortLandscape = windowWidthDp > windowHeightDp && windowHeightDp < 480.dp
    val maxSheetHeight = if (windowHeightDp > 0.dp) {
        if (isShortLandscape) {
            (windowHeightDp * 0.78f).coerceAtLeast(240.dp)
        } else {
            windowHeightDp * maxHeightFraction
        }
    } else {
        Dp.Unspecified
    }
    val resolvedBackdrop = (LocalPopupBackdrop.current ?: LocalBackdrop.current).safeConsume()
    val sheetModifier = if (constrainMaxWidth) {
        modifier
            .wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(max = maxWidth)
            .fillMaxWidth()
            .heightIn(max = maxSheetHeight)
    } else {
        modifier
            .fillMaxWidth()
            .heightIn(max = maxSheetHeight)
    }
    GlassDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = resolvedBackdrop,
        modifier = sheetModifier,
        enableWindowDim = enableWindowDim,
        largeScreen = false,
        maxWidth = maxWidth,
        cornerRadius = cornerRadius,
        outsideMargin = outsideMargin,
        insideMargin = insideMargin,
        material = liquidGlassOverlayMaterial(dialog = true),
        stroke = currentOverlayHighlight(),
        containerColor = frostedOverlayContainerColor(),
        content = {
            if (resolvedBackdrop == null) {
                ApplyDialogWindowBlur(blurRadius = 20.dp)
            }
            content()
        },
    )
}

/**
 * 统一提示胶囊（与 [LiquidGlassSnackbar] 100% 同源的材质、圆角与排版），
 * 可用于多选常驻「已选择 N 项」等需要持续展示并随状态更新的悬浮提示。
 */
@Composable
fun LiquidGlassHintCapsule(
    message: String,
    backdrop: Backdrop? = LocalBackdrop.current,
    modifier: Modifier = Modifier,
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val cornerRadius = 24.dp
    val highlight = currentOverlayHighlight()
    val surfaceModifier = if (backdrop != null && isRuntimeShaderSupported()) {
        glassSurface(
            backdrop = backdrop.guarded(),
            visuals = liquidGlassPopupVisuals(),
            cornerRadius = cornerRadius,
        )(CircleShape)
    } else {
        val fallbackBg = if (isDark) DarkSnackbarGlassBase.copy(alpha = 0.82f) else Color.White.copy(alpha = 0.88f)
        Modifier
            .clip(CircleShape)
            .background(fallbackBg, CircleShape)
            .edgeStroke(shape = CircleShape, stroke = highlight)
    }
    val textColor = if (isDark) Color.White else LightSnackbarTextColor

    Box(
        modifier = modifier
            .semantics(mergeDescendants = false) {
                isTraversalGroup = true
                liveRegion = LiveRegionMode.Polite
            }
            .widthIn(max = 420.dp)
            .then(surfaceModifier),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .defaultMinSize(minHeight = 40.dp)
                .padding(horizontal = 18.dp, vertical = 8.dp),
        ) {
            Text(
                text = message,
                color = textColor,
                style = MiuixTheme.textStyles.body2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 居中悬浮的液态毛玻璃圆角提示胶囊（与设置页 GlassDropdownPreference 同源材质与斜向高光描边）。
 */
@Composable
fun LiquidGlassSnackbar(
    data: SnackbarData,
    backdrop: Backdrop? = LocalBackdrop.current,
    modifier: Modifier = Modifier,
) {
    val visuals = data.visuals
    val scope = rememberCoroutineScope()
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val cornerRadius = 24.dp
    val highlight = currentOverlayHighlight()
    val surfaceModifier = if (backdrop != null && isRuntimeShaderSupported()) {
        glassSurface(
            backdrop = backdrop.guarded(),
            visuals = liquidGlassPopupVisuals(),
            cornerRadius = cornerRadius,
        )(CircleShape)
    } else {
        val fallbackBg = if (isDark) DarkSnackbarGlassBase.copy(alpha = 0.82f) else Color.White.copy(alpha = 0.88f)
        Modifier
            .clip(CircleShape)
            .background(fallbackBg, CircleShape)
            .edgeStroke(shape = CircleShape, stroke = highlight)
    }
    val textColor = if (isDark) Color.White else LightSnackbarTextColor
    val actionColor = activeAccentColor()

    Box(
        modifier = modifier
            .semantics(mergeDescendants = false) {
                isTraversalGroup = true
                liveRegion = LiveRegionMode.Polite
            }
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .widthIn(max = 420.dp)
            .then(surfaceModifier)
            .pointerInput(Unit) {
                detectTapGestures { /* Consume click */ }
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .defaultMinSize(minHeight = 44.dp)
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            Text(
                text = visuals.message,
                color = textColor,
                style = MiuixTheme.textStyles.body2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )

            if (!visuals.actionLabel.isNullOrEmpty()) {
                val onAction by rememberUpdatedState(data::performAction)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(actionColor.copy(alpha = 0.14f))
                        .clickable(role = Role.Button) { scope.launch { onAction() } }
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = visuals.actionLabel.orEmpty(),
                        color = actionColor,
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }

            if (visuals.withDismissAction) {
                val onDismiss by rememberUpdatedState(data::dismiss)
                Icon(
                    imageVector = MiuixIcons.Basic.Close,
                    contentDescription = "Dismiss",
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(
                            indication = null,
                            interactionSource = null,
                        ) {
                            scope.launch { onDismiss() }
                        },
                )
            }
        }
    }
}

val LocalBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/**
 * 专供渲染在同级浮层或独立 `Popup` / `Dialog` 窗口节点下的弹层组件（如 `GlassDropdownPreference`、`GlassDialog`）
 * 消费的单向模糊源。绝不向录制源内部子树透传父级 `Backdrop`，杜绝自引用环路。
 */
val LocalPopupBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * 精确记录当前组合子树正位于哪些 `layerBackdrop` 录制源容器内部。
 * 仅当目标 `backdrop in LocalRecordingBackdrops.current` 时判定为自引用环路并拦截；
 * 多个位于录制源之外的消费者并发读取同一个 Backdrop 绝无递归风险，全部放行。
 */
val LocalRecordingBackdrops = compositionLocalOf<Set<Backdrop>> { emptySet() }

/**
 * 精确防自引用消费入口：
 * - 若当前子树正处于该 Backdrop 的录制源内部，返回 `null` 切断自引用环路；
 * - 否则返回带运行时防录制重入守卫的 [Backdrop]。
 */
@Composable
fun Backdrop?.safeConsume(): Backdrop? {
    if (this == null) return null
    val raw = if (this is SafeBackdrop) this.delegate else this
    if (raw in LocalRecordingBackdrops.current) return null
    return this.guarded()
}

/**
 * 当前组合子树所处的 `layerBackdrop` 录制源嵌套深度（保留兼容）。
 */
val LocalBackdropDepth = compositionLocalOf { 0 }

/**
 * 标记当前组合子树是否位于某个 `layerBackdrop` 录制源容器内部（保留兼容）。
 */
val LocalInsideBackdropRecorder = compositionLocalOf { false }

fun Modifier.blurBackdropSource(backdrop: LayerBackdrop?): Modifier = if (backdrop != null) this.layerBackdrop(backdrop) else this

fun Modifier.backdropBlur(
    backdrop: Backdrop?,
    shape: Shape = RoundedCornerShape(0.dp),
    blurRadius: Dp = 20.dp,
    tintColor: Color = Color.Unspecified,
    tintAlpha: Float = 0.96f,
): Modifier = if (backdrop != null) {
    this.drawBackdrop(
        backdrop = backdrop.guarded(),
        shape = { shape },
        effects = {
            blur(blurRadius.toPx(), blurRadius.toPx())
        },
        onDrawSurface = {
            val color = if (tintColor != Color.Unspecified) tintColor else Color.White
            drawRect(color.copy(alpha = tintAlpha))
        },
    )
} else {
    val color = if (tintColor != Color.Unspecified) tintColor else Color.White
    this.background(color.copy(alpha = tintAlpha), shape)
}

@Composable
fun Modifier.liquidGlass(
    backdrop: Backdrop?,
    shape: Shape = SquircleShape(32.dp),
    blurRadius: Dp = 20.dp,
    tintColor: Color = Color.Unspecified,
    tintAlpha: Float = 0.22f,
): Modifier {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val resolvedTint = if (tintColor != Color.Unspecified) {
        tintColor
    } else if (isDark) {
        DreamyPurplePalette.DarkGlassBase
    } else {
        Color.White
    }
    // 高光随当前主题取明/暗预设，与 LiquidGlass、LiquidGlassSurface 保持一致
    val highlight = if (isDark) {
        LiquidGlassHighlightDark
    } else {
        LiquidGlassHighlightLight
    }
    // 像素换算只随密度与参数变化，缓存后避免每次重组重复计算
    val density = LocalDensity.current
    val edgePaddingPx = remember(density) { with(density) { 40.dp.toPx() } }
    val blurRadiusPx = remember(density, blurRadius) { with(density) { blurRadius.toPx() } }
    val lensHeightPx = remember(density) { with(density) { 16.dp.toPx() } }
    val lensAmountPx = remember(density) { with(density) { 20.dp.toPx() } }
    return if (backdrop != null && isRuntimeShaderSupported()) {
        this.drawBackdrop(
            backdrop = backdrop.guarded(),
            shape = { shape },
            effects = {
                padding = maxOf(padding, edgePaddingPx)
                vibrancy()
                blur(blurRadiusPx, blurRadiusPx)
                lens(lensHeightPx, lensAmountPx)
            },
            onDrawSurface = {
                drawRect(resolvedTint.copy(alpha = tintAlpha))
            },
        ).edgeStroke(shape = shape, stroke = highlight)
    } else if (backdrop != null) {
        this.backdropBlur(
            backdrop = backdrop,
            shape = shape,
            blurRadius = blurRadius,
            tintColor = resolvedTint,
            tintAlpha = tintAlpha,
        )
    } else {
        this.background(resolvedTint.copy(alpha = tintAlpha), shape)
    }
}

@Composable
fun LiquidGlass(
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = DefaultCornerRadius,
    blurRadius: Dp = DefaultBlurRadius,
    refractionRatio: Float = DEFAULT_REFRACTION_RATIO,
    chromaticAberration: Float = DEFAULT_CHROMATIC_ABERRATION,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val shape = remember(cornerRadius) { SquircleShape(cornerRadius) }
    if (backdrop == null || !isRuntimeShaderSupported() || !enabled) {
        Box(modifier = modifier.clip(shape), content = content)
        return
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale = remember { Animatable(1f) }
    LaunchedEffect(isPressed) {
        pressScale.animateTo(
            targetValue = if (isPressed) PRESSED_SCALE else 1f,
            animationSpec = spring(
                dampingRatio = 0.7f,
                stiffness = 400f,
            ),
        )
    }

    val highlight = remember(isDark) {
        if (isDark) LiquidGlassHighlightDark else LiquidGlassHighlightLight
    }

    val density = LocalDensity.current
    val blurRadiusPx = remember(density, blurRadius) { with(density) { blurRadius.toPx() } }
    val refractionAmountPx = remember(density, blurRadiusPx, refractionRatio) {
        blurRadiusPx * refractionRatio.coerceIn(0.08f, 0.15f)
    }
    val edgePaddingPx = remember(density) { with(density) { 40.dp.toPx() } }

    Box(
        modifier = modifier
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {},
            )
            .graphicsLayer {
                scaleX = pressScale.value
                scaleY = pressScale.value
            }
            .clip(shape)
            .drawBackdrop(
                backdrop = backdrop.guarded(),
                shape = { shape },
                effects = {
                    padding = maxOf(padding, edgePaddingPx)
                    vibrancy()
                    blur(blurRadiusPx, blurRadiusPx)
                    lens(
                        refractionHeight = blurRadiusPx * 0.9f,
                        refractionAmount = refractionAmountPx,
                        depthEffect = true,
                        chromaticAberration = chromaticAberration,
                    )
                },
                onDrawSurface = {
                    drawRect(
                        color = if (isDark) {
                            DreamyPurplePalette.DarkGlassBase.copy(alpha = 0.12f)
                        } else {
                            Color.White.copy(alpha = 0.06f)
                        },
                    )
                },
            )
            .edgeStroke(shape = shape, stroke = highlight),
        content = content,
    )
}

/**
 * 全应用统一的清透圆形液态玻璃按钮：
 * 直接基于 [LiquidGlassSurface]，与主导航胶囊、搜索栏胶囊和阅读器标题胶囊共享同一套
 * 极轻光学模糊 (3.dp)、低不透明度底纱 (0.07f/0.06f) 与斜向 [LiquidGlassNavHighlight] 高光。
 */
@Composable
fun LiquidGlassCircleButton(
    onClick: () -> Unit,
    backdrop: Backdrop? = LocalBackdrop.current,
    modifier: Modifier = Modifier,
    size: Dp = LiquidGlassCircleButtonSize,
    shape: Shape = CircleShape,
    enabled: Boolean = true,
    tintAlpha: Float? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    LiquidGlassSurface(
        shape = shape,
        elevation = 4.dp,
        refractionHeight = 14.dp,
        refractionAmount = 14.dp,
        highlight = LiquidGlassNavHighlight,
        containerColor = MiuixTheme.colorScheme.surfaceContainer,
        tintAlpha = tintAlpha,
        enabled = enabled,
        modifier = modifier.size(size),
        backdrop = backdrop,
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(shape)
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

@Composable
fun LiquidGlassIconButton(
    backdrop: Backdrop?,
    imageVector: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = LiquidGlassCircleButtonSize,
    shape: Shape = CircleShape,
    tint: Color = MiuixTheme.colorScheme.onSurface,
) {
    LiquidGlassCircleButton(
        onClick = onClick,
        backdrop = backdrop,
        modifier = modifier,
        size = size,
        shape = shape,
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(LiquidGlassCircleButtonIconSize),
        )
    }
}

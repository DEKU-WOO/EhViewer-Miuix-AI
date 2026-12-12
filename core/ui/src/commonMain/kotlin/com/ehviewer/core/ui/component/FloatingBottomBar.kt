// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
//
// Adapted from InstallerX-Revived (com.rosan.installer.ui.library.FloatingBottomBar)
// and compose-miuix-ui official example (component.liquid.LiquidGlassNavigationBar)
// with core physics and shader pipeline from Kyant0/AndroidLiquidGlass (Apache 2.0).

package com.ehviewer.core.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import com.ehviewer.core.ui.animation.DampedDragAnimation
import com.ehviewer.core.ui.animation.InteractiveHighlight
import com.ehviewer.core.ui.liquid.BackdropReentryGuard
import com.ehviewer.core.ui.liquid.rememberCombinedBackdrop
import com.ehviewer.core.ui.theme.DreamyPurplePalette
import com.ehviewer.core.ui.theme.activeAccentColor
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BadgedBox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.material.sensor.rememberDeviceTilt
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 单个 tab 的理想宽度（dp）：胶囊总宽 = tabsCount × 该值 + 左右各 4dp 内边距。
// 可用宽度不足时整体等比压缩，而不是以固定最小宽度始终撑满。
private const val FLOATING_BAR_ITEM_WIDTH_DP = 62

/** 悬浮导航胶囊高度：压到 56.dp，两端半圆半径 28.dp，8 项全开时高亮圈仍保持舒展的胶囊比例。 */
internal val NavBarHeight = 56.dp

/** 选中高亮滑块高度 = 胶囊高度 − 上下各 4.dp 内边距。 */
internal val NavIndicatorHeight = 48.dp

/** 胶囊内部水平留白：让首尾图标尽量贴近左右半圆圆心（8 项全开时约为 R）。 */
internal val NavBarInsidePadding = 8.dp

/** 胶囊内部上下留白：与选中高亮滑块的缩进保持一致。 */
internal val NavBarVerticalPadding = 4.dp

val LocalTabGesturePosition = staticCompositionLocalOf<State<Float?>?> { null }

val LocalFloatingBottomBarContentColor = staticCompositionLocalOf { Color.Unspecified }
internal val LocalFloatingBottomBarSelectedContentColor = staticCompositionLocalOf { Color.Unspecified }
val LocalFloatingBottomBarTabScale = staticCompositionLocalOf { { 1f } }

/**
 * 点击 tab 时直驱指示器弹簧动画的入口，由调用方创建并传入 [FloatingBottomBar]；
 * 组合期 FloatingBottomBar 注册内部动画器，item 点击处同步调用即零环回延迟起步。
 * StateFlow 环回路径因目标值已达（差值检查）自动跳过，不会重复驱动。
 */
@Stable
class FloatingBottomBarDirectSelector {
    internal var select: ((Int) -> Unit)? = null
    operator fun invoke(index: Int) {
        select?.invoke(index)
    }
}

@Immutable
class FloatingBottomBarColors(
    val containerColor: Color,
    val indicatorColor: Color,
    val contentColor: Color,
    val activeContentColor: Color,
)

object FloatingBottomBarDefaults {
    @Composable
    fun colors(
        containerColor: Color = MiuixTheme.colorScheme.surfaceContainer,
        indicatorColor: Color = MiuixTheme.colorScheme.primary,
        contentColor: Color = MiuixTheme.colorScheme.onSurface,
        activeContentColor: Color = activeAccentColor(),
    ): FloatingBottomBarColors = FloatingBottomBarColors(
        containerColor = containerColor,
        indicatorColor = indicatorColor,
        contentColor = contentColor,
        activeContentColor = activeContentColor,
    )
}

enum class FloatingBottomBarMode {
    LiquidGlass,
    Blur,
    None,
}

internal val iosIndicatorSpecular: EdgeStroke = LiquidGlassNavHighlight

// Light reference point in normalized UV coordinate system
private const val LIGHT_REF_X = 0.5f
private const val LIGHT_REF_Y = 0.7f
private const val GRAVITY_DIR_THRESHOLD_SQ = 0.01f // |g_xy| > 0.1, ≈ 6° tilt
private val GRAVITY_ANGLE_STEP_RAD = (3.0 * PI / 180.0).toFloat() // 3° quantization step

/**
 * Quantized in-plane gravity direction angle (radians).
 * Returns a [State] so that reads are deferred to the Draw phase, preventing 50Hz sensor Recompositions.
 */
@Composable
internal fun rememberQuantizedGravityAngle(enabled: Boolean = true): State<Float> {
    if (!enabled) {
        return remember { mutableFloatStateOf((-PI / 2).toFloat()) }
    }
    val tiltState = rememberDeviceTilt()
    return remember(tiltState) {
        derivedStateOf {
            val tilt = tiltState.value
            val gx = tilt.gravityX
            val gy = tilt.gravityY
            val gMagSq = gx * gx + gy * gy
            if (gMagSq > GRAVITY_DIR_THRESHOLD_SQ) {
                (atan2(gy, gx) / GRAVITY_ANGLE_STEP_RAD).roundToInt() * GRAVITY_ANGLE_STEP_RAD
            } else {
                (-PI / 2).toFloat()
            }
        }
    }
}

/**
 * Tracks gravity angle for specular Bloom highlight with an extra UV-clockwise angle offset.
 * Value should be read in draw phase lambda (e.g. `edgeStroke(stroke = { ... })`).
 */
@Composable
internal fun rememberGravityRotatedHighlight(
    gravityAngle: State<Float>,
    base: EdgeStroke,
    extraDegrees: Float = 0f,
    activeWhen: (() -> Boolean)? = null,
): State<EdgeStroke> = remember(gravityAngle, base, extraDegrees, activeWhen) {
    derivedStateOf {
        if (activeWhen != null && !activeWhen()) {
            base
        } else {
            val basePrimary = base.primary
            val rad = gravityAngle.value + (extraDegrees * PI / 180.0).toFloat()
            base.copy(
                primary = basePrimary.copy(
                    x = LIGHT_REF_X + cos(rad),
                    y = LIGHT_REF_Y + sin(rad),
                ),
            )
        }
    }
}

/**
 * Production-grade Floating Bottom Bar with physical Liquid Glass refraction,
 * chromatic dispersion halo, dual-backdrop sampling, damped drag physics,
 * gravity specular highlight, and multi-tier fallbacks.
 *
 * 三层渲染分别由 [BottomBarBaseLayer] / [BottomBarActiveTabsLayer] / [BottomBarIndicatorLayer] 承载，
 * 本函数仅负责状态持有与图层编排，所有动画与绘制参数保持原样。
 */
@Composable
fun FloatingBottomBar(
    selectedIndex: () -> Int,
    onSelected: (index: Int) -> Unit,
    backdrop: Backdrop?,
    tabsCount: Int,
    modifier: Modifier = Modifier,
    mode: FloatingBottomBarMode = if (isRuntimeShaderSupported() && backdrop != null) FloatingBottomBarMode.LiquidGlass else FloatingBottomBarMode.Blur,
    colors: FloatingBottomBarColors = FloatingBottomBarDefaults.colors(),
    directSelector: FloatingBottomBarDirectSelector? = null,
    sensorEnabled: Boolean = true,
    isExternalPageDragging: () -> Boolean = { false },
    content: @Composable RowScope.() -> Unit,
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val pillShape = remember { CircleShape }
    // 主页 Pager 手势翻页的连续位置；null = 非手势滚动，滑块走 damped spring 动画值
    val gesturePosition = LocalTabGesturePosition.current
    val isLiquidGlassMode = mode == FloatingBottomBarMode.LiquidGlass && backdrop != null && isRuntimeShaderSupported()
    val isBlurMode = mode == FloatingBottomBarMode.Blur && backdrop != null
    val containerColor = if (isLiquidGlassMode) {
        // 底栏专属清透水晶底纱：保留轻微主题染色，避免遮罩盖住下层文字与封面。
        if (isDark) DreamyPurplePalette.DarkGlassBase.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.06f)
    } else {
        colors.containerColor
    }

    val tabsBackdropRef = remember { arrayOfNulls<LayerBackdrop>(1) }
    val tabsBackdrop = rememberLayerBackdrop {
        BackdropReentryGuard.withRecording(tabsBackdropRef[0]) {
            drawContent()
        }
    }.also { tabsBackdropRef[0] = it }
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()

    var tabWidthPx by remember { mutableFloatStateOf(0f) }
    var totalWidthPx by remember { mutableFloatStateOf(0f) }

    val offsetAnimation = remember { Animatable(0f) }
    val rubberBandPx = with(density) { 4.dp.toPx() }
    val panelOffsetState = remember(rubberBandPx) {
        derivedStateOf {
            if (totalWidthPx == 0f) {
                0f
            } else {
                val fraction = (offsetAnimation.value / totalWidthPx).fastCoerceIn(-1f, 1f)
                rubberBandPx * fraction.sign * EaseOut.transform(abs(fraction))
            }
        }
    }

    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val updatedOnSelected by rememberUpdatedState(onSelected)

    class DampedDragAnimationHolder {
        var instance: DampedDragAnimation? = null
    }

    val holder = remember { DampedDragAnimationHolder() }
    var totalDragPx by remember { mutableFloatStateOf(0f) }
    val touchSlopPx = with(density) { 8.dp.toPx() }
    var currentDragValue by remember { mutableFloatStateOf(selectedIndex().toFloat()) }

    // 拖动刻度反馈：高亮胶囊中心每进入一个图标区域触发一次原生短震
    val maxTabIndex = (tabsCount - 1).coerceAtLeast(0)
    if (tabsCount <= 0) return
    val hapticFeedback = LocalHapticFeedback.current
    var lastTickIndex by remember { mutableIntStateOf(selectedIndex()) }
    val iconHalfWidthPx = with(density) { 12.dp.toPx() }
    val navPaddingPx = with(density) { NavBarInsidePadding.toPx() }

    val dampedDragAnimation = remember(animationScope, tabsCount, density, isLtr) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = selectedIndex().coerceIn(0, maxTabIndex).toFloat(),
            valueRange = 0f..maxTabIndex.toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 78f / 56f,
            canDrag = { offset ->
                val anim = holder.instance ?: return@DampedDragAnimation true
                if (tabWidthPx == 0f) return@DampedDragAnimation false

                val currentValue = anim.value
                val indicatorX = currentValue * tabWidthPx
                val padding = navPaddingPx
                val globalTouchX = if (isLtr) {
                    padding + indicatorX + offset.x
                } else {
                    totalWidthPx - padding - tabWidthPx - indicatorX + offset.x
                }
                globalTouchX in 0f..totalWidthPx
            },
            onDragStarted = {
                totalDragPx = 0f
                currentDragValue = value
                lastTickIndex = value.fastRoundToInt().fastCoerceIn(0, maxTabIndex)
            },
            onDragStopped = {
                val dropIndex = targetValue.fastRoundToInt().fastCoerceIn(0, maxTabIndex)
                val isTapOnSameTab = (dropIndex == currentSelectedIndex()) && (totalDragPx < touchSlopPx)
                val isSwitched = dropIndex != currentSelectedIndex()

                animateToValue(dropIndex.toFloat())
                animationScope.launch {
                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                }
                if (isSwitched) {
                    // 落点与拖动中最后一次刻度震动一致时不重复叠加震动
                    if (dropIndex != lastTickIndex) {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        lastTickIndex = dropIndex
                    }
                    updatedOnSelected(dropIndex)
                } else if (isTapOnSameTab) {
                    updatedOnSelected(dropIndex)
                }
            },
            onDrag = { _, dragAmount ->
                totalDragPx += abs(dragAmount.x)
                if (tabWidthPx > 0f) {
                    currentDragValue = (currentDragValue + dragAmount.x / tabWidthPx * if (isLtr) 1f else -1f)
                        .fastCoerceIn(0f, maxTabIndex.toFloat())
                    updateValue(currentDragValue)
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                    // 胶囊中心横坐标：向右拖越过图标左边缘（即进入图标区域）时触发，
                    // 向左拖则越过右边缘进入，天然满足「只震一次、离开不重复、反向再触发」
                    val pillCenterX = if (isLtr) {
                        navPaddingPx + (currentDragValue + 0.5f) * tabWidthPx
                    } else {
                        totalWidthPx - navPaddingPx - (currentDragValue + 0.5f) * tabWidthPx
                    }
                    val hitIndex = (0 until tabsCount).indexOfFirst { index ->
                        val centerX = if (isLtr) {
                            navPaddingPx + (index + 0.5f) * tabWidthPx
                        } else {
                            totalWidthPx - navPaddingPx - (index + 0.5f) * tabWidthPx
                        }
                        abs(pillCenterX - centerX) <= iconHalfWidthPx
                    }
                    if (hitIndex == -1) {
                        // 落在图标间隙：允许下一次重新进入时再次触发
                        lastTickIndex = -1
                    } else if (hitIndex != lastTickIndex) {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        lastTickIndex = hitIndex
                    }
                }
            },
        ).also { holder.instance = it }
    }

    LaunchedEffect(dampedDragAnimation) {
        snapshotFlow { currentSelectedIndex() }.collectLatest { index ->
            val coercedIndex = index.coerceIn(0, maxTabIndex)
            if (abs(dampedDragAnimation.value - coercedIndex.toFloat()) > 0.001f) {
                dampedDragAnimation.animateToValue(coercedIndex.toFloat())
            }
        }
    }

    if (gesturePosition != null) {
        // 手势翻页期间把 pager 连续位置同步进 damped 动画基准：松手落位切回 spring 值时无跳变
        // （snap 会打断进行中的 animateToValue，落位后二者目标一致，行为正确）。
        LaunchedEffect(dampedDragAnimation, gesturePosition) {
            snapshotFlow { gesturePosition.value }.collectLatest { position ->
                if (position != null) {
                    dampedDragAnimation.updateValue(position)
                }
            }
        }
    }

    // 页面手势拖动时复用与按住底栏拖动完全一致的玻璃抬升 / 弹性缩放动画状态机：
    // 位移仍由 Pager 实时浮点位置驱动，这里只合并视觉抬升信号，且仅布尔跳变时驱动。
    val externalPageDraggingState by rememberUpdatedState(isExternalPageDragging)
    LaunchedEffect(dampedDragAnimation) {
        snapshotFlow { externalPageDraggingState() }.collect { lifted ->
            dampedDragAnimation.setExternalLifted(lifted)
        }
    }

    val interactiveHighlight =
        if (isLiquidGlassMode) {
            remember(animationScope, tabWidthPx, isLtr, gesturePosition) {
                InteractiveHighlight(
                    animationScope = animationScope,
                    position = { size, _ ->
                        val progress = gesturePosition?.value ?: dampedDragAnimation.value
                        Offset(
                            if (isLtr) {
                                (progress + 0.5f) * tabWidthPx + panelOffsetState.value
                            } else {
                                size.width - (progress + 0.5f) * tabWidthPx + panelOffsetState.value
                            },
                            size.height / 2f,
                        )
                    },
                )
            }
        } else {
            null
        }

    val gravityAngle = rememberQuantizedGravityAngle(enabled = isLiquidGlassMode && sensorEnabled)
    val baseHighlight = rememberGravityRotatedHighlight(gravityAngle, iosIndicatorSpecular, extraDegrees = -45f)
    val pillHighlight = rememberGravityRotatedHighlight(
        gravityAngle = gravityAngle,
        base = iosIndicatorSpecular,
        extraDegrees = 90f,
        activeWhen = { dampedDragAnimation.pressProgress > 0f },
    )
    val activeBackdropSampling by remember(dampedDragAnimation, gesturePosition) {
        derivedStateOf {
            dampedDragAnimation.pressProgress > 0.001f ||
                gesturePosition?.value != null ||
                abs(dampedDragAnimation.value - currentSelectedIndex().toFloat()) > 0.001f
        }
    }

    val combinedBackdrop = backdrop?.let { rememberCombinedBackdrop(it, tabsBackdrop) }

    // 注册点击直驱：组合期把内部弹簧动画器交给外部 holder，点击处同步调用
    if (directSelector != null) {
        directSelector.select = { index ->
            dampedDragAnimation.animateToValue(index.toFloat())
        }
    }

    Box(
        modifier = modifier.width(IntrinsicSize.Min),
        contentAlignment = Alignment.CenterStart,
    ) {
        // ── 1. Base Layer（未选中状态底层外壳） ──
        BottomBarBaseLayer(
            colors = colors,
            pillShape = pillShape,
            panelOffsetState = panelOffsetState,
            isDark = isDark,
            isLiquidGlassMode = isLiquidGlassMode,
            isBlurMode = isBlurMode,
            containerColor = containerColor,
            backdrop = backdrop,
            dampedDragAnimation = dampedDragAnimation,
            baseHighlight = baseHighlight,
            interactiveHighlight = interactiveHighlight,
            activeBackdropSampling = activeBackdropSampling,
            onSizeChanged = { coords ->
                totalWidthPx = coords.width.toFloat()
                val contentWidthPx = totalWidthPx - with(density) { NavBarInsidePadding.toPx() * 2 }
                tabWidthPx = (contentWidthPx / tabsCount).coerceAtLeast(0f)
            },
            content = content,
        )

        // ── 2. Active Tabs Layer（激活状态隐藏层，供 tabsBackdrop 录制高亮状态） ──
        BottomBarActiveTabsLayer(
            isLiquidGlassMode = isLiquidGlassMode,
            backdrop = backdrop,
            pillShape = pillShape,
            panelOffsetState = panelOffsetState,
            dampedDragAnimation = dampedDragAnimation,
            colors = colors,
            containerColor = containerColor,
            isDark = isDark,
            interactiveHighlight = interactiveHighlight,
            tabsBackdrop = tabsBackdrop,
            activeBackdropSampling = activeBackdropSampling,
            content = content,
        )

        // ── 3. Indicator Layer（双重背景采样透镜折射滑块） ──
        BottomBarIndicatorLayer(
            tabWidthPx = tabWidthPx,
            totalWidthPx = totalWidthPx,
            density = density,
            isLiquidGlassMode = isLiquidGlassMode,
            combinedBackdrop = combinedBackdrop,
            dampedDragAnimation = dampedDragAnimation,
            gesturePosition = gesturePosition,
            panelOffsetState = panelOffsetState,
            interactiveHighlight = interactiveHighlight,
            pillHighlight = pillHighlight,
            pillShape = pillShape,
            colors = colors,
            isDark = isDark,
            isLtr = isLtr,
            activeBackdropSampling = activeBackdropSampling,
            content = content,
        )
    }
}

/**
 * 便捷包装组件：基于 [NavigationItem] 列表快速构建 Liquid Glass 悬浮底栏。
 */
@Composable
fun IosLiquidGlassNavigationBar(
    items: List<NavigationItem>,
    selectedIndex: Int,
    onItemClick: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    mode: FloatingBottomBarMode = if (isRuntimeShaderSupported() && backdrop != null) FloatingBottomBarMode.LiquidGlass else FloatingBottomBarMode.Blur,
    colors: FloatingBottomBarColors = FloatingBottomBarDefaults.colors(),
    sensorEnabled: Boolean = true,
    isExternalPageDragging: () -> Boolean = { false },
    badge: (Int) -> (@Composable () -> Unit)? = { null },
) {
    if (items.isEmpty()) return
    val hapticFeedback = LocalHapticFeedback.current
    val onItemClickUpdated by rememberUpdatedState(onItemClick)
    val directSelector = remember { FloatingBottomBarDirectSelector() }

    val navBarBottomPadding = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()
    val bottomPaddingValue = if (navBarBottomPadding != 0.dp) 8.dp + navBarBottomPadding else 20.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = bottomPaddingValue, start = 10.dp, end = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        BoxWithConstraints(contentAlignment = Alignment.Center) {
            // 胶囊宽度随 tab 数收窄：理想宽度 = tabsCount × 58dp + 8dp；可用宽度不足时压缩到可用宽度。
            val idealBarWidth = FLOATING_BAR_ITEM_WIDTH_DP.dp * items.size + 8.dp
            val barWidth = minOf(idealBarWidth, maxWidth)
            FloatingBottomBar(
                selectedIndex = { selectedIndex },
                onSelected = { index ->
                    // 震动由点击处或拖动刻度负责，这里不再叠加，避免松手时双震
                    onItemClickUpdated(index)
                },
                backdrop = backdrop,
                tabsCount = items.size,
                mode = mode,
                colors = colors,
                directSelector = directSelector,
                sensorEnabled = sensorEnabled,
                isExternalPageDragging = isExternalPageDragging,
                modifier = Modifier.width(barWidth),
            ) {
                items.forEachIndexed { index, item ->
                    FloatingBottomBarItem(
                        onClick = {
                            // 点击瞬间直驱指示器弹簧（零环回延迟），StateFlow 环回因值已达自动跳过。
                            directSelector(index)
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                            onItemClickUpdated(index)
                        },
                        selected = index == selectedIndex,
                        modifier = Modifier.semantics {
                            selected = index == selectedIndex
                        },
                    ) {
                        val currentBadge = badge(index)
                        if (currentBadge != null) {
                            BadgedBox(badge = { currentBadge() }) {
                                Icon(
                                    modifier = Modifier.size(24.dp),
                                    imageVector = item.icon,
                                    contentDescription = null,
                                )
                            }
                        } else {
                            Icon(
                                modifier = Modifier.size(24.dp),
                                imageVector = item.icon,
                                contentDescription = null,
                            )
                        }
                        Text(
                            text = item.label,
                            fontSize = 11.sp,
                            fontWeight = if (index == selectedIndex) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

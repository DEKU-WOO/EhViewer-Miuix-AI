package com.ehviewer.core.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.ehviewer.core.ui.animation.DampedDragAnimation
import com.ehviewer.core.ui.animation.InteractiveHighlight
import com.ehviewer.core.ui.liquid.BackdropReentryGuard
import com.ehviewer.core.ui.liquid.InnerShadow
import com.ehviewer.core.ui.liquid.guarded
import com.ehviewer.core.ui.liquid.innerShadow
import com.ehviewer.core.ui.liquid.lens
import com.ehviewer.core.ui.liquid.rememberCombinedBackdrop
import com.ehviewer.core.ui.theme.DreamyPurplePalette
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 平板大屏竖向液态玻璃导航胶囊（与手机端 [FloatingBottomBar] / [FloatingBottomBarLayers] 100% 同源）：
 * - 三层液态玻璃透镜架构（底层外壳 + 隐藏高亮录制层 + 双背景采样折射透镜滑块），严格单向无环；
 * - 垂直轴（Y 轴）连续位置驱动：按住指示器上下拖动、点击切换图标、或横向滑动 Pager 期间均 1:1 平滑跟随，
 *   全程触发果冻弹性放大（1.20x）+ 液态玻璃折射高光 + 速度形变，落位后自然回弹收缩至 1.0x；
 * - 垂直轴边缘单次刻度震动：向下拖动切过图标上边缘、向上拖动切过图标下边缘时各触发一次短震，离开时不重复震动。
 */
@Composable
fun FloatingVerticalNavCapsule(
    items: List<NavigationItem>,
    selectedIndex: Int,
    onItemClick: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    capsuleWidth: Dp = 54.dp,
    itemSize: Dp = 42.dp,
    itemGap: Dp = 2.dp,
    verticalPadding: Dp = 6.dp,
    iconSize: Dp = 21.dp,
    sensorEnabled: Boolean = true,
    isExternalPageDragging: () -> Boolean = { false },
    onBeforeItemClick: ((Int) -> Unit)? = null,
    colors: FloatingBottomBarColors = FloatingBottomBarDefaults.colors(),
) {
    val tabsCount = items.size
    if (tabsCount <= 0) return

    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val pillShape = remember { CircleShape }
    val gesturePosition = LocalTabGesturePosition.current
    val isLiquidGlassMode = backdrop != null && isRuntimeShaderSupported()
    val isBlurMode = backdrop != null && !isLiquidGlassMode
    val containerColor = if (isLiquidGlassMode) {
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
    val animationScope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current

    val itemSizePx = with(density) { itemSize.toPx() }
    val itemGapPx = with(density) { itemGap.toPx() }
    val stepPx = itemSizePx + itemGapPx
    val verticalPaddingPx = with(density) { verticalPadding.toPx() }
    val iconHalfHeightPx = with(density) { (iconSize * 0.5f).toPx() }
    val touchSlopPx = with(density) { 8.dp.toPx() }
    val rubberBandPx = with(density) { 4.dp.toPx() }

    var totalHeightPx by remember { mutableFloatStateOf(0f) }
    val offsetAnimation = remember { Animatable(0f) }
    val panelOffsetState = remember(rubberBandPx) {
        derivedStateOf {
            if (totalHeightPx <= 0f) {
                0f
            } else {
                val fraction = (offsetAnimation.value / totalHeightPx).fastCoerceIn(-1f, 1f)
                rubberBandPx * fraction.sign * EaseOut.transform(abs(fraction))
            }
        }
    }

    val maxTabIndex = (tabsCount - 1).coerceAtLeast(0)
    val currentSelectedIndexState = rememberUpdatedState(selectedIndex.coerceIn(0, maxTabIndex))
    val updatedOnItemClick by rememberUpdatedState(onItemClick)
    val updatedOnBeforeItemClick by rememberUpdatedState(onBeforeItemClick)

    class VerticalDragHolder {
        var instance: DampedDragAnimation? = null
    }

    val holder = remember { VerticalDragHolder() }
    var totalDragPx by remember { mutableFloatStateOf(0f) }
    var currentDragValue by remember { mutableFloatStateOf(currentSelectedIndexState.value.toFloat()) }
    var lastTickIndex by remember { mutableIntStateOf(currentSelectedIndexState.value) }

    val dampedDragAnimation = remember(animationScope, tabsCount, density, stepPx) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = currentSelectedIndexState.value.toFloat(),
            valueRange = 0f..maxTabIndex.toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.20f,
            canDrag = { offset ->
                val anim = holder.instance ?: return@DampedDragAnimation true
                if (totalHeightPx <= 0f) return@DampedDragAnimation false
                val indicatorY = verticalPaddingPx + anim.value * stepPx
                val globalTouchY = indicatorY + offset.y
                globalTouchY in 0f..totalHeightPx
            },
            onDragStarted = {
                totalDragPx = 0f
                currentDragValue = value
                lastTickIndex = value.fastRoundToInt().fastCoerceIn(0, maxTabIndex)
            },
            onDragStopped = {
                val dropIndex = targetValue.fastRoundToInt().fastCoerceIn(0, maxTabIndex)
                val latestSelected = currentSelectedIndexState.value
                val isTapOnSameTab = (dropIndex == latestSelected) && (totalDragPx < touchSlopPx)
                val isSwitched = dropIndex != latestSelected

                animateToValue(dropIndex.toFloat())
                animationScope.launch {
                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                }
                if (isSwitched) {
                    if (dropIndex != lastTickIndex) {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        lastTickIndex = dropIndex
                    }
                    updatedOnBeforeItemClick?.invoke(dropIndex)
                    updatedOnItemClick(dropIndex)
                } else if (isTapOnSameTab) {
                    updatedOnItemClick(dropIndex)
                }
            },
            onDrag = { _, dragAmount ->
                totalDragPx += abs(dragAmount.y)
                if (stepPx > 0f) {
                    currentDragValue = (currentDragValue + dragAmount.y / stepPx)
                        .fastCoerceIn(0f, maxTabIndex.toFloat())
                    updateValue(currentDragValue)
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.y)
                    }
                    // 胶囊中心纵坐标：向下拖越过图标上边缘进入时触发，向上拖越过下边缘进入时触发，
                    // 离开另一侧边缘时不重复震动
                    val pillCenterY = verticalPaddingPx + currentDragValue * stepPx + itemSizePx * 0.5f
                    val hitIndex = (0 until tabsCount).indexOfFirst { index ->
                        val centerY = verticalPaddingPx + index * stepPx + itemSizePx * 0.5f
                        abs(pillCenterY - centerY) <= iconHalfHeightPx
                    }
                    if (hitIndex == -1) {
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
        snapshotFlow { currentSelectedIndexState.value }.collectLatest { index ->
            val coercedIndex = index.coerceIn(0, maxTabIndex)
            if (abs(dampedDragAnimation.value - coercedIndex.toFloat()) > 0.001f) {
                dampedDragAnimation.animateToValue(coercedIndex.toFloat())
            }
        }
    }

    if (gesturePosition != null) {
        LaunchedEffect(dampedDragAnimation, gesturePosition) {
            snapshotFlow { gesturePosition.value }.collectLatest { position ->
                if (position != null) {
                    dampedDragAnimation.updateValue(position)
                }
            }
        }
    }

    val externalPageDraggingState by rememberUpdatedState(isExternalPageDragging)
    LaunchedEffect(dampedDragAnimation) {
        snapshotFlow { externalPageDraggingState() }.collect { lifted ->
            dampedDragAnimation.setExternalLifted(lifted)
        }
    }

    val interactiveHighlight =
        if (isLiquidGlassMode) {
            remember(animationScope, stepPx, verticalPaddingPx, itemSizePx, gesturePosition) {
                InteractiveHighlight(
                    animationScope = animationScope,
                    position = { size, _ ->
                        val progress = gesturePosition?.value ?: dampedDragAnimation.value
                        Offset(
                            size.width / 2f,
                            verticalPaddingPx + progress * stepPx + itemSizePx * 0.5f + panelOffsetState.value,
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
                abs(dampedDragAnimation.value - currentSelectedIndexState.value.toFloat()) > 0.001f
        }
    }

    val combinedBackdrop = backdrop?.let { rememberCombinedBackdrop(it, tabsBackdrop) }

    Box(
        modifier = modifier.width(capsuleWidth),
        contentAlignment = Alignment.TopCenter,
    ) {
        // ── Layer 1：底层外壳 + 未选中态图标列 ──
        Column(
            modifier = Modifier
                .width(capsuleWidth)
                .selectableGroup()
                .onSizeChanged { totalHeightPx = it.height.toFloat() }
                .graphicsLayer { translationY = panelOffsetState.value }
                .dropShadow(
                    shape = pillShape,
                    shadow = Shadow(
                        radius = 10.dp,
                        color = Color.Black,
                        alpha = if (isDark) 0.2f else 0.1f,
                    ),
                )
                .then(
                    if (backdrop != null && isLiquidGlassMode) {
                        Modifier.drawBackdrop(
                            backdrop = backdrop.guarded(),
                            shape = { pillShape },
                            effects = {
                                padding = maxOf(padding, 40.dp.toPx())
                                blur(3.dp.toPx(), 3.dp.toPx())
                                lens(
                                    refractionHeight = 7.dp.toPx(),
                                    refractionAmount = 24.dp.toPx(),
                                    depthEffect = true,
                                    chromaticAberration = 0.12f,
                                    centerMagnification = 1.03f,
                                )
                            },
                            layerBlock = {
                                val height = size.height.coerceAtLeast(1f)
                                val s = lerp(1f, 1f + 12.dp.toPx() / height, dampedDragAnimation.pressProgress)
                                scaleX = s
                                scaleY = s
                            },
                            onDrawSurface = { drawRect(containerColor) },
                        ).edgeStroke(
                            shape = pillShape,
                            stroke = { baseHighlight.value },
                            alpha = { 0.85f },
                        )
                    } else if (backdrop != null && isBlurMode) {
                        Modifier.drawBackdrop(
                            backdrop = backdrop.guarded(),
                            shape = { pillShape },
                            effects = {
                                blur(3.dp.toPx(), 3.dp.toPx())
                            },
                            onDrawSurface = {
                                val blurBase = if (isDark) DreamyPurplePalette.DarkGlassBase else containerColor
                                drawRect(blurBase.copy(alpha = 0.65f))
                            },
                        )
                    } else {
                        Modifier.background(containerColor, pillShape)
                    },
                )
                .then(if (isLiquidGlassMode && interactiveHighlight != null) interactiveHighlight.modifier else Modifier)
                .padding(vertical = verticalPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(itemGap),
        ) {
            items.forEachIndexed { index, item ->
                val isSelected = index == currentSelectedIndexState.value
                val tint = if (isSelected && (!isLiquidGlassMode || !activeBackdropSampling)) {
                    colors.activeContentColor
                } else {
                    colors.contentColor
                }
                Box(
                    modifier = Modifier
                        .size(itemSize)
                        .clip(CircleShape)
                        .semantics { selected = isSelected }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                        ) {
                            // 点击瞬间直驱果冻放大 + 液态玻璃折射滑向目标图标
                            dampedDragAnimation.animateToValue(index.toFloat())
                            if (!isSelected) {
                                updatedOnBeforeItemClick?.invoke(index)
                            }
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                            updatedOnItemClick(index)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = tint,
                        modifier = Modifier.size(iconSize),
                    )
                }
            }
        }

        // ── Layer 2：激活状态隐藏录制层（仅录制高亮放大图标，禁止嵌套 drawBackdrop） ──
        if (backdrop != null && isLiquidGlassMode) {
            Column(
                modifier = Modifier
                    .width(capsuleWidth)
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer { translationY = panelOffsetState.value }
                    .background(containerColor, pillShape)
                    .then(if (activeBackdropSampling && interactiveHighlight != null) interactiveHighlight.modifier else Modifier)
                    .padding(vertical = verticalPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(itemGap),
            ) {
                items.forEach { item ->
                    Box(
                        modifier = Modifier
                            .size(itemSize)
                            .graphicsLayer {
                                val s = lerp(1f, 1.2f, dampedDragAnimation.pressProgress)
                                scaleX = s
                                scaleY = s
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = colors.activeContentColor,
                            modifier = Modifier.size(iconSize),
                        )
                    }
                }
            }
        }

        // ── Layer 3：液态玻璃透镜滑块指示器（沿 Y 轴连续跟随 + 果冻弹性放大 + 速度拉伸） ──
        val settledPillTint = if (!isDark) {
            DreamyPurplePalette.Primary.copy(alpha = 0.14f)
        } else {
            DreamyPurplePalette.DarkHighlight.copy(alpha = 0.18f)
        }
        if (isLiquidGlassMode && combinedBackdrop != null) {
            Box(
                modifier = Modifier
                    .padding(top = verticalPadding)
                    .graphicsLayer {
                        val progress = gesturePosition?.value ?: dampedDragAnimation.value
                        translationY = progress * stepPx + panelOffsetState.value
                    }
                    .then(interactiveHighlight?.gestureModifier ?: Modifier)
                    .then(dampedDragAnimation.modifier)
                    .drawBackdrop(
                        backdrop = combinedBackdrop.guarded(),
                        shape = { pillShape },
                        enabled = activeBackdropSampling,
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            lens(
                                refractionHeight = 10.dp.toPx() * progress,
                                refractionAmount = 14.dp.toPx() * progress,
                                depthEffect = true,
                                chromaticAberration = 0.5f,
                            )
                        },
                        layerBlock = {
                            scaleX = dampedDragAnimation.scaleX
                            scaleY = dampedDragAnimation.scaleY
                            val velocity = dampedDragAnimation.velocity / 10f
                            // 沿垂直运动轴（Y 轴）弹性拉伸、水平轴（X 轴）微收
                            scaleY /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                            scaleX *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                        },
                        onDrawSurface = {
                            val progress = dampedDragAnimation.pressProgress
                            drawRect(
                                color = settledPillTint,
                                alpha = 1f - progress,
                            )
                            drawRect(DreamyPurplePalette.DarkGlassBase.copy(alpha = 0.05f * progress))
                        },
                    )
                    .then(
                        if (!activeBackdropSampling) {
                            Modifier.background(settledPillTint, pillShape)
                        } else {
                            Modifier
                        },
                    )
                    .edgeStroke(
                        shape = pillShape,
                        stroke = { pillHighlight.value },
                        alpha = { dampedDragAnimation.pressProgress },
                    )
                    .innerShadow(shape = pillShape) {
                        InnerShadow(
                            radius = 8.dp * dampedDragAnimation.pressProgress,
                            color = Color.Black.copy(alpha = 0.15f),
                            alpha = dampedDragAnimation.pressProgress,
                        )
                    }
                    .size(itemSize),
            )
        } else {
            // 降级模式：连续平滑跟随滑块
            Box(
                modifier = Modifier
                    .padding(top = verticalPadding)
                    .graphicsLayer {
                        val progress = gesturePosition?.value ?: dampedDragAnimation.value
                        translationY = progress * stepPx + panelOffsetState.value
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                    }
                    .then(dampedDragAnimation.modifier)
                    .clip(pillShape)
                    .background(settledPillTint, pillShape)
                    .size(itemSize),
            )
        }
    }
}

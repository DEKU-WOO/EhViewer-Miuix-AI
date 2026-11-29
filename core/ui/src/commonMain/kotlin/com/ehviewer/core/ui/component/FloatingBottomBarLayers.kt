// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
//
// Adapted from InstallerX-Revived (com.rosan.installer.ui.library.FloatingBottomBar)
// and compose-miuix-ui official example (component.liquid.LiquidGlassNavigationBar)
// with core physics and shader pipeline from Kyant0/AndroidLiquidGlass (Apache 2.0).

/*
 * [FloatingBottomBar] 的三层渲染子组件（自 FloatingBottomBar.kt 拆分而来，纯代码搬运）：
 *
 * 1. [BottomBarBaseLayer]：未选中状态底层外壳，承载毛玻璃 / 实色 / 液态玻璃折射底衬与点击容器；
 * 2. [BottomBarActiveTabsLayer]：激活状态隐藏层，供 tabsBackdrop 录制高亮状态；
 * 3. [BottomBarIndicatorLayer]：双重背景采样透镜折射滑块，含 Blur / None 降级滑块分支。
 *
 * 所有 `remember` / `derivedStateOf` / 动画状态仍保留在 [FloatingBottomBar] 作用域内，通过参数传入。
 */

package com.ehviewer.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import com.ehviewer.core.ui.animation.DampedDragAnimation
import com.ehviewer.core.ui.animation.InteractiveHighlight
import com.ehviewer.core.ui.liquid.InnerShadow
import com.ehviewer.core.ui.liquid.innerShadow
import com.ehviewer.core.ui.liquid.lens
import com.ehviewer.core.ui.liquid.vibrancy
import com.ehviewer.core.ui.theme.DreamyPurplePalette
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.edgeStroke

/**
 * Layer 1：底层外壳。
 *
 * 负责记录尺寸、按压缩放、拖拽面板位移、阴影，以及液态玻璃 / 毛玻璃 / 实色三种底衬降级。
 */
@Composable
internal fun BottomBarBaseLayer(
    colors: FloatingBottomBarColors,
    pillShape: Shape,
    panelOffsetState: State<Float>,
    isDark: Boolean,
    isLiquidGlassMode: Boolean,
    isBlurMode: Boolean,
    containerColor: Color,
    backdrop: Backdrop?,
    dampedDragAnimation: DampedDragAnimation,
    baseHighlight: State<EdgeStroke>,
    interactiveHighlight: InteractiveHighlight?,
    activeBackdropSampling: Boolean = true,
    onSizeChanged: (IntSize) -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    val selectedColorInBase = if (isLiquidGlassMode && !activeBackdropSampling) {
        colors.activeContentColor
    } else {
        Color.Unspecified
    }
    CompositionLocalProvider(
        LocalFloatingBottomBarContentColor provides colors.contentColor,
        LocalFloatingBottomBarSelectedContentColor provides selectedColorInBase,
    ) {
        Row(
            modifier = Modifier
                .selectableGroup()
                .onSizeChanged(onSizeChanged)
                .graphicsLayer { translationX = panelOffsetState.value }
                .dropShadow(
                    shape = pillShape,
                    shadow = Shadow(
                        radius = 10.dp,
                        color = Color.Black,
                        alpha = if (isDark) 0.2f else 0.1f,
                    ),
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .then(
                    if (backdrop != null && isLiquidGlassMode) {
                        Modifier.drawBackdrop(
                            backdrop = backdrop,
                            shape = { pillShape },
                            effects = {
                                padding = maxOf(padding, 40.dp.toPx())
                                vibrancy()
                                blur(5.dp.toPx(), 5.dp.toPx())
                                lens(
                                    refractionHeight = 12.dp.toPx(),
                                    refractionAmount = 28.dp.toPx(),
                                    depthEffect = true,
                                    chromaticAberration = 0.12f,
                                    dualBevel = true,
                                    centerMagnification = 1.04f,
                                    rimShading = if (isDark) 0.075f else 0.05f,
                                )
                            },
                            layerBlock = {
                                val width = size.width.coerceAtLeast(1f)
                                val s = lerp(1f, 1f + 16.dp.toPx() / width, dampedDragAnimation.pressProgress)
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
                            backdrop = backdrop,
                            shape = { pillShape },
                            effects = {
                                blur(25.dp.toPx(), 25.dp.toPx())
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
                .height(NavBarHeight)
                .padding(horizontal = NavBarInsidePadding, vertical = NavBarVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/**
 * Layer 2：激活状态隐藏层。
 *
 * 仅液态玻璃模式下存在，以 alpha=0 隐藏渲染，供 tabsBackdrop 录制选中态内容；
 * 静息浏览状态下跳过双倍模糊与透镜折射离屏采样，仅在按压、切页过渡或手势滑页期间开启。
 */
@Composable
internal fun BottomBarActiveTabsLayer(
    isLiquidGlassMode: Boolean,
    backdrop: Backdrop?,
    pillShape: Shape,
    panelOffsetState: State<Float>,
    dampedDragAnimation: DampedDragAnimation,
    colors: FloatingBottomBarColors,
    containerColor: Color,
    isDark: Boolean,
    interactiveHighlight: InteractiveHighlight?,
    tabsBackdrop: LayerBackdrop,
    activeBackdropSampling: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    if (backdrop != null && isLiquidGlassMode) {
        CompositionLocalProvider(
            LocalFloatingBottomBarTabScale provides {
                lerp(1f, 1.2f, dampedDragAnimation.pressProgress)
            },
            LocalFloatingBottomBarContentColor provides colors.activeContentColor,
            LocalFloatingBottomBarSelectedContentColor provides Color.Unspecified,
        ) {
            Row(
                modifier = Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer { translationX = panelOffsetState.value }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { pillShape },
                        enabled = activeBackdropSampling,
                        effects = {
                            vibrancy()
                            blur(5.dp.toPx(), 5.dp.toPx())
                            lens(
                                refractionHeight = 12.dp.toPx(),
                                refractionAmount = 28.dp.toPx(),
                                depthEffect = true,
                                chromaticAberration = 0.12f,
                                dualBevel = true,
                                centerMagnification = 1.04f,
                                rimShading = if (isDark) 0.075f else 0.05f,
                            )
                        },
                        onDrawSurface = { drawRect(containerColor) },
                    )
                    .then(if (activeBackdropSampling && interactiveHighlight != null) interactiveHighlight.modifier else Modifier)
                    .height(NavBarHeight)
                    .padding(horizontal = NavBarInsidePadding, vertical = NavBarVerticalPadding),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

/**
 * Layer 3：指示器滑块。
 *
 * 液态玻璃模式下使用双重背景采样透镜折射；静息落位状态直接叠加等色胶囊着色并释放闲置离屏层，否则降级为普通着色滑块 + 横向滚动内容。
 */
@Composable
internal fun BottomBarIndicatorLayer(
    tabWidthPx: Float,
    totalWidthPx: Float,
    density: Density,
    isLiquidGlassMode: Boolean,
    combinedBackdrop: Backdrop?,
    dampedDragAnimation: DampedDragAnimation,
    gesturePosition: State<Float?>?,
    panelOffsetState: State<Float>,
    interactiveHighlight: InteractiveHighlight?,
    pillHighlight: State<EdgeStroke>,
    pillShape: Shape,
    colors: FloatingBottomBarColors,
    isDark: Boolean,
    isLtr: Boolean,
    activeBackdropSampling: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    if (tabWidthPx > 0f) {
        val tabWidthDp = with(density) { tabWidthPx.toDp() }
        if (isLiquidGlassMode && combinedBackdrop != null) {
            val settledPillTint = if (!isDark) {
                DreamyPurplePalette.Primary.copy(alpha = 0.12f)
            } else {
                DreamyPurplePalette.DarkHighlight.copy(alpha = 0.14f)
            }
            Box(
                modifier = Modifier
                    .padding(horizontal = NavBarInsidePadding)
                    .graphicsLayer {
                        val progressOffset = (gesturePosition?.value ?: dampedDragAnimation.value) * tabWidthPx
                        translationX = if (isLtr) progressOffset + panelOffsetState.value else -progressOffset + panelOffsetState.value
                    }
                    .then(interactiveHighlight?.gestureModifier ?: Modifier)
                    .then(dampedDragAnimation.modifier)
                    .drawBackdrop(
                        backdrop = combinedBackdrop,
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
                            scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                            scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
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
                    .height(NavIndicatorHeight)
                    .width(tabWidthDp),
            )
        } else {
            // Blur / None 降级模式滑块
            Box(
                modifier = Modifier
                    .padding(horizontal = NavBarInsidePadding)
                    .graphicsLayer {
                        val progressOffset = (gesturePosition?.value ?: dampedDragAnimation.value) * tabWidthPx
                        translationX = if (isLtr) progressOffset + panelOffsetState.value else -progressOffset + panelOffsetState.value
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                    }
                    .then(dampedDragAnimation.modifier)
                    .clip(pillShape)
                    .background(colors.indicatorColor.copy(alpha = 0.15f), pillShape)
                    .height(NavIndicatorHeight)
                    .width(tabWidthDp),
                contentAlignment = Alignment.CenterStart,
            ) {
                CompositionLocalProvider(
                    LocalFloatingBottomBarContentColor provides colors.activeContentColor,
                    LocalFloatingBottomBarSelectedContentColor provides Color.Unspecified,
                ) {
                    Row(
                        modifier = Modifier
                            .clearAndSetSemantics {}
                            .wrapContentWidth(align = Alignment.Start, unbounded = true)
                            .requiredWidth(with(density) { (totalWidthPx - NavBarInsidePadding.toPx() * 2).toDp() })
                            .height(NavIndicatorHeight)
                            .graphicsLayer {
                                val progressOffset = (gesturePosition?.value ?: dampedDragAnimation.value) * tabWidthPx
                                translationX = if (isLtr) -progressOffset else progressOffset
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        content = content,
                    )
                }
            }
        }
    }
}

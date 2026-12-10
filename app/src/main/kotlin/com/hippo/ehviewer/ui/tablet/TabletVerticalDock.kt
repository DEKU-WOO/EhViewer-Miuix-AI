package com.hippo.ehviewer.ui.tablet

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ehviewer.core.i18n.R
import com.ehviewer.core.ui.component.GlassIconDropdownMenu
import com.ehviewer.core.ui.component.LiquidGlassCircleButton
import com.ehviewer.core.ui.component.LiquidGlassNavHighlight
import com.ehviewer.core.ui.component.LiquidGlassSurface
import com.ehviewer.core.ui.component.liquidGlassClearMaterial
import com.ehviewer.core.ui.component.liquidGlassPopupVisuals
import com.ehviewer.core.ui.theme.activeAccentColor
import com.hippo.ehviewer.Settings
import com.hippo.ehviewer.collectAsState
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.More
import top.yukonga.miuix.kmp.icon.extended.Search
import top.yukonga.miuix.kmp.theme.MiuixTheme

data class TabletDockNavItem(
    val icon: ImageVector,
    val label: String,
)

/**
 * 平板端横竖屏统一的「竖向三段式悬浮坞」：
 * - 最上方：纵向导航胶囊（CircleShape，水平宽度恒定，随启用的导航项数量纵向自适应）
 * - 中间：正圆形「更多 / 功能」按钮（停靠左侧向右弹、停靠右侧向左弹的磨砂玻璃锚点菜单）
 * - 最下方：正圆形「搜索」按钮（点击进入角落生长搜索态）
 * - 支持长按横向拖拽 + 阈值左右磁吸（左下角 <-> 右下角），持久化保存至 [Settings.tabletDockOnRight]。
 */
@Composable
fun TabletVerticalDock(
    items: List<TabletDockNavItem>,
    selectedIndex: Int,
    onItemClick: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val dockOnRight by Settings.tabletDockOnRight.collectAsState()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val accent = activeAccentColor()

    val activeSpec = TabletDockController.activeSpec
    val moreMenuExpanded = TabletDockController.moreMenuExpanded
    val searchExpanded = TabletDockController.isSearchExpanded
    val hasMoreMenu = activeSpec?.hasMoreMenu == true
    val hasSearch = activeSpec?.hasSearch == true

    val moreAnchor = rememberGlassPopupAnchor()
    val dragOffsetX = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val latestDockOnRight by rememberUpdatedState(dockOnRight)
    val latestDragEnabled by rememberUpdatedState(!moreMenuExpanded && !searchExpanded)

    // 返回键：更多菜单分支（独立于搜索分支）
    BackHandler(enabled = moreMenuExpanded) {
        TabletDockController.setMoreMenuExpanded(false)
    }

    val navBarBottomPadding = WindowInsets.navigationBars
        .only(WindowInsetsSides.Bottom)
        .asPaddingValues()
        .calculateBottomPadding()
    val bottomPadding = tabletDockBottomPadding(navBarBottomPadding)
    val snapThresholdPx = with(density) { TabletDockSnapThreshold.toPx() }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerWidthPx = with(density) { maxWidth.toPx() }
        val dockSpanPx = (containerWidthPx - with(density) { (TabletDockWidth + TabletDockHorizontalMargin * 2).toPx() })
            .coerceAtLeast(0f)
        val latestDockSpanPx by rememberUpdatedState(dockSpanPx)

        val dockAlignment = if (dockOnRight) Alignment.BottomEnd else Alignment.BottomStart
        val horizontalAlignment = if (dockOnRight) Alignment.End else Alignment.Start

        Column(
            modifier = Modifier
                .align(dockAlignment)
                .padding(
                    start = TabletDockHorizontalMargin,
                    end = TabletDockHorizontalMargin,
                    bottom = bottomPadding,
                )
                .graphicsLayer {
                    translationX = dragOffsetX.value
                    val dragScale = if (isDragging) 1.03f else 1f
                    scaleX = dragScale
                    scaleY = dragScale
                }
                .pointerInput(Unit) {
                    var rawDragX = 0f
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            if (!latestDragEnabled) return@detectDragGesturesAfterLongPress
                            rawDragX = 0f
                            isDragging = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDragEnd = {
                            if (!isDragging) return@detectDragGesturesAfterLongPress
                            isDragging = false
                            val onRight = latestDockOnRight
                            val crossed = if (onRight) {
                                rawDragX <= -snapThresholdPx
                            } else {
                                rawDragX >= snapThresholdPx
                            }
                            if (crossed) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val targetRight = !onRight
                                val currentVisualX = dragOffsetX.value
                                // 切换停靠侧的同时补偿坐标差，再弹簧平滑飞向 0f，实现跨屏连续磁吸无跳变
                                val compensatedStart = if (targetRight) {
                                    currentVisualX - latestDockSpanPx
                                } else {
                                    currentVisualX + latestDockSpanPx
                                }
                                Settings.tabletDockOnRight.value = targetRight
                                scope.launch {
                                    dragOffsetX.snapTo(compensatedStart)
                                    dragOffsetX.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = 0.78f,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                    )
                                }
                            } else {
                                scope.launch {
                                    dragOffsetX.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = 0.72f,
                                            stiffness = Spring.StiffnessMedium,
                                        ),
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            if (!isDragging) return@detectDragGesturesAfterLongPress
                            isDragging = false
                            scope.launch {
                                dragOffsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.75f,
                                        stiffness = Spring.StiffnessMedium,
                                    ),
                                )
                            }
                        },
                        onDrag = { change, dragAmount ->
                            if (!isDragging || !latestDragEnabled) return@detectDragGesturesAfterLongPress
                            change.consume()
                            rawDragX += dragAmount.x
                            val onRight = latestDockOnRight
                            val movingInward = if (onRight) rawDragX < 0f else rawDragX > 0f
                            // 向屏幕内侧拖动保留 0.85 轻阻尼，反向顶屏幕边缘使用 0.22 强阻尼
                            val damped = if (movingInward) {
                                val mag = abs(rawDragX)
                                val limit = snapThresholdPx * 1.4f
                                val effective = if (mag <= limit) {
                                    mag * 0.85f
                                } else {
                                    limit * 0.85f + (mag - limit) * 0.28f
                                }
                                rawDragX.sign * effective
                            } else {
                                rawDragX * 0.22f
                            }
                            scope.launch { dragOffsetX.snapTo(damped) }
                        },
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TabletDockSegmentGap),
        ) {
            // ── 第 1 段：最上方纵向导航胶囊（水平宽度恒定，高度随启用导航项自适应） ──
            LiquidGlassSurface(
                shape = CircleShape,
                elevation = 6.dp,
                refractionHeight = 16.dp,
                refractionAmount = 16.dp,
                highlight = LiquidGlassNavHighlight,
                containerColor = MiuixTheme.colorScheme.surfaceContainer,
                modifier = Modifier.width(TabletDockWidth),
                backdrop = backdrop,
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items.forEachIndexed { index, item ->
                        val selected = index == selectedIndex
                        val iconTint by animateColorAsState(
                            targetValue = if (selected) accent else MiuixTheme.colorScheme.onSurface,
                            animationSpec = tween(160),
                            label = "DockNavTint",
                        )
                        val indicatorBg by animateColorAsState(
                            targetValue = if (selected) {
                                accent.copy(alpha = if (isDark) 0.22f else 0.14f)
                            } else {
                                Color.Transparent
                            },
                            animationSpec = tween(160),
                            label = "DockNavBg",
                        )
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(indicatorBg, CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Tab,
                                ) {
                                    if (!selected) {
                                        TabletDockController.dismissAll()
                                    }
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onItemClick(index)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = iconTint,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }
            }

            // ── 第 2 段：中间正圆形「更多 / 功能」按钮（清透玻璃 + 锚点弹出磨砂菜单） ──
            GlassIconButton(
                onClick = {
                    if (hasMoreMenu) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        TabletDockController.toggleMoreMenu()
                    }
                },
                modifier = Modifier.glassPopupAnchor(
                    moreAnchor,
                    cornerRadius = TabletDockWidth * 0.5f,
                    floating = true,
                ),
                inheritTopBarMaterial = false,
                backdrop = backdrop,
                material = liquidGlassClearMaterial(),
                size = TabletDockWidth,
                stroke = LiquidGlassNavHighlight,
            ) {
                val moreTint = when {
                    !hasMoreMenu -> MiuixTheme.colorScheme.onSurface.copy(alpha = 0.32f)
                    moreMenuExpanded -> accent
                    else -> MiuixTheme.colorScheme.onSurface
                }
                Icon(
                    imageVector = MiuixIcons.More,
                    contentDescription = stringResource(id = R.string.more_actions),
                    tint = moreTint,
                    modifier = Modifier.size(20.dp),
                )
            }

            // ── 第 3 段：最下方正圆形「搜索」按钮（清透液态玻璃） ──
            LiquidGlassCircleButton(
                onClick = {
                    if (hasSearch) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        TabletDockController.toggleSearch()
                    }
                },
                backdrop = backdrop,
                size = TabletDockWidth,
                enabled = hasSearch,
            ) {
                val searchTint = when {
                    !hasSearch -> MiuixTheme.colorScheme.onSurface.copy(alpha = 0.32f)
                    searchExpanded -> accent
                    else -> MiuixTheme.colorScheme.onSurface
                }
                Icon(
                    imageVector = MiuixIcons.Search,
                    contentDescription = null,
                    tint = searchTint,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // ── 更多按钮锚点磨砂玻璃菜单（停靠左侧向右展开，停靠右侧向左展开） ──
        val customContent = activeSpec?.moreMenuCustomContent
        if (customContent != null) {
            val maxPopupHeight = (maxHeight - 64.dp).coerceAtLeast(240.dp)
            GlassTransformPopup(
                show = moreMenuExpanded,
                onDismissRequest = { TabletDockController.setMoreMenuExpanded(false) },
                anchor = moreAnchor,
                backdrop = backdrop,
                anchorContent = {
                    Box(modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 1.dp)) {
                        Icon(
                            imageVector = MiuixIcons.More,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                modifier = Modifier.heightIn(max = maxPopupHeight),
                sizing = GlassPopupSizing(minWidth = 240.dp, maxWidth = 320.dp),
                horizontalAlignment = horizontalAlignment,
                visuals = liquidGlassPopupVisuals(),
            ) {
                customContent { TabletDockController.setMoreMenuExpanded(false) }
            }
        } else if (activeSpec != null && activeSpec.moreMenuEntries.isNotEmpty()) {
            GlassIconDropdownMenu(
                show = moreMenuExpanded,
                onDismissRequest = { TabletDockController.setMoreMenuExpanded(false) },
                anchor = moreAnchor,
                anchorContent = {
                    Icon(
                        imageVector = MiuixIcons.More,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                },
                entries = activeSpec.moreMenuEntries,
                backdrop = backdrop,
                horizontalAlignment = horizontalAlignment,
                visuals = liquidGlassPopupVisuals(),
            )
        }
    }
}

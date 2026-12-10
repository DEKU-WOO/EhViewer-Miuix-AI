package com.hippo.ehviewer.ui.tablet

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import top.yukonga.miuix.kmp.theme.MiuixTheme

data class TabletDockNavItem(
    val icon: ImageVector,
    val label: String,
)

/**
 * 平板端横竖屏统一的「竖向三段式悬浮坞 + 原地一体化拉长搜索层」：
 * - 最上方：纵向导航胶囊（CircleShape，水平宽度恒定，随启用的导航项数量纵向自适应）；
 * - 中间：正圆形「更多 / 功能」按钮（停靠左侧向右弹、停靠右侧向左弹的磨砂玻璃锚点菜单）；
 * - 最下方：正圆形「搜索」按钮，点击后以原有外侧边缘为锚点直接向内侧原地平滑拉长变形为搜索输入框胶囊
 *   （放大镜纹丝不动，全程仅一颗放大镜，拉长后平滑浮现 `EhViewer AI` 提示字样）；
 * - 搜索展开时，三段式坞体连同上方筛选选项区、以图搜图变形卡片与外侧纯文字搜索历史作为一个完整整体，
 *   通过 `WindowInsets.ime.union(WindowInsets.navigationBars)` 随软键盘弹出一起平滑顶起至键盘正上方；
 * - 完整提升至 HorizontalPager 外部渲染，彻底避免输入框焦点冒泡误触发 Pager 切页。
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

    DisposableEffect(Unit) {
        TabletDockController.isDockMounted = true
        onDispose { TabletDockController.isDockMounted = false }
    }

    val dockOnRight by Settings.tabletDockOnRight.collectAsState()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val accent = activeAccentColor()

    val activeSpec = TabletDockController.activeSpec
    val activeSearchSpec = TabletDockController.activeSearchSpec
    val moreMenuExpanded = TabletDockController.moreMenuExpanded
    val searchExpanded = TabletDockController.isSearchExpanded && activeSearchSpec != null
    val hasMoreMenu = activeSpec?.hasMoreMenu == true
    val hasSearch = activeSpec?.hasSearch == true

    val moreAnchor = rememberGlassPopupAnchor()
    val dragOffsetX = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val latestDockOnRight by rememberUpdatedState(dockOnRight)
    val latestDragEnabled by rememberUpdatedState(!moreMenuExpanded && !searchExpanded)

    // 返回键统一收口：更多菜单 -> 以图搜图 -> 搜索态
    BackHandler(enabled = moreMenuExpanded) {
        TabletDockController.setMoreMenuExpanded(false)
    }
    BackHandler(enabled = searchExpanded && activeSearchSpec?.imageSearchExpanded == true) {
        activeSearchSpec?.onImageSearchExpandedChange?.invoke(false)
    }
    BackHandler(enabled = searchExpanded && activeSearchSpec?.imageSearchExpanded != true) {
        TabletDockController.closeActiveSearch()
    }

    val navBarBottomPadding = WindowInsets.navigationBars
        .only(WindowInsetsSides.Bottom)
        .asPaddingValues()
        .calculateBottomPadding()
    val extraBottomMargin = if (navBarBottomPadding != 0.dp) 12.dp else 20.dp
    val snapThresholdPx = with(density) { TabletDockSnapThreshold.toPx() }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val fullWidthPx = with(density) { maxWidth.toPx() }
        val dockSpanPx = (fullWidthPx - with(density) { (TabletDockWidth + TabletDockHorizontalMargin * 2).toPx() })
            .coerceAtLeast(0f)
        val latestDockSpanPx by rememberUpdatedState(dockSpanPx)
        val maxPopupHeight = (maxHeight - 64.dp).coerceAtLeast(240.dp)

        // 1) 底层全屏淡模糊遮罩（始终覆盖整屏，点击任意空白处走统一收口关闭搜索）
        TabletSearchScrim(
            expanded = searchExpanded,
            backdrop = backdrop,
            onDismiss = { TabletDockController.closeActiveSearch() },
        )

        // 2) 软键盘弹出时作为完整整体垂直上移的坐标系：三段式悬浮坞 + 筛选区 + 搜索历史
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.ime.union(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)),
                )
                .padding(
                    start = TabletDockHorizontalMargin,
                    end = TabletDockHorizontalMargin,
                    bottom = extraBottomMargin,
                ),
        ) {
            val dockAlignment = if (dockOnRight) Alignment.BottomEnd else Alignment.BottomStart
            val horizontalAlignment = if (dockOnRight) Alignment.End else Alignment.Start

            // ── 精准几何尺寸计算（右齐平、左不齐平 + 历史文字水平中线对齐） ──
            val hasFilter = activeSearchSpec?.tabletFilter != null
            val minHistoryWidth = 156.dp
            val maxLeftBlockWidth = (maxWidth - TabletColumnGap - minHistoryWidth)
                .coerceAtLeast(TabletDockWidth + TabletDockSearchGap + 220.dp)
            val filterColWidth = minOf(
                TabletFilterColumnWidth,
                (maxLeftBlockWidth - TabletDockWidth - TabletDockSearchGap).coerceAtLeast(220.dp),
            )
            // 拉长后的搜索胶囊：左边缘齐平导航胶囊左边缘，右边缘严格齐平筛选选项区与「以图搜图」右边缘
            val expandedCapsuleWidth = TabletDockWidth + TabletDockSearchGap + filterColWidth
            val historyColWidth = minOf(
                TabletHistoryColumnWidth,
                (maxWidth - expandedCapsuleWidth - TabletColumnGap).coerceAtLeast(140.dp),
            )

            var filterAreaHeightPx by remember { mutableIntStateOf(0) }
            val filterAreaHeightDp = with(density) { filterAreaHeightPx.toDp() }
            var latestHistoryItemHeightPx by remember { mutableIntStateOf(0) }
            val latestHistoryItemHeightDp = if (latestHistoryItemHeightPx > 0) {
                with(density) { latestHistoryItemHeightPx.toDp() }
            } else {
                TabletHistoryRowMinHeight
            }
            // 使最下方最新一条历史记录的垂直中心严格与左侧 54.dp 搜索胶囊的垂直中心水平齐平
            val historyBottomOffsetDp = ((TabletDockWidth - latestHistoryItemHeightDp) / 2f).coerceAtLeast(0.dp)
            val maxAvailableHistoryHeight = (maxHeight - historyBottomOffsetDp - 16.dp).coerceAtLeast(120.dp)
            val historyMaxHeightDp = when {
                hasFilter && filterAreaHeightDp > 0.dp ->
                    minOf(
                        (TabletDockWidth + TabletSearchPanelsGap + filterAreaHeightDp - historyBottomOffsetDp)
                            .coerceAtLeast(120.dp),
                        maxAvailableHistoryHeight,
                    )
                else -> minOf(280.dp, maxAvailableHistoryHeight)
            }

            // ── 竖向三段式悬浮坞：拆分为「上方 54dp 窄列（导航胶囊 + 更多圆钮）」与「最下方 54dp 搜索胶囊」 ──
            // 严禁把可横向拉长的搜索胶囊与上方导航坞塞入同一个 Column，避免展开态时 Column 被撑宽至 380dp
            // 形成透明矩形边界盖住并吞噬筛选选项区与「以图搜图」按钮的触摸事件。
            val dockVisualTransform = Modifier.graphicsLayer {
                translationX = dragOffsetX.value
                val dragScale = if (isDragging) 1.03f else 1f
                scaleX = dragScale
                scaleY = dragScale
            }
            val dockDragPointerModifier = if (!moreMenuExpanded && !searchExpanded) {
                Modifier.pointerInput(Unit) {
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
                }
            } else {
                Modifier
            }

            // ── 第 1 & 2 段：上方纵向导航胶囊 + 中间更多圆钮（严格锁定宽度 54dp，与右侧筛选区零重叠） ──
            Column(
                modifier = Modifier
                    .align(dockAlignment)
                    .padding(bottom = TabletDockWidth + TabletDockSegmentGap)
                    .width(TabletDockWidth)
                    .then(dockVisualTransform)
                    .then(dockDragPointerModifier),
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
            }

            // ── 第 3 段：最下方「原地一体化拉长变形」搜索按钮 / 输入框胶囊（高度恒定 54dp，与上方筛选区零重叠） ──
            TabletMorphingSearchPill(
                expanded = searchExpanded,
                hasSearch = hasSearch,
                dockOnRight = dockOnRight,
                expandedWidth = expandedCapsuleWidth,
                searchSpec = activeSearchSpec,
                backdrop = backdrop,
                onToggleSearch = {
                    if (hasSearch) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        TabletDockController.toggleSearch()
                    }
                },
                modifier = Modifier
                    .align(dockAlignment)
                    .then(dockVisualTransform)
                    .then(dockDragPointerModifier),
            )

            // ── 筛选选项区 + 「以图搜图」原地向上拉伸变形卡片（位于最前台、竖向导航坞内侧、搜索胶囊正上方） ──
            if (activeSearchSpec != null && hasFilter) {
                val filterEdgeOffset = TabletDockWidth + TabletDockSearchGap
                AnimatedVisibility(
                    visible = searchExpanded,
                    enter = fadeIn(
                        animationSpec = tween(
                            durationMillis = TABLET_PANEL_OPEN_MS,
                            delayMillis = 90,
                            easing = FastOutSlowInEasing,
                        ),
                    ) + slideInVertically(
                        animationSpec = tween(
                            durationMillis = TABLET_PANEL_OPEN_MS,
                            delayMillis = 90,
                            easing = FastOutSlowInEasing,
                        ),
                        initialOffsetY = { it / 5 },
                    ),
                    exit = fadeOut(
                        animationSpec = tween(durationMillis = TABLET_PANEL_CLOSE_MS),
                    ) + slideOutVertically(
                        animationSpec = tween(durationMillis = TABLET_PANEL_CLOSE_MS),
                        targetOffsetY = { it / 6 },
                    ),
                    modifier = Modifier
                        .align(dockAlignment)
                        .padding(
                            start = if (!dockOnRight) filterEdgeOffset else 0.dp,
                            end = if (dockOnRight) filterEdgeOffset else 0.dp,
                            bottom = TabletDockWidth + TabletSearchPanelsGap,
                        ),
                ) {
                    TabletFilterColumnWithMorphImageSearch(
                        width = filterColWidth,
                        backdrop = backdrop,
                        tabletFilter = activeSearchSpec.tabletFilter!!,
                        imageSearchExpanded = activeSearchSpec.imageSearchExpanded,
                        onImageSearchExpandedChange = activeSearchSpec.onImageSearchExpandedChange,
                        selectedImageUri = activeSearchSpec.selectedImageUri,
                        onPickImage = activeSearchSpec.onPickImage,
                        onStartImageSearch = activeSearchSpec.onStartImageSearch,
                        onMeasuredHeightPx = { filterAreaHeightPx = it },
                    )
                }
            }

            // ── 无底板纯文字搜索历史列（紧贴在筛选区与搜索胶囊外侧，最新一条垂直中心与搜索胶囊中线水平齐平） ──
            if (activeSearchSpec != null) {
                val historyEdgeOffset = expandedCapsuleWidth + TabletColumnGap
                AnimatedVisibility(
                    visible = searchExpanded,
                    enter = fadeIn(
                        animationSpec = tween(
                            durationMillis = TABLET_PANEL_OPEN_MS,
                            delayMillis = 150,
                            easing = FastOutSlowInEasing,
                        ),
                    ) + slideInVertically(
                        animationSpec = tween(
                            durationMillis = TABLET_PANEL_OPEN_MS,
                            delayMillis = 150,
                            easing = FastOutSlowInEasing,
                        ),
                        initialOffsetY = { it / 4 },
                    ),
                    exit = fadeOut(
                        animationSpec = tween(durationMillis = TABLET_PANEL_CLOSE_MS),
                    ) + slideOutVertically(
                        animationSpec = tween(durationMillis = TABLET_PANEL_CLOSE_MS),
                        targetOffsetY = { it / 6 },
                    ),
                    modifier = Modifier
                        .align(dockAlignment)
                        .padding(
                            start = if (!dockOnRight) historyEdgeOffset else 0.dp,
                            end = if (dockOnRight) historyEdgeOffset else 0.dp,
                            bottom = historyBottomOffsetDp,
                        ),
                ) {
                    TabletSearchHistoryColumn(
                        width = historyColWidth,
                        maxHeight = historyMaxHeightDp,
                        suggestions = activeSearchSpec.suggestions,
                        onDeleteSuggestion = activeSearchSpec.onDeleteSuggestion,
                        onLatestItemHeightPx = { latestHistoryItemHeightPx = it },
                    )
                }
            }

            // ── 更多按钮锚点磨砂玻璃菜单（停靠左侧向右展开，停靠右侧向左展开） ──
            val customContent = activeSpec?.moreMenuCustomContent
            if (customContent != null) {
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
}

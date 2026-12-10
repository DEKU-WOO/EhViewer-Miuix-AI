package com.hippo.ehviewer.ui.tablet

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage
import com.ehviewer.core.i18n.R
import com.ehviewer.core.ui.component.LiquidGlassNavHighlight
import com.ehviewer.core.ui.component.LiquidGlassOverlayHighlight
import com.ehviewer.core.ui.component.LiquidGlassOverlayHighlightDark
import com.ehviewer.core.ui.component.LiquidGlassSurface
import com.ehviewer.core.ui.component.SquircleShape
import com.ehviewer.core.ui.component.backdropBlur
import com.ehviewer.core.ui.icons.EhIcons
import com.ehviewer.core.ui.icons.filled.MenuBook
import com.ehviewer.core.ui.liquid.lens
import com.ehviewer.core.ui.liquid.vibrancy
import com.ehviewer.core.ui.theme.DreamyPurplePalette
import com.ehviewer.core.ui.theme.activeAccentColor
import com.hippo.ehviewer.Settings
import com.hippo.ehviewer.collectAsState
import com.hippo.ehviewer.ui.screen.Suggestion
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.Image
import top.yukonga.miuix.kmp.icon.extended.Search
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val TabletSearchCapsuleHeight = 48.dp
private val TabletColumnGap = 14.dp
private val TabletFilterColumnWidth = 314.dp
private val TabletHistoryColumnWidth = 212.dp
private val TabletImageSearchPillHeight = 36.dp
private val TabletSearchPanelsGap = 12.dp

/**
 * 平板端「角落生长式」无底板搜索展开层 + 「以图搜图」原地向上生长变形：
 * - 底层全屏淡模糊遮罩（点击空白处收起并持久化筛选条件）；
 * - 底部固定宽度（540.dp）通透液态玻璃搜索胶囊，软键盘弹出时通过 imePadding 整体垂直上移不压缩左右；
 * - 上方双栏角落生长区（按停靠侧自动水平镜像）：
 *   1) 筛选列：完全透明无外层底板，自下而上倒序排布（最底行通栏以图搜图按钮 + 11 分类胶囊 + 顶部开关行），
 *      点击「以图搜图」原地向上拉伸变形为与筛选区等宽等高的磨砂玻璃卡片；
 *   2) 搜索历史列：无胶囊无底板纯文字，自下而上排列，通过 onSizeChanged 测量高度严格封顶（严禁 IntrinsicSize.Max）。
 */
@Composable
fun TabletSearchOverlay(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onApplySearch: () -> Unit,
    searchFieldState: TextFieldState,
    placeholder: String,
    suggestions: List<Suggestion>,
    onDeleteSuggestion: (String) -> Unit,
    backdrop: Backdrop?,
    tabletFilter: (@Composable () -> Unit)?,
    imageSearchExpanded: Boolean,
    onImageSearchExpandedChange: (Boolean) -> Unit,
    selectedImageUri: Uri?,
    onPickImage: () -> Unit,
    onStartImageSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dockOnRight by Settings.tabletDockOnRight.collectAsState()
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val density = LocalDensity.current

    // 返回键：搜索分支（以图搜图优先于搜索态，收起搜索时自动回调 onDismiss -> SearchFilterStore.persist()）
    BackHandler(enabled = expanded && imageSearchExpanded) {
        onImageSearchExpandedChange(false)
    }
    BackHandler(enabled = expanded && !imageSearchExpanded) {
        onDismiss()
    }

    // 底层全屏淡模糊遮罩
    AnimatedVisibility(
        visible = expanded,
        enter = fadeIn(animationSpec = tween(TABLET_PANEL_OPEN_MS)),
        exit = fadeOut(animationSpec = tween(TABLET_PANEL_CLOSE_MS)),
        modifier = modifier.fillMaxSize(),
    ) {
        val scrimColor = if (isDark) Color.Black else Color.White
        val scrimAlpha = if (isDark) 0.34f else 0.28f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .backdropBlur(
                    backdrop = backdrop,
                    shape = RectangleShape,
                    blurRadius = 10.dp,
                    tintColor = scrimColor,
                    tintAlpha = scrimAlpha,
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    if (imageSearchExpanded) {
                        onImageSearchExpandedChange(false)
                    }
                    onDismiss()
                },
        )
    }

    // 底部角落生长主体：软键盘弹出时作为整体垂直上移至键盘正上方，绝不压缩左右宽度与排版比例
    val navBarBottomPadding = WindowInsets.navigationBars
        .only(WindowInsetsSides.Bottom)
        .asPaddingValues()
        .calculateBottomPadding()
    val dockBottomPadding = tabletDockBottomPadding(navBarBottomPadding)
    val dockOccupiedEdge = TabletDockHorizontalMargin + TabletDockWidth + TabletDockSearchGap

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(
                start = if (!dockOnRight) dockOccupiedEdge else TabletDockHorizontalMargin,
                end = if (dockOnRight) dockOccupiedEdge else TabletDockHorizontalMargin,
                bottom = dockBottomPadding,
            ),
    ) {
        val availableWidth = maxWidth
        val capsuleWidth = minOf(TabletSearchCapsuleWidth, availableWidth)
        val hasFilter = tabletFilter != null
        val filterColWidth = if (hasFilter) {
            minOf(TabletFilterColumnWidth, (capsuleWidth - TabletColumnGap - 160.dp).coerceAtLeast(240.dp))
        } else {
            0.dp
        }
        val historyColWidth = if (hasFilter) {
            (capsuleWidth - filterColWidth - TabletColumnGap).coerceAtLeast(160.dp)
        } else {
            minOf(TabletHistoryColumnWidth + 120.dp, capsuleWidth)
        }

        val containerAlignment = if (dockOnRight) Alignment.BottomEnd else Alignment.BottomStart
        val columnAlignment = if (dockOnRight) Alignment.End else Alignment.Start

        var filterAreaHeightPx by remember { mutableIntStateOf(0) }
        val filterAreaHeightDp = with(density) { filterAreaHeightPx.toDp() }
        val historyMaxHeightDp = when {
            hasFilter && filterAreaHeightDp > 0.dp -> filterAreaHeightDp
            hasFilter -> 260.dp
            else -> 280.dp
        }

        Column(
            modifier = Modifier
                .align(containerAlignment)
                .width(capsuleWidth),
            horizontalAlignment = columnAlignment,
            verticalArrangement = Arrangement.spacedBy(TabletSearchPanelsGap),
        ) {
            // ── 上方双栏「角落生长」悬浮区（严禁对父 Row 使用 IntrinsicSize.Max） ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(
                    TabletColumnGap,
                    if (dockOnRight) Alignment.End else Alignment.Start,
                ),
                verticalAlignment = Alignment.Bottom,
            ) {
                @Composable
                fun FilterColumnSlot() {
                    if (!hasFilter) return
                    AnimatedVisibility(
                        visible = expanded,
                        enter = fadeIn(
                            animationSpec = tween(
                                durationMillis = TABLET_PANEL_OPEN_MS,
                                delayMillis = 100,
                                easing = FastOutSlowInEasing,
                            ),
                        ) + slideInVertically(
                            animationSpec = tween(
                                durationMillis = TABLET_PANEL_OPEN_MS,
                                delayMillis = 100,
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
                    ) {
                        TabletFilterColumnWithMorphImageSearch(
                            width = filterColWidth,
                            backdrop = backdrop,
                            tabletFilter = tabletFilter,
                            imageSearchExpanded = imageSearchExpanded,
                            onImageSearchExpandedChange = onImageSearchExpandedChange,
                            selectedImageUri = selectedImageUri,
                            onPickImage = onPickImage,
                            onStartImageSearch = onStartImageSearch,
                            onMeasuredHeightPx = { filterAreaHeightPx = it },
                        )
                    }
                }

                @Composable
                fun HistoryColumnSlot() {
                    AnimatedVisibility(
                        visible = expanded,
                        enter = fadeIn(
                            animationSpec = tween(
                                durationMillis = TABLET_PANEL_OPEN_MS,
                                delayMillis = 190,
                                easing = FastOutSlowInEasing,
                            ),
                        ) + slideInVertically(
                            animationSpec = tween(
                                durationMillis = TABLET_PANEL_OPEN_MS,
                                delayMillis = 190,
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
                    ) {
                        TabletSearchHistoryColumn(
                            width = historyColWidth,
                            maxHeight = historyMaxHeightDp,
                            suggestions = suggestions,
                            onDeleteSuggestion = onDeleteSuggestion,
                        )
                    }
                }

                // 停靠左侧：筛选列居左（外侧）+ 历史列居右（内侧）；停靠右侧：完整水平镜像
                if (!dockOnRight) {
                    FilterColumnSlot()
                    HistoryColumnSlot()
                } else {
                    HistoryColumnSlot()
                    FilterColumnSlot()
                }
            }

            // ── 底部固定宽度通透液态玻璃搜索胶囊 ──
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(
                    animationSpec = tween(TABLET_PANEL_OPEN_MS, easing = FastOutSlowInEasing),
                ) + slideInHorizontally(
                    animationSpec = tween(TABLET_PANEL_OPEN_MS, easing = FastOutSlowInEasing),
                    initialOffsetX = { if (dockOnRight) it / 4 else -it / 4 },
                ),
                exit = fadeOut(
                    animationSpec = tween(TABLET_PANEL_CLOSE_MS),
                ) + slideOutHorizontally(
                    animationSpec = tween(TABLET_PANEL_CLOSE_MS),
                    targetOffsetX = { if (dockOnRight) it / 5 else -it / 5 },
                ),
            ) {
                TabletSearchInputCapsule(
                    width = capsuleWidth,
                    searchFieldState = searchFieldState,
                    placeholder = placeholder,
                    backdrop = backdrop,
                    onApplySearch = {
                        onImageSearchExpandedChange(false)
                        onDismiss()
                        onApplySearch()
                    },
                )
            }
        }
    }
}

@Composable
private fun TabletSearchInputCapsule(
    width: Dp,
    searchFieldState: TextFieldState,
    placeholder: String,
    backdrop: Backdrop?,
    onApplySearch: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val query = searchFieldState.text.toString()

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    LiquidGlassSurface(
        shape = CircleShape,
        elevation = 6.dp,
        refractionHeight = 16.dp,
        refractionAmount = 16.dp,
        highlight = LiquidGlassNavHighlight,
        containerColor = MiuixTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .width(width)
            .height(TabletSearchCapsuleHeight),
        backdrop = backdrop,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = MiuixIcons.Search,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MiuixTheme.textStyles.body2.copy(fontSize = 14.sp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { searchFieldState.setTextAndPlaceCursorAtEnd(it) },
                    singleLine = true,
                    textStyle = MiuixTheme.textStyles.body2.copy(
                        fontSize = 14.sp,
                        color = MiuixTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MiuixTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onApplySearch() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
            }
            if (query.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = MiuixIcons.Close,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(role = Role.Button) { searchFieldState.clearText() },
                )
            }
        }
    }
}

/**
 * 筛选列（无底板独立胶囊阵）+ 最底行「以图搜图」原地向上生长变形卡片：
 * - progress: 0f -> 1f 驱动高度、圆角与背景材质（通透玻璃 -> 磨砂玻璃）连续插值；
 * - 展开到位后严丝合缝覆盖整片筛选按钮区，并淡出底层筛选按钮彻底隔绝视觉打架。
 */
@Composable
private fun TabletFilterColumnWithMorphImageSearch(
    width: Dp,
    backdrop: Backdrop?,
    tabletFilter: @Composable () -> Unit,
    imageSearchExpanded: Boolean,
    onImageSearchExpandedChange: (Boolean) -> Unit,
    selectedImageUri: Uri?,
    onPickImage: () -> Unit,
    onStartImageSearch: () -> Unit,
    onMeasuredHeightPx: (Int) -> Unit,
) {
    val density = LocalDensity.current
    var totalHeightPx by remember { mutableIntStateOf(0) }
    val totalHeightDp = with(density) { totalHeightPx.toDp() }
    val targetCardHeight = totalHeightDp.coerceAtLeast(240.dp)

    val morphProgress by animateFloatAsState(
        targetValue = if (imageSearchExpanded) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (imageSearchExpanded) TABLET_PANEL_OPEN_MS else TABLET_PANEL_CLOSE_MS,
            easing = FastOutSlowInEasing,
        ),
        label = "ImageSearchMorphProgress",
    )

    Box(
        modifier = Modifier
            .width(width)
            .onSizeChanged {
                totalHeightPx = it.height
                onMeasuredHeightPx(it.height)
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        // 底层：完全透明无底板的独立筛选胶囊阵 + 底部给以图搜图按钮预留的等高空间
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = (1f - morphProgress * 1.45f).coerceIn(0f, 1f)
                },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tabletFilter()
            Spacer(modifier = Modifier.height(TabletImageSearchPillHeight))
        }

        // 顶层：以底边为锚点原地向上拉伸变形的「以图搜图」容器（通透玻璃 -> 磨砂玻璃）
        MorphingImageSearchContainer(
            progress = morphProgress,
            collapsedHeight = TabletImageSearchPillHeight,
            expandedHeight = targetCardHeight,
            backdrop = backdrop,
            selectedImageUri = selectedImageUri,
            onExpand = { onImageSearchExpandedChange(true) },
            onCollapse = { onImageSearchExpandedChange(false) },
            onPickImage = onPickImage,
            onStartImageSearch = onStartImageSearch,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        )
    }
}

@Composable
private fun MorphingImageSearchContainer(
    progress: Float,
    collapsedHeight: Dp,
    expandedHeight: Dp,
    backdrop: Backdrop?,
    selectedImageUri: Uri?,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onPickImage: () -> Unit,
    onStartImageSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val shaderSupported = isRuntimeShaderSupported() && backdrop != null

    val currentHeight = lerp(collapsedHeight, expandedHeight, progress)
    val currentCornerRadius = lerp(collapsedHeight * 0.5f, 20.dp, progress)
    val shape = RoundedCornerShape(currentCornerRadius)

    // 连续材质插值：模糊半径 3.dp -> 18.dp，底色遮罩从清透底纱连续过渡至全局同款磨砂玻璃遮蔽层
    val currentBlurRadius = lerp(3.dp, 18.dp, progress)
    val baseGlassColor = if (isDark) DreamyPurplePalette.DarkGlassBase else Color.White
    val baseGlassAlpha = if (isDark) lerp(0.07f, 0.26f, progress) else lerp(0.06f, 0.24f, progress)
    val opaqueVeilAlpha = if (isDark) lerp(0f, 0.56f, progress) else lerp(0f, 0.62f, progress)
    val veilColor = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = opaqueVeilAlpha)
    val stroke = if (progress > 0.5f) {
        if (isDark) LiquidGlassOverlayHighlightDark else LiquidGlassOverlayHighlight
    } else {
        LiquidGlassNavHighlight
    }

    val pillContentAlpha = (1f - progress * 3.2f).coerceIn(0f, 1f)
    val cardContentAlpha = ((progress - 0.45f) / 0.55f).coerceIn(0f, 1f)

    val surfaceModifier = if (backdrop != null && shaderSupported) {
        Modifier
            .clip(shape)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    padding = maxOf(padding, 40.dp.toPx())
                    vibrancy()
                    val r = currentBlurRadius.toPx()
                    blur(r, r)
                    if (progress < 0.9f) {
                        val lensScale = (1f - progress).coerceIn(0f, 1f)
                        lens(
                            refractionHeight = (14.dp * lensScale).toPx(),
                            refractionAmount = (14.dp * lensScale).toPx(),
                            depthEffect = true,
                            chromaticAberration = 0.12f * lensScale,
                        )
                    }
                },
                onDrawSurface = {
                    drawRect(baseGlassColor.copy(alpha = baseGlassAlpha))
                    if (opaqueVeilAlpha > 0.001f) {
                        drawRect(veilColor)
                    }
                },
            )
            .edgeStroke(shape = shape, stroke = stroke)
    } else if (backdrop != null) {
        Modifier
            .clip(shape)
            .backdropBlur(
                backdrop = backdrop,
                shape = shape,
                blurRadius = currentBlurRadius,
                tintColor = MiuixTheme.colorScheme.surfaceContainer,
                tintAlpha = lerp(0.65f, 0.92f, progress),
            )
    } else {
        Modifier
            .clip(shape)
            .background(
                MiuixTheme.colorScheme.surfaceContainer.copy(alpha = lerp(0.86f, 0.96f, progress)),
                shape,
            )
            .border(
                width = 1.dp,
                color = MiuixTheme.colorScheme.outline.copy(alpha = 0.35f),
                shape = shape,
            )
    }

    Box(
        modifier = modifier
            .height(currentHeight)
            .then(surfaceModifier)
            .then(
                if (progress < 0.1f) {
                    Modifier.clickable(role = Role.Button, onClick = onExpand)
                } else {
                    // 展开态拦截点击穿透到全屏背景
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                },
            ),
    ) {
        // 1) 折叠态：通透玻璃「以图搜图」长胶囊按钮内容
        if (pillContentAlpha > 0.01f) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = pillContentAlpha },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = MiuixIcons.Image,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "以图搜图",
                    color = MiuixTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }

        // 2) 展开态：磨砂玻璃以图搜图卡片内容（上半区预览框 + 下半区双操作按钮）
        if (cardContentAlpha > 0.01f) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = cardContentAlpha }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(SquircleShape(14.dp))
                        .background(MiuixTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f))
                        .clickable(role = Role.Button, onClick = onPickImage),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selectedImageUri != null) {
                        AsyncImage(
                            model = selectedImageUri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Image,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = "点击选择图片",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                    // 右上角柔和收起按钮，方便快速退回筛选阵
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MiuixTheme.colorScheme.surface.copy(alpha = 0.6f))
                            .clickable(role = Role.Button, onClick = onCollapse),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Close,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onPickImage,
                        colors = ButtonDefaults.buttonColors(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = if (selectedImageUri != null) "重新选图" else stringResource(id = R.string.select_image),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Button(
                        onClick = onStartImageSearch,
                        enabled = selectedImageUri != null,
                        colors = ButtonDefaults.buttonColorsPrimary(
                            disabledColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.35f),
                            disabledContentColor = Color.White.copy(alpha = 0.78f),
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "开始搜索",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 无底板纯文字搜索历史列：
 * - 自下而上排列（reverseLayout = true，最新一条显示在最下方与筛选区底边齐平）；
 * - 高度通过 [maxHeight] 严格封顶（来自筛选列 onSizeChanged 测量值），绝不触发无限约束崩溃；
 * - 纯文字左对齐 + 安全留白 + 右侧 × 删除按钮，超长单行自动省略号。
 */
@Composable
private fun TabletSearchHistoryColumn(
    width: Dp,
    maxHeight: Dp,
    suggestions: List<Suggestion>,
    onDeleteSuggestion: (String) -> Unit,
) {
    if (suggestions.isEmpty()) {
        Spacer(modifier = Modifier.width(width))
        return
    }
    LazyColumn(
        modifier = Modifier
            .width(width)
            .heightIn(max = maxHeight),
        reverseLayout = true,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        itemsIndexed(
            items = suggestions,
            key = { index, it -> "${index}_${it.keyword}_${it.canDelete}" },
        ) { _, suggestion ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SquircleShape(10.dp))
                    .clickable(role = Role.Button) { suggestion.onClick() }
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (suggestion.canOpenDirectly) {
                    Icon(
                        imageVector = EhIcons.Default.MenuBook,
                        contentDescription = null,
                        tint = activeAccentColor(),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(16.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = suggestion.keyword,
                        color = MiuixTheme.colorScheme.onSurface,
                        style = MiuixTheme.textStyles.body2.copy(fontSize = 14.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    suggestion.hint?.let { hint ->
                        Text(
                            text = hint,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.footnote1,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (suggestion.canDelete) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { onDeleteSuggestion(suggestion.keyword) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Close,
                            contentDescription = stringResource(id = R.string.delete),
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }
}

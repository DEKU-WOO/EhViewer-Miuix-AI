package com.hippo.ehviewer.ui.tablet

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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

internal val TabletColumnGap = 14.dp
internal val TabletFilterColumnWidth = 314.dp
internal val TabletHistoryColumnWidth = 212.dp
internal val TabletImageSearchPillHeight = 36.dp
internal val TabletSearchPanelsGap = 12.dp
internal val TabletHistoryRowMinHeight = 38.dp
internal const val TABLET_SEARCH_PLACEHOLDER = "EhViewer AI"

/**
 * 平板搜索展开态全屏淡模糊遮罩：点击任意空白区域走统一收口关闭搜索。
 */
@Composable
internal fun TabletSearchScrim(
    expanded: Boolean,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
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
                    onClick = onDismiss,
                ),
        )
    }
}

/**
 * 平板端「原地一体化拉长变形」搜索按钮 / 输入框胶囊：
 * - 折叠态为 54.dp × 54.dp 正圆形清透玻璃搜索按钮；
 * - 点击后以原有外侧边缘为锚点直接向内侧平滑拉长为 [expandedWidth] × 54.dp 搜索胶囊
 *   （停靠左下角向右拉长，停靠右下角向左拉长）；
 * - 唯一一颗放大镜图标始终固定在原圆形按钮中心位置纹丝不动，拉长后平滑浮现 `EhViewer AI` 提示字样并唤起输入法；
 * - 展开态再次点击放大镜区域走统一关闭收口，收起搜索并清除焦点与软键盘。
 */
@Composable
internal fun TabletMorphingSearchPill(
    expanded: Boolean,
    hasSearch: Boolean,
    dockOnRight: Boolean,
    expandedWidth: Dp,
    searchSpec: TabletSearchOverlaySpec?,
    backdrop: Backdrop?,
    onToggleSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = activeAccentColor()
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val morphProgress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (expanded) TABLET_PANEL_OPEN_MS else TABLET_PANEL_CLOSE_MS,
            easing = FastOutSlowInEasing,
        ),
        label = "TabletSearchPillMorph",
    )

    val currentWidth = lerp(TabletDockWidth, expandedWidth.coerceAtLeast(TabletDockWidth), morphProgress)
    val inputAlpha = ((morphProgress - 0.18f) / 0.82f).coerceIn(0f, 1f)

    LaunchedEffect(expanded) {
        if (expanded) {
            focusRequester.requestFocus()
            keyboardController?.show()
        } else {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    val searchTint = when {
        !hasSearch -> MiuixTheme.colorScheme.onSurface.copy(alpha = 0.32f)
        expanded -> accent
        else -> MiuixTheme.colorScheme.onSurface
    }

    LiquidGlassSurface(
        shape = CircleShape,
        elevation = 6.dp,
        refractionHeight = 16.dp,
        refractionAmount = 16.dp,
        highlight = LiquidGlassNavHighlight,
        containerColor = MiuixTheme.colorScheme.surfaceContainer,
        enabled = hasSearch,
        modifier = modifier
            .width(currentWidth)
            .height(TabletDockWidth),
        backdrop = backdrop,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            @Composable
            fun FixedSearchIconButton() {
                Box(
                    modifier = Modifier
                        .size(TabletDockWidth)
                        .clip(CircleShape)
                        .clickable(
                            enabled = hasSearch,
                            role = Role.Button,
                            onClick = onToggleSearch,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Search,
                        contentDescription = null,
                        tint = searchTint,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            @Composable
            fun MorphInputSlot(spec: TabletSearchOverlaySpec) {
                val query = spec.searchFieldState.text.toString()
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(
                            start = if (dockOnRight) 16.dp else 0.dp,
                            end = if (dockOnRight) 0.dp else 16.dp,
                        )
                        .graphicsLayer { alpha = inputAlpha },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (dockOnRight && query.isNotEmpty()) {
                        Icon(
                            imageVector = MiuixIcons.Close,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable(role = Role.Button) { spec.searchFieldState.clearText() },
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (query.isEmpty()) {
                            Text(
                                text = TABLET_SEARCH_PLACEHOLDER,
                                style = MiuixTheme.textStyles.body2.copy(fontSize = 14.sp),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { spec.searchFieldState.setTextAndPlaceCursorAtEnd(it) },
                            singleLine = true,
                            textStyle = MiuixTheme.textStyles.body2.copy(
                                fontSize = 14.sp,
                                color = MiuixTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MiuixTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    spec.onDismiss()
                                    spec.onApplySearch()
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                        )
                    }
                    if (!dockOnRight && query.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = MiuixIcons.Close,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable(role = Role.Button) { spec.searchFieldState.clearText() },
                        )
                    }
                }
            }

            if (!dockOnRight) {
                FixedSearchIconButton()
                if ((expanded || morphProgress > 0.12f) && searchSpec != null) {
                    MorphInputSlot(searchSpec)
                }
            } else {
                if ((expanded || morphProgress > 0.12f) && searchSpec != null) {
                    MorphInputSlot(searchSpec)
                }
                FixedSearchIconButton()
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
internal fun TabletFilterColumnWithMorphImageSearch(
    width: Dp,
    backdrop: Backdrop?,
    tabletFilter: @Composable () -> Unit,
    imageSearchExpanded: Boolean,
    onImageSearchExpandedChange: (Boolean) -> Unit,
    selectedImageUri: Uri?,
    onPickImage: () -> Unit,
    onStartImageSearch: () -> Unit,
    onMeasuredHeightPx: (Int) -> Unit,
    modifier: Modifier = Modifier,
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
        modifier = modifier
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
 * - 自下而上排列（reverseLayout = true，最新一条显示在最下方）；
 * - 通过回调 [onLatestItemHeightPx] 上报最下方最新一条历史记录的真实高度，
 *   由父容器精确计算底部对齐偏移，使最新一条历史文字的垂直中心与左侧搜索胶囊垂直中心严格水平齐平；
 * - 高度通过 [maxHeight] 严格封顶（来自筛选列 onSizeChanged 测量值），绝不触发 IntrinsicSize 崩溃；
 * - 纯文字左对齐 + 安全留白 + 右侧 × 删除按钮，超长单行自动省略号。
 */
@Composable
internal fun TabletSearchHistoryColumn(
    width: Dp,
    maxHeight: Dp,
    suggestions: List<Suggestion>,
    onDeleteSuggestion: (String) -> Unit,
    onLatestItemHeightPx: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (suggestions.isEmpty()) {
        Spacer(modifier = modifier.width(width))
        return
    }
    LazyColumn(
        modifier = modifier
            .width(width)
            .heightIn(max = maxHeight),
        reverseLayout = true,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        itemsIndexed(
            items = suggestions,
            key = { index, it -> "${index}_${it.keyword}_${it.canDelete}" },
        ) { index, suggestion ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = TabletHistoryRowMinHeight)
                    .then(
                        if (index == 0) {
                            Modifier.onSizeChanged { onLatestItemHeightPx(it.height) }
                        } else {
                            Modifier
                        },
                    )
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

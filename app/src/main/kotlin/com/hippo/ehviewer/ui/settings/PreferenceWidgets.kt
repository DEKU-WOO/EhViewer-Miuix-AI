package com.hippo.ehviewer.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.integerArrayResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ehviewer.core.ui.component.LocalBackdrop
import com.ehviewer.core.ui.component.LocalPopupBackdrop
import com.ehviewer.core.ui.liquid.guarded
import com.ehviewer.core.ui.component.Slider
import com.ehviewer.core.ui.component.liquidGlassPopupVisuals
import com.ehviewer.core.ui.theme.activeAccentColor
import com.ehviewer.core.ui.util.LocalBottomBarContentPadding
import com.ehviewer.core.ui.util.LocalWindowLayout
import com.ehviewer.core.ui.util.readableWidth
import com.hippo.ehviewer.ui.openBrowser
import com.hippo.ehviewer.ui.tablet.isTabletLayout
import com.hippo.ehviewer.util.ProgressDialog
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import com.ramcosta.composedestinations.spec.DirectionDestinationSpec
import kotlin.concurrent.atomics.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.ArrowRight
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

/** 卡片自身的外边距（与各页 Card 的 padding(horizontal = 12.dp, vertical = 4.dp) 保持一致）。 */
private val CardVerticalPadding = 4.dp

/** Miuix SmallTitle 默认的纵向内边距（SmallTitleDefaults.InsideMargin 的 vertical 值）。 */
private val SmallTitleDefaultVerticalPadding = 8.dp

/** 非首个分组标题距上一张白底卡片的目标间距。 */
internal val SmallTitleTopGap = 20.dp

/** 分组标题距其所属白底卡片上边缘的目标间距。 */
internal val SmallTitleBottomGap = 8.dp

/** 大标题（顶栏）与下方第一个白底卡片之间的目标间距。 */
internal val SettingsContentTopGap = 8.dp

/**
 * 设置页统一的分组小标题。
 *
 * 通过调整 Miuix SmallTitle 的 insideMargin 与外部 padding，统一「上一卡片 → 小标题 → 所属卡片」的
 * 视觉间距，避免各页使用不一致的魔数：
 * - 非首个分组：距上一张卡片 [SmallTitleTopGap]（20.dp）；
 * - 首个分组：紧接大标题下方 [SmallTitleDefaultVerticalPadding]（8.dp）；
 * - 距所属卡片上边缘统一为 [SmallTitleBottomGap]（8.dp，已抵扣卡片自身 4.dp 外边距）。
 *
 * @param first 是否为页面第一个分组（直接位于大标题下方）
 */
@Composable
internal fun SettingsSmallTitle(text: String, first: Boolean = false, modifier: Modifier = Modifier) {
    // 非首个分组额外上移量：目标间距 - 默认上内边距 - 上一卡片的外边距
    // 下间距沿用 MIUIX 默认 8.dp（已在 6~8.dp 规范内），因此无需覆盖 insideMargin
    val extraTopPadding = if (first) 0.dp else SmallTitleTopGap - SmallTitleDefaultVerticalPadding - CardVerticalPadding
    SmallTitle(
        text = text,
        modifier = modifier.padding(top = extraTopPadding),
    )
}

/**
 * 偏好项标题区：左侧图标严格对齐标题第一行的垂直中心。
 *
 * 图标槽高度由标题第一行的真实排版高度回填（onTextLayout），因此 1~6 行的标题/说明
 * 条目都无需字符数估算或硬编码偏移，多行说明时图标始终与第一行文字居中对齐。
 */
@Composable
internal fun PreferenceTitleBlock(
    icon: ImageVector?,
    title: String,
    summary: String?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    var firstLineHeight by remember { mutableStateOf(22.dp) }
    val density = LocalDensity.current
    val titleColor = if (enabled) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.disabledOnSurface
    val summaryColor = if (enabled) MiuixTheme.colorScheme.onSurfaceVariantSummary else MiuixTheme.colorScheme.disabledOnSurface
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(firstLineHeight),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = if (enabled) activeAccentColor() else MiuixTheme.colorScheme.disabledOnSurface,
                )
            }
            // 与 MIUIX GlassDropdownPreference 对 startAction 的默认间距保持一致（12.dp），
            // 确保普通项与下拉项的标题左缘在全页严格对齐。
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title,
                style = MiuixTheme.textStyles.headline1.copy(color = titleColor),
                onTextLayout = { layoutResult ->
                    if (layoutResult.lineCount > 0) {
                        val h = with(density) {
                            (layoutResult.getLineBottom(0) - layoutResult.getLineTop(0)).toDp()
                        }
                        if (h > 0.dp) firstLineHeight = h
                    }
                },
            )
            if (!summary.isNullOrEmpty()) {
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.body2,
                    color = summaryColor,
                )
            }
        }
    }
}

/**
 * 供 MIUIX GlassDropdownPreference（无自定义图标列表时）使用的起始图标槽。
 *
 * 该组件的 startAction 位于标题行内，固定 24.dp 居中即可精准对齐。
 */
@Composable
private fun PreferenceStartIconSlot(
    icon: ImageVector,
    iconSize: Dp,
    enabled: Boolean = true,
) {
    Box(
        modifier = Modifier.size(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            tint = if (enabled) activeAccentColor() else MiuixTheme.colorScheme.disabledOnSurface,
        )
    }
}

@Composable
fun PreferenceHeader(
    icon: ImageVector,
    @StringRes title: Int,
    childRoute: DirectionDestinationSpec,
    navigator: DestinationsNavigator,
) {
    ArrowPreference(
        title = stringResource(title),
        icon = icon,
        onClick = { navigator.navigate(childRoute) },
    )
}

/**
 * 供 MIUIX GlassDropdownPreference 使用的起始图标槽：图标严格对齐标题第一行的垂直中心。
 *
 * 原生 GlassDropdownPreference 会把 startAction 与「标题 + 副标题」整列垂直居中，导致带副标题的下拉项
 * 图标落在两行之间。这里复用 PreferenceTitleBlock 的测量思路：用 textMeasurer 测出标题首行真实高度
 * 与整列（标题 + 副标题）总高度，让图标槽填满整列高度（顶部与标题顶部对齐），再把图标锁定在首行高度
 * 的中心；无副标题时总高 == 首行高，等价于默认的垂直居中。
 *
 * 末尾追加 4.dp 水平补偿：原生 startAction→标题的默认间距小于普通项的 12.dp，补齐后下拉项的标题/
 * 副标题左缘与同卡片 Switch / Arrow / Slider 项严丝合缝对齐。
 */
@Composable
private fun PreferenceDropdownStartIcon(
    icon: ImageVector,
    title: String,
    summary: String?,
    enabled: Boolean,
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val titleStyle = MiuixTheme.textStyles.headline1
    val summaryStyle = MiuixTheme.textStyles.body2
    val metrics = remember(title, summary, titleStyle, summaryStyle, textMeasurer, density) {
        val titleLayout = textMeasurer.measure(AnnotatedString(title), style = titleStyle)
        val firstLineHeight = if (titleLayout.lineCount > 0) {
            with(density) { (titleLayout.getLineBottom(0) - titleLayout.getLineTop(0)).toDp() }
        } else {
            22.dp
        }
        val titleHeight = with(density) { titleLayout.size.height.toDp() }
        val summaryHeight = if (!summary.isNullOrEmpty()) {
            with(density) {
                textMeasurer.measure(AnnotatedString(summary), style = summaryStyle).size.height.toDp()
            }
        } else {
            0.dp
        }
        firstLineHeight to titleHeight + summaryHeight
    }
    val firstLineHeight = metrics.first.coerceAtLeast(1.dp)
    val totalHeight = metrics.second.coerceAtLeast(firstLineHeight)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(width = 24.dp, height = totalHeight),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(firstLineHeight),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = if (enabled) activeAccentColor() else MiuixTheme.colorScheme.disabledOnSurface,
                )
            }
        }
        // 水平补偿：使 startAction 总占用宽度 + 原生间距 == 普通项图标槽(24.dp) + 12.dp
        Spacer(modifier = Modifier.width(4.dp))
    }
}

internal fun preferenceStartAction(
    icon: ImageVector?,
    enabled: Boolean = true,
    title: String? = null,
    summary: String? = null,
): (@Composable () -> Unit)? = icon?.let { vector ->
    {
        if (title != null) {
            PreferenceDropdownStartIcon(icon = vector, title = title, summary = summary, enabled = enabled)
        } else {
            PreferenceStartIconSlot(icon = vector, iconSize = 22.dp, enabled = enabled)
        }
    }
}

@Composable
fun Preference(
    title: String,
    summary: String? = null,
    icon: ImageVector? = null,
    onClick: () -> Unit = {},
) {
    BasicComponent(onClick = onClick) {
        PreferenceTitleBlock(icon = icon, title = title, summary = summary, enabled = true)
    }
}

@Composable
fun ArrowPreference(
    title: String,
    summary: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit = {},
) {
    BasicComponent(
        enabled = enabled,
        endActions = {
            Icon(
                imageVector = MiuixIcons.Basic.ArrowRight,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(16.dp),
            )
        },
        onClick = onClick,
    ) {
        PreferenceTitleBlock(icon = icon, title = title, summary = summary, enabled = enabled)
    }
}

@Composable
fun SwitchPreference(
    title: String,
    summary: String? = null,
    state: MutableState<Boolean>,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    BasicComponent(
        enabled = enabled,
        endActions = {
            Switch(
                checked = state.value,
                onCheckedChange = { state.value = it },
            )
        },
        onClick = { state.value = !state.value },
    ) {
        PreferenceTitleBlock(icon = icon, title = title, summary = summary, enabled = enabled)
    }
}

@Composable
fun IntSliderPreference(
    maxValue: Int,
    minValue: Int = 0,
    step: Int = maxValue - minValue - 1,
    title: String,
    summary: String? = null,
    state: MutableState<Int>,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    display: (Int) -> Int = { it },
) {
    // 拖动过程中只更新本地状态，松手时才写回偏好设置，避免每帧写一次 DataStore
    var sliderValue by remember { mutableFloatStateOf(state.value.toFloat()) }
    LaunchedEffect(state.value) { sliderValue = state.value.toFloat() }
    // 滑块标题区同样使用真实首行高度排版，确保图标锁定在第一行标题中心
    BasicComponent(enabled = enabled) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PreferenceTitleBlock(
                    icon = icon,
                    title = title,
                    summary = summary,
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "${display(sliderValue.toInt())}",
                    style = MiuixTheme.textStyles.body2,
                    color = if (enabled) MiuixTheme.colorScheme.onSurfaceVariantSummary else MiuixTheme.colorScheme.disabledOnSurface,
                )
            }
            Slider(
                value = sliderValue.toInt(),
                onValueChange = { sliderValue = it.toFloat() },
                onValueChangeFinished = { state.value = sliderValue.toInt() },
                valueRange = minValue..maxValue,
                steps = step,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            )
        }
    }
}

@Composable
fun UrlPreference(
    title: String,
    url: String,
    icon: ImageVector? = null,
) = with(LocalContext.current) {
    ArrowPreference(
        title = title,
        summary = url,
        icon = icon,
        onClick = { openBrowser(url) },
    )
}

@Composable
fun HtmlPreference(
    title: String,
    summary: AnnotatedString? = null,
    icon: ImageVector? = null,
    onClick: () -> Unit = {},
) {
    BasicComponent(onClick = onClick) {
        PreferenceTitleBlock(icon = icon, title = title, summary = summary?.text, enabled = true)
    }
}

/**
 * 设置页统一下拉项。
 *
 * [itemIcons] 仅为兼容既有调用保留；菜单统一由原生 GlassDropdownPreference 渲染，
 * 避免在滚动条目内部挂载自定义 GlassTransformPopup 产生无限高度测量。
 */
@Composable
@Suppress("UNUSED_PARAMETER")
fun SimpleMenuPreference(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    summary: String? = null,
    icon: ImageVector? = null,
    itemIcons: List<ImageVector>? = null,
    backdrop: Backdrop? = LocalPopupBackdrop.current ?: LocalSettingsDropdownBackdrop.current ?: LocalBackdrop.current,
    enabled: Boolean = true,
) {
    GlassDropdownPreference(
        title = title,
        summary = summary,
        items = items,
        selectedIndex = selectedIndex,
        backdrop = backdrop?.guarded(),
        visuals = liquidGlassPopupVisuals(),
        showValue = true,
        enabled = enabled,
        startAction = preferenceStartAction(icon = icon, enabled = enabled, title = title, summary = summary),
        onSelectedIndexChange = onSelectedIndexChange,
    )
}

@Composable
fun SimpleMenuPreferenceInt(
    title: String,
    summary: String? = null,
    @ArrayRes entry: Int,
    @ArrayRes entryValueRes: Int,
    state: MutableState<Int>,
    icon: ImageVector? = null,
    itemIcons: List<ImageVector>? = null,
    enabled: Boolean = true,
) {
    val entryArray = stringArrayResource(id = entry)
    val valuesArray = integerArrayResource(id = entryValueRes)
    check(entryArray.size == valuesArray.size)
    val selectedIndex = valuesArray.indexOf(state.value).coerceAtLeast(0)
    SimpleMenuPreference(
        title = title,
        summary = summary,
        items = entryArray.toList(),
        selectedIndex = selectedIndex,
        icon = icon,
        itemIcons = itemIcons,
        enabled = enabled,
        onSelectedIndexChange = { index ->
            if (index in valuesArray.indices) {
                state.value = valuesArray[index]
            }
        },
    )
}

@Composable
fun WorkPreference(
    title: String,
    summary: String? = null,
    icon: ImageVector? = null,
    work: suspend CoroutineScope.() -> Unit,
) {
    val coroutineScope = rememberCoroutineScope { Dispatchers.IO }
    var completed by remember { mutableStateOf(true) }
    if (!completed) {
        ProgressDialog()
    }
    BasicComponent(
        onClick = {
            completed = false
            coroutineScope.launch(block = work).invokeOnCompletion { completed = true }
        },
    ) {
        PreferenceTitleBlock(icon = icon, title = title, summary = summary, enabled = true)
    }
}

@Composable
fun <I, O> LauncherPreference(
    title: String,
    summary: String? = null,
    contract: ActivityResultContract<I, O>,
    key: I,
    icon: ImageVector? = null,
    work: suspend CoroutineScope.(O) -> Unit,
) {
    val coroutineScope = rememberCoroutineScope { Dispatchers.IO }
    val callback = remember { AtomicReference<(O) -> Unit> {} }
    val launcher = rememberLauncherForActivityResult(contract = contract) { callback.exchange { }.invoke(it) }
    var completed by remember { mutableStateOf(true) }
    if (!completed) {
        ProgressDialog()
    }
    BasicComponent(
        onClick = {
            coroutineScope.launch {
                val o = suspendCoroutine { cont ->
                    callback.store { cont.resume(it) }
                    launcher.launch(key)
                }
                completed = false
                work(o)
            }.invokeOnCompletion { completed = true }
        },
    ) {
        PreferenceTitleBlock(icon = icon, title = title, summary = summary, enabled = true)
    }
}

/**
 * 设置页统一的纵向滚动容器。
 *
 * 滚动节点铺满整屏，因此大屏留白区域也可以上下滑动；内部内容再按可读宽度居中限宽，
 * 避免列表项/卡片被拉伸到接近整屏宽。
 */
@Composable
internal fun SettingsScrollColumn(
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    scrollState: androidx.compose.foundation.ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val isTablet = LocalWindowLayout.current.isTabletLayout
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val tabletSidePadding = if (isTablet) computeTabletSettingsSidePadding(maxWidth) else 0.dp
        Column(
            modifier = modifier
                .fillMaxSize()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(scrollState)
                .padding(contentPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isTablet) {
                Spacer(modifier = Modifier.height(TabletSettingsTopExtraGap))
            }
            Column(
                modifier = if (isTablet) {
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = tabletSidePadding)
                } else {
                    Modifier
                        .readableWidth()
                        .fillMaxWidth()
                },
                content = content,
            )
            // 设置页及其二级子页始终展示底部悬浮导航栏，预留内容避让高度
            Spacer(modifier = Modifier.height(LocalBottomBarContentPadding.current))
        }
    }
}

/**
 * 设置页统一的 LazyColumn 容器。
 *
 * LazyColumn 本身铺满整屏以接管两侧留白处的滑动手势，再通过对称的横向 contentPadding
 * 让列表项保持居中限宽。
 */
@Composable
internal fun SettingsLazyColumn(
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    val windowLayout = LocalWindowLayout.current
    val isTablet = windowLayout.isTabletLayout
    val maxContentWidth = windowLayout.contentMaxWidth
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val sidePadding = when {
            isTablet -> computeTabletSettingsSidePadding(maxWidth)
            maxContentWidth != null -> ((maxWidth - maxContentWidth) / 2f).coerceAtLeast(0.dp)
            else -> 0.dp
        }
        val extraTopPadding = if (isTablet) TabletSettingsTopExtraGap else 0.dp
        val layoutDirection = LocalLayoutDirection.current
        val bottomBarPadding = LocalBottomBarContentPadding.current
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = contentPadding.calculateStartPadding(layoutDirection) + sidePadding,
                top = contentPadding.calculateTopPadding() + extraTopPadding,
                end = contentPadding.calculateEndPadding(layoutDirection) + sidePadding,
                bottom = contentPadding.calculateBottomPadding() + bottomBarPadding,
            ),
            content = content,
        )
    }
}

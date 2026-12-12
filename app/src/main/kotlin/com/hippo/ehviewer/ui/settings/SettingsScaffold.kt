package com.hippo.ehviewer.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ehviewer.core.i18n.R
import com.ehviewer.core.ui.component.BlurredBar
import com.ehviewer.core.ui.component.LiquidGlassCircleButtonIconSize
import com.ehviewer.core.ui.component.LiquidGlassCircleButtonSize
import com.ehviewer.core.ui.component.LiquidGlassNavHighlight
import com.ehviewer.core.ui.component.LocalPopupBackdrop
import com.ehviewer.core.ui.component.liquidGlassClearMaterial
import com.ehviewer.core.ui.liquid.guarded
import com.ehviewer.core.ui.util.LocalWindowLayout
import com.hippo.ehviewer.ui.tablet.TabletDockHorizontalMargin
import com.hippo.ehviewer.ui.tablet.isTabletLayout
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 卡片相对内容容器的水平外边距（与各页 Card 的 padding(horizontal = 12.dp) 一致）。 */
private val CardHorizontalPadding: Dp = 12.dp

/** Miuix TopAppBar 默认大标题左侧内边距。 */
private val TopAppBarDefaultTitlePadding: Dp = 26.dp

/** 平板大屏下设置页选项卡片的居中最大宽度（收紧居中，远离侧边竖向导航坞）。 */
internal val TabletSettingsMaxWidth: Dp = 580.dp

/** 平板大屏下设置页左右最小安全外边距（保证远离 54dp + 16dp 的竖向悬浮坞）。 */
internal val TabletSettingsMinSideMargin: Dp = 92.dp

/** 平板大屏下设置一/二级页面大标题到下方首个选项/分组卡片顶端的额外留白（同步加大至原有约 2.5~3 倍）。 */
internal val TabletSettingsTopExtraGap: Dp = 20.dp

internal fun computeTabletSettingsSidePadding(availableWidth: Dp): Dp {
    val contentWidth = minOf(
        TabletSettingsMaxWidth,
        (availableWidth - TabletSettingsMinSideMargin * 2).coerceAtLeast(320.dp),
    )
    return ((availableWidth - contentWidth) / 2f).coerceAtLeast(0.dp)
}

/**
 * 仅向设置页独立 Popup 下拉菜单（`GlassDropdownPreference`）提供的受保护单向模糊源，
 * 严禁与 `LocalPopupBackdrop` 混用，避免 `SettingsPageScaffold` 将正在被自身子树录制的
 * `backdrop` 透传回录制源内部的 `LiquidGlassDialog` / `LiquidGlassBottomSheet` 弹窗消费。
 */
internal val LocalSettingsDropdownBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * 设置页（一级主页 + 所有二级子页面）统一的 Scaffold 封装：
 * - 手机端（!isTablet）：100% 沿用原生 BlurredBar + TopAppBar，不改变任何边距与返回按钮行为；
 * - 平板大屏（isTablet）：
 *   1) 大标题左边缘严格向内对齐下方选项卡片左边缘；
 *   2) 一级主页与二级子页面顶栏大标题处于完全相同的水平/垂直基准；
 *   3) 二级子页面的返回按钮独立为左上角清透圆形玻璃按钮，其左侧安全边距与水平中心轴严格与下方三段式竖向导航胶囊垂直居中对齐。
 */
@Composable
internal fun SettingsPageScaffold(
    title: String,
    scrollBehavior: ScrollBehavior,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = true,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val isTablet = LocalWindowLayout.current.isTabletLayout
    val topBarColor = if (backdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface
    val guardedBackdrop = backdrop?.guarded()

    if (!isTablet) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            topBar = {
                CompositionLocalProvider(LocalPopupBackdrop provides backdrop) {
                    BlurredBar(
                        backdrop = backdrop,
                        scrollBehavior = scrollBehavior,
                    ) {
                        TopAppBar(
                            title = title,
                            navigationIcon = {
                                if (showBackButton && onBack != null) {
                                    // 手机端二级设置页：与画廊详情页完全同款的独立正圆形液态玻璃返回钮
                                    GlassIconButton(
                                        onClick = onBack,
                                        modifier = Modifier.padding(start = 16.dp),
                                        inheritTopBarMaterial = false,
                                        backdrop = guardedBackdrop,
                                        material = liquidGlassClearMaterial(),
                                        size = LiquidGlassCircleButtonSize,
                                        stroke = LiquidGlassNavHighlight,
                                    ) {
                                        Icon(
                                            imageVector = MiuixIcons.Back,
                                            contentDescription = stringResource(id = R.string.desktop_a11y_back),
                                            modifier = Modifier.size(LiquidGlassCircleButtonIconSize),
                                        )
                                    }
                                }
                            },
                            actions = actions,
                            scrollBehavior = scrollBehavior,
                            color = topBarColor,
                        )
                    }
                }
            },
            floatingActionButton = {
                CompositionLocalProvider(LocalPopupBackdrop provides backdrop) {
                    floatingActionButton()
                }
            },
            content = { paddingValues ->
                CompositionLocalProvider(
                    LocalPopupBackdrop provides null,
                    LocalSettingsDropdownBackdrop provides guardedBackdrop,
                ) {
                    content(paddingValues)
                }
            },
        )
    } else {
        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val sidePadding = computeTabletSettingsSidePadding(maxWidth)
            val titleBarHorizontalInset = (sidePadding + CardHorizontalPadding - TopAppBarDefaultTitlePadding)
                .coerceAtLeast(0.dp)

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                topBar = {
                    CompositionLocalProvider(LocalPopupBackdrop provides backdrop) {
                        BlurredBar(
                            backdrop = backdrop,
                            scrollBehavior = scrollBehavior,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = titleBarHorizontalInset),
                            ) {
                                TopAppBar(
                                    title = title,
                                    actions = actions,
                                    scrollBehavior = scrollBehavior,
                                    color = topBarColor,
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    CompositionLocalProvider(LocalPopupBackdrop provides backdrop) {
                        floatingActionButton()
                    }
                },
                content = { paddingValues ->
                    CompositionLocalProvider(
                        LocalPopupBackdrop provides null,
                        LocalSettingsDropdownBackdrop provides guardedBackdrop,
                    ) {
                        content(paddingValues)
                    }
                },
            )

            // 平板设置二级页独立左上角清透圆形玻璃返回按钮：
            // 保持左边缘安全间距 TabletDockHorizontalMargin 不变（左对齐向内收缩），尺寸统一为画廊详情页同款标准小圆钮
            if (showBackButton && onBack != null) {
                GlassIconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(start = TabletDockHorizontalMargin, top = 6.dp),
                    inheritTopBarMaterial = false,
                    backdrop = guardedBackdrop,
                    material = liquidGlassClearMaterial(),
                    size = LiquidGlassCircleButtonSize,
                    stroke = LiquidGlassNavHighlight,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Back,
                        contentDescription = stringResource(id = R.string.desktop_a11y_back),
                        modifier = Modifier.size(LiquidGlassCircleButtonIconSize),
                    )
                }
            }
        }
    }
}

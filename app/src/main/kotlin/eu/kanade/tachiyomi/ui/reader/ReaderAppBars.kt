package eu.kanade.tachiyomi.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ehviewer.core.i18n.R
import com.ehviewer.core.ui.component.FadingMarqueeTitle
import com.ehviewer.core.ui.component.LiquidGlassCircleButton
import com.ehviewer.core.ui.component.LiquidGlassCircleButtonIconSize
import com.ehviewer.core.ui.component.LiquidGlassCircleButtonSize
import com.ehviewer.core.ui.component.LiquidGlassNavHighlight
import com.ehviewer.core.ui.component.LiquidGlassSurface
import com.ehviewer.core.ui.component.LocalBackdrop
import com.ehviewer.core.ui.component.liquidGlassPopupVisuals
import com.ehviewer.core.ui.util.AdaptiveBreakpoints
import com.ehviewer.core.ui.util.LocalWindowLayout
import com.hippo.ehviewer.Settings
import com.hippo.ehviewer.collectAsState
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import eu.kanade.tachiyomi.ui.reader.setting.OrientationType
import eu.kanade.tachiyomi.ui.reader.setting.ReadingModeType
import com.ehviewer.core.ui.component.DropdownEntry
import com.ehviewer.core.ui.component.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SearchBarDefaults
import com.ehviewer.core.ui.component.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val animationSpec = spring<IntOffset>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMediumLow,
    visibilityThreshold = IntOffset.VisibilityThreshold,
)
private val fadeAnimationSpec = tween<Float>(180)
private val ReaderTopBarTopBreathing = SearchBarDefaults.InputFieldMinHeight - LiquidGlassCircleButtonSize

@Composable
context(navigator: DestinationsNavigator)
fun BoxScope.ReaderAppBars(
    visible: Boolean,
    title: String,
    isRtl: Boolean,
    showSeekBar: Boolean,
    currentPage: Int,
    totalPages: Int,
    onSliderValueChange: (Int) -> Unit,
    onClickSettings: () -> Unit,
    bottomBarVisible: Boolean = visible,
) {
    val backdrop = LocalBackdrop.current
    val readingMode by Settings.readingMode.collectAsState { ReadingModeType.fromPreference(it) }
    val orientationMode by Settings.orientationMode.collectAsState { OrientationType.fromPreference(it) }
    val readingModeAnchor = rememberGlassPopupAnchor()
    var readingModeMenuShow by remember { mutableStateOf(false) }
    val orientationAnchor = rememberGlassPopupAnchor()
    var orientationMenuShow by remember { mutableStateOf(false) }

    LaunchedEffect(bottomBarVisible) {
        if (!bottomBarVisible) {
            readingModeMenuShow = false
            orientationMenuShow = false
        }
    }
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility.only(WindowInsetsSides.Horizontal))
            .align(Alignment.TopCenter),
        enter = slideInVertically(initialOffsetY = { -it }, animationSpec = animationSpec),
        exit = slideOutVertically(targetOffsetY = { -it }, animationSpec = animationSpec),
    ) {
        val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
        val topBarTintAlpha = if (isDark) 0.60f else 0.72f
        val windowLayout = LocalWindowLayout.current
        val horizontalPadding = if (windowLayout.isWide) 32.dp else 16.dp
        val topPadding = if (windowLayout.isShortLandscape) 6.dp else ReaderTopBarTopBreathing
        val bottomPadding = if (windowLayout.isShortLandscape) 6.dp else 8.dp
        Row(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .padding(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = topPadding,
                    bottom = bottomPadding,
                )
                .widthIn(max = AdaptiveBreakpoints.READER_BAR_MAX_WIDTH_DP.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 1) 左侧：与右侧标题胶囊同源的高可读正圆形液态玻璃返回钮
            LiquidGlassCircleButton(
                onClick = { navigator.popBackStack() },
                backdrop = backdrop,
                size = LiquidGlassCircleButtonSize,
                tintAlpha = topBarTintAlpha,
            ) {
                Icon(
                    imageVector = MiuixIcons.Back,
                    contentDescription = stringResource(id = R.string.desktop_a11y_back),
                    tint = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.size(LiquidGlassCircleButtonIconSize),
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            // 2) 右侧：高可读单层全圆角液态玻璃标题胶囊（移除顶部页码，接入带左右柔和渐隐的跑马灯标题）
            LiquidGlassSurface(
                modifier = Modifier
                    .weight(1f)
                    .height(LiquidGlassCircleButtonSize),
                shape = CircleShape,
                elevation = 4.dp,
                refractionHeight = 14.dp,
                refractionAmount = 14.dp,
                highlight = LiquidGlassNavHighlight,
                containerColor = MiuixTheme.colorScheme.surfaceContainer,
                tintAlpha = topBarTintAlpha,
                backdrop = backdrop,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    FadingMarqueeTitle(
                        text = title,
                        color = MiuixTheme.colorScheme.onSurface,
                        style = MiuixTheme.textStyles.body2.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
            }
        }
    }

    AnimatedVisibility(
        visible = bottomBarVisible,
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility.only(WindowInsetsSides.Horizontal))
            .align(Alignment.BottomCenter),
        enter = fadeIn(animationSpec = fadeAnimationSpec) + slideInVertically(initialOffsetY = { it }, animationSpec = animationSpec),
        exit = fadeOut(animationSpec = fadeAnimationSpec) + slideOutVertically(targetOffsetY = { it }, animationSpec = animationSpec),
    ) {
        val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
        val topBarTintAlpha = if (isDark) 0.60f else 0.72f
        val windowLayout = LocalWindowLayout.current
        // 横屏/宽屏用更宽松的左右内边距；矮视口收紧纵向间距，避免 chrome 吃掉近半屏高
        val horizontalPadding = if (windowLayout.isWide) 32.dp else 16.dp
        val verticalPadding = if (windowLayout.isShortLandscape) 6.dp else 12.dp
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = horizontalPadding, vertical = verticalPadding)
                .widthIn(max = AdaptiveBreakpoints.READER_BAR_MAX_WIDTH_DP.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (windowLayout.isShortLandscape) 4.dp else 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (showSeekBar && totalPages > 1) {
                ChapterNavigator(
                    isRtl = isRtl,
                    currentPage = currentPage,
                    totalPages = totalPages,
                    onSliderValueChange = onSliderValueChange,
                )
            }
            BottomReaderBar(
                onClickSettings = onClickSettings,
                readingModeAnchor = readingModeAnchor,
                orientationAnchor = orientationAnchor,
                onReadingModeClick = { readingModeMenuShow = true },
                onOrientationClick = { orientationMenuShow = true },
            )
        }
    }

    // 阅读器底部栏快速切换菜单：与设置页同源的液态毛玻璃锚点菜单
    GlassIconDropdownMenu(
        show = readingModeMenuShow,
        onDismissRequest = { readingModeMenuShow = false },
        anchor = readingModeAnchor,
        anchorContent = { Icon(imageVector = readingMode.icon, contentDescription = null) },
        entries = listOf(
            DropdownEntry(
                items = ReadingModeType.entries.map { item ->
                    DropdownItem(
                        text = stringResource(item.stringRes),
                        icon = item.icon,
                        selected = item == readingMode,
                        onClick = { Settings.readingMode.value = item.prefValue },
                    )
                },
            ),
        ),
        backdrop = backdrop,
        visuals = liquidGlassPopupVisuals(),
    )
    GlassIconDropdownMenu(
        show = orientationMenuShow,
        onDismissRequest = { orientationMenuShow = false },
        anchor = orientationAnchor,
        anchorContent = { Icon(imageVector = orientationMode.icon, contentDescription = null) },
        entries = listOf(
            DropdownEntry(
                items = OrientationType.entries.map { item ->
                    DropdownItem(
                        text = stringResource(item.stringRes),
                        icon = item.icon,
                        selected = item == orientationMode,
                        onClick = { Settings.orientationMode.value = item.prefValue },
                    )
                },
            ),
        ),
        backdrop = backdrop,
        visuals = liquidGlassPopupVisuals(),
    )
}

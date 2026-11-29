package com.hippo.ehviewer.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.integerArrayResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ehviewer.core.i18n.R
import com.hippo.ehviewer.Settings
import com.hippo.ehviewer.asMutableState
import eu.kanade.tachiyomi.ui.reader.setting.OrientationType
import eu.kanade.tachiyomi.ui.reader.setting.ReadingModeType
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.HorizontalSplit
import top.yukonga.miuix.kmp.icon.extended.Image
import top.yukonga.miuix.kmp.icon.extended.MoveFile
import top.yukonga.miuix.kmp.icon.extended.Photos
import top.yukonga.miuix.kmp.icon.extended.RotateLeft
import top.yukonga.miuix.kmp.icon.extended.ScreenCapture
import top.yukonga.miuix.kmp.icon.extended.Trim
import top.yukonga.miuix.kmp.icon.extended.Tune
import top.yukonga.miuix.kmp.icon.extended.VerticalSplit
import top.yukonga.miuix.kmp.icon.extended.ZoomOut

@Composable
fun ReaderModeSetting(isWebtoon: Boolean) = Column(
    modifier = Modifier.verticalScroll(rememberScrollState()),
) {
    Card(
        colors = readerGlassCardColors(),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Column {
            SpinnerChoice(
                title = stringResource(id = R.string.pref_category_reading_mode),
                entries = stringArrayResource(id = com.hippo.ehviewer.R.array.viewers_selector),
                values = ReadingModeType.entries.map { it.prefValue },
                field = Settings.readingMode.asMutableState(),
                icon = MiuixIcons.HorizontalSplit,
            )
            SpinnerChoice(
                title = stringResource(id = R.string.rotation_type),
                entries = stringArrayResource(id = com.hippo.ehviewer.R.array.rotation_type),
                values = OrientationType.entries.map { it.prefValue },
                field = Settings.orientationMode.asMutableState(),
                icon = MiuixIcons.RotateLeft,
            )
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
    Crossfade(targetState = isWebtoon, label = "Setting") { webtoon ->
        Column {
            SmallTitle(
                text = stringResource(id = if (webtoon) R.string.webtoon_viewer else R.string.pager_viewer),
            )
            Card(
                colors = readerGlassCardColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                if (webtoon) {
                    WebtoonSetting()
                } else {
                    PagerSetting()
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(12.dp))
}

@Composable
private fun PagerSetting() = Column {
    val pagerNav = Settings.readerPagerNav.asMutableState()
    SpinnerChoice(
        title = stringResource(id = R.string.pref_viewer_nav),
        entries = stringArrayResource(id = com.hippo.ehviewer.R.array.pager_nav),
        values = listOf(0, 1, 2, 3, 4, 5),
        field = pagerNav,
        icon = MiuixIcons.Tune,
    )
    AnimatedVisibility(visible = pagerNav.value != 5) {
        Column {
            SpinnerChoice(
                title = stringResource(id = R.string.pref_read_with_tapping_inverted),
                entries = stringArrayResource(id = com.hippo.ehviewer.R.array.invert_tapping_mode),
                values = listOf(0, 1, 2, 3),
                field = Settings.readerPagerNavInverted.asMutableState(),
                icon = MiuixIcons.MoveFile,
            )
            SwitchChoice(
                title = stringResource(id = R.string.pref_navigate_pan),
                field = Settings.navigateToPan.asMutableState(),
                icon = MiuixIcons.Photos,
            )
        }
    }
    val scaleType = Settings.imageScaleType.asMutableState()
    SpinnerChoice(
        title = stringResource(id = R.string.pref_image_scale_type),
        entries = stringArrayResource(id = com.hippo.ehviewer.R.array.image_scale_type),
        values = listOf(1, 2, 3, 4, 5, 6),
        field = scaleType,
        icon = MiuixIcons.Image,
    )
    AnimatedVisibility(visible = scaleType.value == 1) {
        SwitchChoice(
            title = stringResource(id = R.string.pref_landscape_zoom),
            field = Settings.landscapeZoom.asMutableState(),
            icon = MiuixIcons.ZoomOut,
        )
    }
    SpinnerChoice(
        title = stringResource(id = R.string.pref_zoom_start),
        entries = stringArrayResource(id = com.hippo.ehviewer.R.array.zoom_start),
        values = listOf(1, 2, 3, 4),
        field = Settings.zoomStart.asMutableState(),
        icon = MiuixIcons.ScreenCapture,
    )
    SwitchChoice(
        title = stringResource(id = R.string.pref_crop_borders),
        field = Settings.cropBorder.asMutableState(),
        icon = MiuixIcons.Trim,
    )
}

@Composable
private fun WebtoonSetting() = Column {
    val webtoonNav = Settings.readerWebtoonNav.asMutableState()
    SpinnerChoice(
        title = stringResource(id = R.string.pref_viewer_nav),
        entries = stringArrayResource(id = com.hippo.ehviewer.R.array.webtoon_nav),
        values = listOf(0, 1, 2, 3, 4, 5),
        field = webtoonNav,
        icon = MiuixIcons.Tune,
    )
    AnimatedVisibility(visible = webtoonNav.value != 5) {
        SpinnerChoice(
            title = stringResource(id = R.string.pref_read_with_tapping_inverted),
            entries = stringArrayResource(id = com.hippo.ehviewer.R.array.invert_tapping_mode),
            values = listOf(0, 1, 2, 3),
            field = Settings.readerWebtoonNavInverted.asMutableState(),
            icon = MiuixIcons.MoveFile,
        )
    }
    SpinnerChoice(
        title = stringResource(id = R.string.pref_webtoon_side_padding),
        entries = stringArrayResource(id = com.hippo.ehviewer.R.array.webtoon_side_padding),
        values = integerArrayResource(id = com.hippo.ehviewer.R.array.webtoon_side_padding_values).toList(),
        field = Settings.webtoonSidePadding.asMutableState(),
        icon = MiuixIcons.VerticalSplit,
    )
    SwitchChoice(
        title = stringResource(id = R.string.pref_crop_borders),
        field = Settings.cropBorder.asMutableState(),
        icon = MiuixIcons.Trim,
    )
}

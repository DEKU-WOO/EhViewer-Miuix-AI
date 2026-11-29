package com.hippo.ehviewer.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.integerArrayResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ehviewer.core.i18n.R
import com.ehviewer.core.util.isAtLeastP
import com.hippo.ehviewer.Settings
import com.hippo.ehviewer.asMutableState
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.MoreCircle
import top.yukonga.miuix.kmp.icon.extended.Notes
import top.yukonga.miuix.kmp.icon.extended.Play
import top.yukonga.miuix.kmp.icon.extended.ScreenMirroring
import top.yukonga.miuix.kmp.icon.extended.Show
import top.yukonga.miuix.kmp.icon.extended.Theme
import top.yukonga.miuix.kmp.icon.extended.Timer
import top.yukonga.miuix.kmp.icon.extended.Tune
import top.yukonga.miuix.kmp.icon.extended.VolumeUp
import top.yukonga.miuix.kmp.icon.extended.ZoomOut

@Composable
fun ReaderGeneralSetting() = Column(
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
                title = stringResource(id = R.string.pref_reader_theme),
                entries = stringArrayResource(id = com.hippo.ehviewer.R.array.reader_themes),
                values = integerArrayResource(id = com.hippo.ehviewer.R.array.reader_themes_values).toList(),
                field = Settings.readerTheme.asMutableState(),
                icon = MiuixIcons.Theme,
            )
            SwitchChoice(
                title = stringResource(id = R.string.pref_show_page_number),
                field = Settings.showPageNumber.asMutableState(),
                icon = MiuixIcons.Notes,
            )
            SwitchChoice(
                title = stringResource(id = R.string.pref_show_reader_seekbar),
                field = Settings.showReaderSeekbar.asMutableState(),
                icon = MiuixIcons.Tune,
            )
            SwitchChoice(
                title = stringResource(id = R.string.pref_double_tap_to_zoom),
                field = Settings.doubleTapToZoom.asMutableState(),
                icon = MiuixIcons.ZoomOut,
            )
            val fullscreen = Settings.fullscreen.asMutableState()
            SwitchChoice(
                title = stringResource(id = R.string.pref_fullscreen),
                field = fullscreen,
                icon = MiuixIcons.ScreenMirroring,
            )
            val view = LocalView.current
            val hasDisplayCutout = remember(view) { isAtLeastP && view.rootWindowInsets.displayCutout != null }
            if (hasDisplayCutout) {
                AnimatedVisibility(visible = fullscreen.value) {
                    SwitchChoice(
                        title = stringResource(id = R.string.pref_cutout_short),
                        field = Settings.cutoutShort.asMutableState(),
                        icon = MiuixIcons.Show,
                    )
                }
            }
            SwitchChoice(
                title = stringResource(id = R.string.pref_keep_screen_on),
                field = Settings.keepScreenOn.asMutableState(),
                icon = MiuixIcons.Timer,
            )
            SwitchChoice(
                title = stringResource(id = R.string.pref_read_with_long_tap),
                field = Settings.readerLongTapAction.asMutableState(),
                icon = MiuixIcons.MoreCircle,
            )
            SwitchChoice(
                title = stringResource(id = R.string.pref_page_transitions),
                field = Settings.pageTransitions.asMutableState(),
                icon = MiuixIcons.Play,
            )
            val volume = Settings.readWithVolumeKeys.asMutableState()
            SwitchChoice(
                title = stringResource(id = R.string.settings_read_volume_page),
                field = volume,
                icon = MiuixIcons.VolumeUp,
            )
            AnimatedVisibility(visible = volume.value) {
                SwitchChoice(
                    title = stringResource(id = R.string.settings_read_reverse_volume),
                    field = Settings.readWithVolumeKeysInverted.asMutableState(),
                    icon = MiuixIcons.VolumeUp,
                )
            }
        }
    }
    Spacer(modifier = Modifier.height(12.dp))
}

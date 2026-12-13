package com.hippo.ehviewer.ui.settings

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.unit.dp
import com.ehviewer.core.i18n.R
import com.ehviewer.core.ui.component.BlurredBar
import com.ehviewer.core.ui.component.LocalBackdrop
import com.ehviewer.core.ui.component.LocalBackdropDepth
import com.ehviewer.core.ui.component.LocalInsideBackdropRecorder
import com.ehviewer.core.ui.component.LocalPopupBackdrop
import com.ehviewer.core.ui.component.LocalRecordingBackdrops
import com.ehviewer.core.ui.component.blurBackdropSource
import com.ehviewer.core.ui.component.rememberBlurBackdrop
import com.ehviewer.core.ui.util.readableWidth
import com.ehviewer.core.util.launch
import com.hippo.ehviewer.BuildConfig
import com.hippo.ehviewer.ui.Screen
import com.hippo.ehviewer.ui.destinations.LicenseScreenDestination
import com.hippo.ehviewer.ui.destinations.UpdateScreenDestination
import com.hippo.ehviewer.ui.main.NavigationIcon
import com.hippo.ehviewer.ui.tools.awaitConfirmationOrCancel
import com.hippo.ehviewer.util.addTextToClipboard
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import moe.tarsin.navigate
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Contacts
import top.yukonga.miuix.kmp.icon.extended.File
import top.yukonga.miuix.kmp.icon.extended.Info
import top.yukonga.miuix.kmp.icon.extended.Link
import top.yukonga.miuix.kmp.icon.extended.Notes
import top.yukonga.miuix.kmp.icon.extended.TopDownloads
import top.yukonga.miuix.kmp.icon.extended.Update
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val REPO_URL = "https://github.com/${BuildConfig.REPO_NAME}"
private const val RELEASE_URL = "$REPO_URL/releases"

@Stable
private fun versionSummary() = "${BuildConfig.VERSION_NAME} · 构建于 ${BuildConfig.BUILD_TIME} (${BuildConfig.GIT_HASH})"

@Composable
@Stable
private fun author() = AnnotatedString.fromHtml(stringResource(R.string.settings_about_author_summary).replace('$', '@'))

@Destination<RootGraph>
@Composable
fun AnimatedVisibilityScope.AboutScreen(navigator: DestinationsNavigator) = Screen(navigator) {
    val scrollBehavior = MiuixScrollBehavior()
    val colorScheme = MiuixTheme.colorScheme
    val context = LocalContext.current
    val versionInfo = versionSummary()
    fun showDisclaimer() = launch {
        awaitConfirmationOrCancel(
            title = R.string.settings_about_disclaimer,
            showCancelButton = false,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(text = stringResource(id = R.string.settings_about_disclaimer_content))
            }
        }
    }

    val backdrop = rememberBlurBackdrop()

    SettingsPageScaffold(
        title = stringResource(id = R.string.settings_about),
        scrollBehavior = scrollBehavior,
        backdrop = backdrop,
        onBack = { navigator.popBackStack() },
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colorScheme.surface)
                .blurBackdropSource(backdrop),
            contentAlignment = Alignment.TopCenter,
        ) {
            CompositionLocalProvider(
                LocalBackdrop provides null,
                LocalPopupBackdrop provides null,
                LocalRecordingBackdrops provides (LocalRecordingBackdrops.current + listOfNotNull(backdrop)),
                LocalBackdropDepth provides (LocalBackdropDepth.current + if (backdrop != null) 1 else 0),
                LocalInsideBackdropRecorder provides (LocalInsideBackdropRecorder.current || backdrop != null),
            ) {
            SettingsScrollColumn(
                scrollBehavior = scrollBehavior,
                contentPadding = paddingValues,
            ) {
                SettingsSmallTitle(text = stringResource(id = R.string.settings_about), first = true)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Preference(
                        title = stringResource(id = R.string.settings_about_disclaimer),
                        summary = stringResource(id = R.string.settings_about_declaration_summary),
                        icon = MiuixIcons.Info,
                        onClick = ::showDisclaimer,
                    )
                    HtmlPreference(
                        title = stringResource(id = R.string.settings_about_author),
                        summary = author(),
                        icon = MiuixIcons.Contacts,
                    )
                    UrlPreference(
                        title = stringResource(id = R.string.settings_about_latest_release),
                        url = RELEASE_URL,
                        icon = MiuixIcons.TopDownloads,
                    )
                    UrlPreference(
                        title = stringResource(id = R.string.settings_about_source),
                        url = REPO_URL,
                        icon = MiuixIcons.Link,
                    )
                    ArrowPreference(
                        title = stringResource(id = R.string.license),
                        icon = MiuixIcons.File,
                        onClick = { navigate(LicenseScreenDestination) },
                    )
                    Preference(
                        title = stringResource(id = R.string.settings_about_version),
                        summary = versionInfo,
                        icon = MiuixIcons.Notes,
                        onClick = {
                            with(context) {
                                addTextToClipboard(versionInfo)
                            }
                        },
                    )
                }

                SettingsSmallTitle(text = stringResource(id = R.string.settings_about_check_for_updates))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    ArrowPreference(
                        title = stringResource(id = R.string.settings_about_check_for_updates),
                        summary = stringResource(id = R.string.update_pref_manual_check_idle),
                        icon = MiuixIcons.Update,
                        onClick = { navigate(UpdateScreenDestination) },
                    )
                }
            }
            }
        }
    }
}

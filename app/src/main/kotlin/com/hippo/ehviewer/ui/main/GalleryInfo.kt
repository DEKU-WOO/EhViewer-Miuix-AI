package com.hippo.ehviewer.ui.main

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.ehviewer.core.i18n.R
import com.ehviewer.core.model.GalleryInfo
import com.ehviewer.core.model.GalleryInfo.Companion.NOT_FAVORITED
import com.ehviewer.core.ui.component.CrystalCard
import com.ehviewer.core.ui.component.GalleryListCardRating
import com.ehviewer.core.ui.component.SquircleShape
import com.ehviewer.core.ui.theme.activeAccentColor
import com.ehviewer.core.ui.util.LocalIsPageVisible
import com.ehviewer.core.ui.util.SharedElementBox
import com.ehviewer.core.ui.util.TransitionsVisibilityScope
import com.ehviewer.core.ui.util.listThumbGenerator
import com.hippo.ehviewer.EhDB
import com.hippo.ehviewer.Settings
import com.hippo.ehviewer.client.AiEnqueueResult
import com.hippo.ehviewer.client.AiTranslationManager
import com.hippo.ehviewer.client.EhUtils
import com.hippo.ehviewer.download.DownloadManager
import com.hippo.ehviewer.ui.LocalSnackBarHostState
import com.hippo.ehviewer.ui.destinations.AiTranslationScreenDestination
import com.hippo.ehviewer.util.FavouriteStatusRouter
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SnackbarResult
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Download
import top.yukonga.miuix.kmp.icon.extended.FavoritesFill
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
context(_: SharedTransitionScope, _: TransitionsVisibilityScope, navigator: DestinationsNavigator)
fun GalleryInfoListItem(
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    info: GalleryInfo,
    showPages: Boolean,
    showProgress: Boolean,
    modifier: Modifier = Modifier,
    isInFavScene: Boolean = false,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) = CrystalCard(
    modifier = modifier,
    onClick = onClick,
    onLongClick = onLongClick,
    interactionSource = interactionSource,
) {
    Row {
        with(listThumbGenerator) {
            EhThumbCard(
                key = info,
                modifier = Modifier.aspectRatio(DEFAULT_RATIO),
            )
        }
        Column(modifier = Modifier.padding(start = 8.dp, top = 4.dp, end = 6.dp, bottom = 4.dp)) {
            GalleryTitleText(
                info = info,
                maxLines = 2,
                style = galleryListCardTitleStyle(),
                onOpenAiSettings = { navigator.navigate(AiTranslationScreenDestination) },
            )
            // 标题区与下方元信息区保持清晰分层间距
            Spacer(modifier = Modifier.height(6.dp))
            Spacer(modifier = Modifier.weight(1f))
            val metaStyle = MiuixTheme.textStyles.footnote1.copy(fontSize = 11.5.sp, lineHeight = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = info.uploader.orEmpty(),
                    // 仅对左侧上传者名施加 weight(1f)，确保右侧「红心 + 收藏夹名称」优先按完整宽度横向展示不被截断
                    modifier = Modifier.alignByBaseline().weight(1f).alpha(if (info.disowned) 0.5f else 1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = metaStyle,
                )
                if (isInFavScene) {
                    info.favoriteNote?.let {
                        Text(
                            text = it,
                            modifier = Modifier.alignByBaseline(),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            fontStyle = FontStyle.Italic,
                            style = metaStyle,
                        )
                    }
                } else {
                    val showFav by FavouriteStatusRouter.collectAsState(info) { it != NOT_FAVORITED }
                    if (showFav) {
                        Icon(
                            imageVector = MiuixIcons.FavoritesFill,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp).align(Alignment.CenterVertically),
                            tint = EhUtils.favoriteIconColor,
                        )
                        info.favoriteName?.let {
                            Text(
                                text = it,
                                modifier = Modifier.alignByBaseline(),
                                maxLines = 1,
                                softWrap = false,
                                style = metaStyle,
                            )
                        }
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 补偿星星矢量（24dp 画布内左尖端位于 x=2f）自带的约 1.5~2.dp 左侧透明留白，使首颗星左尖端与上传者及分类徽章严丝合缝左对齐
                GalleryListCardRating(
                    rating = info.rating,
                    modifier = Modifier
                        .offset(x = (-1.5).dp)
                        .padding(vertical = 1.dp),
                )
                Spacer(modifier = Modifier.weight(1f))
                val downloaded by DownloadManager.collectContainDownloadInfo(info.gid)
                if (downloaded) {
                    Icon(
                        imageVector = MiuixIcons.Download,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = activeAccentColor(),
                    )
                }
                info.simpleLanguage?.let { lang ->
                    if (lang == "ZH") {
                        // 中文画廊：使用梦幻紫高亮色（深底 #D277FF / 浅底 #892EC0）渲染醒目圆角徽章
                        val zhAccent = activeAccentColor()
                        Text(
                            text = lang,
                            style = metaStyle,
                            fontWeight = FontWeight.Bold,
                            color = zhAccent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(zhAccent.copy(alpha = 0.16f))
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    } else {
                        // 其他语言（EN / KO / RU 等）保持原有朴素灰色纯文本
                        Text(text = lang, style = metaStyle)
                    }
                }
                if (showPages && info.gid > 0L) {
                    val displayPages = if (info.pages > 1) info.pages else 1
                    val readProgress = if (showProgress) {
                        remember(info.gid) { EhDB.getReadProgressFlow(info.gid) }.collectAsState(0).value
                    } else {
                        0
                    }
                    Text(
                        text = if (readProgress in 1..<displayPages) "${readProgress + 1}/${displayPages}P" else "${displayPages}P",
                        style = metaStyle,
                    )
                }
            }
            Row(
                modifier = Modifier.widthIn(max = 1000.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val categoryColor = EhUtils.getCategoryColor(info.category)
                val categoryTextColor = EhUtils.getCategoryTextColor(info.category)
                val categoryText = EhUtils.getCategoryLabel(info.category)
                Row(
                    modifier = Modifier
                        .clip(SquircleShape(6.dp))
                        .background(categoryColor)
                        .padding(vertical = 2.dp, horizontal = 8.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = EhUtils.getCategoryIcon(info.category),
                        contentDescription = null,
                        tint = categoryTextColor,
                        modifier = Modifier.size(11.5.dp),
                    )
                    Spacer(modifier = Modifier.width(3.5.dp))
                    Text(
                        text = categoryText,
                        maxLines = 1,
                        softWrap = false,
                        color = categoryTextColor,
                        style = MiuixTheme.textStyles.footnote2.copy(lineHeight = 14.sp),
                    )
                }
                // 分类徽章与上传时间之间保持纯留白，避免挤压右侧时间
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = info.posted.orEmpty(),
                    maxLines = 1,
                    softWrap = false,
                    style = MiuixTheme.textStyles.footnote2.copy(lineHeight = 14.sp),
                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                )
            }
        }
    }
}

@Composable
context(_: SharedTransitionScope, _: TransitionsVisibilityScope)
fun GalleryInfoGridItem(
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    info: GalleryInfo,
    modifier: Modifier = Modifier,
    onThumbClick: (() -> Unit)? = null,
    showLanguage: Boolean = true,
    showPages: Boolean = true,
    showProgress: Boolean = true,
    showFavoriteStatus: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) = CrystalCard(
    modifier = modifier,
    onClick = onClick,
    onLongClick = onLongClick,
    interactionSource = interactionSource,
) {
    Box(
        modifier = if (onThumbClick != null) {
            Modifier.clickable(onClick = onThumbClick)
        } else {
            Modifier
        },
    ) {
        with(listThumbGenerator) {
            SharedElementBox(key = "${info.gid}", shape = SquircleShape(12.dp)) {
                var ratio by remember(info) {
                    val ratio = if (info.thumbHeight != 0) {
                        (info.thumbWidth.toFloat() / info.thumbHeight).coerceIn(MIN_RATIO, MAX_RATIO)
                    } else {
                        DEFAULT_RATIO
                    }
                    mutableFloatStateOf(ratio)
                }
                AsyncImage(
                    model = requestOf(info),
                    contentDescription = null,
                    modifier = Modifier.aspectRatio(ratio),
                    onSuccess = {
                        ratio = (it.result.image.width.toFloat() / it.result.image.height).coerceIn(MIN_RATIO, MAX_RATIO)
                    },
                )
            }
        }
        val categoryColor = EhUtils.getCategoryColor(info.category)
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .clip(SquircleShape(6.dp))
                .background(categoryColor)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val shouldShowLanguage = showLanguage && info.simpleLanguage != null
            val textColor = EhUtils.getCategoryTextColor(info.category)
            if (showPages && info.gid > 0L) {
                val displayPages = if (info.pages > 1) info.pages else 1
                val readProgress = if (showProgress) {
                    remember(info.gid) { EhDB.getReadProgressFlow(info.gid) }.collectAsState(0).value
                } else {
                    0
                }
                Text(
                    text = if (readProgress in 1..<displayPages) "${readProgress + 1}/$displayPages" else "$displayPages",
                    style = MiuixTheme.textStyles.footnote2,
                    color = textColor,
                )
                if (shouldShowLanguage) {
                    Spacer(modifier = Modifier.width(4.dp))
                }
            }
            if (shouldShowLanguage) {
                Text(
                    text = info.simpleLanguage.orEmpty(),
                    style = MiuixTheme.textStyles.footnote2,
                    color = textColor,
                )
            }
        }
        if (showFavoriteStatus) {
            val isFavorited by FavouriteStatusRouter.collectAsState(info) { it != NOT_FAVORITED }
            if (isFavorited) {
                Icon(
                    imageVector = MiuixIcons.FavoritesFill,
                    contentDescription = null,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                    tint = EhUtils.favoriteIconColor,
                )
            }
        }
    }
}

/**
 * 画廊标题（带 AI 翻译）。
 *
 * - 自动模式（[AI_TRANSLATION_MODE_AUTO]）：进入列表即把标题轻量入队，真正的请求由
 *   [AiTranslationManager] 的全局队列在后台完成；卡片滑出屏幕不会取消请求，
 *   译写入库后由数据库 Flow 驱动本组件重组显示，因此快速滑动也不会漏翻；
 * - 手动模式：点击标题入队翻译；
 * - 已翻译后再次点击可在原文与译文之间切换显示；
 * - 翻译失败时：自动模式保持原标题静默，手动触发统一走全局玻璃 Snackbar 提示原因。
 */
@Composable
fun GalleryTitleText(
    info: GalleryInfo,
    style: TextStyle,
    maxLines: Int,
    modifier: Modifier = Modifier,
    onOpenAiSettings: (() -> Unit)? = null,
) {
    val enabled by remember { Settings.aiTranslationEnabled.valueFlow() }
        .collectAsState(initial = Settings.aiTranslationEnabled.value)
    val triggerMode by remember { Settings.aiTranslationMode.valueFlow() }
        .collectAsState(initial = Settings.aiTranslationMode.value)
    val original = remember(info.gid) { EhUtils.getSuitableTitle(info) }
    val translation by remember(info.gid) {
        AiTranslationManager.translationFlow(info.gid)
    }.collectAsState(initial = null)
    val translated = translation
        ?.takeIf { it.originalTitle == original }
        ?.translatedTitle
        ?.takeIf { it.isNotBlank() && it != original }
    var showTranslated by remember(info.gid) { mutableStateOf(true) }
    var reportFailure by remember(info.gid) { mutableStateOf(false) }
    val snackbarState = LocalSnackBarHostState.current
    val scope = rememberCoroutineScope()
    val goSettings = stringResource(R.string.open_settings)

    // 未配置 API 方案时附带「去设置」动作，点击直接跳转 AI 翻译设置页
    fun showAiError(message: String) {
        scope.launch {
            val hasSettings = onOpenAiSettings != null && message.contains("未配置")
            val result = snackbarState.showSnackbar(message, if (hasSettings) goSettings else null, true)
            if (result == SnackbarResult.ActionPerformed) onOpenAiSettings?.invoke()
        }
    }

    // 仅当所在页面真正处于可见视口内才轻量入队，严禁离屏预组合页触发 AI 翻译导致 429 限流
    val isPageVisible = LocalIsPageVisible.current
    LaunchedEffect(info.gid, enabled, triggerMode, original, isPageVisible) {
        if (isPageVisible && enabled && triggerMode == AI_TRANSLATION_MODE_AUTO) {
            AiTranslationManager.enqueueTranslation(info.gid, original)
        }
    }

    // 只在用户手动触发时提示失败原因，自动模式保持静默，避免快速滑动时刷屏 Snackbar
    LaunchedEffect(info.gid) {
        AiTranslationManager.failures
            .filter { it.gid == info.gid }
            .collect { failure ->
                if (reportFailure) {
                    reportFailure = false
                    showAiError(failure.message)
                }
            }
    }

    // 手动模式下点击标题即翻译（失败走 Snackbar）；自动模式不拦截点击，避免影响卡片本身的跳转
    val interceptClick = enabled && (translated != null || triggerMode != AI_TRANSLATION_MODE_AUTO)
    Text(
        text = if (showTranslated) translated ?: original else original,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = style,
        modifier = if (interceptClick) {
            modifier.clickable {
                if (translated != null) {
                    showTranslated = !showTranslated
                } else {
                    when (val result = AiTranslationManager.enqueueTranslation(info.gid, original)) {
                        is AiEnqueueResult.Rejected -> showAiError(result.message)
                        AiEnqueueResult.AlreadyChinese -> showAiError("标题已是中文，无需翻译")
                        AiEnqueueResult.Queued, AiEnqueueResult.AlreadyQueued -> reportFailure = true
                    }
                }
            }
        } else {
            modifier
        },
    )
}

/** 画廊列表卡片统一标题样式：适配 88% 卡片高度，字号 14.sp 配合紧凑 18.sp 行高，最多显示 2 行。 */
@Composable
internal fun galleryListCardTitleStyle(): TextStyle = MiuixTheme.textStyles.body1.copy(
    fontSize = 14.sp,
    lineHeight = 18.sp,
)

private const val MIN_RATIO = 0.5F
private const val MAX_RATIO = 1.5F
const val DEFAULT_RATIO = 0.67F

/** AI 翻译触发模式：0 = 列表自动翻译，1 = 手动点击翻译 */
const val AI_TRANSLATION_MODE_AUTO = 0

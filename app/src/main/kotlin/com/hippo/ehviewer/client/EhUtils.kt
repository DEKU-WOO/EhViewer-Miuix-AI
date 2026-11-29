/*
 * Copyright 2016 Hippo Seven
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.hippo.ehviewer.client

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Environment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.net.toUri
import arrow.core.memoize
import com.ehviewer.core.model.GalleryDetail
import com.ehviewer.core.model.GalleryInfo
import com.ehviewer.core.network.EhCookieStore
import com.ehviewer.core.shell.list.GalleryItemVisuals
import com.ehviewer.core.util.withUIContext
import com.hippo.ehviewer.Settings
import com.hippo.ehviewer.client.parser.Archive
import com.hippo.ehviewer.spider.SpiderDen
import com.hippo.ehviewer.util.AppConfig
import com.hippo.ehviewer.util.FileUtils
import com.hippo.ehviewer.util.addTextToClipboard
import com.materialkolor.hct.Hct
import com.materialkolor.ktx.from
import com.materialkolor.ktx.toColor
import com.materialkolor.utils.ColorUtils.lstarFromArgb
import splitties.systemservices.downloadManager
import top.yukonga.miuix.kmp.theme.LocalContentColor as MiuixLocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

object EhUtils {
    const val NONE = -1 // Use it for homepage
    const val MISC = 0x1
    const val DOUJINSHI = 0x2
    const val MANGA = 0x4
    const val ARTIST_CG = 0x8
    const val GAME_CG = 0x10
    const val IMAGE_SET = 0x20
    const val COSPLAY = 0x40
    const val ASIAN_PORN = 0x80
    const val NON_H = 0x100
    const val WESTERN = 0x200
    const val ALL_CATEGORY = 0x3ff
    const val PRIVATE = 0x400
    const val UNKNOWN = 0x800

    // Remove [XXX], (XXX), {XXX}, ~XXX~ stuff
    private val PATTERN_TITLE_PREFIX = Regex(
        """^(?:\([^)]*\)|\[[^]]*]|\{[^}]*\}|~[^~]*~|\s+)*""",
    )

    // Remove [XXX], (XXX), {XXX}, ~XXX~ stuff and something like ch. 1-23
    private val PATTERN_TITLE_SUFFIX = Regex(
        """(?:\s+ch.[\s\d-]+)?(?:\([^)]*\)|\[[^]]*]|\{[^}]*\}|~[^~]*~|\s+)*$""",
        RegexOption.IGNORE_CASE,
    )

    private val CATEGORY_VALUES = hashMapOf(
        MISC to arrayOf("misc", "其他"),
        DOUJINSHI to arrayOf("doujinshi", "同人"),
        MANGA to arrayOf("manga", "漫画", "漫畫"),
        ARTIST_CG to arrayOf("artistcg", "Artist CG Sets", "Artist CG", "画集", "畫集"),
        GAME_CG to arrayOf("gamecg", "Game CG Sets", "Game CG", "游戏", "遊戲"),
        IMAGE_SET to arrayOf("imageset", "Image Sets", "Image Set", "图集", "圖集"),
        COSPLAY to arrayOf("cosplay", "扮装", "扮裝"),
        ASIAN_PORN to arrayOf("asianporn", "Asian Porn", "写真", "寫真"),
        NON_H to arrayOf("non-h", "清水"),
        WESTERN to arrayOf("western", "欧美", "歐美"),
        PRIVATE to arrayOf("private", "私有"),
        UNKNOWN to arrayOf("unknown", "未知"),
    )
    private val CATEGORY_STRINGS = CATEGORY_VALUES.entries.map { (k, v) -> v to k }

    val isExHentai: Boolean
        get() = Settings.gallerySite.value == EhUrl.SITE_EX

    val isMpvAvailable
        get() = EhCookieStore.getHathPerks()?.contains('q') == true

    fun getCategory(type: String?): Int {
        for (entry in CATEGORY_STRINGS) {
            for (str in entry.first) {
                if (str.equals(type, ignoreCase = true)) {
                    return entry.second
                }
            }
        }
        return UNKNOWN
    }

    fun getCategory(type: Int): String = CATEGORY_VALUES.getOrDefault(type, CATEGORY_VALUES[UNKNOWN])!![0]

    /** 返回 2 字纯中文分类显示名（卡片、详情页与顶栏标题共用；保留 getCategory 返回英文原始标识以兼容静态元数据） */
    fun getCategoryLabel(type: Int): String = when (type) {
        DOUJINSHI -> "同人"
        MANGA -> "漫画"
        NON_H -> "清水"
        ARTIST_CG -> "画集"
        GAME_CG -> "游戏"
        IMAGE_SET -> "图集"
        WESTERN -> "欧美"
        COSPLAY -> "扮装"
        ASIAN_PORN -> "写真"
        MISC -> "其他"
        PRIVATE -> "私有"
        else -> "未知"
    }

    /** 返回分类对应的极简语义线性小图标（与筛选胶囊 1:1 同源） */
    fun getCategoryIcon(type: Int): ImageVector = GalleryItemVisuals.categoryIcon(type)

    fun invCategory(category: Int): Int = category.inv() and ALL_CATEGORY

    val mergeColor = { primaryContainer: Color, src: Color ->
        val fromHct = Hct.from(src)
        val toHct = Hct.from(primaryContainer)
        Hct.from(fromHct.hue, toHct.chroma, toHct.tone).toColor()
    }.memoize()

    @Stable
    @ReadOnlyComposable
    @Composable
    fun getCategoryColor(category: Int): Color {
        val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
        return GalleryItemVisuals.morandiBadgeColor(category, isDark)
    }

    @ReadOnlyComposable
    @Composable
    fun getCategoryTextColor(color: Color) = if ((MiuixTheme.colorScheme.surface.luminance() < 0.5f) == lstarFromArgb(color.toArgb()) > 70) {
        MiuixTheme.colorScheme.surface
    } else {
        MiuixLocalContentColor.current
    }

    val favoriteIconColor = Color(0xffff3040)

    fun signOut() {
        com.hippo.ehviewer.ui.main.TabDiskSnapshotStore.clearAll()
        EhCookieStore.removeAllCookies()
        Settings.displayName.value = null
        Settings.hasSignedIn.value = false
        Settings.gallerySite.value = EhUrl.SITE_E
        Settings.needSignIn.value = true
    }

    fun getSuitableTitle(gi: GalleryInfo): String = if (Settings.showJpnTitle.value) {
        if (gi.titleJpn.isNullOrEmpty()) gi.title else gi.titleJpn
    } else {
        if (gi.title.isNullOrEmpty()) gi.titleJpn else gi.title
    }.orEmpty()

    fun extractTitle(fullTitle: String?): String? {
        var title: String = fullTitle ?: return null
        title = PATTERN_TITLE_PREFIX.replaceFirst(title, "")
        title = PATTERN_TITLE_SUFFIX.replaceFirst(title, "")
        // Sometimes title is combined by romaji and english translation.
        // Only need romaji.
        // TODO But not sure every '|' means that
        return title.substringBeforeLast('|').trim().ifEmpty { null }
    }

    context(ctx: Context)
    suspend fun downloadArchive(galleryDetail: GalleryDetail, archive: Archive) {
        val gid = galleryDetail.gid
        EhEngine.downloadArchive(gid, galleryDetail.token, archive.res, archive.isHath)?.let {
            val uri = it.toUri()
            val intent = Intent().apply {
                action = Intent.ACTION_VIEW
                setDataAndType(uri, "application/zip")
            }
            val name = "$gid-${getSuitableTitle(galleryDetail)}.zip"
            try {
                ctx.startActivity(intent)
                withUIContext { addTextToClipboard(name, true) }
            } catch (_: ActivityNotFoundException) {
                val r = DownloadManager.Request(uri)
                r.setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    AppConfig.APP_DIRNAME + "/" + FileUtils.sanitizeFilename(name),
                )
                r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                downloadManager.enqueue(r)
            }
            if (Settings.archiveMetadata.value) {
                SpiderDen(galleryDetail).apply {
                    initDownloadDir()
                    writeComicInfo()
                }
            }
        }
    }
}

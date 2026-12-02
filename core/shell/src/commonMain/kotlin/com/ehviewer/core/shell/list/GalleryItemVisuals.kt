package com.ehviewer.core.shell.list

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import com.ehviewer.core.database.client.CATEGORY_ARTIST_CG
import com.ehviewer.core.database.client.CATEGORY_ASIAN_PORN
import com.ehviewer.core.database.client.CATEGORY_COSPLAY
import com.ehviewer.core.database.client.CATEGORY_DOUJINSHI
import com.ehviewer.core.database.client.CATEGORY_GAME_CG
import com.ehviewer.core.database.client.CATEGORY_IMAGE_SET
import com.ehviewer.core.database.client.CATEGORY_MANGA
import com.ehviewer.core.database.client.CATEGORY_MISC
import com.ehviewer.core.database.client.CATEGORY_NON_H
import com.ehviewer.core.database.client.CATEGORY_PRIVATE
import com.ehviewer.core.database.client.CATEGORY_WESTERN
import com.ehviewer.core.i18n.MR
import com.materialkolor.hct.Hct
import com.materialkolor.ktx.from
import com.materialkolor.ktx.toColor
import dev.icerock.moko.resources.StringResource
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Album
import top.yukonga.miuix.kmp.icon.extended.ContactsBook
import top.yukonga.miuix.kmp.icon.extended.GridView
import top.yukonga.miuix.kmp.icon.extended.Info
import top.yukonga.miuix.kmp.icon.extended.Lock
import top.yukonga.miuix.kmp.icon.extended.MapAlbum
import top.yukonga.miuix.kmp.icon.extended.MoreCircle
import top.yukonga.miuix.kmp.icon.extended.Notes
import top.yukonga.miuix.kmp.icon.extended.Photos
import top.yukonga.miuix.kmp.icon.extended.Play
import top.yukonga.miuix.kmp.icon.extended.Theme
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 画廊条目视觉常量（与 :app EhUtils 同值同规则，桌面/移动共享）：
// 360° 10 色筛选选中色、1:1 同色相低饱和莫兰迪卡片底色、分类线性小图标。
object GalleryItemVisuals {

    // 收藏红心（与移动端 EhUtils.favoriteIconColor 同值）
    val favoriteIconColor: Color = Color(0xffff3040)

    /** 「全部」分类胶囊线性小图标 */
    val allCategoriesIcon: ImageVector
        get() = MiuixIcons.GridView

    /** 官网 10 分类对应筛选选中实心底色（明度/饱和度与梦幻紫 primary 协调统一） */
    fun filterSelectedColor(category: Int): Color = when (category) {
        CATEGORY_DOUJINSHI -> Color(0xFFD96B78)
        CATEGORY_MANGA -> Color(0xFFE08C4A)
        CATEGORY_NON_H -> Color(0xFF56A3C7)
        CATEGORY_ARTIST_CG -> Color(0xFFA6B546)
        CATEGORY_GAME_CG -> Color(0xFF4EA874)
        CATEGORY_IMAGE_SET -> Color(0xFF6C88D4)
        CATEGORY_WESTERN -> Color(0xFF6BB55A)
        CATEGORY_COSPLAY -> Color(0xFF9B6FD6)
        CATEGORY_ASIAN_PORN -> Color(0xFFC96EB3)
        CATEGORY_MISC -> Color(0xFF8A7FA3)
        else -> Color(0xFF000000)
    }

    fun staticCategoryColor(category: Int): Color = filterSelectedColor(category)

    /** 官网素雅粉彩卡片徽章底色：浅色模式粉彩底，深色模式同色相低明度暗彩底 */
    fun morandiBadgeColor(category: Int, isDark: Boolean): Color = if (isDark) {
        when (category) {
            CATEGORY_DOUJINSHI -> Color(0xFF7A3B3E)
            CATEGORY_MANGA -> Color(0xFF7D5324)
            CATEGORY_ARTIST_CG -> Color(0xFF5B6328)
            CATEGORY_GAME_CG -> Color(0xFF2C633B)
            CATEGORY_WESTERN -> Color(0xFF3B6329)
            CATEGORY_NON_H -> Color(0xFF2D5D6E)
            CATEGORY_IMAGE_SET -> Color(0xFF394B75)
            CATEGORY_COSPLAY -> Color(0xFF573B73)
            CATEGORY_ASIAN_PORN -> Color(0xFF6E3B63)
            CATEGORY_MISC -> Color(0xFF54514B)
            else -> Color(0xFF383247)
        }
    } else {
        when (category) {
            CATEGORY_DOUJINSHI -> Color(0xFFF29B9B)
            CATEGORY_MANGA -> Color(0xFFF5B458)
            CATEGORY_ARTIST_CG -> Color(0xFFD2E079)
            CATEGORY_GAME_CG -> Color(0xFF8CD99E)
            CATEGORY_WESTERN -> Color(0xFFA6E08B)
            CATEGORY_NON_H -> Color(0xFF8ED0E6)
            CATEGORY_IMAGE_SET -> Color(0xFF9EB6E8)
            CATEGORY_COSPLAY -> Color(0xFFC59EE8)
            CATEGORY_ASIAN_PORN -> Color(0xFFE3A0D4)
            CATEGORY_MISC -> Color(0xFFCFCBC2)
            else -> Color(0xFFE3E0EA)
        }
    }

    /** 分类徽章文字与图标色：浅色模式同色系深色，深色模式统一柔白 */
    fun morandiBadgeTextColor(category: Int, isDark: Boolean): Color = if (isDark) {
        Color(0xFFF3EDF7)
    } else {
        when (category) {
            CATEGORY_DOUJINSHI -> Color(0xFF5C1D1D)
            CATEGORY_MANGA -> Color(0xFF543208)
            CATEGORY_ARTIST_CG -> Color(0xFF3B450C)
            CATEGORY_GAME_CG -> Color(0xFF114A22)
            CATEGORY_WESTERN -> Color(0xFF1E4A0E)
            CATEGORY_NON_H -> Color(0xFF124454)
            CATEGORY_IMAGE_SET -> Color(0xFF1B2D59)
            CATEGORY_COSPLAY -> Color(0xFF3A1959)
            CATEGORY_ASIAN_PORN -> Color(0xFF541847)
            CATEGORY_MISC -> Color(0xFF3B3832)
            else -> Color(0xFF3B3832)
        }
    }

    /** 10 个分类语义匹配极简线性小图标（筛选胶囊与卡片/详情徽章 1:1 共用） */
    fun categoryIcon(category: Int): ImageVector = when (category) {
        CATEGORY_DOUJINSHI -> MiuixIcons.Album
        CATEGORY_MANGA -> MiuixIcons.Notes
        CATEGORY_NON_H -> Icons.Outlined.FavoriteBorder
        CATEGORY_ARTIST_CG -> MiuixIcons.Theme
        CATEGORY_GAME_CG -> MiuixIcons.Play
        CATEGORY_IMAGE_SET -> MiuixIcons.Photos
        CATEGORY_WESTERN -> MiuixIcons.MapAlbum
        CATEGORY_COSPLAY -> Icons.Outlined.Face
        CATEGORY_ASIAN_PORN -> MiuixIcons.ContactsBook
        CATEGORY_MISC -> MiuixIcons.MoreCircle
        CATEGORY_PRIVATE -> MiuixIcons.Lock
        else -> MiuixIcons.Info
    }

    // 卡片分类底色统一返回官网素雅粉彩/暗彩映射（保留 harmonize 参数向后兼容桌面端签名）
    @Composable
    fun categoryColor(category: Int, harmonize: Boolean = true): Color {
        val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
        return morandiBadgeColor(category, isDark)
    }

    // 分类徽章文字与图标取色（组合内）
    @Composable
    fun categoryTextColor(category: Int): Color {
        val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
        return morandiBadgeTextColor(category, isDark)
    }

    // 移动端规则：chip 亮度（L*>70 等效阈 0.4076）与当前深浅模式一致时用 surface 色文字，否则 onSurface
    fun useSurfaceForChipText(chipColor: Color, isDark: Boolean): Boolean = (chipColor.luminance() > 0.4076f) == isDark

    fun mergeColor(primaryContainer: Color, src: Color): Color {
        val fromHct = Hct.from(src)
        val toHct = Hct.from(primaryContainer)
        return Hct.from(fromHct.hue, toHct.chroma, toHct.tone).toColor()
    }

    // 分类显示名资源（2 字中文译名，移动端与桌面端共享）
    fun categoryLabelRes(category: Int): StringResource = when (category) {
        CATEGORY_DOUJINSHI -> MR.strings.doujinshi
        CATEGORY_MANGA -> MR.strings.manga
        CATEGORY_NON_H -> MR.strings.non_h
        CATEGORY_ARTIST_CG -> MR.strings.artist_cg
        CATEGORY_GAME_CG -> MR.strings.game_cg
        CATEGORY_IMAGE_SET -> MR.strings.image_set
        CATEGORY_WESTERN -> MR.strings.western
        CATEGORY_COSPLAY -> MR.strings.cosplay
        CATEGORY_ASIAN_PORN -> MR.strings.asian_porn
        CATEGORY_MISC -> MR.strings.misc
        CATEGORY_PRIVATE -> MR.strings.desktop_category_private
        else -> MR.strings.desktop_category_unknown
    }
}

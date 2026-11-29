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

    /** 360° 色轮 10 色 1:1 对应筛选选中实心底色 */
    fun filterSelectedColor(category: Int): Color = when (category) {
        CATEGORY_DOUJINSHI -> Color(0xFFD94E5A) // 珊瑚红
        CATEGORY_MANGA -> Color(0xFFDF7B34) // 琥珀橙
        CATEGORY_NON_H -> Color(0xFFCBA024) // 落日金
        CATEGORY_ARTIST_CG -> Color(0xFFD44A7E) // 玫瑰粉红
        CATEGORY_GAME_CG -> Color(0xFF2899A8) // 湖水天青
        CATEGORY_IMAGE_SET -> Color(0xFF349E66) // 翡翠青绿
        CATEGORY_WESTERN -> Color(0xFFB54DA8) // 莓果兰紫
        CATEGORY_COSPLAY -> Color(0xFF6D5FD8) // 矢车菊靛紫
        CATEGORY_ASIAN_PORN -> Color(0xFF3B80DC) // 清透钴蓝
        CATEGORY_MISC -> Color(0xFF726890) // 雾灰紫
        else -> Color(0xFF000000)
    }

    fun staticCategoryColor(category: Int): Color = filterSelectedColor(category)

    /** 与筛选选中色 1:1 同色相的低饱和柔和莫兰迪卡片徽章底色（深/浅模式自适应高可读性） */
    fun morandiBadgeColor(category: Int, isDark: Boolean): Color = if (isDark) {
        when (category) {
            CATEGORY_DOUJINSHI -> Color(0xFF56323B)
            CATEGORY_MANGA -> Color(0xFF573C2D)
            CATEGORY_NON_H -> Color(0xFF524629)
            CATEGORY_ARTIST_CG -> Color(0xFF553145)
            CATEGORY_GAME_CG -> Color(0xFF294952)
            CATEGORY_IMAGE_SET -> Color(0xFF2A4B3D)
            CATEGORY_WESTERN -> Color(0xFF4E3251)
            CATEGORY_COSPLAY -> Color(0xFF3A355E)
            CATEGORY_ASIAN_PORN -> Color(0xFF2E3F5E)
            CATEGORY_MISC -> Color(0xFF3E394F)
            else -> Color(0xFF383247)
        }
    } else {
        when (category) {
            CATEGORY_DOUJINSHI -> Color(0xFFF3DDE0)
            CATEGORY_MANGA -> Color(0xFFF4E3D7)
            CATEGORY_NON_H -> Color(0xFFF2EAD2)
            CATEGORY_ARTIST_CG -> Color(0xFFF3DDE8)
            CATEGORY_GAME_CG -> Color(0xFFD8ECEF)
            CATEGORY_IMAGE_SET -> Color(0xFFDCEEE3)
            CATEGORY_WESTERN -> Color(0xFFEFDFF0)
            CATEGORY_COSPLAY -> Color(0xFFE2E0F5)
            CATEGORY_ASIAN_PORN -> Color(0xFFDCE6F5)
            CATEGORY_MISC -> Color(0xFFE6E3EE)
            else -> Color(0xFFE3E0EA)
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

    // 卡片分类底色统一返回 10 色低饱和莫兰迪 1:1 映射（保留 harmonize 参数向后兼容桌面端签名）
    @Composable
    fun categoryColor(category: Int, harmonize: Boolean = true): Color {
        val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
        return morandiBadgeColor(category, isDark)
    }

    // chip 文字取色（组合内）；规则见 useSurfaceForChipText
    @Composable
    fun categoryTextColor(chipColor: Color): Color = if (useSurfaceForChipText(chipColor, MiuixTheme.colorScheme.surface.luminance() < 0.5f)) {
        MiuixTheme.colorScheme.surface
    } else {
        MiuixTheme.colorScheme.onSurface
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

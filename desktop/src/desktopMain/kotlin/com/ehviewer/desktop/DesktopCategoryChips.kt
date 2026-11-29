package com.ehviewer.desktop

import androidx.compose.runtime.Composable
import com.ehviewer.core.database.client.CATEGORY_ARTIST_CG
import com.ehviewer.core.database.client.CATEGORY_ASIAN_PORN
import com.ehviewer.core.database.client.CATEGORY_COSPLAY
import com.ehviewer.core.database.client.CATEGORY_DOUJINSHI
import com.ehviewer.core.database.client.CATEGORY_GAME_CG
import com.ehviewer.core.database.client.CATEGORY_IMAGE_SET
import com.ehviewer.core.database.client.CATEGORY_MANGA
import com.ehviewer.core.database.client.CATEGORY_MISC
import com.ehviewer.core.database.client.CATEGORY_NON_H
import com.ehviewer.core.database.client.CATEGORY_WESTERN
import com.ehviewer.core.shell.list.CategoryChipSpec
import com.ehviewer.core.shell.list.GalleryItemVisuals
import dev.icerock.moko.resources.compose.stringResource

// 桌面在线搜索分类胶囊数据源：与移动端 3×3+2 排布、360° 10 色选中底色及语义线性小图标同源
object DesktopCategoryChips {

    private val orderedFlags = intArrayOf(
        CATEGORY_DOUJINSHI,
        CATEGORY_MANGA,
        CATEGORY_NON_H,
        CATEGORY_ARTIST_CG,
        CATEGORY_GAME_CG,
        CATEGORY_IMAGE_SET,
        CATEGORY_WESTERN,
        CATEGORY_COSPLAY,
        CATEGORY_ASIAN_PORN,
        CATEGORY_MISC,
    )

    @Composable
    fun specs(): List<CategoryChipSpec> = orderedFlags.map { flag ->
        CategoryChipSpec(
            flag = flag,
            label = stringResource(GalleryItemVisuals.categoryLabelRes(flag)),
            color = GalleryItemVisuals.filterSelectedColor(flag),
            icon = GalleryItemVisuals.categoryIcon(flag),
        )
    }
}

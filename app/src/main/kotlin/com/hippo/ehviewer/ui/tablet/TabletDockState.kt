package com.hippo.ehviewer.ui.tablet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ehviewer.core.ui.component.DropdownEntry
import com.ehviewer.core.ui.util.NavigationChrome
import com.ehviewer.core.ui.util.WindowLayout

/** 平板端统一布局判定（横竖屏均满足宽 ≥ 600dp 且高 ≥ 600dp，绝不影响手机竖屏与横屏手机）。 */
val WindowLayout.isTabletLayout: Boolean
    get() = navigationChrome == NavigationChrome.Rail

/** 平板端列表页顶部 M3E 呼吸留白高度（状态栏下方额外留白，遮罩下边缘严禁压盖首行卡片）。 */
val TabletTopBreathingSpace: Dp = 24.dp

/** 平板端竖向三段式悬浮坞固定水平宽度（导航胶囊与下方两颗圆钮严格同宽）。 */
val TabletDockWidth: Dp = 54.dp

/** 竖向三段式悬浮坞三段之间的垂直间距。 */
val TabletDockSegmentGap: Dp = 10.dp

/** 竖向三段式悬浮坞距屏幕左右边缘的舒适留白。 */
val TabletDockHorizontalMargin: Dp = 16.dp

/** 竖向三段式悬浮坞与展开态搜索区之间的水平间距。 */
val TabletDockSearchGap: Dp = 12.dp

/** 长按横向拖拽吸附至另一侧的位移阈值。 */
val TabletDockSnapThreshold: Dp = 84.dp

/** 平板端展开态搜索胶囊的固定宽度（不受上方导航项数量影响）。 */
val TabletSearchCapsuleWidth: Dp = 540.dp

/** 互斥面板快收动画时长（干脆退场，避免与另一面板展开打架）。 */
const val TABLET_PANEL_CLOSE_MS: Int = 130

/** 互斥面板正常从容展开动画时长。 */
const val TABLET_PANEL_OPEN_MS: Int = 260

/** 竖向悬浮坞与底部三段式多选栏共用的底部安全区外边距，保证两者底部基线水平齐平。 */
fun tabletDockBottomPadding(navBarBottomPadding: Dp): Dp = if (navBarBottomPadding != 0.dp) {
    12.dp + navBarBottomPadding
} else {
    20.dp
}

/**
 * 单个主列表页向平板竖向悬浮坞注册的页面级能力描述。
 */
data class TabletPageDockSpec(
    val ownerKey: String,
    val hasSearch: Boolean = true,
    val searchExpanded: Boolean = false,
    val onSetSearchExpanded: (Boolean) -> Unit = {},
    val moreMenuEntries: List<DropdownEntry> = emptyList(),
    val moreMenuCustomContent: (@Composable (onDismiss: () -> Unit) -> Unit)? = null,
) {
    val hasMoreMenu: Boolean
        get() = moreMenuCustomContent != null || moreMenuEntries.any { it.items.isNotEmpty() }
}

/**
 * 平板端竖向三段式悬浮坞的全局互斥协调器：
 * - 管理当前可见页注册的「更多菜单」与「搜索入口」；
 * - 强制保证「搜索胶囊」与「更多菜单」绝对互斥；
 * - 进入多选态或切换主 Tab 时一键收起所有弹层。
 */
object TabletDockController {
    private val registeredSpecs = mutableStateMapOf<String, TabletPageDockSpec>()
    private var activeOwnerKey by mutableStateOf<String?>(null)

    private var _moreMenuExpanded by mutableStateOf(false)
    val moreMenuExpanded: Boolean get() = _moreMenuExpanded

    val activeSpec: TabletPageDockSpec? by derivedStateOf {
        activeOwnerKey?.let { registeredSpecs[it] }
    }

    val isSearchExpanded: Boolean by derivedStateOf {
        activeSpec?.searchExpanded == true
    }

    fun register(spec: TabletPageDockSpec, visible: Boolean) {
        registeredSpecs[spec.ownerKey] = spec
        if (visible) {
            if (activeOwnerKey != spec.ownerKey) {
                _moreMenuExpanded = false
            }
            activeOwnerKey = spec.ownerKey
        } else if (activeOwnerKey == spec.ownerKey) {
            activeOwnerKey = null
            _moreMenuExpanded = false
        }
    }

    fun unregister(ownerKey: String) {
        registeredSpecs.remove(ownerKey)
        if (activeOwnerKey == ownerKey) {
            activeOwnerKey = null
            _moreMenuExpanded = false
        }
    }

    fun setMoreMenuExpanded(expanded: Boolean) {
        if (expanded) {
            // 点开更多菜单前，若搜索已展开则立即收起搜索态（触发 SearchFilterStore.persist()）
            activeSpec?.takeIf { it.searchExpanded }?.onSetSearchExpanded?.invoke(false)
            if (activeSpec?.hasMoreMenu == true) {
                _moreMenuExpanded = true
            }
        } else {
            _moreMenuExpanded = false
        }
    }

    fun toggleMoreMenu() {
        setMoreMenuExpanded(!_moreMenuExpanded)
    }

    fun toggleSearch() {
        val spec = activeSpec ?: return
        if (!spec.hasSearch) return
        if (spec.searchExpanded) {
            spec.onSetSearchExpanded(false)
        } else {
            // 点开搜索时，若更多菜单已开则立即收起
            if (_moreMenuExpanded) {
                _moreMenuExpanded = false
            }
            spec.onSetSearchExpanded(true)
        }
    }

    fun dismissAll() {
        _moreMenuExpanded = false
        activeSpec?.takeIf { it.searchExpanded }?.onSetSearchExpanded?.invoke(false)
    }
}

/**
 * 在列表页中声明式绑定平板竖向悬浮坞的页面配置；离屏或销毁时自动清理。
 */
@Composable
fun RegisterTabletDockSpec(
    visible: Boolean,
    spec: TabletPageDockSpec,
) {
    LaunchedEffect(visible, spec) {
        TabletDockController.register(spec, visible)
    }
    DisposableEffect(spec.ownerKey) {
        onDispose { TabletDockController.unregister(spec.ownerKey) }
    }
}

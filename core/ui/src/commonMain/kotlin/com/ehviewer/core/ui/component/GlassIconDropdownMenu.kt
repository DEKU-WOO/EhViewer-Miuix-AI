package com.ehviewer.core.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ehviewer.core.ui.liquid.guarded
import com.ehviewer.core.ui.theme.activeAccentColor
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassPopupAnchor
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassPopupVisuals
import top.yukonga.miuix.kmp.glass.GlassSecondaryPopup
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.ArrowRight
import top.yukonga.miuix.kmp.icon.basic.Check
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixIndication

data class DropdownItem(
    val text: String,
    val enabled: Boolean = true,
    val selected: Boolean = false,
    val onClick: () -> Unit = {},
    val icon: ImageVector? = null,
    val summary: String? = null,
    val children: List<DropdownItem>? = null,
    val onClickWithOffset: ((Offset) -> Unit)? = null,
)

data class DropdownEntry(
    val items: List<DropdownItem>,
)

@Composable
fun BoxScope.GlassIconDropdownMenu(
    show: Boolean,
    onDismissRequest: () -> Unit,
    anchor: GlassPopupAnchor,
    anchorContent: @Composable () -> Unit,
    entries: List<DropdownEntry>,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    sizing: GlassPopupSizing = GlassPopupSizing(),
    horizontalAlignment: Alignment.Horizontal = Alignment.End,
    visuals: GlassPopupVisuals = liquidGlassPopupVisuals(),
    compact: Boolean = false,
) {
    var activeSubmenuIndex by remember(show) { mutableStateOf<Int?>(null) }
    var primaryPanelBounds by remember(show) { mutableStateOf<Rect?>(null) }
    val rowBounds = remember(show) { mutableStateMapOf<Int, Rect>() }
    val flatItems = remember(entries) { entries.flatMap { it.items } }
    val subIdx = activeSubmenuIndex
    val subItems = subIdx?.let { flatItems.getOrNull(it)?.children }
    val submenuShown = show && !subItems.isNullOrEmpty()
    // 菜单可能位于可滚动容器（LazyColumn / verticalScroll）子项内，此时父级 maxHeight 为
    // Constraints.Infinity；用窗口高度作为上限兜底，避免测量出 Int.MAX_VALUE 触发尺寸越界崩溃。
    val maxPopupHeight = with(LocalDensity.current) {
        LocalWindowInfo.current.containerSize.height.toDp()
    }.takeIf { it > 0.dp } ?: 720.dp

    // 仅消费调用方显式传入的同级单向 backdrop，禁止回退读取祖先 LocalPopupBackdrop（避免在根级录制源内部自引用崩溃）
    val effectiveBackdrop = backdrop?.guarded()
    GlassTransformPopup(
        show = show,
        onDismissRequest = {
            activeSubmenuIndex = null
            onDismissRequest()
        },
        anchor = anchor,
        backdrop = effectiveBackdrop,
        anchorContent = {
            // 空锚点内容也保留非零测量尺寸，避免展开动画出现除零或 NaN 缩放。
            Box(modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 1.dp)) {
                anchorContent()
            }
        },
        modifier = modifier
            .heightIn(max = maxPopupHeight)
            .onGloballyPositioned { primaryPanelBounds = it.boundsInWindow() },
        stacked = submenuShown,
        sizing = sizing,
        horizontalAlignment = horizontalAlignment,
        visuals = visuals,
    ) {
        val hasAnyIcon = flatItems.any { it.icon != null }
        Column(modifier = Modifier.width(IntrinsicSize.Max)) {
            flatItems.forEachIndexed { index, item ->
                val hasChildren = !item.children.isNullOrEmpty()
                DropdownMenuItemRow(
                    item = item,
                    reserveIconSlot = hasAnyIcon,
                    hasChildren = hasChildren,
                    compact = compact,
                    modifier = Modifier.onGloballyPositioned { rowBounds[index] = it.boundsInWindow() },
                    onClick = {
                        if (hasChildren) {
                            activeSubmenuIndex = if (activeSubmenuIndex == index) null else index
                        } else {
                            item.onClick()
                            activeSubmenuIndex = null
                            onDismissRequest()
                        }
                    },
                )
            }
        }
    }

    val parentBounds = subIdx?.let { rowBounds[it] } ?: primaryPanelBounds
    if (submenuShown && subItems != null && parentBounds != null) {
        val hasAnySubIcon = subItems.any { it.icon != null }
        GlassSecondaryPopup(
            show = true,
            anchorBounds = parentBounds,
            onDismissRequest = { activeSubmenuIndex = null },
            backdrop = effectiveBackdrop,
            sizing = sizing,
            visuals = visuals,
        ) {
            Column(modifier = Modifier.width(IntrinsicSize.Max)) {
                subItems.forEachIndexed { subIndex, subItem ->
                    if (subIndex > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            color = MiuixTheme.colorScheme.outline.copy(alpha = 0.2f),
                        )
                    }
                    DropdownMenuItemRow(
                        item = subItem,
                        reserveIconSlot = hasAnySubIcon,
                        hasChildren = false,
                        compact = compact,
                        onClick = {
                            subItem.onClick()
                            activeSubmenuIndex = null
                            onDismissRequest()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DropdownMenuItemRow(
    item: DropdownItem,
    reserveIconSlot: Boolean,
    hasChildren: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val accentColor = activeAccentColor()
    var itemBounds by remember { mutableStateOf(Rect.Zero) }
    val textColor = when {
        !item.enabled -> MiuixTheme.colorScheme.disabledOnSurface
        item.selected -> accentColor
        else -> MiuixTheme.colorScheme.onSurface
    }
    val isMultiLine = item.summary != null
    val iconSlotSize = if (compact) 18.dp else 20.dp
    Row(
        modifier = modifier
            .onGloballyPositioned { itemBounds = it.boundsInRoot() }
            .fillMaxWidth()
            .widthIn(min = 168.dp)
            .defaultMinSize(minHeight = 46.dp)
            .clickable(
                enabled = item.enabled,
                role = Role.Button,
                indication = MiuixIndication(),
                interactionSource = null,
                onClick = {
                    item.onClickWithOffset?.invoke(itemBounds.center)
                    onClick()
                },
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = if (isMultiLine) Alignment.Top else Alignment.CenterVertically,
    ) {
        if (reserveIconSlot) {
            Box(
                modifier = Modifier
                    .size(iconSlotSize)
                    .then(if (isMultiLine) Modifier.padding(top = 2.dp) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                item.icon?.let { iconVector ->
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = if (item.enabled) accentColor else MiuixTheme.colorScheme.disabledOnSurface,
                        modifier = Modifier.size(iconSlotSize),
                    )
                }
            }
            Spacer(modifier = Modifier.width(if (compact) 8.dp else 10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            if (compact) {
                BasicText(
                    text = item.text,
                    style = MiuixTheme.textStyles.body2.copy(
                        color = textColor,
                        fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    text = item.text,
                    color = textColor,
                    fontSize = 15.sp,
                    fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            item.summary?.let { summary ->
                Text(
                    text = summary,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (item.selected) {
            Spacer(modifier = Modifier.width(10.dp))
            Icon(
                imageVector = MiuixIcons.Basic.Check,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp),
            )
        } else if (hasChildren) {
            Spacer(modifier = Modifier.width(10.dp))
            Icon(
                imageVector = MiuixIcons.Basic.ArrowRight,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

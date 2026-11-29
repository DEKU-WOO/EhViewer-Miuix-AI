package com.ehviewer.core.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ehviewer.core.ui.theme.activeAccentColor
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupVisuals
import top.yukonga.miuix.kmp.glass.GlassSecondaryPopup
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.ArrowRight
import top.yukonga.miuix.kmp.icon.basic.Check
import top.yukonga.miuix.kmp.overlay.CascadingPopupDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixIndication

sealed interface DropdownEntry

@Suppress("FunctionName")
fun DropdownEntry(items: List<DropdownItem>): List<DropdownItem> = items

@Composable
fun GlassIconDropdownMenu(
    show: Boolean,
    onDismissRequest: () -> Unit,
    anchor: Any? = null,
    anchorContent: (@Composable () -> Unit)? = null,
    entries: List<List<DropdownItem>>,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    visuals: GlassPopupVisuals = liquidGlassPopupVisuals(),
    offset: DpOffset = DpOffset.Zero,
    maxHeight: Dp? = null,
    insideMargin: PaddingValues = PaddingValues(vertical = 4.dp),
) {
    val flatItems = remember(entries) { entries.flatten() }
    Box(modifier = modifier) {
        GlassIconDropdownMenu(
            expanded = show,
            onDismissRequest = onDismissRequest,
            items = flatItems,
            backdrop = backdrop,
            visuals = visuals,
            offset = offset,
            maxHeight = maxHeight,
            insideMargin = insideMargin,
        )
    }
}

data class DropdownItem(
    val text: String,
    val enabled: Boolean = true,
    val selected: Boolean = false,
    val onClick: () -> Unit = {},
    val icon: ImageVector? = null,
    val summary: String? = null,
    val children: List<DropdownEntry>? = null,
) : DropdownEntry

@Composable
fun BoxScope.GlassIconDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    items: List<DropdownItem>,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    visuals: GlassPopupVisuals = liquidGlassPopupVisuals(),
    offset: DpOffset = DpOffset.Zero,
    maxHeight: Dp? = null,
    insideMargin: PaddingValues = PaddingValues(vertical = 4.dp),
) {
    var activeSubmenuIndex by remember(expanded) { mutableStateOf<Int?>(null) }
    var primaryPanelBounds by remember(expanded) { mutableStateOf<Rect?>(null) }
    val rowBounds = remember(expanded) { mutableStateMapOf<Int, Rect>() }

    GlassTransformPopup(
        show = expanded,
        onDismissRequest = {
            activeSubmenuIndex = null
            onDismissRequest()
        },
        backdrop = backdrop,
        modifier = modifier.onGloballyPositioned { primaryPanelBounds = it.boundsInWindow() },
        visuals = visuals,
        cornerRadius = GlassPopupDefaults.CornerRadius,
        offset = offset,
        maxHeight = maxHeight,
        insideMargin = insideMargin,
        transformOrigin = GlassMotion.transformBounds,
    ) {
        val hasAnyIcon = items.any { it.icon != null }
        Column(modifier = Modifier.width(IntrinsicSize.Max)) {
            items.forEachIndexed { index, item ->
                val hasChildren = !item.children.isNullOrEmpty()
                DropdownMenuItemRow(
                    item = item,
                    reserveIconSlot = hasAnyIcon,
                    hasChildren = hasChildren,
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

    val subIdx = activeSubmenuIndex
    val subEntries = subIdx?.let { items.getOrNull(it)?.children }
    val parentBounds = subIdx?.let { rowBounds[it] } ?: primaryPanelBounds
    if (expanded && subEntries != null && parentBounds != null) {
        val subItems = subEntries.filterIsInstance<DropdownItem>()
        val hasAnySubIcon = subItems.any { it.icon != null }
        GlassSecondaryPopup(
            show = true,
            parentBounds = parentBounds,
            onDismissRequest = { activeSubmenuIndex = null },
            backdrop = backdrop,
            visuals = visuals,
            cornerRadius = GlassPopupDefaults.CornerRadius,
            maxHeight = maxHeight,
            insideMargin = insideMargin,
            preferRight = CascadingPopupDefaults.PreferRight,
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
) {
    val accentColor = activeAccentColor()
    val textColor = when {
        !item.enabled -> MiuixTheme.colorScheme.disabledOnSurface
        item.selected -> accentColor
        else -> MiuixTheme.colorScheme.onSurface
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(min = 168.dp)
            .defaultMinSize(minHeight = 46.dp)
            .clickable(
                enabled = item.enabled,
                role = Role.Button,
                indication = MiuixIndication(),
                interactionSource = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (reserveIconSlot) {
            Box(
                modifier = Modifier.size(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                item.icon?.let { iconVector ->
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = if (item.enabled) accentColor else MiuixTheme.colorScheme.disabledOnSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.text,
                color = textColor,
                fontSize = 15.sp,
                fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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

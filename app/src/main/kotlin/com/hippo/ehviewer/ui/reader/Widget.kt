package com.hippo.ehviewer.ui.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.ehviewer.core.ui.component.LocalBackdrop
import com.ehviewer.core.ui.component.Slider
import com.ehviewer.core.ui.component.liquidGlassPopupVisuals
import com.ehviewer.core.ui.theme.DreamyPurplePalette
import com.ehviewer.core.ui.theme.activeAccentColor
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 阅读器毛玻璃弹窗内部卡片配色：柔和低不透明度自适应暮紫容器，区分层级且保留背景通透感。 */
@Composable
fun readerGlassCardColors(): CardColors {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val baseColor = if (isDark) {
        DreamyPurplePalette.DarkSurfaceContainerHigh
    } else {
        MiuixTheme.colorScheme.surfaceContainerHigh
    }
    return CardDefaults.defaultColors(
        color = baseColor.copy(alpha = if (isDark) 0.38f else 0.50f),
        contentColor = MiuixTheme.colorScheme.onSurface,
    )
}

@Composable
private fun ReaderSettingIconSlot(icon: ImageVector) {
    // 向上越过 startAction 的紧贴包装节点，以整行高度和标题首行中心计算偏移；
    // 单行项 offsetY == 0 保持居中，多行项精准对齐标题第一行。
    var offsetY by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val firstLineCenterPx = with(density) { 24.dp.toPx() }
    Box(
        modifier = Modifier
            .onGloballyPositioned { coordinates ->
                var rowCoords = coordinates.parentLayoutCoordinates
                while (rowCoords != null && rowCoords.size.height <= coordinates.size.height + 4) {
                    rowCoords = rowCoords.parentLayoutCoordinates
                }
                val rowHeightPx = rowCoords?.size?.height ?: return@onGloballyPositioned
                offsetY = (firstLineCenterPx - rowHeightPx / 2f).roundToInt().coerceAtMost(0)
            }
            .offset { IntOffset(0, offsetY) }
            .size(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = activeAccentColor(),
            modifier = Modifier.size(22.dp),
        )
    }
}

internal fun readerSettingStartAction(icon: ImageVector?): (@Composable () -> Unit)? = icon?.let { vector ->
    { ReaderSettingIconSlot(icon = vector) }
}

@Composable
fun SpinnerChoice(
    title: String,
    entries: Array<String>,
    values: List<Int>,
    field: MutableState<Int>,
    icon: ImageVector? = null,
) {
    var value by field
    val items = remember(entries) { entries.toList() }
    val selectedIndex = values.indexOf(value).coerceAtLeast(0)
    GlassDropdownPreference(
        title = title,
        items = items,
        selectedIndex = selectedIndex,
        backdrop = LocalBackdrop.current,
        visuals = liquidGlassPopupVisuals(),
        showValue = true,
        startAction = readerSettingStartAction(icon),
        onSelectedIndexChange = { index ->
            if (index in values.indices) {
                value = values[index]
            }
        },
    )
}

@Composable
fun SwitchChoice(
    title: String,
    field: MutableState<Boolean>,
    icon: ImageVector? = null,
) {
    SwitchPreference(
        checked = field.value,
        onCheckedChange = { field.value = it },
        title = title,
        startAction = readerSettingStartAction(icon),
    )
}

@Composable
fun SliderChoice(
    startSlot: @Composable () -> Unit,
    endSlot: @Composable () -> Unit,
    range: IntRange,
    field: MutableState<Int>,
) {
    var value by field
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        startSlot()
        Slider(
            value = value,
            onValueChange = { value = it },
            modifier = Modifier.weight(1f).padding(8.dp),
            valueRange = range,
        )
        endSlot()
    }
}

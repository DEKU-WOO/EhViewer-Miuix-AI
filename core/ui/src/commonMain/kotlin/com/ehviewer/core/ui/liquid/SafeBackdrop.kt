package com.ehviewer.core.ui.liquid

import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import top.yukonga.miuix.kmp.blur.Backdrop

/**
 * 是否运行在 Android 17+ (API 37+) 等对 RenderNode / SkiaDisplayList 递归深度与重入严格敏感的平台。
 */
expect fun isStrictRenderNodeRecursionPlatform(): Boolean

internal expect fun backdropRecordingStack(): MutableList<Any>

internal expect fun backdropDrawingStack(): MutableList<Any>

/**
 * Backdrop 录制与绘制的线程局部防重入守卫：
 * - 拦截同一 Backdrop 实例在自身录制或绘制期间的直接/间接重入；
 * - 在 Android 17+ 上额外阻止任意 Backdrop 录制阶段内部再次触发嵌套 Backdrop 采样，
 *   从机制上杜绝 `RenderNode::prepareTreeImpl` / `SkiaDisplayList::prepareListAndChildren` 栈溢出。
 */
object BackdropReentryGuard {

    private const val MAX_RECORDING_DEPTH = 2
    private const val MAX_TOTAL_DEPTH = 4

    fun isRecording(target: Any?): Boolean = containsIdentity(backdropRecordingStack(), target)

    fun isDrawing(target: Any?): Boolean = containsIdentity(backdropDrawingStack(), target)

    fun isActive(target: Any?): Boolean = isRecording(target) || isDrawing(target)

    fun isRecordingAny(): Boolean = backdropRecordingStack().isNotEmpty()

    fun withRecording(target: Any?, block: () -> Unit) {
        if (target == null) {
            block()
            return
        }
        val stack = backdropRecordingStack()
        if (containsIdentity(stack, target) || stack.size >= MAX_RECORDING_DEPTH) return
        stack.add(target)
        try {
            block()
        } finally {
            if (stack.isNotEmpty()) {
                stack.removeAt(stack.lastIndex)
            }
        }
    }

    fun withDrawing(target: Any?, block: () -> Unit) {
        if (target == null) {
            block()
            return
        }
        // 拦截同一 Backdrop 实例在录制或绘制期间的重入（防止 RenderNode 自引用环路），
        // 同时放行多个独立消费方按顺序单向读取同一个已录制完成的 Backdrop。
        if (isRecording(target)) return
        val stack = backdropDrawingStack()
        if (containsIdentity(stack, target) || backdropRecordingStack().size + stack.size >= MAX_TOTAL_DEPTH) return
        stack.add(target)
        try {
            block()
        } finally {
            if (stack.isNotEmpty()) {
                stack.removeAt(stack.lastIndex)
            }
        }
    }

    fun containsIdentity(stack: List<Any>, target: Any?): Boolean {
        if (target == null) return false
        for (i in 0 until stack.size) {
            if (stack[i] === target) return true
        }
        return false
    }
}

/**
 * 带有重入检测保护的 [Backdrop] 包装器。
 */
@Stable
class SafeBackdrop(
    val delegate: Backdrop,
) : Backdrop {

    override val isCoordinatesDependent: Boolean
        get() = delegate.isCoordinatesDependent

    override val offsetResidualX: Float
        get() = delegate.offsetResidualX

    override val offsetResidualY: Float
        get() = delegate.offsetResidualY

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
        downscaleFactor: Float,
    ) {
        BackdropReentryGuard.withDrawing(delegate) {
            with(delegate) {
                drawBackdrop(density, coordinates, layerBlock, downscaleFactor)
            }
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SafeBackdrop) return false
        return delegate == other.delegate
    }

    override fun hashCode(): Int = delegate.hashCode()
}

fun Backdrop.guarded(): Backdrop = if (this is SafeBackdrop) this else SafeBackdrop(this)

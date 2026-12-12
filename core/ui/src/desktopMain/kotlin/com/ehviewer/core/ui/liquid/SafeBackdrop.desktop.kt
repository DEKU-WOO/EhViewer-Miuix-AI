package com.ehviewer.core.ui.liquid

actual fun isStrictRenderNodeRecursionPlatform(): Boolean = false

private val recordingStackLocal = object : ThreadLocal<MutableList<Any>>() {
    override fun initialValue(): MutableList<Any> = ArrayList(4)
}

private val drawingStackLocal = object : ThreadLocal<MutableList<Any>>() {
    override fun initialValue(): MutableList<Any> = ArrayList(4)
}

internal actual fun backdropRecordingStack(): MutableList<Any> = recordingStackLocal.get()!!

internal actual fun backdropDrawingStack(): MutableList<Any> = drawingStackLocal.get()!!

package com.hippo.ehviewer.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.navigation.NavBackStackEntry
import com.ehviewer.core.ui.util.ProvideVectorPainterCache
import com.ehviewer.core.ui.util.SHARED_THUMB_DURATION_MS
import com.ehviewer.core.ui.util.SHARED_THUMB_SHRINK_DURATION_MS
import com.ehviewer.core.ui.util.SharedThumbEasing
import com.ehviewer.core.ui.util.SharedThumbShrinkEasing
import com.hippo.ehviewer.Settings
import com.hippo.ehviewer.collectAsState
import com.hippo.ehviewer.ui.destinations.GalleryDetailScreenDestination
import com.hippo.ehviewer.ui.theme.EhTheme
import com.hippo.ehviewer.ui.theme.resolveUseDarkTheme
import com.hippo.ehviewer.ui.tools.DialogState
import com.hippo.ehviewer.ui.tools.LocalGlobalDialogState
import com.ramcosta.composedestinations.animations.NavHostAnimatedDestinationStyle
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.flow.first
import soup.compose.material.motion.animation.materialSharedAxisXIn
import soup.compose.material.motion.animation.materialSharedAxisXOut
import soup.compose.material.motion.animation.rememberSlideDistance

@PublishedApi
internal val ThemeRevealEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@PublishedApi
internal val ThemeRevealRimColor = Color(0xFFDCC7FF)

@Stable
class ThemeRevealController(private val captureEnabled: Boolean = true) {
    @PublishedApi
    internal var isCapturing by mutableStateOf(false)

    @PublishedApi
    internal var revealBitmap by mutableStateOf<ImageBitmap?>(null)

    @PublishedApi
    internal var revealCenter by mutableStateOf(Offset.Zero)

    val revealProgress = Animatable(0f)

    @PublishedApi
    internal var pendingApply: (() -> Unit)? = null

    fun switchThemeWithReveal(center: Offset, applyTheme: () -> Unit) {
        if (!captureEnabled || isCapturing || revealBitmap != null) {
            applyTheme()
            return
        }
        revealCenter = center
        pendingApply = applyTheme
        isCapturing = true
    }
}

val LocalThemeRevealController = compositionLocalOf { ThemeRevealController(captureEnabled = false) }

inline fun ComponentActivity.setMiuixContent(crossinline content: @Composable DialogState.() -> Unit) = setContent {
    // 应用内深色设置（theme_2：-1 跟随系统 / 1 浅色 / 2 深色）实时驱动主题，
    // Android 12+ 不经 AppCompatDelegate，必须在此显式解析
    val theme by Settings.theme.collectAsState()
    val useDarkTheme = resolveUseDarkTheme(theme, isSystemInDarkTheme())
    val revealController = remember { ThemeRevealController() }
    val revealGraphicsLayer = rememberGraphicsLayer()

    SideEffect {
        if (revealController.revealBitmap == null) {
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !useDarkTheme
                isAppearanceLightNavigationBars = !useDarkTheme
            }
        }
    }
    LaunchedEffect(useDarkTheme, revealController) {
        if (revealController.revealBitmap != null) {
            snapshotFlow { revealController.revealProgress.value }.first { it > 0.35f }
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !useDarkTheme
                isAppearanceLightNavigationBars = !useDarkTheme
            }
        }
    }
    LaunchedEffect(revealController.isCapturing) {
        if (!revealController.isCapturing) return@LaunchedEffect
        withFrameNanos { }
        val captured = runCatching { revealGraphicsLayer.toImageBitmap() }.getOrNull()
        revealController.revealProgress.snapTo(0f)
        revealController.revealBitmap = captured
        revealController.isCapturing = false
        val applyTheme = revealController.pendingApply
        revealController.pendingApply = null
        applyTheme?.invoke()
    }
    val activeRevealBitmap = revealController.revealBitmap
    LaunchedEffect(activeRevealBitmap) {
        if (activeRevealBitmap == null) return@LaunchedEffect
        try {
            revealController.revealProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, easing = ThemeRevealEasing),
            )
        } finally {
            if (revealController.revealBitmap === activeRevealBitmap) {
                revealController.revealBitmap = null
            }
        }
    }

    CompositionLocalProvider(LocalThemeRevealController provides revealController) {
        EhTheme(useDarkTheme = useDarkTheme) {
            ProvideVectorPainterCache {
                val dialogState = remember { DialogState() }
                CompositionLocalProvider(LocalGlobalDialogState provides dialogState) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithContent {
                                if (revealController.isCapturing) {
                                    revealGraphicsLayer.record {
                                        this@drawWithContent.drawContent()
                                    }
                                    drawLayer(revealGraphicsLayer)
                                } else {
                                    drawContent()
                                }
                            },
                    ) {
                        content(dialogState)
                        activeRevealBitmap?.let { bitmap ->
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val progress = revealController.revealProgress.value
                                val center = revealController.revealCenter
                                val maxX = maxOf(abs(center.x), abs(size.width - center.x))
                                val maxY = maxOf(abs(center.y), abs(size.height - center.y))
                                val maxRadius = sqrt(maxX * maxX + maxY * maxY)
                                val currentRadius = maxRadius * progress
                                val outsideCircle = Path().apply {
                                    val screen = Path().apply { addRect(Rect(Offset.Zero, size)) }
                                    val circle = Path().apply { addOval(Rect(center, currentRadius)) }
                                    op(screen, circle, PathOperation.Difference)
                                }
                                clipPath(outsideCircle) {
                                    drawImage(bitmap)
                                }
                                if (currentRadius > 0f && progress < 1f) {
                                    drawCircle(
                                        color = ThemeRevealRimColor.copy(alpha = 0.24f * (1f - progress * 0.5f)),
                                        center = center,
                                        radius = currentRadius,
                                        style = Stroke(width = 1.5.dp.toPx()),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private typealias Ty = AnimatedContentTransitionScope<NavBackStackEntry>

private val DetailEnterFloatSpec = tween<Float>(
    durationMillis = SHARED_THUMB_DURATION_MS,
    easing = SharedThumbEasing,
)

private val DetailPopFloatSpec = tween<Float>(
    durationMillis = SHARED_THUMB_SHRINK_DURATION_MS,
    easing = SharedThumbShrinkEasing,
)

@Composable
fun rememberEhNavAnim(): NavHostAnimatedDestinationStyle {
    val slideDistance = rememberSlideDistance()
    return remember(slideDistance) {
        object : NavHostAnimatedDestinationStyle() {
            override val enterTransition: Ty.() -> EnterTransition = {
                if (targetState.destination.route == GalleryDetailScreenDestination.route) {
                    fadeIn(animationSpec = DetailEnterFloatSpec) +
                        scaleIn(initialScale = 0.94f, animationSpec = DetailEnterFloatSpec) +
                        slideInHorizontally(
                            animationSpec = tween(
                                durationMillis = SHARED_THUMB_DURATION_MS,
                                easing = SharedThumbEasing,
                            ),
                        ) { (it * 0.06f).toInt() }
                } else {
                    materialSharedAxisXIn(true, slideDistance)
                }
            }

            override val exitTransition: Ty.() -> ExitTransition = {
                if (targetState.destination.route == GalleryDetailScreenDestination.route) {
                    fadeOut(animationSpec = DetailEnterFloatSpec) +
                        scaleOut(targetScale = 0.96f, animationSpec = DetailEnterFloatSpec)
                } else {
                    materialSharedAxisXOut(true, slideDistance)
                }
            }

            override val popEnterTransition: Ty.() -> EnterTransition = {
                if (initialState.destination.route == GalleryDetailScreenDestination.route) {
                    fadeIn(animationSpec = DetailPopFloatSpec) +
                        scaleIn(initialScale = 0.96f, animationSpec = DetailPopFloatSpec)
                } else {
                    materialSharedAxisXIn(false, slideDistance)
                }
            }

            override val popExitTransition: Ty.() -> ExitTransition = {
                if (initialState.destination.route == GalleryDetailScreenDestination.route) {
                    fadeOut(animationSpec = DetailPopFloatSpec) +
                        scaleOut(targetScale = 0.94f, animationSpec = DetailPopFloatSpec) +
                        slideOutHorizontally(
                            animationSpec = tween(
                                durationMillis = SHARED_THUMB_SHRINK_DURATION_MS,
                                easing = SharedThumbShrinkEasing,
                            ),
                        ) { (it * 0.06f).toInt() }
                } else {
                    materialSharedAxisXOut(false, slideDistance)
                }
            }
        }
    }
}

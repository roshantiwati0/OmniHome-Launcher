package com.omnihome.launcher.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.IconShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Tracks live root-coordinate bounds of visible launchable icons across all styles,
 * drawers, folders, and panels without triggering recomposition.
 */
class IconBoundsTracker {
    private class Entry(val key: String, var rect: Rect)

    private val entries = ConcurrentHashMap<Any, Entry>()

    @Volatile
    var viewportWidth: Float = 0f

    @Volatile
    var viewportHeight: Float = 0f

    fun update(token: Any, key: String, rect: Rect) {
        if (rect.width <= 2f || rect.height <= 2f) return
        entries[token] = Entry(key, rect)
    }

    fun remove(token: Any) {
        entries.remove(token)
    }

    /** Returns the on-screen bounds for [key], or null if not currently on the visible viewport. */
    fun visibleBoundsFor(key: String): Rect? {
        if (key.isBlank()) return null
        val w = viewportWidth
        val h = viewportHeight
        if (w <= 0f || h <= 0f) return null
        for (entry in entries.values) {
            if (entry.key != key) continue
            val r = entry.rect
            if (r.width <= 4f || r.height <= 4f) continue
            if (r.center.x in 0f..w && r.center.y in 0f..h) {
                return r
            }
        }
        return null
    }
}

val LocalIconBoundsTracker = staticCompositionLocalOf<IconBoundsTracker?> { null }

/** Registers a composable's exact root bounds in [IconBoundsTracker] while attached. */
@Composable
fun Modifier.trackIconBounds(appKey: String?): Modifier {
    val tracker = LocalIconBoundsTracker.current ?: return this
    if (appKey.isNullOrBlank()) return this
    val token = remember(appKey) { Any() }
    DisposableEffect(tracker, token) {
        onDispose { tracker.remove(token) }
    }
    return this.onGloballyPositioned { coords ->
        if (coords.isAttached) {
            tracker.update(token, appKey, coords.boundsInRoot())
        }
    }
}

/** Extracts and caches each app icon's dominant card color using Palette. */
object AppIconColorCache {
    private val cache = ConcurrentHashMap<String, Color>()

    suspend fun prewarm(apps: List<AppEntry>) = withContext(Dispatchers.Default) {
        for (app in apps) {
            if (!cache.containsKey(app.key) && app.icon != null) {
                extractAndStore(app.key, app.icon)
            }
        }
    }

    fun colorFor(app: AppEntry?, isLightTheme: Boolean): Color {
        val fallback = if (isLightTheme) Color(0xFFF4F6FA) else Color(0xFF151822)
        if (app == null) return fallback
        cache[app.key]?.let { return it }
        val bmp = app.icon ?: return fallback
        return extractAndStore(app.key, bmp) ?: fallback
    }

    private fun extractAndStore(key: String, image: ImageBitmap): Color? {
        val extracted = runCatching {
            val bmp: Bitmap = image.asAndroidBitmap()
            val palette = Palette.from(bmp)
                .clearFilters()
                .maximumColorCount(16)
                .generate()
            val rgb = palette.dominantSwatch?.rgb
                ?: palette.vibrantSwatch?.rgb
                ?: palette.lightVibrantSwatch?.rgb
                ?: palette.mutedSwatch?.rgb
                ?: palette.lightMutedSwatch?.rgb
                ?: palette.darkVibrantSwatch?.rgb
                ?: palette.darkMutedSwatch?.rgb
            rgb?.let { Color(it) }
        }.getOrNull()
        if (extracted != null) {
            cache[key] = extracted
        }
        return extracted
    }
}

/**
 * Snapshot-backed transform values read only inside `Modifier.graphicsLayer`
 * so the desktop tree never recomposes during 120 Hz open/close animations.
 */
@Stable
class HomeMotionDriver {
    var scale by mutableFloatStateOf(1f)
    var alpha by mutableFloatStateOf(1f)
    var offsetY by mutableFloatStateOf(0f)
    var pivotX by mutableFloatStateOf(0.5f)
    var pivotY by mutableFloatStateOf(0.5f)

    fun reset() {
        scale = 1f
        alpha = 1f
        offsetY = 0f
        pivotX = 0.5f
        pivotY = 0.5f
    }

    fun applyCardProgress(progress: Float) {
        val p = progress.coerceIn(0f, 1f)
        // the home stays still: scaling it redraws every glass panel each frame; the card + dim carry the motion
        scale = 1f
        // keep the home fully opaque: fading the whole screen forces an extra full-screen layer every frame
        alpha = 1f
        offsetY = 0f
        pivotX = 0.5f
        pivotY = 0.5f
    }
}

data class AppLaunchAnimSession(
    val appKey: String,
    val packageName: String,
    val appIcon: ImageBitmap?,
    val cardColor: Color,
    val startBounds: Rect,
    val iconCornerFraction: Float,
    val isOpening: Boolean,
    val token: Long,
    val speedScale: Float = 1f,
    val reduceMotion: Boolean = false
)

fun iconShapeCornerFraction(shape: IconShape): Float = when (shape) {
    IconShape.SQUIRCLE -> 0.25f
    IconShape.CIRCLE -> 0.50f
    IconShape.ROUNDED -> 0.225f
    IconShape.TEARDROP -> 0.36f
    IconShape.SQUARE -> 0.04f
}

private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/**
 * Full-screen overlay drawn at top z-order that expands a rounded app-colored card
 * out of the tapped icon on open, and shrinks it back into the icon on close.
 * Uses `drawBehind` and `graphicsLayer` so animations stay locked at 120 Hz without recomposing.
 */
@Composable
fun AppLaunchAnimatorOverlay(
    session: AppLaunchAnimSession?,
    tracker: IconBoundsTracker,
    onTriggerLaunch: () -> Unit,
    onHiddenKeyChange: (String?) -> Unit,
    onHomeProgress: (Float) -> Unit,
    onCloseLanded: (String) -> Unit,
    onFinished: () -> Unit
) {
    if (session == null) return
    val density = LocalDensity.current
    var rootSize by remember {
        mutableStateOf(
            if (tracker.viewportWidth > 0f && tracker.viewportHeight > 0f) {
                IntSize(tracker.viewportWidth.toInt(), tracker.viewportHeight.toInt())
            } else {
                IntSize.Zero
            }
        )
    }
    val wPx = rootSize.width.toFloat().coerceAtLeast(1f)
    val hPx = rootSize.height.toFloat().coerceAtLeast(1f)
    val screenCornerPx = with(density) { 40.dp.toPx() }
    val iconDrawDp = 64.dp
    val iconDrawPx = with(density) { iconDrawDp.toPx() }
    val fallbackCardPx = with(density) { 72.dp.toPx() }
    val noTargetCenterPx = with(density) { 92.dp.toPx() }
    val noTargetCornerPx = with(density) { 26.dp.toPx() }

    val targetRect = remember(session.token, session.isOpening, rootSize) {
        if (session.isOpening) {
            if (session.startBounds.width > 4f && session.startBounds.height > 4f) {
                session.startBounds
            } else {
                val cx = wPx * 0.5f
                val cy = hPx * 0.5f
                Rect(
                    cx - fallbackCardPx * 0.5f,
                    cy - fallbackCardPx * 0.5f,
                    cx + fallbackCardPx * 0.5f,
                    cy + fallbackCardPx * 0.5f
                )
            }
        } else {
            tracker.visibleBoundsFor(session.appKey) ?: Rect.Zero
        }
    }
    val hasVisibleTarget = if (session.isOpening) true else (targetRect.width > 4f && targetRect.height > 4f)
    val effectiveBounds = remember(targetRect, hasVisibleTarget, rootSize) {
        if (hasVisibleTarget) {
            targetRect
        } else {
            val cx = wPx * 0.5f
            val cy = hPx * 0.5f
            Rect(
                cx - noTargetCenterPx * 0.5f,
                cy - noTargetCenterPx * 0.5f,
                cx + noTargetCenterPx * 0.5f,
                cy + noTargetCenterPx * 0.5f
            )
        }
    }

    val anim = remember(session.token, session.isOpening) {
        Animatable(if (session.isOpening) 0f else 1f)
    }

    LaunchedEffect(session.token, session.isOpening) {
        if (session.isOpening) {
            val hasSource = session.startBounds.width > 4f && session.startBounds.height > 4f
            onHiddenKeyChange(if (hasSource) session.appKey else null)
            onHomeProgress(0f)
            var launchFired = false
            val scale = session.speedScale.coerceIn(0.5f, 2f)
            val spec = if (session.reduceMotion) {
                tween<Float>(durationMillis = 70)
            } else {
                spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = (640f / (scale * scale)).coerceIn(120f, 3200f),
                    visibilityThreshold = 0.002f
                )
            }
            anim.animateTo(1f, spec) {
                onHomeProgress(value)
                if (!launchFired) {
                    // start the app on the very first frame: the start call blocks the UI thread, better before the card is moving fast
                    launchFired = true
                    onTriggerLaunch()
                }
            }
            if (!launchFired) {
                onTriggerLaunch()
            }
            onHiddenKeyChange(null)
        } else {
            onHiddenKeyChange(if (hasVisibleTarget) session.appKey else null)
            onHomeProgress(1f)
            val scale = session.speedScale.coerceIn(0.5f, 2f)
            val spec = if (session.reduceMotion) {
                tween<Float>(durationMillis = 70)
            } else {
                spring(
                    dampingRatio = 0.96f,
                    stiffness = (430f / (scale * scale)).coerceIn(90f, 2400f),
                    visibilityThreshold = 0.002f
                )
            }
            var landedShown = false
            anim.animateTo(0f, spec) {
                onHomeProgress(value)
                if (!landedShown && hasVisibleTarget && value <= 0.04f) {
                    landedShown = true
                    onHiddenKeyChange(null)
                    onCloseLanded(session.appKey)
                }
            }
            onHiddenKeyChange(null)
            if (hasVisibleTarget && !landedShown) {
                onCloseLanded(session.appKey)
            }
            onHomeProgress(0f)
            onFinished()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { rootSize = it }
            .drawBehind {
                if (size.width <= 1f || size.height <= 1f) return@drawBehind
                val p = anim.value.coerceIn(0f, 1f)
                val fullW = size.width
                val fullH = size.height
                val smallRect = effectiveBounds
                val startCorner = if (hasVisibleTarget) {
                    smallRect.width * session.iconCornerFraction
                } else {
                    noTargetCornerPx
                }

                val left = lerpF(smallRect.left, 0f, p)
                val top = lerpF(smallRect.top, 0f, p)
                val right = lerpF(smallRect.right, fullW, p)
                val bottom = lerpF(smallRect.bottom, fullH, p)
                val corner = lerpF(startCorner, screenCornerPx, p)

                // cheap dim of the home behind the card (instead of fading the whole home layer)
                drawRect(color = Color.Black, alpha = 0.28f * p)

                val cardAlpha = when {
                    session.isOpening -> 1f // solid card, like the reference
                    hasVisibleTarget -> if (p < 0.08f) (p / 0.08f).coerceIn(0f, 1f) else 1f
                    else -> (p * 1.25f).coerceIn(0f, 1f)
                }

                drawRoundRect(
                    color = session.cardColor,
                    topLeft = Offset(left, top),
                    size = Size((right - left).coerceAtLeast(1f), (bottom - top).coerceAtLeast(1f)),
                    cornerRadius = CornerRadius(corner, corner),
                    alpha = cardAlpha
                )
            }
    ) {
        val bmp = session.appIcon
        if (bmp != null) {
            val iconShape = RoundedCornerShape((session.iconCornerFraction * 100f).toInt().coerceIn(4, 50))
            Image(
                bitmap = bmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(iconDrawDp)
                    .graphicsLayer {
                        val p = anim.value.coerceIn(0f, 1f)
                        val smallRect = effectiveBounds
                        val left = lerpF(smallRect.left, 0f, p)
                        val top = lerpF(smallRect.top, 0f, p)
                        val right = lerpF(smallRect.right, wPx, p)
                        val bottom = lerpF(smallRect.bottom, hPx, p)
                        val cx = (left + right) * 0.5f
                        val cy = (top + bottom) * 0.5f

                        val smallScale = (smallRect.width / iconDrawPx).coerceIn(0.45f, 1.35f)
                        val targetScale = lerpF(smallScale, 1.0f, p)
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                        translationX = cx - iconDrawPx * 0.5f
                        translationY = cy - iconDrawPx * 0.5f
                        scaleX = targetScale
                        scaleY = targetScale
                        alpha = when {
                            session.isOpening -> (1f - p * 1.55f).coerceIn(0f, 1f)
                            hasVisibleTarget -> ((1f - p) * 2.1f).coerceIn(0f, 1f)
                            else -> (p * 0.85f).coerceIn(0f, 1f)
                        }
                    }
                    .clip(iconShape)
            )
        }
    }
}

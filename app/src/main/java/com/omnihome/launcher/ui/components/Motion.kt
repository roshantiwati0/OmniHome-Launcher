package com.omnihome.launcher.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import kotlinx.serialization.Serializable

@Serializable
enum class HapticsLevel(val title: String) {
    OFF("Off"),
    LIGHT("Light"),
    STRONG("Strong")
}

@Serializable
enum class AppLaunchAnimStyle(val title: String) {
    ICON_ZOOM("Icon zoom — like the reference"),
    SPRING_ZOOM("Spring Zoom"),
    IOS_ZOOM("iOS Zoom"),
    CLIP_REVEAL("Clip Reveal"),
    SCALE_UP("Scale Up"),
    ZOOM("Zoom"),
    SLIDE_UP("Slide Up"),
    FADE("Fade"),
    NONE("None");

    fun usesSourceBounds(): Boolean =
        this == SPRING_ZOOM || this == SCALE_UP || this == CLIP_REVEAL
}

@Serializable
enum class AppCloseAnimStyle(val title: String) {
    ICON_ZOOM("Icon zoom — like the reference"),
    ZOOM_IN("Zoom in"),
    FADE("Fade"),
    SLIDE_DOWN("Slide down"),
    NONE("None")
}

data class AppLaunchTransitionState(
    val appKey: String = "",
    val anchorX: Float = 0.5f,
    val anchorY: Float = 0.5f,
    val isOpening: Boolean = true,
    val token: Long = 0L
)

@Serializable
data class MotionConfig(
    /** 0.5 = fast, 1.0 = normal, 2.0 = slow. */
    val speedScale: Float = 1f,
    val reduceMotion: Boolean = false,
    val hapticsLevel: HapticsLevel = HapticsLevel.LIGHT,
    val appLaunchAnim: AppLaunchAnimStyle = AppLaunchAnimStyle.ICON_ZOOM,
    val appCloseAnim: AppCloseAnimStyle = AppCloseAnimStyle.ICON_ZOOM
) {
    fun <T> spatialSpring(
        stiffness: Float = OmniMotion.WORKBENCH_STIFFNESS,
        damping: Float = OmniMotion.WORKBENCH_DAMPING,
        visibilityThreshold: T? = null
    ): FiniteAnimationSpec<T> {
        if (reduceMotion) return tween(durationMillis = 70)
        val scale = speedScale.coerceIn(0.5f, 2f)
        val scaledStiffness = (stiffness / (scale * scale)).coerceIn(80f, 4000f)
        return spring(
            dampingRatio = damping.coerceIn(0.45f, 1.2f),
            stiffness = scaledStiffness,
            visibilityThreshold = visibilityThreshold
        )
    }
}

enum class OmniHapticKind { TAP, LONG_PRESS, SNAP, LETTER, SUCCESS }

/**
 * Shared spring presets and haptic helpers tuned for 120 Hz displays.
 * All springs are interruptible and respect the user's animation speed and reduce-motion setting.
 */
object OmniMotion {
    const val ICON_PRESS_STIFFNESS = 950f
    const val ICON_PRESS_DAMPING = 0.68f

    const val FOLDER_STIFFNESS = 460f
    const val FOLDER_DAMPING = 0.78f

    const val MENU_STIFFNESS = 560f
    const val MENU_DAMPING = 0.75f

    const val SHEET_STIFFNESS = 420f
    const val SHEET_DAMPING = 0.85f

    const val WORKBENCH_STIFFNESS = 380f
    const val WORKBENCH_DAMPING = 0.82f

    const val PAGE_STIFFNESS = 400f
    const val PAGE_DAMPING = 0.88f

    fun <T> spec(
        config: MotionConfig,
        stiffness: Float = SHEET_STIFFNESS,
        damping: Float = SHEET_DAMPING,
        visibilityThreshold: T? = null
    ): FiniteAnimationSpec<T> {
        if (config.reduceMotion) {
            return tween(durationMillis = 70)
        }
        val scale = config.speedScale.coerceIn(0.5f, 2f)
        val scaledStiffness = (stiffness / (scale * scale)).coerceIn(80f, 4000f)
        return spring(
            dampingRatio = damping.coerceIn(0.45f, 1.2f),
            stiffness = scaledStiffness,
            visibilityThreshold = visibilityThreshold
        )
    }

    fun <T> snappy(config: MotionConfig): FiniteAnimationSpec<T> =
        spec(config, stiffness = ICON_PRESS_STIFFNESS, damping = ICON_PRESS_DAMPING)

    fun <T> fluid(config: MotionConfig): FiniteAnimationSpec<T> =
        spec(config, stiffness = FOLDER_STIFFNESS, damping = FOLDER_DAMPING)

    fun <T> sheet(config: MotionConfig): FiniteAnimationSpec<T> =
        spec(config, stiffness = SHEET_STIFFNESS, damping = SHEET_DAMPING)

    fun <T> menu(config: MotionConfig): FiniteAnimationSpec<T> =
        spec(config, stiffness = MENU_STIFFNESS, damping = MENU_DAMPING)

    fun durationMs(config: MotionConfig, baseMs: Int): Int {
        if (config.reduceMotion) return 60
        return (baseMs * config.speedScale.coerceIn(0.5f, 2f)).toInt().coerceIn(50, 1200)
    }
}

val LocalOmniMotion = staticCompositionLocalOf { MotionConfig() }
val LocalOmniPulsingAppKey = staticCompositionLocalOf<String?> { null }
val LocalOmniHiddenAppKey = staticCompositionLocalOf<String?> { null }

/**
 * Which icon is hidden under the open/close card and which one pulses after landing.
 * One holder object is provided once; icons read it inside draw/derived state, so a change
 * redraws only the one icon involved instead of recomposing the whole home screen.
 */
@androidx.compose.runtime.Stable
class LaunchIconKeys {
    var hidden by androidx.compose.runtime.mutableStateOf<String?>(null)
    var pulsing by androidx.compose.runtime.mutableStateOf<String?>(null)
}

val LocalLaunchIconKeys = staticCompositionLocalOf { LaunchIconKeys() }

/** Hides the icon under the launch card and plays the small landing pulse, without recomposing other icons. */
@Composable
fun Modifier.launchIconEffects(appKey: String?): Modifier {
    val keys = LocalLaunchIconKeys.current
    val isPulsing by androidx.compose.runtime.remember(appKey, keys) {
        androidx.compose.runtime.derivedStateOf { appKey != null && keys.pulsing == appKey }
    }
    val pulse = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isPulsing) 1.06f else 1f,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.56f, stiffness = 560f),
        label = "icon_return_pulse"
    )
    return this.graphicsLayer {
        val s = pulse.value
        scaleX = s
        scaleY = s
        alpha = if (appKey != null && keys.hidden == appKey) 0f else 1f
    }
}

fun performOmniHaptic(
    haptics: HapticFeedback,
    view: View,
    level: HapticsLevel,
    kind: OmniHapticKind
) {
    if (level == HapticsLevel.OFF) return
    runCatching {
        when (level) {
            HapticsLevel.OFF -> Unit
            HapticsLevel.LIGHT -> when (kind) {
                OmniHapticKind.TAP, OmniHapticKind.SNAP ->
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                OmniHapticKind.LONG_PRESS ->
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                OmniHapticKind.LETTER ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                OmniHapticKind.SUCCESS ->
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
            HapticsLevel.STRONG -> when (kind) {
                OmniHapticKind.TAP ->
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                OmniHapticKind.SNAP ->
                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                OmniHapticKind.LONG_PRESS, OmniHapticKind.LETTER ->
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                OmniHapticKind.SUCCESS -> {
                    val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        HapticFeedbackConstants.CONFIRM
                    } else {
                        HapticFeedbackConstants.LONG_PRESS
                    }
                    view.performHapticFeedback(code)
                }
            }
        }
    }
}

@Composable
fun rememberOmniHaptic(): (OmniHapticKind) -> Unit {
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    val motion = LocalOmniMotion.current
    return { kind -> performOmniHaptic(haptics, view, motion.hapticsLevel, kind) }
}
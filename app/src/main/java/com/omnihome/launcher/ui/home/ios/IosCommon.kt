package com.omnihome.launcher.ui.home.ios

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.view.WindowManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.omnihome.launcher.data.model.IosAppearance
import com.omnihome.launcher.data.model.IosOptions
import kotlinx.coroutines.delay

/** Colours of the iOS panels for the light or the dark appearance. */
class IosPalette(
    val dark: Boolean,
    val scrim: Color,
    val card: Color,
    val tile: Color,
    val text: Color,
    val textDim: Color,
    val stroke: Color,
    val sheet: Color
)

private val DarkPalette = IosPalette(
    dark = true,
    scrim = Color(0xB304060C),
    card = Color(0x9E121624),
    tile = Color(0x24FFFFFF),
    text = Color.White,
    textDim = Color(0xFFCBD5E1),
    stroke = Color(0x30FFFFFF),
    sheet = Color(0xF21B1E2A)
)

private val LightPalette = IosPalette(
    dark = false,
    scrim = Color(0x99E7EAF2),
    card = Color(0xD9FFFFFF),
    tile = Color(0x1F000000),
    text = Color(0xFF111318),
    textDim = Color(0xFF5B6472),
    stroke = Color(0x1A000000),
    sheet = Color(0xF7F2F2F7)
)

@Composable
fun iosPalette(options: IosOptions): IosPalette {
    val dark = when (options.appearance) {
        IosAppearance.AUTO -> isSystemInDarkTheme()
        IosAppearance.LIGHT -> false
        IosAppearance.DARK -> true
    }
    return if (dark) DarkPalette else LightPalette
}

/** Things of the iOS style that are open right now. Nothing here is saved. */
object IosRuntime {
    var notificationCenterOpen by mutableStateOf(false)
    var wallpaperPickerOpen by mutableStateOf(false)

    /** Wall-clock time the running timer ends at, or 0 when there is none. */
    var timerEndAt by mutableLongStateOf(0L)
    var timerTotalMs by mutableLongStateOf(0L)

    /** Starts a real timer in the phone's clock app and mirrors its countdown here. */
    fun startTimer(context: Context, minutes: Int): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            .putExtra(AlarmClock.EXTRA_MESSAGE, "Timer")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val ok = runCatching { context.startActivity(intent) }.isSuccess
        if (ok) {
            timerTotalMs = minutes * 60_000L
            timerEndAt = System.currentTimeMillis() + timerTotalMs
        }
        return ok
    }

    fun clearTimer() {
        timerEndAt = 0L
        timerTotalMs = 0L
    }

    /** Opens the clock app's timer list, where a running timer can be stopped. */
    fun showTimers(context: Context): Boolean = runCatching {
        context.startActivity(Intent(AlarmClock.ACTION_SHOW_TIMERS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
}

/**
 * Milliseconds left on the timer, updated twice a second. Null when no timer runs.
 * It stays at zero or below for a few seconds after the end so "done" can be shown.
 */
@Composable
fun timerRemainingMs(): Long? {
    val end = IosRuntime.timerEndAt
    val now by produceState(System.currentTimeMillis(), end) {
        while (end > 0L) {
            val t = System.currentTimeMillis()
            value = t
            if (t >= end + 5000L) {
                IosRuntime.clearTimer()
                break
            }
            delay(500L)
        }
    }
    return if (end > 0L) end - now else null
}

fun formatTimer(ms: Long): String {
    val total = ((ms + 999L) / 1000L).coerceAtLeast(0L)
    val h = total / 3600L
    val m = (total % 3600L) / 60L
    val s = total % 60L
    return if (h > 0L) "$h:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    else "$m:${s.toString().padStart(2, '0')}"
}

fun openCalculatorApp(context: Context): Boolean = runCatching {
    context.startActivity(
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}.isSuccess

fun openCameraApp(context: Context): Boolean = runCatching {
    context.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}.isSuccess

/** Blurs the wallpaper behind the launcher while the caller is on screen, where the phone supports it. */
@Composable
fun IosBackdropBlur(radius: Float) {
    val context = LocalContext.current
    val activity = remember(context) { context as? Activity }
    DisposableEffect(activity, radius) {
        if (activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                if (radius >= 1f && activity.windowManager.isCrossWindowBlurEnabled) {
                    activity.window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    activity.window.attributes = activity.window.attributes.apply { blurBehindRadius = radius.toInt() }
                }
            }
        }
        onDispose {
            if (activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching { activity.window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND) }
            }
        }
    }
}

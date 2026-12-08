package com.omnihome.launcher.ui.components

import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.GestureAction
import com.omnihome.launcher.data.model.IosOptions
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.services.OmniAccessibilityService
import com.omnihome.launcher.ui.home.ios.IosRuntime
import com.omnihome.launcher.ui.theme.omniGlassCard
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Everything the floating button and its menu can do. Settings stores the names. */
enum class AssistiveAction(val title: String, val short: String, val icon: ImageVector) {
    NONE("Nothing", "None", Icons.Rounded.Block),
    MENU("Open menu", "Menu", Icons.Rounded.Apps),
    HOME("Home", "Home", Icons.Rounded.Home),
    BACK("Back", "Back", Icons.Rounded.ArrowBack),
    RECENTS("App switcher", "Recents", Icons.Rounded.ViewCarousel),
    NOTIFICATIONS("Notification Center", "Notifications", Icons.Rounded.Notifications),
    CONTROL_CENTER("Control Center", "Control", Icons.Rounded.Tune),
    SEARCH("Search", "Search", Icons.Rounded.Search),
    SCREENSHOT("Screenshot", "Screenshot", Icons.Rounded.Screenshot),
    LOCK("Lock screen", "Lock", Icons.Rounded.Lock),
    DEVICE("Device", "Device", Icons.Rounded.PhoneIphone),
    VOLUME_UP("Volume up", "Vol +", Icons.Rounded.VolumeUp),
    VOLUME_DOWN("Volume down", "Vol -", Icons.Rounded.VolumeDown),
    MUTE("Mute", "Mute", Icons.Rounded.VolumeOff),
    TORCH("Flashlight", "Torch", Icons.Rounded.FlashlightOn),
    QUICK_SETTINGS("Quick settings", "Quick", Icons.Rounded.Settings),
    APP_LIBRARY("App Library", "Apps", Icons.Rounded.GridView),
    SWITCH_STYLE("Switch launcher style", "Style", Icons.Rounded.SwapHoriz),
    STUDIO("Widget studio", "Studio", Icons.Rounded.Widgets),
    SETTINGS("Launcher settings", "Settings", Icons.Rounded.Build)
}

fun assistiveActionOf(name: String): AssistiveAction =
    AssistiveAction.entries.firstOrNull { it.name == name } ?: AssistiveAction.NONE

private val DeviceActions = listOf(
    AssistiveAction.VOLUME_UP, AssistiveAction.VOLUME_DOWN, AssistiveAction.MUTE,
    AssistiveAction.LOCK, AssistiveAction.SCREENSHOT, AssistiveAction.TORCH
)

private fun adjustVolume(context: Context, direction: Int) {
    runCatching {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
    }
}

/**
 * The floating button. Drag it anywhere and it snaps to the nearest side and remembers the spot.
 * Tap, double tap and long press each run the action chosen in Settings; the menu shows the chosen buttons.
 */
@Composable
fun AssistiveTouchOrb(
    onOpenControlCenter: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenStudio: () -> Unit,
    onSwitchMode: () -> Unit,
    modifier: Modifier = Modifier,
    vm: MainViewModel? = null,
    settings: LauncherSettings? = null
) {
    val density = LocalDensity.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val options = settings?.iosOptions ?: IosOptions()
    var menuExpanded by remember { mutableStateOf(false) }
    var deviceMenu by remember { mutableStateOf(false) }
    var activity by remember { mutableIntStateOf(0) }
    var idle by remember { mutableStateOf(false) }

    BackHandler(enabled = menuExpanded) {
        if (deviceMenu) deviceMenu = false else menuExpanded = false
    }
    LaunchedEffect(activity, menuExpanded) {
        idle = false
        if (!menuExpanded) {
            delay(3500L)
            idle = true
        }
    }

    fun closeMenu() {
        menuExpanded = false
        deviceMenu = false
    }

    fun perform(action: AssistiveAction) {
        activity++
        when (action) {
            AssistiveAction.NONE -> Unit
            AssistiveAction.MENU -> {
                deviceMenu = false
                menuExpanded = !menuExpanded
            }
            AssistiveAction.DEVICE -> {
                menuExpanded = true
                deviceMenu = true
            }
            AssistiveAction.HOME -> {
                closeMenu()
                if (!OmniAccessibilityService.performHome()) vm?.onHomePressed()
            }
            AssistiveAction.BACK -> {
                closeMenu()
                if (!OmniAccessibilityService.performBack()) vm?.onBackPressed()
            }
            AssistiveAction.RECENTS -> {
                closeMenu()
                if (vm != null) vm.executeGesture(GestureAction.RECENT_APPS) else OmniAccessibilityService.openRecents()
            }
            AssistiveAction.NOTIFICATIONS -> {
                closeMenu()
                val ownCenter = settings != null && settings.homeMode == com.omnihome.launcher.data.model.HomeMode.IOS &&
                    options.notificationCenterEnabled
                if (ownCenter) {
                    IosRuntime.notificationCenterOpen = true
                } else if (vm != null) {
                    vm.executeGesture(GestureAction.NOTIFICATION_SHADE)
                } else {
                    OmniAccessibilityService.openNotifications()
                }
            }
            AssistiveAction.CONTROL_CENTER -> {
                closeMenu()
                onOpenControlCenter()
            }
            AssistiveAction.SEARCH -> {
                closeMenu()
                onOpenSearch()
            }
            AssistiveAction.SCREENSHOT -> {
                closeMenu()
                if (vm != null) vm.executeGesture(GestureAction.SCREENSHOT) else OmniAccessibilityService.takeScreenshot()
            }
            AssistiveAction.LOCK -> {
                closeMenu()
                if (vm != null) vm.executeGesture(GestureAction.LOCK_SCREEN) else OmniAccessibilityService.lockScreen()
            }
            AssistiveAction.VOLUME_UP -> adjustVolume(context, AudioManager.ADJUST_RAISE)
            AssistiveAction.VOLUME_DOWN -> adjustVolume(context, AudioManager.ADJUST_LOWER)
            AssistiveAction.MUTE -> adjustVolume(context, AudioManager.ADJUST_TOGGLE_MUTE)
            AssistiveAction.TORCH -> {
                if (vm != null) vm.executeGesture(GestureAction.TOGGLE_TORCH)
            }
            AssistiveAction.QUICK_SETTINGS -> {
                closeMenu()
                if (vm != null) vm.executeGesture(GestureAction.QUICK_SETTINGS) else OmniAccessibilityService.openQuickSettings()
            }
            AssistiveAction.APP_LIBRARY -> {
                closeMenu()
                if (vm != null) vm.executeGesture(GestureAction.OPEN_DRAWER)
            }
            AssistiveAction.SWITCH_STYLE -> {
                closeMenu()
                onSwitchMode()
            }
            AssistiveAction.STUDIO -> {
                closeMenu()
                onOpenStudio()
            }
            AssistiveAction.SETTINGS -> {
                closeMenu()
                if (vm != null) vm.executeGesture(GestureAction.OPEN_SETTINGS)
            }
        }
    }

    val runState = rememberUpdatedState<(AssistiveAction) -> Unit> { perform(it) }
    val singleTap = assistiveActionOf(options.assistiveSingleTap)
    val doubleTap = assistiveActionOf(options.assistiveDoubleTap)
    val longPress = assistiveActionOf(options.assistiveLongPress)
    val menuItems = remember(options.assistiveMenu) {
        options.assistiveMenu.map { assistiveActionOf(it) }
            .filter { it != AssistiveAction.NONE && it != AssistiveAction.MENU }
            .distinct()
            .take(9)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val orbSize = options.assistiveSizeDp.coerceIn(36, 72).dp
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val orbPx = with(density) { orbSize.toPx() }
        val marginPx = with(density) { 8.dp.toPx() }
        val topLimit = with(density) { 48.dp.toPx() }
        val maxX = (widthPx - orbPx - marginPx).coerceAtLeast(marginPx)
        val maxY = (heightPx - orbPx - with(density) { 56.dp.toPx() }).coerceAtLeast(topLimit)

        var offsetX by remember(widthPx, orbPx) { mutableFloatStateOf((options.assistivePosX * widthPx - orbPx / 2f).coerceIn(marginPx, maxX)) }
        var offsetY by remember(heightPx, orbPx) { mutableFloatStateOf((options.assistivePosY * heightPx - orbPx / 2f).coerceIn(topLimit, maxY)) }
        var dragging by remember { mutableStateOf(false) }
        val orbAlpha by animateFloatAsState(
            if (idle && !dragging && !menuExpanded) options.assistiveIdleOpacity.coerceIn(0.15f, 1f) else 1f,
            label = "orbAlpha"
        )

        // the menu
        AnimatedVisibility(
            visible = menuExpanded,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x33000000))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { closeMenu() }
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(288.dp)
                        .omniGlassCard(34.dp, 0.92f)
                        .pointerInput(Unit) { detectTapGestures { } }
                        .padding(14.dp)
                ) {
                    val shown = if (deviceMenu) DeviceActions else menuItems
                    if (deviceMenu) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Icon(
                                Icons.Rounded.ArrowBack, "Back to menu", tint = Color.White,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { deviceMenu = false }
                                    .padding(8.dp)
                            )
                            Text("Device", color = Color.White, fontSize = 14.sp)
                        }
                    }
                    if (shown.isEmpty()) {
                        Text(
                            "No buttons chosen. Pick them in Settings, Extras, AssistiveTouch.",
                            color = Color(0xFFCBD5E1), fontSize = 13.sp, textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    shown.chunked(3).forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                            rowItems.forEach { action ->
                                OrbMenuBtn(action.icon, action.short) { runState.value(action) }
                            }
                            repeat(3 - rowItems.size) { Spacer(Modifier.width(76.dp)) }
                        }
                    }
                }
            }
        }

        // the button itself
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .size(orbSize)
                .graphicsLayer { this.alpha = orbAlpha }
                .clip(RoundedCornerShape(30))
                .background(Color(0xB3111827))
                .border(1.5.dp, Color(0x66FFFFFF), RoundedCornerShape(30))
                .pointerInput(maxX, maxY) {
                    detectDragGestures(
                        onDragStart = {
                            dragging = true
                            activity++
                        },
                        onDragEnd = {
                            dragging = false
                            activity++
                            // snap to the nearer side and remember the place
                            offsetX = if (offsetX + orbPx / 2f < widthPx / 2f) marginPx else maxX
                            val fx = ((offsetX + orbPx / 2f) / widthPx).coerceIn(0f, 1f)
                            val fy = ((offsetY + orbPx / 2f) / heightPx).coerceIn(0f, 1f)
                            vm?.updateSettings { s -> s.copy(iosOptions = s.iosOptions.copy(assistivePosX = fx, assistivePosY = fy)) }
                        },
                        onDragCancel = { dragging = false }
                    ) { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount.x).coerceIn(marginPx, maxX)
                        offsetY = (offsetY + dragAmount.y).coerceIn(topLimit, maxY)
                    }
                }
                .pointerInput(singleTap, doubleTap, longPress) {
                    detectTapGestures(
                        onTap = { _: Offset -> runState.value(singleTap) },
                        onDoubleTap = if (doubleTap != AssistiveAction.NONE) {
                            { _: Offset -> runState.value(doubleTap) }
                        } else null,
                        onLongPress = if (longPress != AssistiveAction.NONE) {
                            { _: Offset ->
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                runState.value(longPress)
                            }
                        } else null
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize(0.62f)
                    .clip(CircleShape)
                    .background(Color(0x59FFFFFF))
            )
            Box(
                modifier = Modifier
                    .fillMaxSize(0.44f)
                    .clip(CircleShape)
                    .background(Color(0xD9FFFFFF))
            )
        }
    }
}

@Composable
private fun OrbMenuBtn(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(76.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color(0x26FFFFFF))
        ) {
            Icon(icon, label, tint = Color.White, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color(0xFFCBD5E1), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

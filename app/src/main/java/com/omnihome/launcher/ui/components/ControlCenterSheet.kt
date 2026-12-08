package com.omnihome.launcher.ui.components

import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.media.AudioManager
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.GestureAction
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.IosAppearance
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.SystemTelemetry
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.home.ios.IosPalette
import com.omnihome.launcher.ui.home.ios.IosRuntime
import com.omnihome.launcher.ui.home.ios.formatTimer
import com.omnihome.launcher.ui.home.ios.iosPalette
import com.omnihome.launcher.ui.home.ios.openCalculatorApp
import com.omnihome.launcher.ui.home.ios.openCameraApp
import com.omnihome.launcher.ui.home.ios.timerRemainingMs
import com.omnihome.launcher.ui.theme.LocalOmniTokens

/** Every control the user can put into Control Center. Settings stores the names. */
enum class CcControl(val title: String, val icon: ImageVector) {
    TORCH("Flashlight", Icons.Rounded.FlashlightOn),
    FOCUS("Focus", Icons.Rounded.DoNotDisturbOn),
    ROTATION("Rotation lock", Icons.Rounded.ScreenLockRotation),
    TIMER("Timer", Icons.Rounded.Timer),
    CALCULATOR("Calculator", Icons.Rounded.Calculate),
    CAMERA("Camera", Icons.Rounded.CameraAlt),
    SCREENSHOT("Screenshot", Icons.Rounded.Screenshot),
    LOCK("Lock screen", Icons.Rounded.Lock),
    ALARM("Alarm", Icons.Rounded.Alarm),
    APPEARANCE("Dark mode", Icons.Rounded.DarkMode),
    LOW_POWER("Low Power", Icons.Rounded.BatterySaver),
    SILENT("Silent mode", Icons.Rounded.NotificationsOff),
    CAST("Screen mirroring", Icons.Rounded.Cast),
    HOTSPOT("Hotspot", Icons.Rounded.WifiTethering),
    LOCATION("Location", Icons.Rounded.LocationOn),
    NFC("NFC", Icons.Rounded.Nfc),
    WALLPAPER("Wallpaper", Icons.Rounded.Wallpaper),
    SETTINGS("Launcher settings", Icons.Rounded.Settings),
    STUDIO("Widget studio", Icons.Rounded.Widgets)
}

private class CcEnv(
    val context: Context,
    val vm: MainViewModel,
    val settings: LauncherSettings,
    val telemetry: SystemTelemetry,
    val dark: Boolean,
    val timerRunning: Boolean,
    val dismiss: () -> Unit,
    val refresh: () -> Unit,
    val openTimerPicker: () -> Unit
)

private fun rotationLocked(context: Context): Boolean = runCatching {
    Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 0
}.getOrDefault(false)

private fun isControlActive(c: CcControl, env: CcEnv): Boolean = when (c) {
    CcControl.TORCH -> env.telemetry.isTorchOn
    CcControl.FOCUS -> env.telemetry.isDndEnabled
    CcControl.ROTATION -> rotationLocked(env.context)
    CcControl.TIMER -> env.timerRunning
    CcControl.APPEARANCE -> env.dark
    CcControl.LOW_POWER -> runCatching {
        (env.context.getSystemService(Context.POWER_SERVICE) as PowerManager).isPowerSaveMode
    }.getOrDefault(false)
    CcControl.SILENT -> runCatching {
        (env.context.getSystemService(Context.AUDIO_SERVICE) as AudioManager).ringerMode != AudioManager.RINGER_MODE_NORMAL
    }.getOrDefault(false)
    CcControl.LOCATION -> runCatching {
        (env.context.getSystemService(Context.LOCATION_SERVICE) as LocationManager).isLocationEnabled
    }.getOrDefault(false)
    else -> false
}

private fun openSystemPage(env: CcEnv, action: String, fallback: String? = null) {
    val ok = runCatching { env.context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    if (ok) return
    val second = fallback != null &&
        runCatching { env.context.startActivity(Intent(fallback).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    if (!second) env.vm.showToast("This phone has no such settings page")
}

private fun performControl(c: CcControl, env: CcEnv) {
    val vm = env.vm
    when (c) {
        CcControl.TORCH -> vm.telemetryProvider.toggleTorch()
        CcControl.FOCUS -> vm.telemetryProvider.toggleDnd()
        CcControl.ROTATION -> {
            if (vm.telemetryProvider.canWriteSettings()) {
                val locked = rotationLocked(env.context)
                runCatching {
                    Settings.System.putInt(
                        env.context.contentResolver,
                        Settings.System.ACCELEROMETER_ROTATION,
                        if (locked) 1 else 0
                    )
                }
                env.refresh()
            } else {
                vm.requestPermission("write_settings")
            }
        }
        CcControl.TIMER -> {
            if (env.timerRunning) {
                // only the clock app can stop its timer, so it opens there
                if (IosRuntime.showTimers(env.context)) IosRuntime.clearTimer() else vm.showToast("No clock app found")
            } else {
                env.openTimerPicker()
            }
        }
        CcControl.CALCULATOR -> {
            if (openCalculatorApp(env.context)) env.dismiss() else vm.showToast("No calculator app found")
        }
        CcControl.CAMERA -> {
            if (openCameraApp(env.context)) env.dismiss() else vm.showToast("No camera app found")
        }
        CcControl.SCREENSHOT -> {
            env.dismiss()
            vm.executeGesture(GestureAction.SCREENSHOT)
        }
        CcControl.LOCK -> {
            env.dismiss()
            vm.executeGesture(GestureAction.LOCK_SCREEN)
        }
        CcControl.ALARM -> {
            env.dismiss()
            vm.openClockApp()
        }
        CcControl.APPEARANCE -> {
            val next = if (env.dark) IosAppearance.LIGHT else IosAppearance.DARK
            vm.updateSettings { it.copy(iosOptions = it.iosOptions.copy(appearance = next)) }
        }
        CcControl.LOW_POWER -> openSystemPage(env, Settings.ACTION_BATTERY_SAVER_SETTINGS)
        CcControl.SILENT -> {
            val changed = runCatching {
                val am = env.context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.ringerMode = if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) AudioManager.RINGER_MODE_VIBRATE
                else AudioManager.RINGER_MODE_NORMAL
            }.isSuccess
            if (!changed) openSystemPage(env, Settings.ACTION_SOUND_SETTINGS)
            env.refresh()
        }
        CcControl.CAST -> openSystemPage(env, Settings.ACTION_CAST_SETTINGS)
        CcControl.HOTSPOT -> openSystemPage(env, "android.settings.TETHER_SETTINGS", Settings.ACTION_WIRELESS_SETTINGS)
        CcControl.LOCATION -> openSystemPage(env, Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        CcControl.NFC -> openSystemPage(env, Settings.Panel.ACTION_NFC, Settings.ACTION_NFC_SETTINGS)
        CcControl.WALLPAPER -> {
            env.dismiss()
            if (env.settings.homeMode == HomeMode.IOS) {
                IosRuntime.wallpaperPickerOpen = true
            } else {
                runCatching {
                    env.context.startActivity(
                        Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }.onFailure { vm.showToast("No wallpaper app found") }
            }
        }
        CcControl.SETTINGS -> {
            env.dismiss()
            vm.setSettingsOpen(true)
        }
        CcControl.STUDIO -> {
            env.dismiss()
            vm.setStudioOpen(true)
        }
    }
}

private val TimerChoices = listOf(1, 3, 5, 10, 15, 30, 45, 60)

/**
 * Pull-down panel with network buttons, music, brightness, volume and the controls
 * the user picked in Settings. Back, a tap outside or a swipe up closes it.
 */
@Composable
fun ControlCenterSheet(vm: MainViewModel, settings: LauncherSettings) {
    val context = LocalContext.current
    val tokens = LocalOmniTokens.current
    val options = settings.iosOptions
    val pal = iosPalette(options)
    val telemetry by vm.telemetry.collectAsState()
    val media by vm.mediaState.collectAsState()
    val resumeTick by vm.resumeTick.collectAsState()
    val telemetryProvider = vm.telemetryProvider
    val currentMode = settings.homeMode
    var refresh by remember { mutableIntStateOf(0) }
    var timerPicker by remember { mutableStateOf(false) }
    val remaining = timerRemainingMs()
    val timerRunning = remaining != null && remaining > 0L
    val onDismiss = { vm.setControlCenterOpen(false) }

    BackHandler(enabled = timerPicker) { timerPicker = false }

    val controls = remember(options.controlCenterTiles) {
        options.controlCenterTiles.mapNotNull { name -> CcControl.entries.firstOrNull { it.name == name } }.distinct()
    }
    val env = CcEnv(
        context = context,
        vm = vm,
        settings = settings,
        telemetry = telemetry,
        dark = pal.dark,
        timerRunning = timerRunning,
        dismiss = onDismiss,
        refresh = { refresh++ },
        openTimerPicker = { timerPicker = true }
    )
    // read again after a toggle and after coming back from a settings page
    val activeSet = remember(controls, refresh, resumeTick, telemetry, pal.dark, timerRunning) {
        controls.filter { isControlActive(it, env) }.toSet()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.scrim)
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total < -90.dp.toPx()) onDismiss() }
                ) { _, dy -> total += dy }
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .pointerInput(Unit) { detectTapGestures { } }
        ) {
            // status line: network on the left, battery and buttons on the right
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Control Center", color = pal.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        listOf(telemetry.networkLabel, "Battery ${telemetry.batteryPercent}%" + if (telemetry.isCharging) ", charging" else "")
                            .filter { it.isNotBlank() }
                            .joinToString("  •  "),
                        color = pal.textDim,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallGlassAction(Icons.Rounded.Settings, "Settings", pal) {
                        onDismiss()
                        vm.setSettingsOpen(true)
                    }
                    SmallGlassAction(Icons.Rounded.Close, "Close", pal, onDismiss)
                }
            }

            // Row 1: network buttons + now playing
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .ccCard(pal, 26)
                        .padding(12.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        RoundControlToggle(Icons.Rounded.AirplanemodeActive, telemetry.airplaneOn, Color(0xFFF59E0B), pal) {
                            openSystemPage(env, Settings.ACTION_AIRPLANE_MODE_SETTINGS)
                        }
                        RoundControlToggle(Icons.Rounded.SignalCellularAlt, telemetry.mobileDataOn, Color(0xFF22C55E), pal) {
                            openSystemPage(env, Settings.Panel.ACTION_INTERNET_CONNECTIVITY, Settings.ACTION_WIRELESS_SETTINGS)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        RoundControlToggle(Icons.Rounded.Wifi, telemetry.wifiOn, Color(0xFF3B82F6), pal) {
                            openSystemPage(env, Settings.Panel.ACTION_WIFI, Settings.ACTION_WIFI_SETTINGS)
                        }
                        RoundControlToggle(Icons.Rounded.Bluetooth, telemetry.bluetoothOn, Color(0xFF6366F1), pal) {
                            openSystemPage(env, Settings.ACTION_BLUETOOTH_SETTINGS)
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .ccCard(pal, 26)
                        .padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = media.packageName != null) {
                                media.packageName?.let {
                                    onDismiss()
                                    vm.launchPackage(it)
                                }
                            }
                    ) {
                        val art = media.artwork
                        if (art != null) {
                            Image(
                                bitmap = art,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pal.tile)
                            ) { Icon(Icons.Rounded.MusicNote, null, tint = pal.text, modifier = Modifier.size(22.dp)) }
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = media.title,
                                color = pal.text,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = media.artist.ifBlank { if (media.hasSession) "" else "Play something to control it here" },
                                color = pal.textDim,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (media.durationMs > 0L) {
                        val done = (media.positionMs.toFloat() / media.durationMs.toFloat()).coerceIn(0f, 1f)
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(pal.tile)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(done)
                                    .fillMaxHeight()
                                    .background(pal.text)
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MediaRoundButton(Icons.Rounded.SkipPrevious, pal, false) { OmniNotificationListenerService.skipPrevious() }
                        MediaRoundButton(if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, pal, true) {
                            OmniNotificationListenerService.togglePlayPause()
                        }
                        MediaRoundButton(Icons.Rounded.SkipNext, pal, false) { OmniNotificationListenerService.skipNext() }
                    }
                }
            }

            // Row 2: the first four controls + brightness and volume
            val firstFour = controls.take(4)
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    for (rowIndex in 0..1) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                            for (colIndex in 0..1) {
                                val control = firstFour.getOrNull(rowIndex * 2 + colIndex)
                                if (control != null) {
                                    TileToggle(
                                        icon = control.icon,
                                        label = if (control == CcControl.TIMER && remaining != null) formatTimer(remaining) else control.title,
                                        active = control in activeSet,
                                        pal = pal,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                        onClick = { performControl(control, env) }
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    VerticalIosSlider(
                        valuePercent = telemetry.brightnessPercent,
                        icon = Icons.Rounded.BrightnessHigh,
                        label = "${telemetry.brightnessPercent}%",
                        pal = pal,
                        onChange = {
                            if (telemetryProvider.canWriteSettings()) telemetryProvider.setBrightnessPercent(it)
                            else vm.requestPermission("write_settings")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    VerticalIosSlider(
                        valuePercent = telemetry.volumePercent,
                        icon = if (telemetry.volumePercent == 0) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        label = "${telemetry.volumePercent}%",
                        pal = pal,
                        onChange = { telemetryProvider.setVolumePercent(it) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }

            // the quick timer lengths
            if (timerPicker) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .ccCard(pal, 24)
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Start a timer", color = pal.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(
                            "Cancel", color = pal.textDim, fontSize = 13.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { timerPicker = false }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        TimerChoices.forEach { minutes ->
                            Text(
                                if (minutes < 60) "$minutes min" else "1 hour",
                                color = pal.text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(pal.tile)
                                    .clickable {
                                        if (IosRuntime.startTimer(context, minutes)) timerPicker = false
                                        else vm.showToast("No clock app that can run a timer")
                                    }
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            // the rest of the chosen controls, four in a row
            controls.drop(4).chunked(4).forEach { rowControls ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    rowControls.forEach { control ->
                        TileToggle(
                            icon = control.icon,
                            label = if (control == CcControl.TIMER && remaining != null) formatTimer(remaining) else control.title,
                            active = control in activeSet,
                            pal = pal,
                            modifier = Modifier
                                .weight(1f)
                                .height(76.dp),
                            onClick = { performControl(control, env) }
                        )
                    }
                    repeat(4 - rowControls.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            // one-tap launcher style switcher
            if (options.controlCenterStyleSwitcher) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .ccCard(pal, 24)
                        .padding(14.dp)
                ) {
                    Text("Launcher style", color = pal.textDim, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        HomeMode.entries.forEach { mode ->
                            val selected = mode == currentMode
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) tokens.accent else pal.tile)
                                    .clickable { vm.setHomeMode(mode) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp)
                            ) {
                                Text(
                                    text = if (mode == HomeMode.SMART) "Smart" else mode.title,
                                    color = if (selected) Color.White else pal.text,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun Modifier.ccCard(pal: IosPalette, corner: Int): Modifier =
    this
        .clip(RoundedCornerShape(corner.dp))
        .background(pal.card)
        .border(1.dp, pal.stroke, RoundedCornerShape(corner.dp))

@Composable
private fun SmallGlassAction(icon: ImageVector, desc: String, pal: IosPalette, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(pal.tile)
            .clickable(onClick = onClick)
    ) {
        Icon(icon, desc, tint = pal.text, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun MediaRoundButton(icon: ImageVector, pal: IosPalette, big: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(if (big) 40.dp else 36.dp)
            .clip(CircleShape)
            .background(if (big) pal.tile else Color.Transparent)
            .clickable(onClick = onClick)
    ) {
        Icon(icon, null, tint = pal.text, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun RoundControlToggle(
    icon: ImageVector,
    active: Boolean,
    activeColor: Color,
    pal: IosPalette,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(if (active) activeColor else pal.tile)
            .clickable(onClick = onClick)
    ) {
        Icon(icon, null, tint = if (active) Color.White else pal.text, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun TileToggle(
    icon: ImageVector,
    label: String,
    active: Boolean,
    pal: IosPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    // an active control turns white with dark content, as on an iPhone
    val bg = if (active) Color(0xF2FFFFFF) else pal.card
    val fg = if (active) Color(0xFF0A0D16) else pal.text
    Column(
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(bg)
            .border(1.dp, pal.stroke, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp)
    ) {
        Icon(icon, label, tint = fg, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            color = fg,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun VerticalIosSlider(
    valuePercent: Int,
    icon: ImageVector,
    label: String,
    pal: IosPalette,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val fraction = (valuePercent / 100f).coerceIn(0f, 1f)
    val changeState = rememberUpdatedState(onChange)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(pal.card)
            .border(1.dp, pal.stroke, RoundedCornerShape(26.dp))
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    changeState.value(((1f - (pos.y / h)) * 100f).toInt().coerceIn(0, 100))
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    changeState.value(((1f - (change.position.y / h)) * 100f).toInt().coerceIn(0, 100))
                }
            }
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(fraction)
                .background(Color(0xE6FFFFFF))
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            Icon(
                icon,
                null,
                tint = if (fraction > 0.25f) Color(0xFF0F172A) else pal.text,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                color = if (fraction > 0.2f) Color(0xFF0F172A) else pal.text,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

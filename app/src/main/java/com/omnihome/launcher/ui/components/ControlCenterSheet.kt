package com.omnihome.launcher.ui.components

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.MediaPlaybackState
import com.omnihome.launcher.data.model.SystemTelemetry
import com.omnihome.launcher.providers.SystemTelemetryProvider
import com.omnihome.launcher.services.OmniAccessibilityService
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.omniGlassCard

@Composable
fun ControlCenterSheet(
    telemetry: SystemTelemetry,
    media: MediaPlaybackState,
    currentMode: HomeMode,
    telemetryProvider: SystemTelemetryProvider,
    onSwitchMode: (HomeMode) -> Unit,
    onOpenStudio: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalOmniTokens.current

    val wifiOn = remember(telemetry.timeText) {
        runCatching {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            wm.isWifiEnabled
        }.getOrDefault(true)
    }
    val btOn = remember(telemetry.timeText) {
        runCatching {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            bm.adapter?.isEnabled == true
        }.getOrDefault(false)
    }
    val mobileDataOn = remember(telemetry.timeText) {
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        }.getOrDefault(false)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB304060C))
            .clickable { onDismiss() }
            .padding(horizontal = 18.dp, vertical = 28.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .clickable(enabled = false) {}
        ) {
            // Top bar
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Control Center", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallGlassAction(Icons.Rounded.Widgets, "Studio") {
                        onDismiss()
                        onOpenStudio()
                    }
                    SmallGlassAction(Icons.Rounded.Settings, "Settings") {
                        onDismiss()
                        onOpenSettings()
                    }
                    SmallGlassAction(Icons.Rounded.Close, "Close", onDismiss)
                }
            }

            // Row 1: Connectivity Cluster + Media Player Card
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp)
            ) {
                // 2x2 Connectivity Tile
                Column(
                    verticalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .omniGlassCard(26.dp, 0.72f)
                        .padding(12.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        RoundControlToggle(
                            icon = Icons.Rounded.Wifi,
                            active = wifiOn,
                            activeColor = Color(0xFF3B82F6),
                            onClick = {
                                context.startActivity(Intent(Settings.Panel.ACTION_WIFI).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        )
                        RoundControlToggle(
                            icon = Icons.Rounded.Bluetooth,
                            active = btOn,
                            activeColor = Color(0xFF6366F1),
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        RoundControlToggle(
                            icon = Icons.Rounded.SignalCellularAlt,
                            active = mobileDataOn,
                            activeColor = Color(0xFF22C55E),
                            onClick = {
                                context.startActivity(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        )
                        RoundControlToggle(
                            icon = Icons.Rounded.AirplanemodeActive,
                            active = false,
                            activeColor = Color(0xFFF59E0B),
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        )
                    }
                }

                // Media Now Playing Card
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .omniGlassCard(26.dp, 0.72f)
                        .padding(14.dp)
                ) {
                    Column {
                        Text(
                            text = media.title,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = media.artist,
                            color = tokens.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IconButton(onClick = { OmniNotificationListenerService.skipPrevious() }) {
                            Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White)
                        }
                        IconButton(
                            onClick = { OmniNotificationListenerService.togglePlayPause() },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0x28FFFFFF))
                        ) {
                            Icon(
                                if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                null,
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = { OmniNotificationListenerService.skipNext() }) {
                            Icon(Icons.Rounded.SkipNext, null, tint = Color.White)
                        }
                    }
                }
            }

            // Row 2: Quick Action Toggles + Vertical Brightness & Volume Sliders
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
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                        TileToggle(
                            icon = if (telemetry.isTorchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                            label = "Torch",
                            active = telemetry.isTorchOn,
                            activeColor = Color(0xFFFACC15),
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onClick = { telemetryProvider.toggleTorch() }
                        )
                        TileToggle(
                            icon = Icons.Rounded.DoNotDisturbOn,
                            label = "Focus",
                            active = telemetry.isDndEnabled,
                            activeColor = Color(0xFF8B5CF6),
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onClick = { telemetryProvider.toggleDnd() }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                        TileToggle(
                            icon = Icons.Rounded.Screenshot,
                            label = "Shot",
                            active = false,
                            activeColor = tokens.accentSecondary,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onClick = {
                                onDismiss()
                                OmniAccessibilityService.takeScreenshot()
                            }
                        )
                        TileToggle(
                            icon = Icons.Rounded.Lock,
                            label = "Lock",
                            active = false,
                            activeColor = Color(0xFFFB7185),
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onClick = {
                                onDismiss()
                                OmniAccessibilityService.lockScreen()
                            }
                        )
                    }
                }

                // Vertical Brightness & Volume Sliders (iOS Style)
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
                        onChange = { telemetryProvider.setBrightnessPercent(it) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    VerticalIosSlider(
                        valuePercent = telemetry.volumePercent,
                        icon = Icons.Rounded.VolumeUp,
                        label = "${telemetry.volumePercent}%",
                        onChange = { telemetryProvider.setVolumePercent(it) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }

            // Row 3: Instant 1-Tap Home Mode Switcher inside Control Center
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .omniGlassCard(24.dp, 0.72f)
                    .padding(14.dp)
            ) {
                Text("Instant Launcher Mode Switch", color = tokens.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    HomeMode.entries.forEach { mode ->
                        val selected = mode == currentMode
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) tokens.accent else Color(0x1EFFFFFF))
                                .clickable { onSwitchMode(mode) }
                                .padding(vertical = 10.dp, horizontal = 4.dp)
                        ) {
                            Text(
                                text = mode.title.replace(" Mode", ""),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallGlassAction(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color(0x28FFFFFF))
            .clickable(onClick = onClick)
    ) {
        Icon(icon, desc, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun RoundControlToggle(
    icon: ImageVector,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(if (active) activeColor else Color(0x24FFFFFF))
            .clickable(onClick = onClick)
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun TileToggle(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(if (active) activeColor.copy(alpha = 0.85f) else Color(0x9E121624))
            .border(1.dp, Color(0x30FFFFFF), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        Icon(icon, label, tint = if (active) Color(0xFF0A0D16) else Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = if (active) Color(0xFF0A0D16) else Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun VerticalIosSlider(
    valuePercent: Int,
    icon: ImageVector,
    label: String,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val fraction = (valuePercent / 100f).coerceIn(0f, 1f)
    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0x9E121624))
            .border(1.dp, Color(0x30FFFFFF), RoundedCornerShape(26.dp))
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val pct = ((1f - (change.position.y / h)) * 100f).toInt().coerceIn(0, 100)
                    onChange(pct)
                }
            }
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(fraction)
                .background(Color(0xD9FFFFFF))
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
                tint = if (fraction > 0.25f) Color(0xFF0F172A) else Color.White,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                color = if (fraction > 0.2f) Color(0xFF0F172A) else Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

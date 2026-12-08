package com.omnihome.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.data.model.IosOptions
import com.omnihome.launcher.data.model.MediaPlaybackState
import com.omnihome.launcher.data.model.NotificationPreview
import com.omnihome.launcher.data.model.SystemTelemetry
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.home.ios.IosRuntime
import com.omnihome.launcher.ui.home.ios.formatTimer
import com.omnihome.launcher.ui.home.ios.timerRemainingMs
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import kotlinx.coroutines.delay

private enum class IslandKind { MEDIA, TIMER, CHARGING, TORCH, FOCUS, NOTIFICATION, IDLE }

/**
 * The pill at the top. It shows what is going on right now: music, a running timer,
 * charging, the flashlight, Focus or a notification that just came in.
 * Tap opens the bigger card, a long press opens the app behind it, Back closes the card.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DynamicIslandPill(
    media: MediaPlaybackState,
    telemetry: SystemTelemetry,
    latestNotification: NotificationPreview?,
    onOpenControlCenter: () -> Unit,
    onOpenApp: (String) -> Unit,
    modifier: Modifier = Modifier,
    options: IosOptions = IosOptions()
) {
    val tokens = LocalOmniTokens.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var expanded by remember { mutableStateOf(false) }
    var touches by remember { mutableIntStateOf(0) }
    val remaining = timerRemainingMs()

    // a new notification shows for a few seconds, then the pill goes back to what it showed
    var flashKey by remember { mutableStateOf<String?>(null) }
    var seenKey by remember { mutableStateOf(latestNotification?.key) }
    LaunchedEffect(latestNotification?.key) {
        val key = latestNotification?.key
        if (key != null && key != seenKey) {
            seenKey = key
            flashKey = key
            delay(6000L)
            if (flashKey == key) flashKey = null
        } else if (key == null) {
            seenKey = null
            flashKey = null
        }
    }
    // charging shows for a moment when the cable goes in
    var chargeFlash by remember { mutableStateOf(false) }
    LaunchedEffect(telemetry.isCharging) {
        if (telemetry.isCharging) {
            chargeFlash = true
            delay(5000L)
        }
        chargeFlash = false
    }

    val flashing = latestNotification != null && flashKey == latestNotification.key && options.islandShowNotifications
    val kind = when {
        flashing -> IslandKind.NOTIFICATION
        chargeFlash && options.islandShowCharging -> IslandKind.CHARGING
        media.isPlaying -> IslandKind.MEDIA
        remaining != null -> IslandKind.TIMER
        telemetry.isTorchOn -> IslandKind.TORCH
        telemetry.isCharging && options.islandShowCharging -> IslandKind.CHARGING
        telemetry.isDndEnabled -> IslandKind.FOCUS
        else -> IslandKind.IDLE
    }

    // the open card closes by itself when left alone
    LaunchedEffect(expanded, touches) {
        if (expanded) {
            delay(9000L)
            expanded = false
        }
    }
    BackHandler(enabled = expanded) { expanded = false }

    val infinite = rememberInfiniteTransition(label = "wave")
    val barPulse by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "bar"
    )

    val longPressTarget: String? = when (kind) {
        IslandKind.MEDIA -> media.packageName
        IslandKind.NOTIFICATION -> latestNotification?.packageName
        else -> if (media.hasSession) media.packageName else null
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = options.islandOffsetDp.coerceIn(0, 60).dp)
    ) {
        val corner = if (expanded) 30.dp else 22.dp
        Column(
            modifier = Modifier
                .animateContentSize(spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow))
                .widthIn(min = if (kind == IslandKind.IDLE && !options.islandIdleInfo && !expanded) 96.dp else 132.dp, max = if (expanded) 352.dp else 250.dp)
                .clip(RoundedCornerShape(corner))
                .background(Color(0xFF000000))
                .border(1.dp, Color(0x29FFFFFF), RoundedCornerShape(corner))
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        expanded = !expanded
                        touches++
                    },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        expanded = false
                        when {
                            kind == IslandKind.TIMER -> IosRuntime.showTimers(context)
                            longPressTarget != null -> onOpenApp(longPressTarget)
                            else -> onOpenControlCenter()
                        }
                    }
                )
                .padding(horizontal = 12.dp, vertical = if (expanded) 14.dp else 7.dp)
        ) {
            if (!expanded) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(min = 22.dp)
                ) {
                    when (kind) {
                        IslandKind.MEDIA -> {
                            IslandArt(media, 22, 7, tokens.accent)
                            Text(
                                text = media.title,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (remaining != null) {
                                Text(
                                    if (remaining > 0L) formatTimer(remaining) else "Done",
                                    color = Color(0xFFFF9F0A), fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                                )
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                    listOf(0.5f, 1f, 0.7f, 0.9f).forEachIndexed { idx, factor ->
                                        val h = (6f + 10f * factor * if (idx % 2 == 0) barPulse else (1.35f - barPulse)).dp
                                        Box(
                                            modifier = Modifier
                                                .width(2.5.dp)
                                                .height(h)
                                                .clip(CircleShape)
                                                .background(tokens.accentSecondary)
                                        )
                                    }
                                }
                            }
                        }
                        IslandKind.TIMER -> {
                            Icon(Icons.Rounded.Timer, null, tint = Color(0xFFFF9F0A), modifier = Modifier.size(16.dp))
                            Text(
                                text = if ((remaining ?: 0L) > 0L) formatTimer(remaining ?: 0L) else "Timer done",
                                color = Color(0xFFFF9F0A),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IslandKind.CHARGING -> {
                            Icon(Icons.Rounded.Bolt, null, tint = Color(0xFF4ADE80), modifier = Modifier.size(16.dp))
                            Text(
                                text = "Charging ${telemetry.batteryPercent}%",
                                color = Color(0xFF4ADE80),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IslandKind.TORCH -> {
                            Icon(Icons.Rounded.FlashlightOn, null, tint = Color(0xFFFACC15), modifier = Modifier.size(15.dp))
                            Text("Flashlight on", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                        IslandKind.FOCUS -> {
                            Icon(Icons.Rounded.DoNotDisturbOn, null, tint = Color(0xFFA78BFA), modifier = Modifier.size(15.dp))
                            Text("Focus on", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                        IslandKind.NOTIFICATION -> {
                            Icon(Icons.Rounded.NotificationsActive, null, tint = tokens.accentSecondary, modifier = Modifier.size(15.dp))
                            Text(
                                text = listOf(latestNotification?.appName.orEmpty(), latestNotification?.title.orEmpty())
                                    .filter { it.isNotBlank() }
                                    .joinToString(": "),
                                color = Color.White,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IslandKind.IDLE -> {
                            if (options.islandIdleInfo) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(tokens.accentSecondary)
                                )
                                Text(
                                    text = telemetry.dayOfWeek.take(3) + " " + telemetry.dayOfMonth,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                if (telemetry.weatherLoaded) {
                                    Text(
                                        text = "${telemetry.weatherTempC}°",
                                        color = Color(0xFF94A3B8),
                                        fontSize = 12.sp
                                    )
                                }
                            } else {
                                Spacer(Modifier.width(60.dp))
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // timer card
                    if (remaining != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Timer, null, tint = Color(0xFFFF9F0A), modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (remaining > 0L) formatTimer(remaining) else "Timer done",
                                    color = Color(0xFFFF9F0A), fontSize = 24.sp, fontWeight = FontWeight.Light
                                )
                                val total = IosRuntime.timerTotalMs
                                if (total > 0L) {
                                    val done = (1f - remaining.coerceAtLeast(0L).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                    Box(
                                        Modifier
                                            .padding(top = 4.dp)
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x33FFFFFF))
                                    ) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth(done)
                                                .fillMaxHeight()
                                                .background(Color(0xFFFF9F0A))
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            IslandButton(Icons.Rounded.Close, "Stop timer") {
                                touches++
                                // the clock app owns the timer, so stopping happens there
                                IosRuntime.showTimers(context)
                                IosRuntime.clearTimer()
                                expanded = false
                            }
                        }
                    }

                    // music card
                    if (media.isPlaying || media.hasSession) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        media.packageName?.let {
                                            expanded = false
                                            onOpenApp(it)
                                        }
                                    }
                            ) { IslandArt(media, 46, 12, tokens.accent.copy(alpha = 0.35f)) }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(media.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(media.artist, color = Color(0xFF94A3B8), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IslandButton(Icons.Rounded.SkipPrevious, "Previous") {
                                touches++
                                OmniNotificationListenerService.skipPrevious()
                            }
                            IslandButton(if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause") {
                                touches++
                                OmniNotificationListenerService.togglePlayPause()
                            }
                            IslandButton(Icons.Rounded.SkipNext, "Next") {
                                touches++
                                OmniNotificationListenerService.skipNext()
                            }
                        }
                        if (media.durationMs > 0L) {
                            val done = (media.positionMs.toFloat() / media.durationMs.toFloat()).coerceIn(0f, 1f)
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x33FFFFFF))
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(done)
                                        .fillMaxHeight()
                                        .background(Color.White)
                                )
                            }
                        }
                    }

                    // newest notification
                    if (latestNotification != null && options.islandShowNotifications) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x1FFFFFFF))
                                .clickable {
                                    expanded = false
                                    if (!OmniNotificationListenerService.openNotification(latestNotification.key)) {
                                        onOpenApp(latestNotification.packageName)
                                    }
                                }
                                .padding(10.dp)
                        ) {
                            Icon(Icons.Rounded.MarkChatUnread, null, tint = tokens.accentSecondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(latestNotification.title.ifBlank { latestNotification.appName }, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(latestNotification.text, color = Color(0xFFCBD5E1), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    // date, weather, battery and the way into Control Center
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            listOfNotNull(
                                telemetry.dateText.takeIf { it.isNotBlank() },
                                if (telemetry.weatherLoaded) "${telemetry.weatherTempC}° ${telemetry.weatherCondition}" else null,
                                "${telemetry.batteryPercent}%" + if (telemetry.isCharging) " charging" else ""
                            ).joinToString("  •  "),
                            color = Color(0xFFCBD5E1),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "Control Center",
                            color = tokens.accentSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    expanded = false
                                    onOpenControlCenter()
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Album art, or a note on a coloured tile when the player gives none. */
@Composable
private fun IslandArt(media: MediaPlaybackState, sizeDp: Int, cornerDp: Int, fallback: Color) {
    val art = media.artwork
    if (art != null) {
        Image(
            bitmap = art,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(cornerDp.dp))
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(cornerDp.dp))
                .background(fallback)
        ) {
            Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size((sizeDp * 0.55f).dp))
        }
    }
}

@Composable
private fun IslandButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Icon(icon, description, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}

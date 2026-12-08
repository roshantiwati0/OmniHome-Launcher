package com.omnihome.launcher.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.data.model.MediaPlaybackState
import com.omnihome.launcher.data.model.NotificationPreview
import com.omnihome.launcher.data.model.SystemTelemetry
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.theme.LocalOmniTokens

@Composable
fun DynamicIslandPill(
    media: MediaPlaybackState,
    telemetry: SystemTelemetry,
    latestNotification: NotificationPreview?,
    onOpenControlCenter: () -> Unit,
    onOpenApp: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    var expanded by remember { mutableStateOf(false) }

    val infinite = rememberInfiniteTransition(label = "wave")
    val barPulse by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "bar"
    )

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
    ) {
        Column(
            modifier = Modifier
                .animateContentSize(spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow))
                .widthIn(min = 152.dp, max = if (expanded) 348.dp else 260.dp)
                .clip(RoundedCornerShape(if (expanded) 28.dp else 24.dp))
                .background(Color(0xF005070D))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(if (expanded) 28.dp else 24.dp))
                .clickable { expanded = !expanded }
                .padding(horizontal = 14.dp, vertical = if (expanded) 14.dp else 8.dp)
        ) {
            if (!expanded) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (media.isPlaying) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(tokens.accent)
                        ) {
                            Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                        Text(
                            text = media.title,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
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
                    } else if (telemetry.isCharging) {
                        Icon(Icons.Rounded.Bolt, null, tint = Color(0xFF4ADE80), modifier = Modifier.size(16.dp))
                        Text(
                            text = "Charging ${telemetry.batteryPercent}%",
                            color = Color(0xFF4ADE80),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else if (latestNotification != null) {
                        Icon(Icons.Rounded.NotificationsActive, null, tint = tokens.accentSecondary, modifier = Modifier.size(15.dp))
                        Text(
                            text = "${latestNotification.appName}: ${latestNotification.title}",
                            color = Color.White,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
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
                    }
                }
            } else {
                // Expanded Dynamic Island Capsule
                AnimatedContent(targetState = media.isPlaying, label = "islandContent") { playing ->
                    if (playing || media.hasSession) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(tokens.accent.copy(alpha = 0.35f))
                                        .clickable { media.packageName?.let(onOpenApp) }
                                ) {
                                    Icon(Icons.Rounded.Album, null, tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(media.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(media.artist, color = Color(0xFF94A3B8), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { OmniNotificationListenerService.skipPrevious() }) {
                                    Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White)
                                }
                                IconButton(onClick = { OmniNotificationListenerService.togglePlayPause() }) {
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
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Battery ${telemetry.batteryPercent}%",
                                    color = Color(0xFF4ADE80),
                                    fontSize = 11.sp
                                )
                                Text(
                                    "Open Control Center →",
                                    color = tokens.accentSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable {
                                        expanded = false
                                        onOpenControlCenter()
                                    }
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(telemetry.timeText, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(
                                    "Control Center",
                                    color = tokens.accentSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable {
                                        expanded = false
                                        onOpenControlCenter()
                                    }
                                )
                            }
                            if (latestNotification != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0x1FFFFFFF))
                                        .clickable {
                                            expanded = false
                                            onOpenApp(latestNotification.packageName)
                                        }
                                        .padding(10.dp)
                                ) {
                                    Icon(Icons.Rounded.MarkChatUnread, null, tint = tokens.accentSecondary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(latestNotification.title.ifBlank { latestNotification.appName }, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        Text(latestNotification.text, color = Color(0xFFCBD5E1), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            } else {
                                Text(
                                    listOfNotNull(
                                        telemetry.dateText,
                                        if (telemetry.weatherLoaded) "${telemetry.weatherTempC}°C ${telemetry.weatherCondition}" else null,
                                        "Battery ${telemetry.batteryPercent}%"
                                    ).joinToString("  •  "),
                                    color = Color(0xFFCBD5E1),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

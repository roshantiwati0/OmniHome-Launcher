package com.omnihome.launcher.ui.home.ios

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.NotificationPreview
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.components.AppIconImage
import com.omnihome.launcher.ui.components.NotificationCard
import kotlin.math.abs
import kotlin.math.roundToInt

private fun timeAgo(then: Long, now: Long): String {
    val minutes = ((now - then) / 60_000L).coerceAtLeast(0L)
    return when {
        minutes < 1L -> "now"
        minutes < 60L -> "${minutes}m ago"
        minutes < 1440L -> "${minutes / 60L}h ago"
        else -> "${minutes / 1440L}d ago"
    }
}

/**
 * Notification Center in the lock screen look: big clock, music, then every notification.
 * Swipe a notification sideways to clear it, tap to open it, reply where the app allows.
 * Back, the handle at the bottom or a swipe up on it closes the screen.
 */
@Composable
fun IosNotificationCenter(vm: MainViewModel, settings: LauncherSettings, appMap: Map<String, AppEntry>) {
    val options = settings.iosOptions
    val context = LocalContext.current
    val telemetry by vm.telemetry.collectAsState()
    val notifications by vm.notifications.collectAsState()
    val media by vm.mediaState.collectAsState()
    val connected by OmniNotificationListenerService.connected.collectAsState()
    val close = { IosRuntime.notificationCenterOpen = false }
    var expandedGroups by remember { mutableStateOf(setOf<String>()) }
    val byPackage = remember(appMap) { appMap.values.associateBy { it.packageName } }
    val now = remember(telemetry.minutes, notifications) { System.currentTimeMillis() }

    BackHandler { close() }
    IosBackdropBlur(settings.blurIntensity)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC05070C))
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Spacer(Modifier.height(46.dp))
        Text(
            "${telemetry.dayOfWeek}, ${telemetry.dayOfMonth} ${telemetry.monthName}",
            color = Color(0xE6FFFFFF),
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            telemetry.timeText,
            color = Color.White,
            fontSize = 78.sp,
            lineHeight = 84.sp,
            fontWeight = FontWeight.Light,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        LazyColumn(
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (media.hasSession) {
                item(key = "media") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0x26FFFFFF))
                            .clickable(enabled = media.packageName != null) {
                                media.packageName?.let {
                                    close()
                                    vm.launchPackage(it)
                                }
                            }
                            .padding(12.dp)
                    ) {
                        val art = media.artwork
                        if (art != null) {
                            Image(
                                bitmap = art, contentDescription = null, contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x33FFFFFF))
                            ) { Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(24.dp)) }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(media.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(media.artist, color = Color(0xFFCBD5E1), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        RoundIcon(Icons.Rounded.SkipPrevious, "Previous", 38) { OmniNotificationListenerService.skipPrevious() }
                        RoundIcon(if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause", 38) {
                            OmniNotificationListenerService.togglePlayPause()
                        }
                        RoundIcon(Icons.Rounded.SkipNext, "Next", 38) { OmniNotificationListenerService.skipNext() }
                    }
                }
            }

            if (!connected) {
                item(key = "access") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0x26FFFFFF))
                            .padding(16.dp)
                    ) {
                        Text(
                            "OmniHome needs notification access to show your notifications here.",
                            color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Allow",
                            color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable { vm.requestPermission("notification_access") }
                                .padding(horizontal = 22.dp, vertical = 9.dp)
                        )
                    }
                }
            } else {
                item(key = "title") {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp, start = 6.dp)) {
                        Text(
                            if (notifications.isEmpty()) "No Notifications" else "Notification Center",
                            color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        if (notifications.isNotEmpty()) {
                            Text(
                                "Clear all",
                                color = Color.White, fontSize = 13.sp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0x33FFFFFF))
                                    .clickable {
                                        notifications.forEach { OmniNotificationListenerService.dismissNotification(it.key) }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                if (options.notificationGroupByApp) {
                    val groups = notifications.groupBy { it.packageName }.values.toList()
                    groups.forEach { group ->
                        val first = group.first()
                        val pkg = first.packageName
                        val open = pkg in expandedGroups
                        item(key = "head_$pkg") {
                            GroupHeader(
                                app = byPackage[pkg],
                                name = first.appName,
                                time = timeAgo(first.timestampMillis, now),
                                count = group.size,
                                expanded = open,
                                onToggle = { expandedGroups = if (open) expandedGroups - pkg else expandedGroups + pkg },
                                onClear = { group.forEach { OmniNotificationListenerService.dismissNotification(it.key) } }
                            )
                        }
                        val shown = if (open) group else group.take(1)
                        shown.forEach { n ->
                            item(key = n.key) {
                                SwipeToClear(n.key) {
                                    NotificationCard(visible(n, options.notificationShowPreviews), onOpened = close)
                                }
                            }
                        }
                    }
                } else {
                    notifications.forEach { n ->
                        item(key = n.key) {
                            SwipeToClear(n.key) {
                                Column {
                                    GroupHeader(
                                        app = byPackage[n.packageName],
                                        name = n.appName,
                                        time = timeAgo(n.timestampMillis, now),
                                        count = 1,
                                        expanded = false,
                                        onToggle = {},
                                        onClear = { OmniNotificationListenerService.dismissNotification(n.key) }
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    NotificationCard(visible(n, options.notificationShowPreviews), onOpened = close)
                                }
                            }
                        }
                    }
                }
            }
        }

        // flashlight and camera, with the handle that closes the screen between them
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 34.dp, vertical = 10.dp)
        ) {
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(if (telemetry.isTorchOn) Color.White else Color(0x40FFFFFF))
            ) {
                RoundIcon(Icons.Rounded.FlashlightOn, "Flashlight", 50, if (telemetry.isTorchOn) Color.Black else Color.White) {
                    vm.telemetryProvider.toggleTorch()
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .clickable { close() }
                    .pointerInput(Unit) {
                        var total = 0f
                        detectVerticalDragGestures(
                            onDragStart = { total = 0f },
                            onDragEnd = { if (total < -30.dp.toPx()) close() }
                        ) { change, dy ->
                            change.consume()
                            total += dy
                        }
                    }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(width = 120.dp, height = 5.dp)
                            .clip(CircleShape)
                            .background(Color(0xCCFFFFFF))
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Swipe up to close", color = Color(0x99FFFFFF), fontSize = 11.sp)
                }
            }
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(Color(0x40FFFFFF))
            ) {
                RoundIcon(Icons.Rounded.CameraAlt, "Camera", 50) {
                    if (openCameraApp(context)) close() else vm.showToast("No camera app found")
                }
            }
        }
    }
}

private fun visible(n: NotificationPreview, previews: Boolean): NotificationPreview =
    if (previews) n else n.copy(title = n.appName, text = "Notification")

@Composable
private fun RoundIcon(icon: ImageVector, description: String, sizeDp: Int, tint: Color = Color.White, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Icon(icon, description, tint = tint, modifier = Modifier.size((sizeDp * 0.52f).dp))
    }
}

@Composable
private fun GroupHeader(
    app: AppEntry?,
    name: String,
    time: String,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    onClear: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 6.dp)
    ) {
        AppIconImage(app, 22.dp, RoundedCornerShape(27))
        Spacer(Modifier.width(8.dp))
        Text(
            name.uppercase(),
            color = Color(0xE6FFFFFF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(Modifier.width(8.dp))
        Text(time, color = Color(0x99FFFFFF), fontSize = 12.sp, maxLines = 1)
        Spacer(Modifier.weight(1f))
        if (count > 1) {
            Text(
                if (expanded) "Show less" else "${count - 1} more",
                color = Color.White, fontSize = 12.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0x33FFFFFF))
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Icon(
            Icons.Rounded.Close, "Clear", tint = Color.White,
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(Color(0x33FFFFFF))
                .clickable(onClick = onClear)
                .padding(5.dp)
        )
    }
}

/** Drag the content sideways past a third of its width to clear the notification. */
@Composable
private fun SwipeToClear(key: String, content: @Composable () -> Unit) {
    var dx by remember(key) { mutableFloatStateOf(0f) }
    val shown by animateFloatAsState(dx, label = "swipe")
    Box(
        Modifier
            .fillMaxWidth()
            .offset { IntOffset(shown.roundToInt(), 0) }
            .graphicsLayer { alpha = (1f - abs(shown) / 700f).coerceIn(0.25f, 1f) }
            .pointerInput(key) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (abs(dx) > size.width * 0.33f) OmniNotificationListenerService.dismissNotification(key)
                        dx = 0f
                    },
                    onDragCancel = { dx = 0f }
                ) { change, amount ->
                    change.consume()
                    dx += amount
                }
            }
    ) { content() }
}

package com.omnihome.launcher.ui.extras

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.omnihome.launcher.data.model.LookConfig
import com.omnihome.launcher.data.model.MediaPlaybackState
import com.omnihome.launcher.data.model.NotificationPreview
import com.omnihome.launcher.data.model.SystemTelemetry
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.components.NotificationCard
import com.omnihome.launcher.ui.components.OmniHapticKind
import com.omnihome.launcher.ui.components.rememberOmniHaptic
import com.omnihome.launcher.ui.look.DotMatrixTimeText
import com.omnihome.launcher.ui.look.omniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LauncherLockPage(
    look: LookConfig,
    telemetry: SystemTelemetry,
    notifications: List<NotificationPreview>,
    media: MediaPlaybackState,
    onChangeStyle: (Int) -> Unit,
    onChangePhoto: (String?) -> Unit,
    onDismiss: () -> Unit,
    hideNotificationPreviews: Boolean = false,
    lockedPackages: Set<String> = emptySet()
) {
    val context = LocalContext.current
    val tokens = LocalOmniTokens.current
    val liquid = LocalOmniLiquidGlass.current
    val haptic = rememberOmniHaptic()
    var dragY by remember { mutableFloatStateOf(0f) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            onChangePhoto(uri.toString())
        }
    }

    val nextAlarmLabel = remember(telemetry.minutes, telemetry.hours) {
        runCatching {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val info = am.nextAlarmClock ?: return@runCatching ""
            val is24 = DateFormat.is24HourFormat(context)
            val fmt = SimpleDateFormat(if (is24) "EEE HH:mm" else "EEE h:mm a", Locale.getDefault())
            fmt.format(Date(info.triggerTime))
        }.getOrDefault("")
    }

    val styleIdx = look.lockClockStyle.coerceIn(0, 2)
    val styleNames = listOf("Classic", "Stacked", "Dot Matrix")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.wallpaperBrush)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { dragY = 0f },
                    onVerticalDrag = { change, dy ->
                        change.consume()
                        dragY += dy
                        if (dragY < -90f) {
                            haptic(OmniHapticKind.SNAP)
                            onDismiss()
                        }
                    }
                )
            }
    ) {
        if (!look.lockPhotoUri.isNullOrBlank()) {
            AsyncImage(
                model = look.lockPhotoUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x8804070F), Color(0x4404070F), Color(0xBB04070F))
                    )
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            // Top bar: page tag + style & photo actions
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x44000000))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                    Text("Launcher Page", color = Color.White, fontSize = 11.sp)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = styleNames[styleIdx],
                    color = Color.White,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x44000000))
                        .clickable { onChangeStyle((styleIdx + 1) % 3) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = { photoPicker.launch(arrayOf("image/*")) },
                    modifier = Modifier.size(32.dp).clip(CircleShape).background(Color(0x44000000))
                ) {
                    Icon(Icons.Rounded.Photo, contentDescription = "Pick photo", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp).clip(CircleShape).background(Color(0x44000000))
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Return home", tint = Color.White, modifier = Modifier.size(17.dp))
                }
            }

            Spacer(Modifier.height(22.dp))

            // Big Date & Alarm line
            Text(
                text = telemetry.dateText.uppercase(),
                color = Color(0xE6FFFFFF),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.4.sp
            )

            // Big Clock styles
            when (styleIdx) {
                0 -> {
                    Text(
                        text = telemetry.timeText,
                        color = Color.White,
                        fontSize = 84.sp,
                        fontWeight = FontWeight.Light,
                        fontFamily = FontFamily.Serif
                    )
                }
                1 -> {
                    val parts = telemetry.timeText.split(":")
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = parts.getOrNull(0) ?: telemetry.timeText,
                            color = Color.White,
                            fontSize = 84.sp,
                            lineHeight = 80.sp,
                            fontWeight = FontWeight.Black
                        )
                        if (parts.size > 1) {
                            Text(
                                text = parts[1],
                                color = tokens.accent,
                                fontSize = 84.sp,
                                lineHeight = 80.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
                else -> {
                    DotMatrixTimeText(
                        text = telemetry.timeText,
                        dotSize = 7.5.dp,
                        color = Color.White,
                        modifier = Modifier.padding(vertical = 14.dp)
                    )
                }
            }

            // Next alarm + Weather line
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (nextAlarmLabel.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Alarm, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(15.dp))
                        Text(nextAlarmLabel, color = Color(0xE6FFFFFF), fontSize = 12.sp)
                    }
                }
                if (telemetry.weatherLoaded) {
                    Text(
                        text = "${telemetry.weatherTempC}° ${telemetry.weatherCondition}",
                        color = Color(0xE6FFFFFF),
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Music player card
            if (media.hasSession) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .omniLiquidGlass(RoundedCornerShape(22.dp), tokens, liquid, surfaceAlpha = 0.56f)
                        .padding(12.dp)
                ) {
                    if (media.artwork != null) {
                        Image(
                            bitmap = media.artwork,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(tokens.accent.copy(alpha = 0.25f))
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(media.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (media.artist.isNotBlank()) {
                            Text(media.artist, color = Color(0xB3FFFFFF), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    IconButton(onClick = { OmniNotificationListenerService.skipPrevious() }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White)
                    }
                    IconButton(onClick = { OmniNotificationListenerService.togglePlayPause() }, modifier = Modifier.size(38.dp)) {
                        Icon(
                            if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or pause",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = { OmniNotificationListenerService.skipNext() }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // Notifications list
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                items(notifications.take(8), key = { it.key }) { item ->
                    val shown = remember(item, hideNotificationPreviews, lockedPackages) {
                        redactNotification(item, hideNotificationPreviews, lockedPackages)
                    }
                    NotificationCard(
                        n = shown,
                        onOpened = onDismiss
                    )
                }
            }

            // Bottom unlock hint
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Text("Swipe up to open Home", color = Color(0xCCFFFFFF), fontSize = 12.sp)
            }
        }
    }
}

private fun redactNotification(
    item: NotificationPreview,
    hidePreviews: Boolean,
    lockedPackages: Set<String>
): NotificationPreview {
    val isAppLocked = item.packageName in lockedPackages
    if (!hidePreviews && !isAppLocked) return item
    return if (isAppLocked) {
        item.copy(
            title = item.appName.ifBlank { "Locked app" },
            text = "Message hidden",
            avatar = null,
            canReply = false,
            actions = emptyList()
        )
    } else {
        item.copy(
            text = "Message hidden",
            canReply = false,
            actions = emptyList()
        )
    }
}
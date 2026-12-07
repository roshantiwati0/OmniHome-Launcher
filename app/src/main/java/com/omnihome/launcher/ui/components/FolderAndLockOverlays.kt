package com.omnihome.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.omniGlassCard

@Composable
fun FolderPreviewTile(
    folder: HomeFolder,
    allApps: List<AppEntry>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val folderApps = remember(folder.packageNames, allApps) {
        folder.packageNames.mapNotNull { pkg -> allApps.firstOrNull { it.packageName == pkg } }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(58.dp)
                .omniGlassCard(18.dp, 0.55f)
                .padding(6.dp)
        ) {
            when (folder.style) {
                FolderStyle.GRID, FolderStyle.IOS_BLUR -> {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        for (r in 0..1) {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                for (c in 0..1) {
                                    val app = folderApps.getOrNull(r * 2 + c)
                                    MiniFolderAppIcon(app, Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
                FolderStyle.STACK -> {
                    folderApps.take(3).reversed().forEachIndexed { idx, app ->
                        MiniFolderAppIcon(
                            app = app,
                            modifier = Modifier
                                .size(30.dp)
                                .graphicsLayer {
                                    translationX = (idx - 1) * 8f
                                    translationY = (1 - idx) * 6f
                                }
                        )
                    }
                }
                FolderStyle.FAN -> {
                    folderApps.take(3).forEachIndexed { idx, app ->
                        MiniFolderAppIcon(
                            app = app,
                            modifier = Modifier
                                .size(26.dp)
                                .graphicsLayer {
                                    rotationZ = (idx - 1) * 18f
                                    translationX = (idx - 1) * 12f
                                }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = folder.name,
            color = tokens.textPrimary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MiniFolderAppIcon(app: AppEntry?, modifier: Modifier = Modifier) {
    if (app == null) {
        Box(modifier = modifier)
        return
    }
    val bmp = remember(app.packageName, app.icon) {
        app.icon?.let { runCatching { it.toBitmap(48, 48).asImageBitmap() }.getOrNull() }
    }
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = app.displayName,
            modifier = modifier.clip(RoundedCornerShape(6.dp))
        )
    } else {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0x55FFFFFF))
        )
    }
}

@Composable
fun ExpandedFolderOverlay(
    folder: HomeFolder,
    allApps: List<AppEntry>,
    iconShape: IconShape,
    badgeStyle: BadgeStyle,
    onLaunchApp: (AppEntry) -> Unit,
    onDeleteFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    val folderApps = remember(folder.packageNames, allApps) {
        folder.packageNames.mapNotNull { pkg -> allApps.firstOrNull { it.packageName == pkg } }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA05070D))
            .clickable { onDismiss() }
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .omniGlassCard(30.dp, 0.85f)
                .clickable(enabled = false) {}
                .padding(20.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(folder.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Row {
                    IconButton(onClick = onDeleteFolder) {
                        Icon(Icons.Rounded.DeleteOutline, "Delete Folder", tint = Color(0xFFFB7185))
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, "Close", tint = Color.White)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 320.dp)
            ) {
                items(folderApps, key = { it.packageName }) { app ->
                    AppIconView(
                        app = app,
                        iconShape = iconShape,
                        badgeStyle = badgeStyle,
                        onTap = {
                            onDismiss()
                            onLaunchApp(app)
                        },
                        onSwipeUp = {},
                        onToggleFavorite = {},
                        onToggleDock = {},
                        onToggleHidden = {},
                        onToggleLock = {},
                        onRename = {},
                        onUninstall = {}
                    )
                }
            }
        }
    }
}

@Composable
fun PopupWidgetAppSheet(
    app: AppEntry,
    notifications: List<NotificationPreview>,
    onOpenApp: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    val appNotifs = notifications.filter { it.packageName == app.packageName }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x9904060C))
            .clickable { onDismiss() }
            .padding(24.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .omniGlassCard(28.dp, 0.88f)
                .clickable(enabled = false) {}
                .padding(20.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text("${app.displayName} Pop-up", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Category: ${app.category.title} • Unread: ${app.badgeCount}", color = tokens.textSecondary, fontSize = 12.sp)
                }
                Button(onClick = {
                    onDismiss()
                    onOpenApp()
                }) {
                    Text("Open")
                }
            }
            if (appNotifs.isEmpty()) {
                Text("No active notifications for ${app.displayName}.", color = tokens.textSecondary, fontSize = 13.sp)
            } else {
                appNotifs.take(4).forEach { n ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x1EFFFFFF))
                            .padding(12.dp)
                    ) {
                        Text(n.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(n.text, color = tokens.textSecondary, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun AppLockOverlay(
    targetName: String,
    expectedPin: String,
    useBiometric: Boolean,
    onRequestBiometric: () -> Unit,
    onUnlocked: () -> Unit,
    onCancel: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    LaunchedEffect(targetName, useBiometric) {
        if (useBiometric) onRequestBiometric()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE605070E))
            .padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .omniGlassCard(30.dp, 0.9f)
                .padding(24.dp)
        ) {
            Icon(Icons.Rounded.Lock, null, tint = Color(0xFFFACC15), modifier = Modifier.size(36.dp))
            Text("Unlock $targetName", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(4) { idx ->
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    error -> Color(0xFFEF4444)
                                    idx < pinInput.length -> Color(0xFF22D3EE)
                                    else -> Color(0x33FFFFFF)
                                }
                            )
                    )
                }
            }
            if (error) {
                Text("Incorrect PIN (default: $expectedPin)", color = Color(0xFFFB7185), fontSize = 12.sp)
            }
            // Numeric Keypad
            val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("Bio", "0", "⌫"))
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEach { key ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(Color(0x22FFFFFF))
                                .border(1.dp, Color(0x22FFFFFF), CircleShape)
                                .clickable {
                                    error = false
                                    when (key) {
                                        "Bio" -> onRequestBiometric()
                                        "⌫" -> if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                                        else -> {
                                            if (pinInput.length < 4) {
                                                pinInput += key
                                                if (pinInput.length == 4) {
                                                    if (pinInput == expectedPin) {
                                                        onUnlocked()
                                                    } else {
                                                        error = true
                                                        pinInput = ""
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                        ) {
                            if (key == "Bio") {
                                Icon(Icons.Rounded.Fingerprint, "Biometric", tint = Color(0xFF22D3EE))
                            } else {
                                Text(key, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
            TextButton(onClick = onCancel) {
                Text("Cancel", color = Color(0xFF94A3B8))
            }
        }
    }
}

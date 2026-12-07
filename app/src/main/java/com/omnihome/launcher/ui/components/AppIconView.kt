package com.omnihome.launcher.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import coil.compose.AsyncImage
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.BadgeStyle
import com.omnihome.launcher.data.model.IconShape
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.iconShapeToCompose

@Composable
fun AppIconView(
    app: AppEntry,
    iconShape: IconShape,
    badgeStyle: BadgeStyle,
    showLabel: Boolean = true,
    iconSize: Dp = 54.dp,
    jiggleMode: Boolean = false,
    minimalDot: Boolean = false,
    onTap: () -> Unit,
    onSwipeUp: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleDock: () -> Unit,
    onToggleHidden: () -> Unit,
    onToggleLock: () -> Unit,
    onRename: (String) -> Unit,
    onUninstall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    var showMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "jiggle")
    val jiggleAngle by infiniteTransition.animateFloat(
        initialValue = -2.2f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(140, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "jiggleRot"
    )

    val bitmap = remember(app.packageName, app.customIconPackDrawable, app.icon) {
        val drawable = app.customIconPackDrawable ?: app.icon
        drawable?.let { runCatching { it.toBitmap(128, 128).asImageBitmap() }.getOrNull() }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .graphicsLayer {
                if (jiggleMode) rotationZ = jiggleAngle
            }
            .pointerInput(app.packageName) {
                detectTapGestures(
                    onTap = { onTap() },
                    onLongPress = { showMenu = true }
                )
            }
            .pointerInput(app.packageName) {
                var dragY = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragY = 0f },
                    onVerticalDrag = { _, amount -> dragY += amount },
                    onDragEnd = { if (dragY < -42f) onSwipeUp() }
                )
            }
            .padding(vertical = 4.dp, horizontal = 2.dp)
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            val shape = iconShapeToCompose(iconShape)
            if (minimalDot) {
                Box(
                    modifier = Modifier
                        .size(iconSize * 0.48f)
                        .clip(CircleShape)
                        .background(tokens.accent)
                )
            } else if (!app.customPhotoUri.isNullOrBlank()) {
                AsyncImage(
                    model = app.customPhotoUri,
                    contentDescription = app.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(iconSize)
                        .clip(shape)
                )
            } else if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = app.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(iconSize)
                        .clip(shape)
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(iconSize)
                        .clip(shape)
                        .background(tokens.accent.copy(alpha = 0.85f))
                ) {
                    Text(
                        text = app.displayName.take(1).uppercase(),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                }
            }

            // Notification Badge (Nova Numeric or Minimal Dot)
            if (app.badgeCount > 0 && badgeStyle != BadgeStyle.NONE) {
                if (badgeStyle == BadgeStyle.NUMERIC) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .offset(x = 4.dp, y = (-4).dp)
                            .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444))
                            .border(1.5.dp, Color(0xFF0B0E17), CircleShape)
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = if (app.badgeCount > 99) "99+" else app.badgeCount.toString(),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .offset(x = 2.dp, y = (-2).dp)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(tokens.accentSecondary)
                            .border(1.5.dp, Color(0xFF0B0E17), CircleShape)
                    )
                }
            }

            // Lock indicator
            if (app.isLocked) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC0F172A))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Locked",
                        tint = Color(0xFFFACC15),
                        modifier = Modifier.size(10.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false }
            ) {
                DropdownMenuItem(
                    text = { Text(if (app.isFavorite) "Remove Favorite" else "Pin to Favorites") },
                    leadingIcon = { Icon(Icons.Rounded.Star, null) },
                    onClick = { showMenu = false; onToggleFavorite() }
                )
                DropdownMenuItem(
                    text = { Text(if (app.isInDock) "Remove from Dock" else "Add to Dock") },
                    leadingIcon = { Icon(Icons.Rounded.VerticalAlignBottom, null) },
                    onClick = { showMenu = false; onToggleDock() }
                )
                DropdownMenuItem(
                    text = { Text("Rename App") },
                    leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                    onClick = { showMenu = false; showRenameDialog = true }
                )
                DropdownMenuItem(
                    text = { Text(if (app.isLocked) "Unlock App" else "Biometric Lock") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, null) },
                    onClick = { showMenu = false; onToggleLock() }
                )
                DropdownMenuItem(
                    text = { Text(if (app.isHidden) "Unhide App" else "Hide in Vault") },
                    leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null) },
                    onClick = { showMenu = false; onToggleHidden() }
                )
                DropdownMenuItem(
                    text = { Text("Pop-up Widget / Shortcut") },
                    leadingIcon = { Icon(Icons.Rounded.Widgets, null) },
                    onClick = { showMenu = false; onSwipeUp() }
                )
                DropdownMenuItem(
                    text = { Text("Uninstall", color = Color(0xFFEF4444)) },
                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = Color(0xFFEF4444)) },
                    onClick = { showMenu = false; onUninstall() }
                )
            }
        }

        if (showLabel) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = app.displayName,
                color = tokens.textPrimary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }

    if (showRenameDialog) {
        var text by remember { mutableStateOf(app.displayName) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename ${app.label}") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text("Custom Name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRename(text)
                    showRenameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }
}

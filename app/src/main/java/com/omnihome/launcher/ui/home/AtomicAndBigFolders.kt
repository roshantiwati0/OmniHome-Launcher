package com.omnihome.launcher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.HomeFolder
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.MediaPlaybackState
import com.omnihome.launcher.data.model.NotificationPreview
import com.omnihome.launcher.data.model.ReadyWidgetKind
import com.omnihome.launcher.data.model.SystemTelemetry
import com.omnihome.launcher.data.model.WidgetInstance
import com.omnihome.launcher.data.model.WidgetStyle
import com.omnihome.launcher.ui.components.AppIconImage
import com.omnihome.launcher.ui.components.NotificationBadge
import com.omnihome.launcher.ui.components.trackIconBounds
import com.omnihome.launcher.ui.look.omniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.iconShapeToCompose
import com.omnihome.launcher.ui.widgets.LocalWidgetDefaultCornerDp
import com.omnihome.launcher.ui.widgets.ReadyWidget
import com.omnihome.launcher.ui.workbench.WorkbenchSet

sealed class BigFolderTapResult {
    data class LaunchApp(val appKey: String) : BigFolderTapResult()
    data object OpenFolder : BigFolderTapResult()
}

fun resolveBigFolderTap(folder: HomeFolder, relX: Float, relY: Float): BigFolderTapResult {
    // Top title area (top 20%) always opens the folder overlay
    if (relY < 0.20f) return BigFolderTapResult.OpenFolder
    val gridX = ((relX - 0.05f) / 0.90f).coerceIn(0f, 0.999f)
    val gridY = ((relY - 0.20f) / 0.76f).coerceIn(0f, 0.999f)
    val col = (gridX * 3f).toInt().coerceIn(0, 2)
    val row = (gridY * 3f).toInt().coerceIn(0, 2)
    val slot = row * 3 + col
    val keys = folder.appKeys
    if (slot == 8 && keys.size > 9) return BigFolderTapResult.OpenFolder
    val picked = keys.getOrNull(slot) ?: return BigFolderTapResult.OpenFolder
    return BigFolderTapResult.LaunchApp(picked)
}

@Composable
fun BigFolderHomeCard(
    folder: HomeFolder,
    appMap: Map<String, AppEntry>,
    settings: LauncherSettings,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val liquid = LocalOmniLiquidGlass.current
    val apps = remember(folder.appKeys, appMap) { folder.appKeys.mapNotNull { appMap[it] } }
    val badgeTotal = apps.sumOf { it.badgeCount }
    val shape = iconShapeToCompose(settings.iconShape)
    val customUri = settings.folderCustomIcons[folder.id]
    val cardCorner = LocalWidgetDefaultCornerDp.current ?: 24.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .omniLiquidGlass(
                shape = RoundedCornerShape(cardCorner),
                tokens = tokens,
                liquidGlass = liquid,
                surfaceAlpha = if (liquid) 0.48f else 0.72f
            )
    ) {
        val cardW = maxWidth
        val cardH = maxHeight
        val headerH = cardH * 0.20f

        // Header bar (title + badge count; tap opens folder)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(headerH)
                .padding(horizontal = 10.dp)
        ) {
            Text(
                text = folder.name,
                color = tokens.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (badgeTotal > 0) {
                NotificationBadge(count = badgeTotal, style = settings.badgeStyle)
            } else if (!customUri.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(tokens.accent)
                )
            }
        }

        // 3x3 direct-launch tiles matching resolveBigFolderTap() geometry
        val gridLeft = cardW * 0.05f
        val gridTop = headerH
        val gridW = cardW * 0.90f
        val gridH = cardH * 0.76f
        val cellW = gridW / 3f
        val cellH = gridH / 3f
        val iconSide = (minOf(cellW.value, cellH.value) * 0.74f).dp.coerceIn(22.dp, 46.dp)

        for (slot in 0 until 9) {
            val col = slot % 3
            val row = slot / 3
            val tileX = gridLeft + cellW * col
            val tileY = gridTop + cellH * row
            val isOverflowCell = slot == 8 && apps.size > 9
            val app = if (!isOverflowCell) apps.getOrNull(slot) else null

            if (isOverflowCell || app != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset(x = tileX, y = tileY)
                        .width(cellW)
                        .height(cellH)
                ) {
                    if (isOverflowCell) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(iconSide)
                                .clip(shape)
                                .background(tokens.textPrimary.copy(alpha = 0.14f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "Open folder",
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(iconSide * 0.56f)
                            )
                        }
                    } else if (app != null) {
                        Box {
                            AppIconImage(app = app, size = iconSide, shape = shape, modifier = Modifier.trackIconBounds(app.key))
                            if (app.badgeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFF3B30))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AtomicAppHomeCard(
    itemId: String,
    app: AppEntry?,
    spanX: Int,
    spanY: Int,
    settings: LauncherSettings,
    vm: MainViewModel,
    notifications: List<NotificationPreview>,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val liquid = LocalOmniLiquidGlass.current
    val shape = iconShapeToCompose(settings.iconShape)
    val atomicCfg = app?.let { settings.atomicCards[itemId] ?: settings.atomicCards[it.key] }
    val pairedKind = atomicCfg?.widgetKind
    val cardCorner = LocalWidgetDefaultCornerDp.current ?: 24.dp

    if (pairedKind != null) {
        val syntheticWidget = remember(itemId, pairedKind, tokens.accent) {
            WidgetInstance(
                id = "atomic-$itemId",
                readyKind = pairedKind,
                style = WidgetStyle(
                    accentColor = settings.accentOverrideHex ?: 0xFF38BDF8L
                )
            )
        }
        Box(
            modifier = modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(cardCorner))
        ) {
            ReadyWidget(
                widget = syntheticWidget,
                vm = vm,
                modifier = Modifier.fillMaxSize()
            )
            if (app != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x88000000))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    AppIconImage(app = app, size = 14.dp, shape = CircleShape)
                }
            }
        }
        return
    }

    val pkgNotifs = remember(notifications, app) {
        if (app == null) emptyList() else notifications.filter { it.packageName == app.packageName }
    }
    val latestNotif = pkgNotifs.firstOrNull()
    val compact = spanY == 1

    Box(
        modifier = modifier
            .fillMaxSize()
            .omniLiquidGlass(
                shape = RoundedCornerShape(cardCorner),
                tokens = tokens,
                liquidGlass = liquid,
                surfaceAlpha = if (liquid) 0.50f else 0.78f
            )
            .padding(horizontal = 12.dp, vertical = if (compact) 8.dp else 12.dp)
    ) {
        if (compact) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxSize()
            ) {
                AppIconImage(app = app, size = 38.dp, shape = shape)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app?.displayName ?: "App",
                        color = tokens.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sub = if (latestNotif != null) {
                        if (settings.hideNotificationPreviews) {
                            if (pkgNotifs.size > 1) "${pkgNotifs.size} notifications hidden" else "Notification hidden"
                        } else {
                            "${latestNotif.title}: ${latestNotif.text}".trim(' ', ':').ifBlank { app?.category?.title ?: "" }
                        }
                    } else {
                        app?.category?.title ?: ""
                    }
                    if (sub.isNotBlank()) {
                        Text(
                            text = sub,
                            color = tokens.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (app != null && app.badgeCount > 0) {
                    NotificationBadge(count = app.badgeCount, style = settings.badgeStyle)
                }
            }
        } else {
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxSize()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AppIconImage(app = app, size = 44.dp, shape = shape)
                    if (app != null && app.badgeCount > 0) {
                        NotificationBadge(count = app.badgeCount, style = settings.badgeStyle)
                    } else if (latestNotif != null) {
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = app?.displayName ?: "App",
                        color = tokens.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    val detail = if (latestNotif != null) {
                        if (settings.hideNotificationPreviews) {
                            if (pkgNotifs.size > 1) "${pkgNotifs.size} notifications hidden" else "Notification hidden"
                        } else {
                            val t = latestNotif.title.ifBlank { latestNotif.text }
                            val body = if (latestNotif.title.isNotBlank()) latestNotif.text else ""
                            (if (body.isNotBlank()) "$t - $body" else t).ifBlank { app?.category?.title ?: "Tap to open" }
                        }
                    } else {
                        app?.category?.title ?: "Tap to open"
                    }
                    Text(
                        text = detail,
                        color = tokens.textSecondary,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun WorkbenchSetHomeTile(
    set: WorkbenchSet?,
    fallbackTitle: String,
    appMap: Map<String, AppEntry>,
    iconSize: Dp,
    showLabel: Boolean,
    settings: LauncherSettings,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val keys = set?.appKeys.orEmpty()
    val apps = remember(keys, appMap) { keys.mapNotNull { appMap[it] } }
    val shape = iconShapeToCompose(settings.iconShape)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(iconSize)
                .clip(shape)
                .background(tokens.accent.copy(alpha = 0.20f))
                .border(1.dp, tokens.accent.copy(alpha = 0.55f), shape)
                .padding(5.dp)
        ) {
            if (apps.size >= 2) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIconImage(app = apps[0], size = iconSize * 0.36f, shape = RoundedCornerShape(6.dp))
                    AppIconImage(app = apps[1], size = iconSize * 0.36f, shape = RoundedCornerShape(6.dp))
                }
            } else if (apps.isNotEmpty()) {
                AppIconImage(app = apps.first(), size = iconSize * 0.62f, shape = RoundedCornerShape(8.dp))
            } else {
                Icon(Icons.Rounded.Layers, contentDescription = null, tint = tokens.accent)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color(0xDD0F172A))
            ) {
                Icon(Icons.Rounded.Layers, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(10.dp))
            }
        }
        if (showLabel) {
            Spacer(Modifier.height(5.dp))
            com.omnihome.launcher.ui.components.IconLabel(
                text = set?.name ?: fallbackTitle,
                settings = settings,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}
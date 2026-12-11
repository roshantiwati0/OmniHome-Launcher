package com.omnihome.launcher.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import coil.compose.AsyncImage
import com.omnihome.launcher.data.model.IconLookStyle
import com.omnihome.launcher.ui.theme.LocalOmniIconLook
import com.omnihome.launcher.ui.theme.LocalOmniIsLight
import com.omnihome.launcher.ui.theme.LocalOmniLauncherFont
import com.omnihome.launcher.ui.theme.LocalOmniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.BadgeStyle
import com.omnihome.launcher.data.model.FolderStyle
import com.omnihome.launcher.data.model.HomeFolder
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.ui.theme.iconShapeToCompose

/** Holds the last known on-screen bounds of a composable without causing recomposition. */
class BoundsHolder {
    var rect: Rect = Rect.Zero
}

val LabelShadow = Shadow(color = Color(0xB3000000), offset = Offset(0f, 1.5f), blurRadius = 5f)

/** Just the picture of an app, clipped to the chosen icon shape. */
@Composable
fun AppIconImage(
    app: AppEntry?,
    size: Dp,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    val look = LocalOmniIconLook.current
    val tokens = LocalOmniTokens.current
    val isLight = LocalOmniIsLight.current
    val bmp = app?.icon
    val mono = app?.monochromeIcon
    val isHiddenForAnim = app != null && LocalOmniHiddenAppKey.current == app.key
    val pulseScale by animateFloatAsState(
        targetValue = if (app != null && LocalOmniPulsingAppKey.current == app.key) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 560f),
        label = "icon_return_pulse"
    )
    val pulsedModifier = if (pulseScale != 1f || isHiddenForAnim) {
        modifier.graphicsLayer {
            scaleX = pulseScale
            scaleY = pulseScale
            alpha = if (isHiddenForAnim) 0f else 1f
        }
    } else {
        modifier
    }

    if (bmp == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = pulsedModifier
                .size(size)
                .clip(shape)
                .background(Color(0x40FFFFFF))
        ) {
            Text(
                text = app?.displayName?.take(1)?.uppercase() ?: "",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.4f).sp
            )
        }
        return
    }

    when (look) {
        IconLookStyle.ORIGINAL -> {
            Image(
                bitmap = bmp,
                contentDescription = app.displayName,
                contentScale = if (app.iconPreShaped) ContentScale.Fit else ContentScale.Crop,
                modifier = pulsedModifier
                    .size(size)
                    .then(if (app.iconPreShaped) Modifier else Modifier.clip(shape))
            )
        }
        IconLookStyle.MONOCHROME -> {
            if (mono != null) {
                val bgCol = if (isLight) tokens.accent.copy(alpha = 0.22f) else Color(0xFF151926)
                val fgCol = if (isLight) tokens.accent else tokens.accent
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = pulsedModifier
                        .size(size)
                        .clip(shape)
                        .background(bgCol)
                        .border(0.6.dp, tokens.accent.copy(alpha = 0.35f), shape)
                ) {
                    Image(
                        bitmap = mono,
                        contentDescription = app.displayName,
                        colorFilter = ColorFilter.tint(fgCol, BlendMode.SrcIn),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(size)
                    )
                }
            } else {
                val grayMatrix = remember { ColorMatrix().apply { setToSaturation(0.05f) } }
                Image(
                    bitmap = bmp,
                    contentDescription = app.displayName,
                    colorFilter = ColorFilter.colorMatrix(grayMatrix),
                    contentScale = if (app.iconPreShaped) ContentScale.Fit else ContentScale.Crop,
                    modifier = pulsedModifier
                        .size(size)
                        .then(if (app.iconPreShaped) Modifier else Modifier.clip(shape))
                        .border(0.8.dp, tokens.accent.copy(alpha = 0.35f), shape)
                )
            }
        }
        IconLookStyle.TINTED -> {
            if (mono != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = pulsedModifier
                        .size(size)
                        .clip(shape)
                        .background(
                            Brush.linearGradient(
                                listOf(tokens.accent.copy(alpha = 0.88f), tokens.accentSecondary.copy(alpha = 0.72f))
                            )
                        )
                ) {
                    Image(
                        bitmap = mono,
                        contentDescription = app.displayName,
                        colorFilter = ColorFilter.tint(Color.White, BlendMode.SrcIn),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(size)
                    )
                }
            } else {
                Box(modifier = pulsedModifier.size(size).clip(shape)) {
                    Image(
                        bitmap = bmp,
                        contentDescription = app.displayName,
                        colorFilter = ColorFilter.tint(tokens.accent.copy(alpha = 0.78f), BlendMode.Color),
                        contentScale = if (app.iconPreShaped) ContentScale.Fit else ContentScale.Crop,
                        modifier = Modifier.size(size)
                    )
                }
            }
        }
        IconLookStyle.CLEAR_GLASS -> {
            val glassTint = ColorFilter.colorMatrix(
                remember { ColorMatrix().apply { setToSaturation(0.25f) } }
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = pulsedModifier
                    .size(size)
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.34f),
                                Color.White.copy(alpha = 0.08f),
                                Color.White.copy(alpha = 0.18f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.85f),
                                Color.White.copy(alpha = 0.14f),
                                Color.White.copy(alpha = 0.55f)
                            )
                        ),
                        shape = shape
                    )
            ) {
                Image(
                    bitmap = if (mono != null) mono else bmp,
                    contentDescription = app.displayName,
                    colorFilter = if (mono != null) ColorFilter.tint(Color.White.copy(alpha = 0.92f), BlendMode.SrcIn) else glassTint,
                    alpha = if (mono != null) 0.92f else 0.78f,
                    contentScale = if (app.iconPreShaped || mono != null) ContentScale.Fit else ContentScale.Crop,
                    modifier = Modifier.size(size * if (mono != null) 0.96f else 0.78f).clip(shape)
                )
            }
        }
    }
}

@Composable
fun NotificationBadge(count: Int, style: BadgeStyle, modifier: Modifier = Modifier) {
    if (count <= 0 || style == BadgeStyle.NONE) return
    if (style == BadgeStyle.DOT) {
        Box(
            modifier = modifier
                .size(11.dp)
                .clip(CircleShape)
                .background(Color(0xFFFF3B30))
                .border(1.5.dp, Color.White, CircleShape)
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                .clip(CircleShape)
                .background(Color(0xFFFF3B30))
                .padding(horizontal = 4.dp)
        ) {
            Text(
                text = if (count > 99) "99+" else count.toString(),
                color = Color.White,
                fontSize = 10.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun IconLabel(
    text: String,
    settings: LauncherSettings,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    maxLines: Int = 1
) {
    Text(
        text = text,
        color = color,
        fontSize = settings.labelSizeSp.sp,
        lineHeight = (settings.labelSizeSp + 3).sp,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        style = TextStyle(shadow = LabelShadow, fontFamily = LocalOmniLauncherFont.current),
        modifier = modifier
    )
}

/**
 * Icon with badge and optional label. It handles no touches: the desktop engine does
 * its own hit testing, and lists wrap it in [AppIconButton].
 */
@Composable
fun AppIconTile(
    app: AppEntry?,
    settings: LauncherSettings,
    iconSize: Dp,
    showLabel: Boolean,
    modifier: Modifier = Modifier,
    labelColor: Color = Color.White,
    shape: Shape = iconShapeToCompose(settings.iconShape),
    labelOverride: String? = null,
    trackLaunchBounds: Boolean = false,
    onIconBounds: ((Rect) -> Unit)? = null
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Box(
            modifier = Modifier
                .then(if (trackLaunchBounds) Modifier.trackIconBounds(app?.key) else Modifier)
                .then(
                    if (onIconBounds != null) {
                        Modifier.onGloballyPositioned { if (it.isAttached) onIconBounds(it.boundsInRoot()) }
                    } else {
                        Modifier
                    }
                )
        ) {
            AppIconImage(app = app, size = iconSize, shape = shape)
            if (app != null) {
                NotificationBadge(
                    count = app.badgeCount,
                    style = settings.badgeStyle,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 5.dp, y = (-5).dp)
                )
                if (app.isWorkProfile) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset(x = (-3).dp, y = 4.dp)
                            .size(17.dp)
                            .clip(CircleShape)
                            .background(Color(0xE60F172A))
                            .border(0.6.dp, Color(0x55FFFFFF), CircleShape)
                    ) {
                        Icon(Icons.Rounded.Work, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(10.dp))
                    }
                }
                if (app.isLocked) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 4.dp, y = 4.dp)
                            .size(17.dp)
                            .clip(CircleShape)
                            .background(Color(0xE6111827))
                    ) {
                        Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(10.dp))
                    }
                }
            }
        }
        if (showLabel) {
            Spacer(Modifier.height(5.dp))
            IconLabel(
                text = labelOverride ?: app?.displayName ?: "",
                settings = settings,
                color = labelColor,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}

/** Tappable icon for lists and grids. Long press reports where the icon is on screen. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppIconButton(
    app: AppEntry,
    settings: LauncherSettings,
    iconSize: Dp,
    showLabel: Boolean,
    onClick: () -> Unit,
    onLongClick: (Rect) -> Unit,
    modifier: Modifier = Modifier,
    labelColor: Color = Color.White,
    shape: Shape = iconShapeToCompose(settings.iconShape),
    onClickWithBounds: ((Rect) -> Unit)? = null
) {
    val motion = LocalOmniMotion.current
    val haptic = rememberOmniHaptic()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = OmniMotion.snappy(motion),
        label = "press"
    )
    val bounds = remember { BoundsHolder() }
    val iconBounds = remember { BoundsHolder() }
    AppIconTile(
        app = app,
        settings = settings,
        iconSize = iconSize,
        showLabel = showLabel,
        labelColor = labelColor,
        shape = shape,
        trackLaunchBounds = true,
        onIconBounds = { iconBounds.rect = it },
        modifier = modifier
            .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    haptic(OmniHapticKind.TAP)
                    val target = if (iconBounds.rect.width > 4f) iconBounds.rect else bounds.rect
                    if (onClickWithBounds != null) onClickWithBounds(target) else onClick()
                },
                onLongClick = {
                    haptic(OmniHapticKind.LONG_PRESS)
                    onLongClick(bounds.rect)
                }
            )
    )
}

/** The little preview of a folder: grid, iOS 3x3, stack or fan. */
@Composable
fun FolderIconImage(
    apps: List<AppEntry>,
    style: FolderStyle,
    size: Dp,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    when (style) {
        FolderStyle.GRID, FolderStyle.IOS_BLUR -> {
            val perRow = if (style == FolderStyle.IOS_BLUR) 3 else 2
            val pad = size * 0.13f
            val gap = size * 0.06f
            val mini = (size - pad * 2 - gap * (perRow - 1)) / perRow
            val iosFolderShape = RoundedCornerShape(size * 0.225f)
            val resolvedMiniShape = RoundedCornerShape(if (style == FolderStyle.IOS_BLUR) mini * 0.225f else mini * 0.26f)
            val containerShape = if (style == FolderStyle.IOS_BLUR) iosFolderShape else shape
            Box(
                modifier = modifier
                    .size(size)
                    .clip(containerShape)
                    .background(if (LocalOmniLiquidGlass.current) Color(0x3DFFFFFF) else Color(0x59FFFFFF))
                    .border(0.5.dp, Color(0x40FFFFFF), containerShape)
                    .padding(pad)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    apps.take(perRow * perRow).chunked(perRow).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            row.forEach { a -> AppIconImage(a, mini, resolvedMiniShape) }
                        }
                    }
                }
            }
        }
        FolderStyle.STACK -> {
            Box(modifier = modifier.size(size)) {
                val shown = apps.take(3).reversed()
                shown.forEachIndexed { i, a ->
                    val depth = shown.size - 1 - i
                    AppIconImage(
                        app = a,
                        size = size * 0.78f,
                        shape = shape,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset(x = size * 0.11f * depth, y = -(size * 0.11f * depth))
                            .graphicsLayer { alpha = 1f - depth * 0.18f }
                    )
                }
            }
        }
        FolderStyle.FAN -> {
            Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
                val shown = apps.take(3)
                shown.forEachIndexed { i, a ->
                    val angle = (i - (shown.size - 1) / 2f) * 22f
                    AppIconImage(
                        app = a,
                        size = size * 0.66f,
                        shape = shape,
                        modifier = Modifier.graphicsLayer {
                            rotationZ = angle
                            translationX = angle * 0.012f * size.toPx()
                            translationY = kotlin.math.abs(angle) * 0.004f * size.toPx()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun FolderIconTile(
    folder: HomeFolder,
    appMap: Map<String, AppEntry>,
    settings: LauncherSettings,
    iconSize: Dp,
    showLabel: Boolean,
    modifier: Modifier = Modifier,
    shape: Shape = iconShapeToCompose(settings.iconShape)
) {
    val apps = remember(folder.appKeys, appMap) { folder.appKeys.mapNotNull { appMap[it] } }
    val badge = apps.sumOf { it.badgeCount }
    val customUri = settings.folderCustomIcons[folder.id]
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Box {
            if (!customUri.isNullOrBlank()) {
                AsyncImage(
                    model = customUri,
                    contentDescription = folder.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(iconSize)
                        .clip(shape)
                        .border(0.8.dp, Color(0x40FFFFFF), shape)
                )
            } else {
                FolderIconImage(
                    apps = apps,
                    style = folder.style ?: settings.folderStyle,
                    size = iconSize,
                    shape = shape
                )
            }
            NotificationBadge(
                count = badge,
                style = settings.badgeStyle,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 5.dp, y = (-5).dp)
            )
        }
        if (showLabel) {
            Spacer(Modifier.height(5.dp))
            IconLabel(text = folder.name, settings = settings, modifier = Modifier.padding(horizontal = 2.dp))
        }
    }
}

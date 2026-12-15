package com.omnihome.launcher.ui.home

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.ui.look.omniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniTokens

@Composable
private fun RowScope.MenuTile(icon: ImageVector, label: String, onClick: () -> Unit) {
    val tokens = LocalOmniTokens.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(tokens.textPrimary.copy(alpha = 0.12f))
        ) { Icon(icon, null, tint = tokens.textPrimary, modifier = Modifier.size(22.dp)) }
        Text(
            label,
            color = tokens.textPrimary,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
private fun QuickActionPill(icon: ImageVector, label: String, onClick: () -> Unit) {
    val tokens = LocalOmniTokens.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(tokens.textPrimary.copy(alpha = 0.1f))
            .border(1.dp, tokens.textPrimary.copy(alpha = 0.12f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Icon(icon, null, tint = tokens.textPrimary, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = tokens.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** Sheet you get from a long press on empty home space: wallpaper, widgets, home settings, change style, workbench and edit home. */
@Composable
fun HomeMenuSheet(vm: MainViewModel, settings: LauncherSettings) {
    val context = LocalContext.current
    val tokens = LocalOmniTokens.current
    val mode = settings.homeMode
    val close = { vm.setHomeMenuOpen(false) }

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x66000000))
            .pointerInput(Unit) { detectTapGestures { close() } }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(12.dp)
                .omniLiquidGlass(
                    shape = RoundedCornerShape(30.dp),
                    tokens = tokens,
                    liquidGlass = LocalOmniLiquidGlass.current,
                    surfaceAlpha = 0.90f
                )
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(horizontal = 14.dp, vertical = 16.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                MenuTile(Icons.Rounded.Wallpaper, "Wallpaper") {
                    close()
                    runCatching {
                        context.startActivity(
                            Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.onFailure { vm.showToast("No wallpaper app found") }
                }
                MenuTile(Icons.Rounded.Widgets, "Widgets") { vm.openWidgetPicker(false) }
                MenuTile(Icons.Rounded.Tune, "Home settings") {
                    close()
                    vm.openSettingsCategory("home_screen")
                }
                MenuTile(Icons.Rounded.Style, "Change style") {
                    vm.setStylePickerOpen(true)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                MenuTile(Icons.Rounded.Layers, "Workbench") {
                    close()
                    vm.setWorkbenchOpen(true)
                }
                MenuTile(Icons.Rounded.Edit, "Edit home") {
                    vm.requestEditHome()
                }
                MenuTile(Icons.Rounded.Brush, "Studio") {
                    close()
                    vm.setStudioOpen(true)
                }
                MenuTile(Icons.Rounded.Settings, "All settings") {
                    close()
                    vm.setSettingsOpen(true)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 8.dp)
            ) {
                if (mode == HomeMode.GRID || mode == HomeMode.IOS) {
                    QuickActionPill(Icons.Rounded.Add, "New page") {
                        close()
                        vm.addPage(mode)
                        vm.showToast("Page added at the end")
                    }
                }
                if (settings.lockPageEnabled) {
                    QuickActionPill(Icons.Rounded.Lock, "Lock page") {
                        close()
                        vm.setLockPageOpen(true)
                    }
                }
                QuickActionPill(Icons.Rounded.VerticalAlignBottom, if (settings.oneHandMode) "Full reach" else "One-hand") {
                    close()
                    vm.updateSettings { it.copy(oneHandMode = !it.oneHandMode) }
                }
            }

            Text(
                "LAUNCHER STYLE",
                color = tokens.textSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 6.dp, top = 6.dp, bottom = 8.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeMode.entries.forEach { m ->
                    val active = m == mode
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (active) tokens.accent else tokens.textPrimary.copy(alpha = 0.1f))
                            .clickable { vm.setHomeMode(m) }
                            .padding(vertical = 11.dp)
                    ) {
                        Text(
                            if (m == HomeMode.SMART) "Smart" else m.title,
                            color = if (active) Color.White else tokens.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

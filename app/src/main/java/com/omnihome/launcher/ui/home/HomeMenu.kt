package com.omnihome.launcher.ui.home

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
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
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(Color(0x29FFFFFF))
        ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp)) }
        Text(label, color = Color.White, fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Sheet you get from a long press on empty home space: wallpaper, widgets, settings and the style switcher. */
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
                    surfaceAlpha = 0.88f
                )
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(horizontal = 14.dp, vertical = 16.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                MenuTile(Icons.Rounded.Wallpaper, "Wallpaper") {
                    close()
                    runCatching {
                        context.startActivity(
                            Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.onFailure { vm.showToast("No wallpaper app found") }
                }
                MenuTile(Icons.Rounded.Widgets, "Widgets") { vm.openWidgetPicker(false) }
                MenuTile(Icons.Rounded.Brush, "Studio") {
                    close()
                    vm.setStudioOpen(true)
                }
                if (mode == HomeMode.GRID || mode == HomeMode.IOS) {
                    MenuTile(Icons.Rounded.Add, "New page") {
                        close()
                        vm.addPage(mode)
                        vm.showToast("Page added at the end")
                    }
                }
                MenuTile(Icons.Rounded.Settings, "Settings") {
                    close()
                    vm.setSettingsOpen(true)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                MenuTile(Icons.Rounded.Layers, "Workbench") {
                    close()
                    vm.setWorkbenchOpen(true)
                }
                MenuTile(Icons.Rounded.Tune, "Customize") {
                    close()
                    vm.openSettingsTab(1)
                }
                if (settings.lockPageEnabled) {
                    MenuTile(Icons.Rounded.Lock, "Lock page") {
                        close()
                        vm.setLockPageOpen(true)
                    }
                }
                MenuTile(Icons.Rounded.VerticalAlignBottom, if (settings.oneHandMode) "Full reach" else "One-hand") {
                    close()
                    vm.updateSettings { it.copy(oneHandMode = !it.oneHandMode) }
                }
            }

            Text(
                "LAUNCHER STYLE",
                color = Color(0xFF94A3B8), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 6.dp, top = 14.dp, bottom = 8.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeMode.entries.forEach { m ->
                    val active = m == mode
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (active) tokens.accent else Color(0x1FFFFFFF))
                            .clickable { vm.setHomeMode(m) }
                            .padding(vertical = 12.dp)
                    ) {
                        Text(
                            if (m == HomeMode.SMART) "Smart" else m.title,
                            color = Color.White, fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

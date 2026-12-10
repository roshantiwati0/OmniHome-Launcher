package com.omnihome.launcher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.ui.components.FullSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Big cards to choose one of the four launcher styles. Also used on the first-run screen. */
@Composable
fun StyleCards(selected: HomeMode, onSelect: (HomeMode) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HomeMode.entries.forEach { mode ->
            val active = mode == selected
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (active) Color(0xFF1D2A4A) else Color(0xFF151824))
                    .border(if (active) 2.dp else 1.dp, if (active) Color(0xFF0A84FF) else Color(0x14FFFFFF), RoundedCornerShape(20.dp))
                    .clickable { onSelect(mode) }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(mode.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(mode.subtitle, color = Color(0xFF94A3B8), fontSize = 12.sp, lineHeight = 16.sp)
                }
                if (active) Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF0A84FF), modifier = Modifier.size(24.dp))
            }
        }
    }
}

@Composable
fun SuperSettingsScreen(vm: MainViewModel, settings: LauncherSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val initialTab by vm.settingsInitialTab.collectAsState()
    val initialCategoryId by vm.settingsInitialCategory.collectAsState()

    var selectedCategory by remember(initialCategoryId, initialTab) {
        mutableStateOf(resolveSettingsCategory(initialCategoryId, initialTab))
    }
    val initialStyleForSubPage = remember(initialCategoryId) {
        resolveInitialStyleMode(initialCategoryId)
    }
    var searchQuery by remember { mutableStateOf("") }
    var changingPin by remember { mutableStateOf(false) }
    var askReset by remember { mutableStateOf(false) }

    // Back clears search first, then returns to category list before closing Settings.
    BackHandler(enabled = searchQuery.isNotBlank() || selectedCategory != null) {
        if (searchQuery.isNotBlank()) searchQuery = "" else selectedCategory = null
    }

    val mode = settings.homeMode

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = runCatching {
                    val json = vm.exportBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                    }
                }.isSuccess
                vm.showToast(if (ok) "Backup saved" else "Could not save the backup")
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
                }
                if (raw == null) vm.showToast("Could not read that file") else vm.importBackupJson(raw)
            }
        }
    }

    val currentCategory = selectedCategory
    FullSheet(
        title = currentCategory?.title ?: "Settings",
        subtitle = if (currentCategory != null) "OmniHome Settings" else "OmniHome",
        onBack = if (currentCategory != null) { { selectedCategory = null } } else null,
        onClose = { vm.setSettingsOpen(false) }
    ) {
        if (currentCategory == null) {
            SettingsSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                if (searchQuery.isNotBlank()) {
                    SettingsSearchResults(query = searchQuery) { entry ->
                        selectedCategory = entry.category
                        searchQuery = ""
                    }
                } else {
                    SettingsCategoryList(settings = settings) { cat ->
                        selectedCategory = cat
                    }
                }
                Spacer(Modifier.height(30.dp))
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                when (currentCategory) {
                    SettingsCategory.LAUNCHER_STYLE -> LauncherStyleSettingsPage(
                        vm = vm,
                        settings = settings,
                        onRequestReset = { askReset = true },
                        onOpenStyleSpecific = { selectedCategory = SettingsCategory.STYLE_SPECIFIC }
                    )
                    SettingsCategory.HOME_SCREEN -> HomeScreenSettingsPage(
                        vm = vm,
                        settings = settings,
                        onOpenStyleSpecific = { selectedCategory = SettingsCategory.STYLE_SPECIFIC }
                    )
                    SettingsCategory.ICONS -> IconsSettingsPage(vm, settings)
                    SettingsCategory.APP_DRAWER_FOLDERS -> AppDrawerFoldersSettingsPage(vm, settings)
                    SettingsCategory.THEME_GLASS -> ThemeGlassSettingsPage(vm, settings)
                    SettingsCategory.WALLPAPERS -> WallpapersSettingsPage(vm, settings)
                    SettingsCategory.ANIMATIONS -> AnimationsSettingsPage(vm, settings)
                    SettingsCategory.WIDGETS_STUDIO -> WidgetsStudioSettingsPage(vm, settings)
                    SettingsCategory.WORKBENCH -> WorkbenchSettingsPage(vm, settings)
                    SettingsCategory.GESTURES_EDGE -> GesturesEdgeSettingsPage(vm, settings)
                    SettingsCategory.ROUTINES_LAYOUTS -> RoutinesLayoutsSettingsPage(vm, settings)
                    SettingsCategory.STYLE_SPECIFIC -> StyleSpecificSettingsPage(vm, settings, initialStyleForSubPage)
                    SettingsCategory.PRIVACY_LOCK -> PrivacyLockSettingsPage(vm, settings) { changingPin = true }
                    SettingsCategory.PERMISSIONS -> PermissionsSettingsPage(vm)
                    SettingsCategory.BACKUP_UPDATES_ABOUT -> BackupUpdatesAboutSettingsPage(
                        vm = vm,
                        settings = settings,
                        context = context,
                        onExportBackup = { exportLauncher.launch("omnihome-backup.json") },
                        onImportBackup = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                        onRequestReset = { askReset = true }
                    )
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }

    // Nova sub pages draw on top of Settings; Back goes up one level
    NovaSettingsHost(vm, settings)

    if (changingPin) {
        ChangePinDialog(
            currentPin = settings.appLockPin,
            onDismiss = { changingPin = false },
            onChange = {
                vm.changePin(it)
                changingPin = false
            }
        )
    }
    if (askReset) {
        AlertDialog(
            onDismissRequest = { askReset = false },
            title = { Text("Reset the ${mode.title} home screen?") },
            text = { Text("Its icons, folders and widgets go back to the starter layout. Other styles and your apps are not touched.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.resetHome(mode)
                    askReset = false
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { askReset = false }) { Text("Cancel") } }
        )
    }
}

package com.omnihome.launcher

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.ui.components.*
import com.omnihome.launcher.ui.drawer.AppDrawerSheet
import com.omnihome.launcher.ui.drawer.SmartSearchOverlay
import com.omnihome.launcher.ui.home.GridModeView
import com.omnihome.launcher.ui.home.IosModeView
import com.omnihome.launcher.ui.home.SmartModeView
import com.omnihome.launcher.ui.home.WaveModeView
import com.omnihome.launcher.ui.settings.SuperSettingsScreen
import com.omnihome.launcher.ui.studio.WidgetStudioScreen
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.OmniHomeTheme
import com.omnihome.launcher.ui.theme.omniGlassCard

class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val pickAppWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val id = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) ?: -1
            if (id != -1) {
                viewModel.addExternalAppWidget(id)
                viewModel.setStudioOpen(false)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (intent?.getBooleanExtra("open_control_center", false) == true) {
            viewModel.setControlCenterOpen(true)
        }

        setContent {
            val settings by viewModel.settings.collectAsState()
            val wallpaperColors by viewModel.wallpaperColors.collectAsState()
            val apps by viewModel.apps.collectAsState()
            val telemetry by viewModel.telemetry.collectAsState()
            val notifications by viewModel.notifications.collectAsState()
            val media by viewModel.mediaState.collectAsState()
            val iconPacks by viewModel.iconPacks.collectAsState()

            val isDrawerOpen by viewModel.isDrawerOpen.collectAsState()
            val isSearchOpen by viewModel.isSearchOpen.collectAsState()
            val isControlCenterOpen by viewModel.isControlCenterOpen.collectAsState()
            val isStudioOpen by viewModel.isStudioOpen.collectAsState()
            val isSettingsOpen by viewModel.isSettingsOpen.collectAsState()
            val openFolder by viewModel.openFolder.collectAsState()
            val popupWidgetApp by viewModel.popupWidgetApp.collectAsState()
            val lockedAppPending by viewModel.lockedAppPending.collectAsState()
            val hiddenVaultUnlocked by viewModel.hiddenVaultUnlocked.collectAsState()
            val searchQuery by viewModel.searchQuery.collectAsState()
            val contactResults by viewModel.contactResults.collectAsState()
            val mathResult by viewModel.mathResult.collectAsState()
            val toastMessage by viewModel.toastMessage.collectAsState()

            var editMode by remember { mutableStateOf(false) }
            var vaultUnlockPrompt by remember { mutableStateOf(false) }

            // Ultra-Immersive Mode toggle (Smart Launcher feature)
            LaunchedEffect(settings.ultraImmersiveMode) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                if (settings.ultraImmersiveMode) {
                    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }

            LaunchedEffect(toastMessage) {
                toastMessage?.let {
                    Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show()
                    viewModel.clearToast()
                }
            }

            BackHandler {
                when {
                    lockedAppPending != null -> viewModel.dismissAppLockPrompt()
                    vaultUnlockPrompt -> vaultUnlockPrompt = false
                    openFolder != null -> viewModel.setOpenFolder(null)
                    popupWidgetApp != null -> viewModel.closePopupWidget()
                    isControlCenterOpen -> viewModel.setControlCenterOpen(false)
                    isSearchOpen -> viewModel.setSearchOpen(false)
                    isDrawerOpen -> viewModel.setDrawerOpen(false)
                    isStudioOpen -> viewModel.setStudioOpen(false)
                    isSettingsOpen -> viewModel.setSettingsOpen(false)
                    editMode -> editMode = false
                    else -> Unit // Home screen stays at root
                }
            }

            OmniHomeTheme(settings = settings, wallpaperColors = wallpaperColors) {
                val tokens = LocalOmniTokens.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(tokens.wallpaperBrush)
                        .pointerInput(settings.gestures) {
                            detectTapGestures(
                                onDoubleTap = { viewModel.executeGesture(settings.gestures.doubleTap) }
                            )
                        }
                        .pointerInput(settings.gestures, settings.controlCenterEnabled) {
                            var startX = 0f
                            var dragY = 0f
                            detectVerticalDragGestures(
                                onDragStart = { offset ->
                                    startX = offset.x
                                    dragY = 0f
                                },
                                onVerticalDrag = { _, amount -> dragY += amount },
                                onDragEnd = {
                                    when {
                                        dragY < -90f -> viewModel.executeGesture(settings.gestures.swipeUp)
                                        dragY > 90f && startX > size.width * 0.6f && settings.controlCenterEnabled ->
                                            viewModel.executeGesture(settings.gestures.swipeDownRightCorner)
                                        dragY > 90f -> viewModel.executeGesture(settings.gestures.swipeDown)
                                    }
                                }
                            )
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (!settings.ultraImmersiveMode) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
                    ) {
                        // Top Bar: Dynamic Island + Quick Controls
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (settings.dynamicIslandEnabled) {
                                DynamicIslandPill(
                                    media = media,
                                    telemetry = telemetry,
                                    latestNotification = notifications.firstOrNull(),
                                    onOpenControlCenter = { viewModel.setControlCenterOpen(true) },
                                    onOpenApp = { viewModel.launchPackage(it) }
                                )
                            }

                            // Quick Switcher + Settings + Studio Corner Icons
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 12.dp, top = 6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0x33FFFFFF))
                                        .clickable { viewModel.cycleHomeMode() }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = settings.homeMode.title.substringBefore(" "),
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x33FFFFFF))
                                        .clickable { viewModel.setSettingsOpen(true) }
                                ) {
                                    Icon(Icons.Rounded.Settings, "Settings", tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                            }
                        }

                        // Active Switchable Home Mode Content
                        Box(modifier = Modifier.weight(1f)) {
                            AnimatedContent(targetState = settings.homeMode, label = "homeMode") { mode ->
                                when (mode) {
                                    HomeMode.GRID -> GridModeView(
                                        apps = apps,
                                        settings = settings,
                                        telemetry = telemetry,
                                        media = media,
                                        appWidgetManager = viewModel.appWidgetManager,
                                        appWidgetHost = viewModel.appWidgetHost,
                                        editMode = editMode,
                                        onToggleEditMode = { editMode = !editMode },
                                        onLaunchApp = viewModel::launchApp,
                                        onSwipeUpApp = viewModel::handleIconSwipeUp,
                                        onOpenFolder = viewModel::setOpenFolder,
                                        onOpenSearch = { viewModel.setSearchOpen(true) },
                                        onOpenStudio = { viewModel.setStudioOpen(true) },
                                        onToggleFavorite = viewModel::toggleAppFavorite,
                                        onToggleDock = viewModel::toggleAppInDock,
                                        onToggleHidden = viewModel::toggleAppHidden,
                                        onToggleLock = viewModel::toggleAppLocked,
                                        onRenameApp = viewModel::renameApp,
                                        onUninstallApp = { uninstallApp(it.packageName) },
                                        onRemoveWidget = viewModel::removeHomeWidget,
                                        onToggleTodo = viewModel::toggleTodo,
                                        onAddTodo = viewModel::addTodo,
                                        onTapAction = { act, pkg ->
                                            if (pkg != null) viewModel.launchPackage(pkg) else viewModel.executeGesture(act)
                                        },
                                        onOpenMediaApp = { pkg -> pkg?.let(viewModel::launchPackage) }
                                    )
                                    HomeMode.SMART -> SmartModeView(
                                        apps = apps,
                                        settings = settings,
                                        telemetry = telemetry,
                                        media = media,
                                        onLaunchApp = viewModel::launchApp,
                                        onSwipeUpApp = viewModel::handleIconSwipeUp,
                                        onOpenSearch = { viewModel.setSearchOpen(true) },
                                        onOpenStudio = { viewModel.setStudioOpen(true) },
                                        onToggleFavorite = viewModel::toggleAppFavorite,
                                        onToggleDock = viewModel::toggleAppInDock,
                                        onToggleHidden = viewModel::toggleAppHidden,
                                        onToggleLock = viewModel::toggleAppLocked,
                                        onRenameApp = viewModel::renameApp,
                                        onUninstallApp = { uninstallApp(it.packageName) }
                                    )
                                    HomeMode.WAVE -> WaveModeView(
                                        apps = apps,
                                        notifications = notifications,
                                        settings = settings,
                                        telemetry = telemetry,
                                        media = media,
                                        onLaunchApp = viewModel::launchApp,
                                        onSwipeRightApp = viewModel::handleIconSwipeUp,
                                        onOpenSearch = { viewModel.setSearchOpen(true) },
                                        onToggleFavorite = viewModel::toggleAppFavorite,
                                        onToggleDock = viewModel::toggleAppInDock,
                                        onToggleHidden = viewModel::toggleAppHidden,
                                        onToggleLock = viewModel::toggleAppLocked,
                                        onRenameApp = viewModel::renameApp,
                                        onUninstallApp = { uninstallApp(it.packageName) }
                                    )
                                    HomeMode.IOS -> IosModeView(
                                        apps = apps,
                                        settings = settings,
                                        telemetry = telemetry,
                                        media = media,
                                        appWidgetManager = viewModel.appWidgetManager,
                                        appWidgetHost = viewModel.appWidgetHost,
                                        jiggleMode = editMode,
                                        onToggleJiggleMode = { editMode = !editMode },
                                        onLaunchApp = viewModel::launchApp,
                                        onSwipeUpApp = viewModel::handleIconSwipeUp,
                                        onOpenFolder = viewModel::setOpenFolder,
                                        onOpenSearch = { viewModel.setSearchOpen(true) },
                                        onToggleFavorite = viewModel::toggleAppFavorite,
                                        onToggleDock = viewModel::toggleAppInDock,
                                        onToggleHidden = viewModel::toggleAppHidden,
                                        onToggleLock = viewModel::toggleAppLocked,
                                        onRenameApp = viewModel::renameApp,
                                        onUninstallApp = { uninstallApp(it.packageName) },
                                        onRemoveWidget = viewModel::removeHomeWidget,
                                        onToggleTodo = viewModel::toggleTodo,
                                        onAddTodo = viewModel::addTodo,
                                        onTapAction = { act, pkg ->
                                            if (pkg != null) viewModel.launchPackage(pkg) else viewModel.executeGesture(act)
                                        },
                                        onOpenMediaApp = { pkg -> pkg?.let(viewModel::launchPackage) }
                                    )
                                }
                            }
                        }
                    }

                    // AssistiveTouch Floating Orb inside Launcher
                    if (settings.assistiveTouchEnabled) {
                        AssistiveTouchOrb(
                            onOpenControlCenter = { viewModel.setControlCenterOpen(true) },
                            onOpenSearch = { viewModel.setSearchOpen(true) },
                            onOpenStudio = { viewModel.setStudioOpen(true) },
                            onSwitchMode = { viewModel.cycleHomeMode() }
                        )
                    }

                    // App Drawer
                    AnimatedVisibility(
                        visible = isDrawerOpen,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut()
                    ) {
                        AppDrawerSheet(
                            apps = apps,
                            settings = settings,
                            hiddenVaultUnlocked = hiddenVaultUnlocked,
                            onRequestVaultUnlock = { vaultUnlockPrompt = true },
                            onLaunchApp = viewModel::launchApp,
                            onSwipeUpApp = viewModel::handleIconSwipeUp,
                            onToggleFavorite = viewModel::toggleAppFavorite,
                            onToggleDock = viewModel::toggleAppInDock,
                            onToggleHidden = viewModel::toggleAppHidden,
                            onToggleLock = viewModel::toggleAppLocked,
                            onRenameApp = viewModel::renameApp,
                            onUninstallApp = { uninstallApp(it.packageName) },
                            onChangeDrawerStyle = { style -> viewModel.updateSettings { it.copy(drawerStyle = style) } },
                            onClose = { viewModel.setDrawerOpen(false) }
                        )
                    }

                    // Smart Search Overlay
                    AnimatedVisibility(visible = isSearchOpen, enter = fadeIn(), exit = fadeOut()) {
                        SmartSearchOverlay(
                            query = searchQuery,
                            apps = apps,
                            contacts = contactResults,
                            mathResult = mathResult,
                            settings = settings,
                            onQueryChange = viewModel::updateSearchQuery,
                            onLaunchApp = viewModel::launchApp,
                            onCallContact = viewModel::callContact,
                            onWebSearch = viewModel::webSearch,
                            onDismiss = { viewModel.setSearchOpen(false) }
                        )
                    }

                    // iOS Control Center
                    AnimatedVisibility(visible = isControlCenterOpen, enter = fadeIn(), exit = fadeOut()) {
                        ControlCenterSheet(
                            telemetry = telemetry,
                            media = media,
                            currentMode = settings.homeMode,
                            telemetryProvider = viewModel.telemetryProvider,
                            onSwitchMode = { viewModel.setHomeMode(it) },
                            onOpenStudio = { viewModel.setStudioOpen(true) },
                            onOpenSettings = { viewModel.setSettingsOpen(true) },
                            onDismiss = { viewModel.setControlCenterOpen(false) }
                        )
                    }

                    // Widget & Theme Studio
                    AnimatedVisibility(
                        visible = isStudioOpen,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut()
                    ) {
                        WidgetStudioScreen(
                            settings = settings,
                            telemetry = telemetry,
                            media = media,
                            iconPacks = iconPacks,
                            onAddReadyWidget = viewModel::addReadyWidgetToHome,
                            onLaunchExternalWidgetPicker = { launchAndroidWidgetPicker() },
                            onSaveWidgy = viewModel::saveAndAddWidgy,
                            onApplyThemePack = viewModel::applyThemePack,
                            onSelectIconPack = viewModel::selectIconPack,
                            onChangeIconShape = { sh -> viewModel.updateSettings { it.copy(iconShape = sh) } },
                            onChangeThemeStyle = { st -> viewModel.updateSettings { it.copy(themeStyle = st) } },
                            onChangeBlurIntensity = { b -> viewModel.updateSettings { it.copy(blurIntensity = b) } },
                            onToggleTodo = viewModel::toggleTodo,
                            onAddTodo = viewModel::addTodo,
                            onTapAction = { act, pkg ->
                                if (pkg != null) viewModel.launchPackage(pkg) else viewModel.executeGesture(act)
                            },
                            onShowToast = viewModel::showToast,
                            onClose = { viewModel.setStudioOpen(false) }
                        )
                    }

                    // Super Settings Hub
                    AnimatedVisibility(
                        visible = isSettingsOpen,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut()
                    ) {
                        SuperSettingsScreen(
                            settings = settings,
                            apps = apps,
                            onUpdateSettings = viewModel::updateSettings,
                            onCreateFolder = viewModel::createFolder,
                            onToggleSystemOverlay = viewModel::setSystemWideOverlay,
                            onExportBackup = viewModel::exportBackupJson,
                            onImportBackup = viewModel::importBackupJson,
                            onShowToast = viewModel::showToast,
                            onOpenStudio = { viewModel.setStudioOpen(true) },
                            onClose = { viewModel.setSettingsOpen(false) }
                        )
                    }

                    // Expanded Folder Modal
                    openFolder?.let { folder ->
                        ExpandedFolderOverlay(
                            folder = folder,
                            allApps = apps,
                            iconShape = settings.iconShape,
                            badgeStyle = settings.badgeStyle,
                            onLaunchApp = viewModel::launchApp,
                            onDeleteFolder = { viewModel.deleteFolder(folder.id) },
                            onDismiss = { viewModel.setOpenFolder(null) }
                        )
                    }

                    // Pop-up Widget / Notification Sheet on Icon Swipe
                    popupWidgetApp?.let { app ->
                        PopupWidgetAppSheet(
                            app = app,
                            notifications = notifications,
                            onOpenApp = { viewModel.launchApp(app) },
                            onDismiss = viewModel::closePopupWidget
                        )
                    }

                    // App Lock Overlay (Biometric / PIN)
                    lockedAppPending?.let { app ->
                        AppLockOverlay(
                            targetName = app.displayName,
                            expectedPin = settings.appLockPin,
                            useBiometric = settings.useBiometricLock,
                            onRequestBiometric = {
                                showBiometricPrompt(
                                    title = "Unlock ${app.displayName}",
                                    onSuccess = { viewModel.unlockPendingAppAndLaunch() }
                                )
                            },
                            onUnlocked = { viewModel.unlockPendingAppAndLaunch() },
                            onCancel = { viewModel.dismissAppLockPrompt() }
                        )
                    }

                    // Hidden Vault Unlock Prompt
                    if (vaultUnlockPrompt) {
                        AppLockOverlay(
                            targetName = "Hidden Apps Vault",
                            expectedPin = settings.appLockPin,
                            useBiometric = settings.useBiometricLock,
                            onRequestBiometric = {
                                showBiometricPrompt(
                                    title = "Unlock Hidden Apps Vault",
                                    onSuccess = {
                                        viewModel.setHiddenVaultUnlocked(true)
                                        vaultUnlockPrompt = false
                                    }
                                )
                            },
                            onUnlocked = {
                                viewModel.setHiddenVaultUnlocked(true)
                                vaultUnlockPrompt = false
                            },
                            onCancel = { vaultUnlockPrompt = false }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshInstalledApps()
        viewModel.telemetryProvider.refreshWallpaperPalette()
    }

    private fun launchAndroidWidgetPicker() {
        val widgetId = viewModel.appWidgetHost.allocateAppWidgetId()
        val pickIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        }
        pickAppWidgetLauncher.launch(pickIntent)
    }

    private fun uninstallApp(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
        startActivity(intent)
    }

    private fun showBiometricPrompt(title: String, onSuccess: () -> Unit) {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(this, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle("Authenticate to continue")
            .setNegativeButtonText("Use PIN")
            .build()
        runCatching { prompt.authenticate(info) }
    }
}

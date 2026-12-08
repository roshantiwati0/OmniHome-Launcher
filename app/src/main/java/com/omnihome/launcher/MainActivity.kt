package com.omnihome.launcher

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.omnihome.launcher.data.model.GestureAction
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.components.AppEditDialog
import com.omnihome.launcher.ui.components.AppMenuOverlay
import com.omnihome.launcher.ui.components.AssistiveTouchOrb
import com.omnihome.launcher.ui.components.ControlCenterSheet
import com.omnihome.launcher.ui.components.DynamicIslandPill
import com.omnihome.launcher.ui.components.FolderOverlay
import com.omnihome.launcher.ui.components.PinPromptOverlay
import com.omnihome.launcher.ui.drawer.AppDrawerOverlay
import com.omnihome.launcher.ui.drawer.HiddenAppsOverlay
import com.omnihome.launcher.ui.drawer.SearchOverlay
import com.omnihome.launcher.ui.home.HomeMenuSheet
import com.omnihome.launcher.ui.home.IosHome
import com.omnihome.launcher.ui.home.NiagaraHome
import com.omnihome.launcher.ui.home.NovaHome
import com.omnihome.launcher.ui.home.SmartHome
import com.omnihome.launcher.ui.home.WidgetListMenuOverlay
import com.omnihome.launcher.ui.onboarding.OnboardingScreen
import com.omnihome.launcher.ui.settings.SuperSettingsScreen
import com.omnihome.launcher.ui.settings.UpdateBanner
import com.omnihome.launcher.ui.studio.WidgetStudioScreen
import com.omnihome.launcher.ui.theme.OmniHomeTheme
import com.omnihome.launcher.ui.widgets.WidgetEditorOverlay
import com.omnihome.launcher.ui.widgets.WidgetPickerOverlay
import kotlinx.coroutines.launch
import kotlin.math.ceil

class MainActivity : FragmentActivity() {

    private val vm: MainViewModel by viewModels()
    private var biometricAvailable by mutableStateOf(false)
    private var runtimeRequestAt = 0L

    private val runtimePermissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            vm.onPermissionResult()
            val nothingGranted = result.isNotEmpty() && result.values.none { it }
            // an answer this fast means the phone showed no dialog: it was refused before
            if (nothingGranted && SystemClock.elapsedRealtime() - runtimeRequestAt < 450) {
                vm.showToast("Allow it under Permissions")
                openSettingsPage(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
        }

    private val settingsPage =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            vm.onPermissionResult()
            // the floating button was waiting for this permission
            if (pendingOverlaySwitch && Settings.canDrawOverlays(this)) {
                vm.setSystemWideOverlay(true)
            }
            pendingOverlaySwitch = false
        }

    private var pendingOverlaySwitch = false

    private val bindWidget =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) configurePendingWidget() else cancelPendingWidget()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.isNavigationBarContrastEnforced = false
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        biometricAvailable = runCatching {
            BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                BiometricManager.BIOMETRIC_SUCCESS
        }.getOrDefault(false)

        lifecycleScope.launch { vm.permissionRequests.collect { handlePermissionRequest(it) } }
        lifecycleScope.launch { vm.externalWidgetRequests.collect { startWidgetBind(it) } }
        lifecycleScope.launch {
            vm.installConfirms.collect { confirm ->
                runCatching { startActivity(confirm) }.onFailure { vm.showToast("Could not open the install screen") }
            }
        }

        setContent {
            val settings by vm.settings.collectAsState()
            val loaded by vm.settingsLoaded.collectAsState()
            val wallpaperColors by vm.wallpaperColors.collectAsState()
            OmniHomeTheme(settings, wallpaperColors) {
                if (loaded) {
                    LauncherRoot(
                        vm = vm,
                        settings = settings,
                        biometricAvailable = biometricAvailable,
                        onBiometric = ::showBiometric,
                        onBlur = ::applyBlur,
                        onImmersive = ::applyImmersive
                    )
                }
            }
        }
        handleIntent(intent, isNew = false)
    }

    override fun onResume() {
        super.onResume()
        vm.onActivityResumed()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent, isNew = true)
    }

    private fun handleIntent(intent: Intent?, isNew: Boolean) {
        if (intent == null) return
        if (intent.getBooleanExtra("open_control_center", false)) {
            intent.removeExtra("open_control_center")
            vm.closeAllOverlays()
            vm.setControlCenterOpen(true)
            return
        }
        if (isNew && intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            val alreadyOnHome = hasWindowFocus() &&
                (intent.flags and Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT) != Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT
            if (alreadyOnHome) vm.onHomePressed() else vm.closeAllOverlays()
        }
    }

    // ------------------------------------------------------------ permissions

    private fun askRuntime(vararg permissions: String) {
        runtimeRequestAt = SystemClock.elapsedRealtime()
        runCatching { runtimePermissions.launch(arrayOf(*permissions)) }
    }

    private fun openSettingsPage(intent: Intent, fallback: Intent? = null) {
        runCatching { settingsPage.launch(intent) }.onFailure {
            if (fallback != null) runCatching { settingsPage.launch(fallback) }
            else vm.showToast("This phone has no such settings page")
        }
    }

    private fun handlePermissionRequest(kind: String) {
        val pkgUri = Uri.parse("package:$packageName")
        when (kind) {
            "location" -> askRuntime(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
            "calendar" -> askRuntime(Manifest.permission.READ_CALENDAR)
            "contacts" -> askRuntime(Manifest.permission.READ_CONTACTS)
            "steps" -> askRuntime(Manifest.permission.ACTIVITY_RECOGNITION)
            "bluetooth" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) askRuntime(Manifest.permission.BLUETOOTH_CONNECT)
            "notifications" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) askRuntime(Manifest.permission.POST_NOTIFICATIONS)
            "notification_access" -> {
                val general = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                        Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                        ComponentName(this, OmniNotificationListenerService::class.java).flattenToString()
                    )
                    openSettingsPage(detail, general)
                } else {
                    openSettingsPage(general)
                }
            }
            "accessibility" -> {
                vm.showToast("Find OmniHome in the list and turn it on")
                openSettingsPage(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            "write_settings" -> openSettingsPage(
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, pkgUri),
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
            )
            "overlay", "overlay_enable" -> {
                // "overlay_enable" comes from the floating button switch, which turns itself on once allowed
                pendingOverlaySwitch = kind == "overlay_enable"
                openSettingsPage(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkgUri),
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                )
            }
            "install_updates" -> {
                vm.showToast("Allow OmniHome to install its updates")
                openSettingsPage(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, pkgUri),
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                )
            }
            "default_home" -> {
                val role = getSystemService(RoleManager::class.java)
                val home = Intent(Settings.ACTION_HOME_SETTINGS)
                if (role != null && role.isRoleAvailable(RoleManager.ROLE_HOME) && !role.isRoleHeld(RoleManager.ROLE_HOME)) {
                    openSettingsPage(role.createRequestRoleIntent(RoleManager.ROLE_HOME), home)
                } else {
                    openSettingsPage(home)
                }
            }
        }
    }

    // ------------------------------------------------- widgets of other apps

    private fun startWidgetBind(info: AppWidgetProviderInfo) {
        val id = runCatching { vm.appWidgetHost.allocateAppWidgetId() }.getOrNull()
        if (id == null) {
            vm.showToast("Could not add that widget")
            return
        }
        vm.pendingAppWidgetId = id
        val bound = runCatching {
            vm.appWidgetManager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)
        }.getOrDefault(false)
        if (bound) {
            configurePendingWidget()
        } else {
            val ask = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
            runCatching { bindWidget.launch(ask) }.onFailure { cancelPendingWidget() }
        }
    }

    private fun configurePendingWidget() {
        val id = vm.pendingAppWidgetId
        if (id == -1) return
        val info = vm.appWidgetManager.getAppWidgetInfo(id)
        val optional = info != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0
        if (info?.configure != null && !optional) {
            runCatching {
                vm.appWidgetHost.startAppWidgetConfigureActivityForResult(this, id, 0, REQUEST_CONFIGURE_WIDGET, null)
            }.onFailure { finishPendingWidget() }
        } else {
            finishPendingWidget()
        }
    }

    private fun finishPendingWidget() {
        val id = vm.pendingAppWidgetId
        if (id == -1) return
        vm.pendingAppWidgetId = -1
        val info = vm.appWidgetManager.getAppWidgetInfo(id)
        val s = vm.settings.value
        val columns = if (s.homeMode == HomeMode.IOS) s.ios.columns else s.nova.columns
        var spanX = 2
        var spanY = 2
        if (info != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellWidth > 0 && info.targetCellHeight > 0) {
                spanX = info.targetCellWidth
                spanY = info.targetCellHeight
            } else {
                val density = resources.displayMetrics.density
                spanX = ceil((info.minWidth / density + 30f) / 70f).toInt()
                spanY = ceil((info.minHeight / density + 30f) / 70f).toInt()
            }
        }
        vm.addExternalAppWidget(id, spanX.coerceIn(1, columns), spanY.coerceIn(1, 5))
    }

    private fun cancelPendingWidget() {
        val id = vm.pendingAppWidgetId
        if (id != -1) runCatching { vm.appWidgetHost.deleteAppWidgetId(id) }
        vm.pendingAppWidgetId = -1
    }

    @Deprecated("The widget host can only report its setup screen this way")
    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET) {
            if (resultCode == Activity.RESULT_OK) finishPendingWidget() else cancelPendingWidget()
        }
    }

    // ------------------------------------------------------------ window bits

    private fun showBiometric(title: String, onSuccess: () -> Unit) {
        if (!biometricAvailable) return
        runCatching {
            val prompt = BiometricPrompt(
                this,
                ContextCompat.getMainExecutor(this),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        onSuccess()
                    }
                }
            )
            prompt.authenticate(
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle(title)
                    .setNegativeButtonText("Use PIN")
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                    .build()
            )
        }
    }

    /** Blurs the wallpaper behind the launcher while a panel is open, where the phone supports it. */
    private fun applyBlur(on: Boolean, radius: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        runCatching {
            if (on && radius >= 1f && windowManager.isCrossWindowBlurEnabled) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply { blurBehindRadius = radius.toInt() }
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            }
        }
    }

    private fun applyImmersive(on: Boolean) {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (on) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private companion object {
        const val REQUEST_CONFIGURE_WIDGET = 7341
    }
}

/** The pill is in its own composable so the once-a-second clock does not redraw the whole launcher. */
@Composable
private fun IslandLayer(vm: MainViewModel, modifier: Modifier = Modifier) {
    val telemetry by vm.telemetry.collectAsState()
    val media by vm.mediaState.collectAsState()
    val notifications by vm.notifications.collectAsState()
    DynamicIslandPill(
        media = media,
        telemetry = telemetry,
        latestNotification = notifications.firstOrNull(),
        onOpenControlCenter = { vm.setControlCenterOpen(true) },
        onOpenApp = { vm.launchPackage(it) },
        modifier = modifier,
        options = vm.settings.collectAsState().value.iosOptions
    )
}

@Composable
private fun LauncherRoot(
    vm: MainViewModel,
    settings: LauncherSettings,
    biometricAvailable: Boolean,
    onBiometric: (String, () -> Unit) -> Unit,
    onBlur: (Boolean, Float) -> Unit,
    onImmersive: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val apps by vm.apps.collectAsState()
    val appMap by vm.appMap.collectAsState()
    val drawerOpen by vm.isDrawerOpen.collectAsState()
    val searchOpen by vm.isSearchOpen.collectAsState()
    val controlCenterOpen by vm.isControlCenterOpen.collectAsState()
    val studioOpen by vm.isStudioOpen.collectAsState()
    val settingsOpen by vm.isSettingsOpen.collectAsState()
    val homeMenuOpen by vm.isHomeMenuOpen.collectAsState()
    val openFolderId by vm.openFolderId.collectAsState()
    val lockedApp by vm.lockedAppPending.collectAsState()
    val vaultPrompt by vm.vaultPrompt.collectAsState()
    val vaultOpen by vm.hiddenVaultOpen.collectAsState()
    val toast by vm.toastMessage.collectAsState()
    val mode = settings.homeMode
    val useBiometric = settings.useBiometricLock && biometricAvailable

    // Back never leaves the launcher: it closes whatever is on top
    BackHandler(enabled = true) { vm.onBackPressed() }

    LaunchedEffect(toast) {
        val message = toast
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            vm.clearToast()
        }
    }

    LaunchedEffect(settings.ultraImmersiveMode) { onImmersive(settings.ultraImmersiveMode) }

    val blurWanted = (drawerOpen && mode == HomeMode.GRID) || searchOpen || controlCenterOpen ||
        homeMenuOpen || openFolderId != null
    LaunchedEffect(blurWanted, settings.blurIntensity) { onBlur(blurWanted, settings.blurIntensity) }

    // with Control Center switched off, the same gesture opens the phone's own quick settings
    LaunchedEffect(controlCenterOpen, settings.controlCenterEnabled) {
        if (controlCenterOpen && !settings.controlCenterEnabled) {
            vm.setControlCenterOpen(false)
            vm.executeGesture(GestureAction.QUICK_SETTINGS)
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (settings.wallpaperDim > 0.001f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = settings.wallpaperDim.coerceIn(0f, 0.9f)))
            )
        }

        if (settings.onboardingDone) {
            // the four styles keep separate state, so each one is its own subtree
            key(mode) {
                when (mode) {
                    HomeMode.GRID -> NovaHome(vm, settings, appMap)
                    HomeMode.SMART -> SmartHome(vm, settings, appMap, apps)
                    HomeMode.WAVE -> NiagaraHome(vm, settings, appMap, apps)
                    HomeMode.IOS -> IosHome(vm, settings, appMap, apps)
                }
            }

            // Declared after the home screen so it wins over the home's own Back handling:
            // with something open on top, Back closes that one thing and nothing else.
            val menuOpen = vm.appMenu.collectAsState().value != null || vm.widgetMenu.collectAsState().value != null
            val editorOpen = vm.editingAppKey.collectAsState().value != null ||
                vm.editingWidgetId.collectAsState().value != null || vm.widgetPickerTarget.collectAsState().value != null
            BackHandler(
                enabled = menuOpen || editorOpen || drawerOpen || searchOpen || controlCenterOpen || studioOpen ||
                    settingsOpen || homeMenuOpen || openFolderId != null || lockedApp != null || vaultPrompt || vaultOpen
            ) { vm.onBackPressed() }

            if (settings.dynamicIslandEnabled && (mode == HomeMode.IOS || settings.dynamicIslandAllModes)) {
                IslandLayer(vm, Modifier.statusBarsPadding())
            }

            if (settings.assistiveTouchEnabled) {
                AssistiveTouchOrb(
                    onOpenControlCenter = { vm.setControlCenterOpen(true) },
                    onOpenSearch = { vm.setSearchOpen(true) },
                    onOpenStudio = { vm.setStudioOpen(true) },
                    onSwitchMode = { vm.cycleHomeMode() },
                    vm = vm,
                    settings = settings
                )
            }

            UpdateBanner(vm, Modifier.statusBarsPadding())

            if (drawerOpen && mode == HomeMode.GRID) AppDrawerOverlay(vm, settings, apps)
            if (searchOpen) SearchOverlay(vm, settings, apps, iosStyle = mode == HomeMode.IOS)
            if (vaultOpen) HiddenAppsOverlay(vm, settings, apps)
            FolderOverlay(vm, settings, appMap, iosStyle = mode == HomeMode.IOS)
            if (homeMenuOpen) HomeMenuSheet(vm, settings)
            if (controlCenterOpen && settings.controlCenterEnabled) ControlCenterSheet(vm, settings)
            if (settingsOpen) SuperSettingsScreen(vm, settings)
            if (studioOpen) WidgetStudioScreen(vm, settings)
            WidgetPickerOverlay(vm, settings)
            WidgetEditorOverlay(vm, settings)
            AppMenuOverlay(vm, mode)
            WidgetListMenuOverlay(vm)
            AppEditDialog(vm)

            val locked = lockedApp
            if (locked != null) {
                key(locked.key) {
                    PinPromptOverlay(
                        title = locked.displayName,
                        subtitle = "Enter your PIN to open",
                        pin = settings.appLockPin,
                        onUnlocked = { vm.unlockPendingAppAndLaunch() },
                        onCancel = { vm.dismissAppLockPrompt() },
                        onBiometric = if (useBiometric) {
                            { onBiometric("Open ${locked.displayName}") { vm.unlockPendingAppAndLaunch() } }
                        } else null
                    )
                }
            }
            if (vaultPrompt) {
                PinPromptOverlay(
                    title = "Hidden apps",
                    subtitle = "Enter your PIN to see them",
                    pin = settings.appLockPin,
                    onUnlocked = { vm.unlockHiddenVault() },
                    onCancel = { vm.closeHiddenVault() },
                    onBiometric = if (useBiometric) {
                        { onBiometric("Hidden apps") { vm.unlockHiddenVault() } }
                    } else null
                )
            }
        } else {
            OnboardingScreen(vm, settings)
        }
    }
}

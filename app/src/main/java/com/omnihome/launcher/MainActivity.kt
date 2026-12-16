package com.omnihome.launcher

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.omnihome.launcher.ui.components.AppCloseAnimStyle
import com.omnihome.launcher.ui.components.AppEditDialog
import com.omnihome.launcher.ui.components.AppLaunchAnimatorOverlay
import com.omnihome.launcher.ui.components.AppMenuOverlay
import com.omnihome.launcher.ui.components.AppLaunchAnimStyle
import com.omnihome.launcher.ui.components.AssistiveTouchOrb
import com.omnihome.launcher.ui.components.ControlCenterSheet
import com.omnihome.launcher.ui.components.DynamicIslandPill
import com.omnihome.launcher.ui.components.EdgePanelOverlay
import com.omnihome.launcher.ui.components.FolderOverlay
import com.omnihome.launcher.ui.components.HapticsLevel
import com.omnihome.launcher.ui.components.HomeMotionDriver
import com.omnihome.launcher.ui.components.LocalIconBoundsTracker
import com.omnihome.launcher.ui.components.LocalOmniHiddenAppKey
import com.omnihome.launcher.ui.components.LocalOmniMotion
import com.omnihome.launcher.ui.components.LocalOmniPulsingAppKey
import com.omnihome.launcher.ui.components.OmniMotion
import com.omnihome.launcher.ui.components.PinPromptOverlay
import com.omnihome.launcher.ui.components.StyleHintCardOverlay
import com.omnihome.launcher.ui.components.StylePickerOverlay
import com.omnihome.launcher.ui.drawer.AppDrawerOverlay
import com.omnihome.launcher.ui.drawer.HiddenAppsOverlay
import com.omnihome.launcher.ui.drawer.SearchOverlay
import com.omnihome.launcher.ui.extras.LauncherLockPage
import com.omnihome.launcher.ui.home.HomeMenuSheet
import com.omnihome.launcher.ui.home.IosHome
import com.omnihome.launcher.ui.home.NiagaraHome
import com.omnihome.launcher.ui.home.NovaHome
import com.omnihome.launcher.ui.home.SmartHome
import com.omnihome.launcher.ui.home.WidgetListMenuOverlay
import com.omnihome.launcher.ui.look.LauncherWallpaperLayer
import com.omnihome.launcher.ui.onboarding.OnboardingScreen
import com.omnihome.launcher.ui.settings.SuperSettingsScreen
import com.omnihome.launcher.ui.settings.UpdateBanner
import com.omnihome.launcher.ui.studio.WidgetStudioScreen
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.OmniHomeTheme
import com.omnihome.launcher.ui.widgets.WidgetEditorOverlay
import com.omnihome.launcher.ui.widgets.WidgetPickerOverlay
import com.omnihome.launcher.ui.workbench.WorkbenchScreen
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt

class MainActivity : FragmentActivity() {

    private val vm: MainViewModel by viewModels()
    private var biometricAvailable by mutableStateOf(false)
    private var runtimeRequestAt = 0L
    private var isActivityResumed = false
    private var shakeListenerRegistered = false
    private var shakeLastTriggerAtMs = 0L
    private var shakePeakAtMs = 0L
    private var shakePeakCount = 0
    private var volUpLongPressed = false
    private var volDownLongPressed = false

    private val sensorManager: SensorManager? by lazy {
        getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    }

    private val shakeListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
            val s = vm.settings.value
            val action = s.gestures.shakeAction
            if (!isActivityResumed || !vm.settingsLoaded.value || !s.onboardingDone || action == GestureAction.NONE) {
                syncShakeSensor()
                return
            }
            if (!hasWindowFocus()) return
            if (vm.lockedAppPending.value != null || vm.vaultPrompt.value ||
                vm.editingAppKey.value != null || vm.editingWidgetId.value != null
            ) {
                return
            }

            val gx = event.values[0] / SensorManager.GRAVITY_EARTH
            val gy = event.values[1] / SensorManager.GRAVITY_EARTH
            val gz = event.values[2] / SensorManager.GRAVITY_EARTH
            val gForce = sqrt(gx * gx + gy * gy + gz * gz)
            val netForce = abs(gForce - 1f)
            if (netForce <= 1.55f) return

            val now = SystemClock.elapsedRealtime()
            if (now - shakeLastTriggerAtMs < 1000L) return

            if (netForce > 2.3f) {
                shakePeakCount = 0
                shakeLastTriggerAtMs = now
                triggerHardwareGesture(action, "shake")
                return
            }

            if (now - shakePeakAtMs <= 450L) {
                shakePeakCount += 1
            } else {
                shakePeakCount = 1
            }
            shakePeakAtMs = now
            if (shakePeakCount >= 2) {
                shakePeakCount = 0
                shakeLastTriggerAtMs = now
                triggerHardwareGesture(action, "shake")
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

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
        lifecycleScope.launch {
            vm.settingsLoaded.collect { syncShakeSensor() }
        }
        lifecycleScope.launch {
            vm.settings
                .map { it.onboardingDone to it.gestures.shakeAction }
                .distinctUntilChanged()
                .collect { syncShakeSensor() }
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
                        onImmersive = ::applyImmersive,
                        onAllowLandscape = ::applyOrientation
                    )
                }
            }
        }
        handleIntent(intent, isNew = false)
    }

    override fun onResume() {
        super.onResume()
        isActivityResumed = true
        vm.onActivityResumed()
        syncShakeSensor()
    }

    override fun onPause() {
        isActivityResumed = false
        vm.onActivityPaused()
        syncShakeSensor()
        super.onPause()
    }

    override fun onStop() {
        vm.onActivityStopped()
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            vm.onWindowFocused()
        }
    }

    override fun onDestroy() {
        if (shakeListenerRegistered) {
            sensorManager?.unregisterListener(shakeListener)
            shakeListenerRegistered = false
        }
        super.onDestroy()
    }

    private fun syncShakeSensor() {
        val s = vm.settings.value
        val shouldListen = isActivityResumed &&
            vm.settingsLoaded.value &&
            s.onboardingDone &&
            s.gestures.shakeAction != GestureAction.NONE
        val sm = sensorManager ?: return
        if (shouldListen && !shakeListenerRegistered) {
            val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
            shakePeakCount = 0
            shakePeakAtMs = 0L
            shakeListenerRegistered = sm.registerListener(shakeListener, accel, SensorManager.SENSOR_DELAY_UI)
        } else if (!shouldListen && shakeListenerRegistered) {
            sm.unregisterListener(shakeListener)
            shakeListenerRegistered = false
            shakePeakCount = 0
        }
    }

    private fun triggerHardwareGesture(action: GestureAction, slot: String) {
        if (vm.settings.value.motion.hapticsLevel != HapticsLevel.OFF) {
            window.decorView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
        vm.executeGesture(action, slot)
    }

    private fun volumeHoldActionFor(keyCode: Int): GestureAction {
        if (!vm.settingsLoaded.value) return GestureAction.NONE
        val s = vm.settings.value
        if (!s.onboardingDone) return GestureAction.NONE
        if (vm.lockedAppPending.value != null || vm.vaultPrompt.value) return GestureAction.NONE
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> s.gestures.volumeUpHoldAction
            KeyEvent.KEYCODE_VOLUME_DOWN -> s.gestures.volumeDownHoldAction
            else -> GestureAction.NONE
        }
    }

    private fun adjustSystemVolume(keyCode: Int) {
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val direction = if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            AudioManager.ADJUST_RAISE
        } else {
            AudioManager.ADJUST_LOWER
        }
        runCatching {
            am.adjustSuggestedStreamVolume(
                direction,
                AudioManager.USE_DEFAULT_STREAM_TYPE,
                AudioManager.FLAG_SHOW_UI
            )
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            val action = volumeHoldActionFor(keyCode)
            if (action != GestureAction.NONE) {
                if (event.repeatCount == 0) {
                    if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) volUpLongPressed = false else volDownLongPressed = false
                    event.startTracking()
                }
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyLongPress(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            val action = volumeHoldActionFor(keyCode)
            if (action != GestureAction.NONE) {
                val slot = if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                    volUpLongPressed = true
                    "volUpHold"
                } else {
                    volDownLongPressed = true
                    "volDownHold"
                }
                triggerHardwareGesture(action, slot)
                return true
            }
        }
        return super.onKeyLongPress(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            val action = volumeHoldActionFor(keyCode)
            if (action != GestureAction.NONE) {
                val wasLong = if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                    volUpLongPressed.also { volUpLongPressed = false }
                } else {
                    volDownLongPressed.also { volDownLongPressed = false }
                }
                if (!wasLong && !event.isCanceled) {
                    adjustSystemVolume(keyCode)
                }
                return true
            }
        }
        return super.onKeyUp(keyCode, event)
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
        if (intent.getBooleanExtra("open_workbench", false)) {
            intent.removeExtra("open_workbench")
            vm.closeAllOverlays()
            vm.setWorkbenchOpen(true)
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
            "usage_stats" -> {
                vm.showToast("Find OmniHome and allow usage access")
                openSettingsPage(
                    Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, pkgUri),
                    Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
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

    private fun applyOrientation(allowLandscape: Boolean) {
        requestedOrientation = if (allowLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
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
    onImmersive: (Boolean) -> Unit,
    onAllowLandscape: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val rootView = LocalView.current
    DisposableEffect(rootView) {
        vm.rootViewRef = rootView
        onDispose {
            if (vm.rootViewRef === rootView) vm.rootViewRef = null
        }
    }

    val apps by vm.apps.collectAsState()
    val appMap by vm.appMap.collectAsState()
    val drawerOpen by vm.isDrawerOpen.collectAsState()
    val searchOpen by vm.isSearchOpen.collectAsState()
    val controlCenterOpen by vm.isControlCenterOpen.collectAsState()
    val studioOpen by vm.isStudioOpen.collectAsState()
    val settingsOpen by vm.isSettingsOpen.collectAsState()
    val homeMenuOpen by vm.isHomeMenuOpen.collectAsState()
    val stylePickerOpen by vm.isStylePickerOpen.collectAsState()
    val activeStyleHint by vm.activeStyleHint.collectAsState()
    val openFolderId by vm.openFolderId.collectAsState()
    val workbenchOpen by vm.isWorkbenchOpen.collectAsState()
    val workbenchDraft by vm.workbenchDraft.collectAsState()
    val edgePanelOpen by vm.isEdgePanelOpen.collectAsState()
    val lockPageOpen by vm.isLockPageOpen.collectAsState()
    // Read only inside effects, draw lambdas and a small child composable, so a tap on an app
    // does not recompose this whole screen (that cost a ~50 ms first frame).
    val appLaunchTransitionState = vm.appLaunchTransition.collectAsState()
    val launchAnimSessionState = vm.launchAnimSession.collectAsState()
    // Kept out of composition on purpose: only the one icon involved redraws (see LaunchIconKeys).
    val launchIconKeys = remember { com.omnihome.launcher.ui.components.LaunchIconKeys() }
    LaunchedEffect(Unit) {
        launch { vm.hiddenAppKey.collect { launchIconKeys.hidden = it } }
        launch { vm.pulsingAppKey.collect { launchIconKeys.pulsing = it } }
    }
    val lockedApp by vm.lockedAppPending.collectAsState()
    val vaultPrompt by vm.vaultPrompt.collectAsState()
    val vaultOpen by vm.hiddenVaultOpen.collectAsState()
    val telemetry by vm.telemetry.collectAsState()
    val mediaState by vm.mediaState.collectAsState()
    val notifications by vm.notifications.collectAsState()
    val toast by vm.toastMessage.collectAsState()
    val resumeTick by vm.resumeTick.collectAsState()
    val mode = settings.homeMode
    val motion = LocalOmniMotion.current
    val tokens = LocalOmniTokens.current
    val useBiometric = settings.useBiometricLock && biometricAvailable
    val homeMotionDriver = remember { HomeMotionDriver() }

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
    LaunchedEffect(settings.allowLandscape) { onAllowLandscape(settings.allowLandscape) }

    val drawerBlurOn = drawerOpen && mode == HomeMode.GRID && settings.novaConfig.drawerBlur
    val homeBlurPx = with(LocalDensity.current) { settings.novaConfig.drawerBlurRadius.coerceIn(4, 60).dp.toPx() }
    val blurWanted = drawerBlurOn || searchOpen || controlCenterOpen ||
        homeMenuOpen || stylePickerOpen || activeStyleHint != null || openFolderId != null || edgePanelOpen || workbenchOpen
    LaunchedEffect(blurWanted, settings.blurIntensity, drawerBlurOn, settings.novaConfig.drawerBlurRadius) {
        onBlur(blurWanted, if (drawerBlurOn) settings.novaConfig.drawerBlurRadius.toFloat() else settings.blurIntensity)
    }

    // with Control Center switched off, the same gesture opens the phone's own quick settings
    LaunchedEffect(controlCenterOpen, settings.controlCenterEnabled) {
        if (controlCenterOpen && !settings.controlCenterEnabled) {
            vm.setControlCenterOpen(false)
            vm.executeGesture(GestureAction.QUICK_SETTINGS)
        }
    }

    val homeScaleAnim = remember { Animatable(1f) }
    val homeAlphaAnim = remember { Animatable(1f) }
    LaunchedEffect(workbenchOpen, lockPageOpen, motion) {
        snapshotFlow { appLaunchTransitionState.value?.isOpening == true }
            .collect { opening ->
                val styled = opening && motion.appLaunchAnim != AppLaunchAnimStyle.NONE &&
                    motion.appLaunchAnim != AppLaunchAnimStyle.ICON_ZOOM && !motion.reduceMotion
                val targetHomeScale = when {
                    workbenchOpen || lockPageOpen -> 0.92f
                    styled -> when (motion.appLaunchAnim) {
                        AppLaunchAnimStyle.SPRING_ZOOM, AppLaunchAnimStyle.SCALE_UP, AppLaunchAnimStyle.IOS_ZOOM, AppLaunchAnimStyle.ZOOM -> 1.08f
                        else -> 0.94f
                    }
                    else -> 1f
                }
                val targetHomeAlpha = when {
                    workbenchOpen || lockPageOpen -> 0.65f
                    styled -> 0.84f
                    else -> 1f
                }
                launch { homeScaleAnim.animateTo(targetHomeScale, motion.spatialSpring()) }
                launch { homeAlphaAnim.animateTo(targetHomeAlpha, tween(durationMillis = if (motion.reduceMotion) 0 else 220)) }
            }
    }
    val returnScale = remember { Animatable(1f) }
    val returnAlpha = remember { Animatable(1f) }
    val returnOffsetY = remember { Animatable(0f) }

    LaunchedEffect(motion) {
        snapshotFlow { appLaunchTransitionState.value?.let { it.token to it.isOpening } }
            .collectLatest { _ -> coroutineScope {
        val tr = appLaunchTransitionState.value
        if (tr != null && !tr.isOpening && !motion.reduceMotion) {
            when (motion.appCloseAnim) {
                AppCloseAnimStyle.ICON_ZOOM -> {
                    // Driven directly by homeMotionDriver synchronized with AppLaunchAnimatorOverlay
                    returnScale.snapTo(1f)
                    returnAlpha.snapTo(1f)
                    returnOffsetY.snapTo(0f)
                }
                AppCloseAnimStyle.ZOOM_IN -> {
                    returnScale.snapTo(1.08f)
                    returnAlpha.snapTo(0.80f)
                    returnOffsetY.snapTo(0f)
                    launch { returnScale.animateTo(1f, motion.spatialSpring()) }
                    launch { returnAlpha.animateTo(1f, tween(OmniMotion.durationMs(motion, 260))) }
                }
                AppCloseAnimStyle.FADE -> {
                    returnScale.snapTo(1f)
                    returnAlpha.snapTo(0.25f)
                    returnOffsetY.snapTo(0f)
                    returnAlpha.animateTo(1f, tween(OmniMotion.durationMs(motion, 260)))
                }
                AppCloseAnimStyle.SLIDE_DOWN -> {
                    returnScale.snapTo(1f)
                    returnAlpha.snapTo(0.45f)
                    returnOffsetY.snapTo(-48f)
                    launch { returnOffsetY.animateTo(0f, motion.spatialSpring()) }
                    launch { returnAlpha.animateTo(1f, tween(OmniMotion.durationMs(motion, 260))) }
                }
                AppCloseAnimStyle.NONE -> {
                    returnScale.snapTo(1f)
                    returnAlpha.snapTo(1f)
                    returnOffsetY.snapTo(0f)
                }
            }
        } else {
            returnScale.snapTo(1f)
            returnAlpha.snapTo(1f)
            returnOffsetY.snapTo(0f)
        }
            } }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { launchAnimSessionState.value == null }.collect { idle -> if (idle) homeMotionDriver.reset() }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                vm.boundsTracker.viewportWidth = size.width.toFloat()
                vm.boundsTracker.viewportHeight = size.height.toFloat()
            }
    ) {
        if (settings.onboardingDone && (mode == HomeMode.SMART || mode == HomeMode.WAVE)) {
            LauncherWallpaperLayer(settings = settings, currentPage = 0)
        }
        if (settings.wallpaperDim > 0.001f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = settings.wallpaperDim.coerceIn(0f, 0.9f)))
            )
        }

        if (settings.onboardingDone) {
            CompositionLocalProvider(
                com.omnihome.launcher.ui.components.LocalLaunchIconKeys provides launchIconKeys,
                LocalIconBoundsTracker provides vm.boundsTracker
            ) {
            // the four styles keep separate state, so each one is its own subtree
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val activeCard = launchAnimSessionState.value != null
                        val homePivot = appLaunchTransitionState.value?.let { TransformOrigin(it.anchorX, it.anchorY) } ?: TransformOrigin.Center
                        transformOrigin = if (activeCard) TransformOrigin.Center else homePivot
                        val totalScale = homeScaleAnim.value * returnScale.value * (if (activeCard) homeMotionDriver.scale else 1f)
                        scaleX = totalScale
                        scaleY = totalScale
                        alpha = (homeAlphaAnim.value * returnAlpha.value * (if (activeCard) homeMotionDriver.alpha else 1f)).coerceIn(0f, 1f)
                        translationY = returnOffsetY.value
                        // while the card moves, keep the home as one cached GPU texture instead of redrawing every widget each frame
                        compositingStrategy = if (activeCard || returnScale.value != 1f || returnAlpha.value != 1f || returnOffsetY.value != 0f) {
                            androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                        } else {
                            androidx.compose.ui.graphics.CompositingStrategy.Auto
                        }
                        // the home itself is blurred behind the Nova drawer (works even where the phone has no window blur)
                        renderEffect = if (drawerBlurOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            androidx.compose.ui.graphics.BlurEffect(homeBlurPx, homeBlurPx, androidx.compose.ui.graphics.TileMode.Decal)
                        } else null
                    }
            ) {
                if (settings.oneHandMode) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.28f)
                            .clickable { vm.updateSettings { it.copy(oneHandMode = false) } }
                            .statusBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(tokens.glassSurface)
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                "One-hand mode",
                                color = tokens.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "Tap for full reach",
                                color = tokens.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    key(mode) {
                        when (mode) {
                            HomeMode.GRID -> NovaHome(vm, settings, appMap)
                            HomeMode.SMART -> SmartHome(vm, settings, appMap, apps)
                            HomeMode.WAVE -> NiagaraHome(vm, settings, appMap, apps)
                            HomeMode.IOS -> IosHome(vm, settings, appMap, apps)
                        }
                    }
                }
            }

            // Declared after the home screen so it wins over the home's own Back handling:
            // with something open on top, Back closes that one thing and nothing else.
            val menuOpen = vm.appMenu.collectAsState().value != null || vm.widgetMenu.collectAsState().value != null
            val editorOpen = vm.editingAppKey.collectAsState().value != null ||
                vm.editingWidgetId.collectAsState().value != null || vm.widgetPickerTarget.collectAsState().value != null
            BackHandler(
                enabled = menuOpen || editorOpen || drawerOpen || searchOpen || controlCenterOpen || studioOpen ||
                    settingsOpen || homeMenuOpen || stylePickerOpen || activeStyleHint != null || openFolderId != null ||
                    lockedApp != null || vaultPrompt || vaultOpen || workbenchOpen || edgePanelOpen || lockPageOpen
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
            EdgePanelOverlay(
                config = settings.edgePanel,
                open = edgePanelOpen,
                onOpenChange = { vm.setEdgePanelOpen(it) },
                apps = apps,
                appMap = appMap,
                todoItems = settings.todoItems,
                onUpdateConfig = { cfg -> vm.updateSettings { it.copy(edgePanel = cfg) } },
                onLaunchApp = { app, rect -> vm.launchApp(app, rect) },
                onLoadShortcuts = { vm.loadShortcuts(it) },
                onStartShortcut = { vm.startShortcut(it) },
                onAddTodo = { vm.addTodo(it) },
                onToggleTodo = { vm.toggleTodo(it) },
                onDeleteTodo = { vm.deleteTodo(it) },
                onSearchContacts = { vm.searchContacts(it) },
                onRequestPermission = { perm ->
                    val kind = if (perm == Manifest.permission.READ_CONTACTS) "contacts" else perm
                    vm.requestPermission(kind)
                },
                onOpenEdgeSettings = {
                    vm.setEdgePanelOpen(false)
                    vm.openSettingsTab(3)
                }
            )
            AnimatedVisibility(
                visible = workbenchOpen,
                enter = if (motion.reduceMotion) fadeIn(tween(1)) else fadeIn(tween(200)) + slideInVertically(motion.spatialSpring()) { it / 6 },
                exit = if (motion.reduceMotion) fadeOut(tween(1)) else fadeOut(tween(160)) + slideOutVertically { it / 8 }
            ) {
                val recentWorkbenchSets = remember(settings.recentWorkbenchSetIds, settings.workbenchSets) {
                    settings.recentWorkbenchSetIds.mapNotNull { id -> settings.workbenchSets.firstOrNull { it.id == id } }
                }
                WorkbenchScreen(
                    apps = apps,
                    appMap = appMap,
                    activeSet = workbenchDraft,
                    savedSets = settings.workbenchSets,
                    recentSets = recentWorkbenchSets,
                    guideShown = settings.workbenchGuideShown,
                    resumeTick = resumeTick,
                    onRequestAccessibility = { vm.requestPermission("accessibility") },
                    onUpdateDraft = { vm.updateWorkbenchDraft(it) },
                    onSaveSet = { name, set -> vm.saveWorkbenchSet(name, set) },
                    onRenameSet = { id, name -> vm.renameWorkbenchSet(id, name) },
                    onDeleteSet = { vm.deleteWorkbenchSet(it) },
                    onLoadSet = { vm.loadWorkbenchSet(it) },
                    onPinSetToHome = { vm.pinWorkbenchSetToHome(it) },
                    onMarkSetLaunched = { vm.markWorkbenchSetLaunched(it) },
                    onMarkGuideShown = { vm.updateSettings { it.copy(workbenchGuideShown = true) } },
                    onShowMessage = { vm.showToast(it) },
                    onClose = { vm.setWorkbenchOpen(false) }
                )
            }
            AnimatedVisibility(
                visible = lockPageOpen,
                enter = if (motion.reduceMotion) fadeIn(tween(1)) else fadeIn(tween(200)) + slideInVertically(motion.spatialSpring()) { -it / 5 },
                exit = if (motion.reduceMotion) fadeOut(tween(1)) else fadeOut(tween(160)) + slideOutVertically { -it / 5 }
            ) {
                val lockedPackages = remember(apps, settings.appOverrides) {
                    buildSet {
                        apps.forEach { if (it.isLocked || it.isHidden) add(it.packageName) }
                        settings.appOverrides.values.forEach { ov ->
                            if (ov.isLocked || ov.isHidden) add(ov.key.substringBefore("/"))
                        }
                    }
                }
                LauncherLockPage(
                    look = settings.look,
                    telemetry = telemetry,
                    notifications = notifications,
                    media = mediaState,
                    onChangeStyle = { style -> vm.updateSettings { it.copy(look = it.look.copy(lockClockStyle = style)) } },
                    onChangePhoto = { uri -> vm.updateSettings { it.copy(look = it.look.copy(lockPhotoUri = uri)) } },
                    onDismiss = { vm.setLockPageOpen(false) },
                    hideNotificationPreviews = settings.hideNotificationPreviews,
                    lockedPackages = lockedPackages
                )
            }
            if (homeMenuOpen) HomeMenuSheet(vm, settings)
            if (stylePickerOpen) {
                StylePickerOverlay(
                    currentMode = mode,
                    onPick = { vm.setHomeMode(it) },
                    onDismiss = { vm.setStylePickerOpen(false) }
                )
            }
            val offerNewLook by vm.offerNewLook.collectAsState()
            if (offerNewLook) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { vm.answerNewLook(false) },
                    title = { Text("Try the new look?") },
                    text = {
                        Text(
                            "Full-colour icons with their names, a 4-column iPhone grid, and apps that grow out of " +
                                "their icon when they open. Your apps, folders and widgets stay where they are. " +
                                "You can change any of this later in Settings."
                        )
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = { vm.answerNewLook(true) }) { Text("Use new look") }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(onClick = { vm.answerNewLook(false) }) { Text("Keep mine") }
                    }
                )
            }
            val hintMode = activeStyleHint
            if (hintMode != null) {
                StyleHintCardOverlay(
                    mode = hintMode,
                    onGotIt = { vm.dismissStyleHint() },
                    onOpenSettings = {
                        vm.dismissStyleHint()
                        val catId = when (hintMode) {
                            HomeMode.GRID -> "style_nova"
                            HomeMode.SMART -> "style_smart"
                            HomeMode.WAVE -> "style_wave"
                            HomeMode.IOS -> "style_ios"
                        }
                        vm.openSettingsCategory(catId)
                    }
                )
            }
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
            }
            LaunchOverlayHost(launchAnimSessionState, vm, homeMotionDriver)
        } else {
            OnboardingScreen(vm, settings)
        }
    }
}

/** Reads the launch card state on its own, so only this small part recomposes when an app opens or closes. */
@Composable
private fun LaunchOverlayHost(
    state: androidx.compose.runtime.State<com.omnihome.launcher.ui.components.AppLaunchAnimSession?>,
    vm: MainViewModel,
    homeMotionDriver: HomeMotionDriver
) {
    val session = state.value
    AppLaunchAnimatorOverlay(
        session = session,
        tracker = vm.boundsTracker,
        onTriggerLaunch = { session?.let { vm.triggerPendingIconZoomLaunch(it.token) } },
        onHiddenKeyChange = { vm.setHiddenAppKey(it) },
        onHomeProgress = { p -> homeMotionDriver.applyCardProgress(p) },
        onCloseLanded = { key -> vm.triggerIconReturnPulse(key) },
        onFinished = { session?.let { vm.finishLaunchAnimSession(it.token) } }
    )
}

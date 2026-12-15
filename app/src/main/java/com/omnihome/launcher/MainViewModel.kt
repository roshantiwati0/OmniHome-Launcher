package com.omnihome.launcher

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.view.View
import com.omnihome.launcher.services.TodoReminderReceiver
import com.omnihome.launcher.ui.components.AppCloseAnimStyle
import com.omnihome.launcher.ui.components.AppLaunchAnimStyle
import com.omnihome.launcher.ui.components.AppLaunchTransitionState
import com.omnihome.launcher.ui.extras.LayoutSnapshotHelper
import com.omnihome.launcher.ui.extras.RoutineEngine
import com.omnihome.launcher.ui.workbench.WorkbenchLaunchResult
import com.omnihome.launcher.ui.workbench.WorkbenchLauncher
import com.omnihome.launcher.ui.workbench.WorkbenchSet
import java.util.UUID
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.SystemClock
import android.provider.AlarmClock
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.data.repository.IconPackInfo
import com.omnihome.launcher.data.repository.SmartMathEvaluator
import com.omnihome.launcher.data.update.InstallEvent
import com.omnihome.launcher.data.update.UpdateEvents
import com.omnihome.launcher.data.update.UpdateInfo
import com.omnihome.launcher.data.update.UpdateManager
import com.omnihome.launcher.data.update.UpdateState
import com.omnihome.launcher.services.OmniAccessibilityService
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.services.OmniOverlayService
import com.omnihome.launcher.ui.components.AppIconColorCache
import com.omnihome.launcher.ui.components.AppLaunchAnimSession
import com.omnihome.launcher.ui.components.IconBoundsTracker
import com.omnihome.launcher.ui.components.iconShapeCornerFraction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Which app's long-press menu is showing and where its icon is on screen. */
data class AppMenuRequest(
    val appKey: String,
    val anchor: Rect,
    val gridItemId: String? = null,
    val folderId: String? = null
)

/** Long-press menu of a widget that lives in a list (Smart, Niagara, Today view). */
data class WidgetMenuRequest(val widgetId: String, val anchor: Rect)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as OmniHomeApp
    private val prefsRepo = app.preferencesRepository
    private val catalogRepo = app.appCatalogRepository
    val telemetryProvider = app.telemetryProvider

    val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(application)
    val appWidgetHost: AppWidgetHost = AppWidgetHost(application, 1024)

    private val loadedSettings: StateFlow<LauncherSettings?> = prefsRepo.settingsFlow
        .map<LauncherSettings, LauncherSettings?> { it }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val settingsLoaded: StateFlow<Boolean> = loadedSettings.map { it != null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val settings: StateFlow<LauncherSettings> = loadedSettings.map { it ?: LauncherSettings() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, LauncherSettings())

    val telemetry: StateFlow<SystemTelemetry> = telemetryProvider.telemetry
    val wallpaperColors: StateFlow<List<Long>> = telemetryProvider.wallpaperColors
    val notifications: StateFlow<List<NotificationPreview>> = OmniNotificationListenerService.notifications
    val mediaState: StateFlow<MediaPlaybackState> = OmniNotificationListenerService.mediaState

    private val _rawApps = MutableStateFlow<List<AppEntry>>(emptyList())
    private val _iconPacks = MutableStateFlow<List<IconPackInfo>>(emptyList())
    val iconPacks: StateFlow<List<IconPackInfo>> = _iconPacks.asStateFlow()

    /** Every launchable activity, hidden ones included, sorted by name. */
    val apps: StateFlow<List<AppEntry>> = combine(
        _rawApps,
        OmniNotificationListenerService.badgeCounts,
        notifications,
        settings
    ) { list, badges, notifs, cfg ->
        list.map { entry ->
            val latest = notifs.firstOrNull { it.packageName == entry.packageName }
            val ov = cfg.appOverrides[entry.key]
            entry.copy(
                customLabel = ov?.customLabel,
                category = ov?.customCategory ?: entry.category,
                isHidden = ov?.isHidden ?: false,
                isLocked = ov?.isLocked ?: false,
                swipeUpKey = ov?.swipeUpKey,
                usageScore = ov?.usageScore ?: 0,
                lastUsed = ov?.lastUsed ?: 0L,
                badgeCount = badges[entry.packageName] ?: 0,
                latestNotificationTitle = latest?.title,
                latestNotificationText = latest?.text
            )
        }.sortedBy { it.displayName.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val appMap: StateFlow<Map<String, AppEntry>> = apps.map { list -> list.associateBy { it.key } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    // ------------------------------------------------------------ overlay state
    private val _isDrawerOpen = MutableStateFlow(false)
    val isDrawerOpen: StateFlow<Boolean> = _isDrawerOpen.asStateFlow()

    private val _isSearchOpen = MutableStateFlow(false)
    val isSearchOpen: StateFlow<Boolean> = _isSearchOpen.asStateFlow()

    private val _isControlCenterOpen = MutableStateFlow(false)
    val isControlCenterOpen: StateFlow<Boolean> = _isControlCenterOpen.asStateFlow()

    private val _isStudioOpen = MutableStateFlow(false)
    val isStudioOpen: StateFlow<Boolean> = _isStudioOpen.asStateFlow()

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    private val _isHomeMenuOpen = MutableStateFlow(false)
    val isHomeMenuOpen: StateFlow<Boolean> = _isHomeMenuOpen.asStateFlow()

    private val _isStylePickerOpen = MutableStateFlow(false)
    val isStylePickerOpen: StateFlow<Boolean> = _isStylePickerOpen.asStateFlow()

    private val _offerNewLook = MutableStateFlow(false)
    /** True once after an update that brought a new recommended look, until the owner answers. */
    val offerNewLook: StateFlow<Boolean> = _offerNewLook.asStateFlow()

    fun answerNewLook(use: Boolean) {
        _offerNewLook.value = false
        updateSettings { s ->
            var n = s.copy(settingsVersion = NEW_LOOK_VERSION)
            if (use) {
                n = n.copy(
                    showAppLabels = true,
                    look = n.look.copy(iconLook = IconLookStyle.ORIGINAL),
                    motion = n.motion.copy(appLaunchAnim = AppLaunchAnimStyle.ICON_ZOOM, appCloseAnim = AppCloseAnimStyle.ICON_ZOOM)
                )
            }
            n
        }
        if (use) {
            val ios = settings.value.ios
            if (ios.columns != 4) setGridSize(HomeMode.IOS, 4, ios.rows)
            if (ios.dockColumns != 4 && ios.dockItems.size <= 4) setDockColumns(HomeMode.IOS, 4)
        }
    }

    private val _activeStyleHint = MutableStateFlow<HomeMode?>(null)
    val activeStyleHint: StateFlow<HomeMode?> = _activeStyleHint.asStateFlow()

    private val _editHomeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
    val editHomeEvents: SharedFlow<Unit> = _editHomeEvents.asSharedFlow()

    private val _openFolderId = MutableStateFlow<String?>(null)
    val openFolderId: StateFlow<String?> = _openFolderId.asStateFlow()

    var rootViewRef: View? = null
    private var pendingLaunchBounds: android.graphics.Rect? = null
    private var lastActiveRoutineId: String? = null

    private val _openFolderBounds = MutableStateFlow<Rect?>(null)
    val openFolderBounds: StateFlow<Rect?> = _openFolderBounds.asStateFlow()

    private val _isWorkbenchOpen = MutableStateFlow(false)
    val isWorkbenchOpen: StateFlow<Boolean> = _isWorkbenchOpen.asStateFlow()

    private val _workbenchDraft = MutableStateFlow(WorkbenchSet(id = "draft", name = "Workbench"))
    val workbenchDraft: StateFlow<WorkbenchSet> = _workbenchDraft.asStateFlow()

    private val _isEdgePanelOpen = MutableStateFlow(false)
    val isEdgePanelOpen: StateFlow<Boolean> = _isEdgePanelOpen.asStateFlow()

    private val _isLockPageOpen = MutableStateFlow(false)
    val isLockPageOpen: StateFlow<Boolean> = _isLockPageOpen.asStateFlow()

    private val _settingsInitialTab = MutableStateFlow(0)
    val settingsInitialTab: StateFlow<Int> = _settingsInitialTab.asStateFlow()

    private val _settingsInitialCategory = MutableStateFlow<String?>(null)
    val settingsInitialCategory: StateFlow<String?> = _settingsInitialCategory.asStateFlow()

    private val _appLaunchTransition = MutableStateFlow<AppLaunchTransitionState?>(null)
    val appLaunchTransition: StateFlow<AppLaunchTransitionState?> = _appLaunchTransition.asStateFlow()

    private val _launchAnimSession = MutableStateFlow<AppLaunchAnimSession?>(null)
    val launchAnimSession: StateFlow<AppLaunchAnimSession?> = _launchAnimSession.asStateFlow()

    private val _hiddenAppKey = MutableStateFlow<String?>(null)
    val hiddenAppKey: StateFlow<String?> = _hiddenAppKey.asStateFlow()

    private val _pulsingAppKey = MutableStateFlow<String?>(null)
    val pulsingAppKey: StateFlow<String?> = _pulsingAppKey.asStateFlow()

    val boundsTracker = IconBoundsTracker()

    private var pendingReturnTransition: AppLaunchTransitionState? = null
    private var activityPausedForLaunch = false
    private var lastLaunchedKey: String? = null
    private var lastLaunchedBounds: Rect = Rect.Zero
    private var lastLaunchedIcon: ImageBitmap? = null
    private var lastLaunchedColor: Color = Color(0xFF151822)
    private var lastLaunchedAtMs: Long = 0L
    private var pendingIconZoomToken: Long = 0L
    private var pendingIconZoomAction: (() -> Unit)? = null

    private val _lockedAppPending = MutableStateFlow<AppEntry?>(null)
    val lockedAppPending: StateFlow<AppEntry?> = _lockedAppPending.asStateFlow()

    /** True while the PIN is being asked to show hidden apps. */
    private val _vaultPrompt = MutableStateFlow(false)
    val vaultPrompt: StateFlow<Boolean> = _vaultPrompt.asStateFlow()

    private val _hiddenVaultOpen = MutableStateFlow(false)
    val hiddenVaultOpen: StateFlow<Boolean> = _hiddenVaultOpen.asStateFlow()

    private val _appMenu = MutableStateFlow<AppMenuRequest?>(null)
    val appMenu: StateFlow<AppMenuRequest?> = _appMenu.asStateFlow()

    private val _widgetMenu = MutableStateFlow<WidgetMenuRequest?>(null)
    val widgetMenu: StateFlow<WidgetMenuRequest?> = _widgetMenu.asStateFlow()

    private val _editingAppKey = MutableStateFlow<String?>(null)
    val editingAppKey: StateFlow<String?> = _editingAppKey.asStateFlow()

    private val _editingWidgetId = MutableStateFlow<String?>(null)
    val editingWidgetId: StateFlow<String?> = _editingWidgetId.asStateFlow()

    /** "home" or "today" while the widget list is open, otherwise null. */
    private val _widgetPickerTarget = MutableStateFlow<String?>(null)
    val widgetPickerTarget: StateFlow<String?> = _widgetPickerTarget.asStateFlow()

    /** Asks the activity to show a system permission dialog or settings page. */
    private val _permissionRequests = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val permissionRequests: SharedFlow<String> = _permissionRequests.asSharedFlow()

    /** Asks the activity to bind a widget of another app. */
    private val _externalWidgetRequests = MutableSharedFlow<AppWidgetProviderInfo>(extraBufferCapacity = 4)
    val externalWidgetRequests: SharedFlow<AppWidgetProviderInfo> = _externalWidgetRequests.asSharedFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _contactResults = MutableStateFlow<List<ContactSearchResult>>(emptyList())
    val contactResults: StateFlow<List<ContactSearchResult>> = _contactResults.asStateFlow()

    val mathResult: StateFlow<String?> = _searchQuery.map { q -> SmartMathEvaluator.tryEvaluate(q) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(2000), null)

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    /** Fired when Home is pressed while the launcher is already showing. */
    private val _homeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val homeEvents: SharedFlow<Unit> = _homeEvents.asSharedFlow()

    /** Goes up each time the launcher comes back to the front, so permission rows re-check themselves. */
    private val _resumeTick = MutableStateFlow(0)
    val resumeTick: StateFlow<Int> = _resumeTick.asStateFlow()

    /** The desktop page the user is looking at, so new items land where they can see them. */
    var visibleDesktopPage: Int = 0

    /** Widget of another app that is being bound or set up right now, or -1. */
    var pendingAppWidgetId: Int = -1

    // ------------------------------------------------------------- app update
    val updateManager = UpdateManager(application)
    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    /** Asks the activity to show the phone's own "install this update?" screen. */
    private val _installConfirms = MutableSharedFlow<Intent>(extraBufferCapacity = 2)
    val installConfirms: SharedFlow<Intent> = _installConfirms.asSharedFlow()

    private var updateJob: Job? = null
    private var installWhenAllowed = false

    private var refreshJob: Job? = null
    private var contactJob: Job? = null

    init {
        runCatching { appWidgetHost.startListening() }
        viewModelScope.launch {
            val s = loadedSettings.filterNotNull().first()
            if (s.settingsVersion < NEW_LOOK_VERSION) {
                if (s.onboardingDone) _offerNewLook.value = true
                else updateSettings { it.copy(settingsVersion = NEW_LOOK_VERSION) }
            }
        }
        viewModelScope.launch {
            telemetryProvider.telemetry
                .distinctUntilChangedBy { "${it.hours}:${it.minutes}:${it.earphonesConnected}" }
                .collect { t ->
                    val s = settings.value
                    val active = RoutineEngine.activeRoutine(s.routines, t.earphonesConnected)
                    if (active != null && active.id != lastActiveRoutineId) {
                        lastActiveRoutineId = active.id
                        updateSettings { RoutineEngine.applyRoutineOverlay(it, active) }
                    } else if (active == null) {
                        lastActiveRoutineId = null
                    }
                    advanceSlideshowIfDue(onUnlock = false)
                }
        }
        viewModelScope.launch {
            UpdateEvents.events.collect { event ->
                when (event) {
                    is InstallEvent.NeedsConfirm -> _installConfirms.tryEmit(event.intent)
                    is InstallEvent.Failed -> {
                        val info = (_updateState.value as? UpdateState.Installing)?.info
                        // a cancelled or refused install keeps the download, so it can be tried again
                        _updateState.value = if (info != null && updateManager.isUsable(info)) UpdateState.Ready(info)
                        else UpdateState.Failed(event.message, info)
                        showToast(event.message)
                    }
                }
            }
        }
        catalogRepo.registerPackageListener { refreshInstalledApps() }
        viewModelScope.launch {
            // wait for the stored settings before the first app load so overrides apply
            loadedSettings.filterNotNull().first()
            refreshInstalledApps()
            refreshIconPacks()
            if (settings.value.systemWideOverlayEnabled) runCatching { OmniOverlayService.start(app) }
        }
    }

    // ------------------------------------------------------------------- apps

    fun refreshInstalledApps() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            delay(150) // several package broadcasts usually arrive together
            val cfg = loadedSettings.filterNotNull().first()
            val loaded = catalogRepo.loadInstalledApps(cfg.appOverrides, cfg.selectedIconPackPackage)
            if (loaded.isEmpty()) return@launch
            _rawApps.value = loaded
            viewModelScope.launch { AppIconColorCache.prewarm(loaded) }

            val roles = withContext(Dispatchers.IO) { catalogRepo.resolveRolePackages() }
            val valid = loaded.map { it.key }.toSet()
            val current = settings.value
            val referenced = buildSet {
                current.nova.items.filter { it.type == GridItemType.APP }.forEach { add(it.ref) }
                current.ios.items.filter { it.type == GridItemType.APP }.forEach { add(it.ref) }
                current.folders.forEach { addAll(it.appKeys) }
                addAll(current.smartHomeKeys)
                addAll(current.niagaraFavorites)
            }
            val gone = withContext(Dispatchers.IO) {
                referenced.filter { it !in valid && !catalogRepo.isInstalled(it.substringBefore("/")) }.toSet()
            }
            prefsRepo.updateSettings { s ->
                LayoutSeeder.reconcile(LayoutSeeder.seed(s, loaded, roles), loaded, gone)
            }
        }
    }

    fun refreshIconPacks() {
        viewModelScope.launch { _iconPacks.value = catalogRepo.discoverIconPacks() }
    }

    private fun Rect.toAndroidRect(): android.graphics.Rect = android.graphics.Rect(
        left.toInt(), top.toInt(), right.toInt(), bottom.toInt()
    )

    fun launchApp(entry: AppEntry, sourceBounds: Rect? = null) {
        if (entry.isLocked) {
            pendingLaunchBounds = sourceBounds?.toAndroidRect()
            _lockedAppPending.value = entry
            return
        }
        performActualLaunch(entry, sourceBounds?.toAndroidRect())
    }

    fun launchKey(key: String, sourceBounds: Rect? = null) {
        val match = appMap.value[key]
        if (match != null) launchApp(match, sourceBounds)
        else {
            val m = settings.value.motion
            catalogRepo.launchPackage(key.substringBefore("/"), sourceBounds?.toAndroidRect(), rootViewRef, m.appLaunchAnim, m.reduceMotion)
        }
    }

    fun launchPackage(pkg: String) {
        val match = apps.value.firstOrNull { it.packageName == pkg }
        if (match != null) launchApp(match)
        else {
            val m = settings.value.motion
            catalogRepo.launchPackage(pkg, null, rootViewRef, m.appLaunchAnim, m.reduceMotion)
        }
    }

    fun unlockPendingAppAndLaunch() {
        val entry = _lockedAppPending.value ?: return
        val bounds = pendingLaunchBounds
        pendingLaunchBounds = null
        _lockedAppPending.value = null
        performActualLaunch(entry, bounds)
    }

    fun dismissAppLockPrompt() {
        pendingLaunchBounds = null
        _lockedAppPending.value = null
    }

    private fun isLightThemeNow(): Boolean {
        return when (settings.value.look.appearance) {
            ThemeAppearance.LIGHT -> true
            ThemeAppearance.DARK -> false
            ThemeAppearance.AUTO -> {
                val mode = app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                mode != Configuration.UI_MODE_NIGHT_YES
            }
        }
    }

    fun setHiddenAppKey(key: String?) {
        _hiddenAppKey.value = key
    }

    fun triggerPendingIconZoomLaunch(token: Long) {
        if (pendingIconZoomToken != token) return
        val action = pendingIconZoomAction ?: return
        pendingIconZoomAction = null
        action.invoke()
    }

    fun finishLaunchAnimSession(token: Long) {
        if (_launchAnimSession.value?.token == token) {
            _launchAnimSession.value = null
        }
        _hiddenAppKey.value = null
    }

    fun triggerIconReturnPulse(appKey: String) {
        _pulsingAppKey.value = appKey
        val clearMs = (360f * settings.value.motion.speedScale.coerceIn(0.5f, 2f)).toLong().coerceIn(180L, 750L)
        viewModelScope.launch {
            delay(clearMs)
            if (_pulsingAppKey.value == appKey) {
                _pulsingAppKey.value = null
            }
        }
    }

    private fun performActualLaunch(entry: AppEntry, sourceBounds: android.graphics.Rect? = null) {
        if (entry.isVirtualSettings) {
            closeTransientOverlays()
            setSettingsOpen(true)
            return
        }
        val motion = settings.value.motion
        val animStyle = motion.appLaunchAnim
        val explicitRect = sourceBounds?.takeIf { it.width() > 4 && it.height() > 4 }?.let {
            Rect(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat())
        }
        val startComposeRect = explicitRect ?: boundsTracker.visibleBoundsFor(entry.key) ?: Rect.Zero
        val cardColor = AppIconColorCache.colorFor(entry, isLightThemeNow())
        val cornerFraction = iconShapeCornerFraction(settings.value.iconShape)
        val viewW = (rootViewRef?.width ?: 1080).coerceAtLeast(1).toFloat()
        val viewH = (rootViewRef?.height ?: 2400).coerceAtLeast(1).toFloat()
        val nx = if (startComposeRect.width > 4f) {
            (startComposeRect.center.x / viewW).coerceIn(0.08f, 0.92f)
        } else 0.5f
        val ny = if (startComposeRect.height > 4f) {
            (startComposeRect.center.y / viewH).coerceIn(0.08f, 0.92f)
        } else 0.5f

        val launchToken = SystemClock.elapsedRealtimeNanos()
        val nowMs = SystemClock.elapsedRealtime()
        lastLaunchedKey = entry.key
        lastLaunchedBounds = startComposeRect
        lastLaunchedIcon = entry.icon
        lastLaunchedColor = cardColor
        lastLaunchedAtMs = nowMs
        activityPausedForLaunch = false

        val legacyState = AppLaunchTransitionState(
            appKey = entry.key,
            anchorX = nx,
            anchorY = ny,
            isOpening = true,
            token = launchToken
        )
        pendingReturnTransition = legacyState

        fun completeLaunchRecord() {
            // Saving usage changes the settings and redraws the launcher, so it waits until the
            // launcher is back and the close animation is over (see flushPendingUsage).
            pendingUsage += entry.key to System.currentTimeMillis()
            viewModelScope.launch {
                delay(350)
                closeTransientOverlays()
            }
        }

        if (animStyle == AppLaunchAnimStyle.ICON_ZOOM && !motion.reduceMotion) {
            pendingIconZoomToken = launchToken
            pendingIconZoomAction = {
                val ok = catalogRepo.launchApp(entry, null, rootViewRef, AppLaunchAnimStyle.ICON_ZOOM, false)
                if (!ok) {
                    showToast("Could not open ${entry.displayName}")
                    lastLaunchedKey = null
                    pendingReturnTransition = null
                    _launchAnimSession.value = null
                    _hiddenAppKey.value = null
                } else {
                    completeLaunchRecord()
                }
            }
            _launchAnimSession.value = AppLaunchAnimSession(
                appKey = entry.key,
                packageName = entry.packageName,
                appIcon = entry.icon,
                cardColor = cardColor,
                startBounds = startComposeRect,
                iconCornerFraction = cornerFraction,
                isOpening = true,
                token = launchToken,
                speedScale = motion.speedScale,
                reduceMotion = false
            )
            viewModelScope.launch {
                val timeoutMs = (1200f * motion.speedScale.coerceIn(0.5f, 2f)).toLong().coerceIn(700L, 2400L)
                delay(timeoutMs)
                if (_launchAnimSession.value?.let { it.token == launchToken && it.isOpening } == true) {
                    _launchAnimSession.value = null
                    _hiddenAppKey.value = null
                }
                if (!activityPausedForLaunch && pendingReturnTransition?.token == launchToken) {
                    pendingReturnTransition = null
                    lastLaunchedKey = null
                }
            }
            return
        }

        pendingIconZoomAction = null
        val androidBounds = if (startComposeRect.width > 4f && startComposeRect.height > 4f) {
            startComposeRect.toAndroidRect()
        } else sourceBounds
        if (!catalogRepo.launchApp(entry, androidBounds, rootViewRef, animStyle, motion.reduceMotion)) {
            showToast("Could not open ${entry.displayName}")
            lastLaunchedKey = null
            pendingReturnTransition = null
            return
        }
        if (animStyle != AppLaunchAnimStyle.NONE && !motion.reduceMotion) {
            _appLaunchTransition.value = legacyState
        }
        completeLaunchRecord()
        viewModelScope.launch {
            delay(1600)
            if (!activityPausedForLaunch && pendingReturnTransition?.token == launchToken) {
                pendingReturnTransition = null
                lastLaunchedKey = null
            }
            if (_appLaunchTransition.value?.let { it.token == launchToken && it.isOpening } == true) {
                _appLaunchTransition.value = null
            }
        }
    }

    fun openAppInfo(entry: AppEntry) = catalogRepo.openAppInfo(entry.packageName)

    fun uninstallApp(packageName: String) {
        runCatching {
            app.startActivity(
                Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure { showToast("This app cannot be uninstalled") }
    }

    fun openCalendarApp() {
        runCatching {
            app.startActivity(
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure { showToast("No calendar app found") }
    }

    fun openClockApp() {
        runCatching {
            app.startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { showToast("No clock app found") }
    }

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(app, android.Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun requestPermission(kind: String) {
        _permissionRequests.tryEmit(kind)
    }

    fun requestExternalWidget(info: AppWidgetProviderInfo) {
        _externalWidgetRequests.tryEmit(info)
    }

    /** What a tap on a designed widget or one of its layers does. */
    fun runWidgetAction(action: GestureAction, pkg: String?) {
        if (action == GestureAction.OPEN_APP) {
            if (!pkg.isNullOrBlank()) launchPackage(pkg)
        } else {
            executeGesture(action)
        }
    }

    suspend fun loadShortcuts(entry: AppEntry): List<ShortcutEntry> = catalogRepo.loadShortcuts(entry.packageName)

    suspend fun searchContacts(query: String): List<ContactSearchResult> = catalogRepo.searchContacts(query.trim())

    fun canReadShortcuts(): Boolean = catalogRepo.canReadShortcuts()

    fun startShortcut(shortcut: ShortcutEntry) {
        if (!catalogRepo.startShortcut(shortcut)) showToast("Shortcut not available")
        else closeTransientOverlays()
    }

    fun handleIconSwipeUp(entry: AppEntry) {
        val target = entry.swipeUpKey
        if (!target.isNullOrBlank()) launchKey(target)
    }

    private fun updateAppOverride(key: String, transform: (AppOverride) -> AppOverride) {
        viewModelScope.launch {
            prefsRepo.updateSettings { s ->
                val cur = s.appOverrides[key] ?: AppOverride(key)
                s.copy(appOverrides = s.appOverrides + (key to transform(cur)))
            }
        }
    }

    fun toggleAppHidden(key: String) = updateAppOverride(key) { it.copy(isHidden = !it.isHidden) }

    fun toggleAppLocked(key: String) = updateAppOverride(key) { it.copy(isLocked = !it.isLocked) }

    fun renameApp(key: String, customName: String?) =
        updateAppOverride(key) { it.copy(customLabel = customName?.trim()?.takeIf { n -> n.isNotBlank() }) }

    fun setAppCategory(key: String, category: AppCategory?) =
        updateAppOverride(key) { it.copy(customCategory = category) }

    fun setAppSwipeUp(key: String, targetKey: String?) =
        updateAppOverride(key) { it.copy(swipeUpKey = targetKey) }

    fun setAppCustomIcon(key: String, uri: String?) {
        viewModelScope.launch {
            prefsRepo.updateSettings { s ->
                val cur = s.appOverrides[key] ?: AppOverride(key)
                s.copy(appOverrides = s.appOverrides + (key to cur.copy(customIconUri = uri)))
            }
            refreshInstalledApps()
        }
    }

    // ---------------------------------------------------------------- search

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        contactJob?.cancel()
        contactJob = viewModelScope.launch {
            delay(120)
            _contactResults.value = catalogRepo.searchContacts(query.trim())
        }
    }

    fun callContact(number: String) {
        runCatching {
            app.startActivity(
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun webSearch(query: String) {
        rememberSearch(query)
        runCatching {
            app.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(settings.value.searchEngine.urlTemplate.replace("%s", Uri.encode(query))))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun playStoreSearch(query: String) {
        runCatching {
            app.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=${Uri.encode(query)}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure { webSearch(query) }
    }

    private fun rememberSearch(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        viewModelScope.launch {
            prefsRepo.updateSettings { s ->
                s.copy(recentSearches = (listOf(q) + s.recentSearches.filterNot { it.equals(q, true) }).take(8))
            }
        }
    }

    fun clearRecentSearches() = updateSettings { it.copy(recentSearches = emptyList()) }

    // -------------------------------------------------------------- settings

    fun setHomeMode(mode: HomeMode) {
        val prev = settings.value.homeMode
        closeAllOverlays()
        updateSettings { it.copy(homeMode = mode) }
        if (prev != mode && mode.name !in settings.value.shownStyleHints) {
            _activeStyleHint.value = mode
        }
    }

    fun dismissStyleHint() {
        val m = _activeStyleHint.value ?: return
        _activeStyleHint.value = null
        if (m.name !in settings.value.shownStyleHints) {
            updateSettings { s ->
                if (m.name in s.shownStyleHints) s
                else s.copy(shownStyleHints = s.shownStyleHints + m.name)
            }
        }
    }

    fun setStylePickerOpen(open: Boolean) {
        if (open) _isHomeMenuOpen.value = false
        _isStylePickerOpen.value = open
    }

    fun requestEditHome() {
        closeTransientOverlays()
        _editHomeEvents.tryEmit(Unit)
    }

    fun cycleHomeMode() {
        val modes = HomeMode.entries
        val next = modes[(modes.indexOf(settings.value.homeMode) + 1) % modes.size]
        setHomeMode(next)
        showToast("${next.title} style")
    }

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch { prefsRepo.updateSettings(transform) }
    }

    fun finishOnboarding(mode: HomeMode) = updateSettings { it.copy(onboardingDone = true, homeMode = mode) }

    fun applyThemePack(pack: ThemePack) {
        updateSettings {
            it.copy(
                themeStyle = pack.themeStyle,
                iconShape = pack.iconShape,
                accentOverrideHex = pack.accentHex,
                selectedWallpaperPresetId = pack.id
            )
        }
        showToast("${pack.name} applied")
    }

    fun selectIconPack(pkg: String?) {
        viewModelScope.launch {
            prefsRepo.updateSettings { it.copy(selectedIconPackPackage = pkg) }
            refreshInstalledApps()
        }
    }

    // ---------------------------------------------------------------- layout

    private fun layoutOf(s: LauncherSettings, mode: HomeMode): DesktopLayout =
        if (mode == HomeMode.IOS) s.ios else s.nova

    private fun withLayout(s: LauncherSettings, mode: HomeMode, layout: DesktopLayout): LauncherSettings =
        if (mode == HomeMode.IOS) s.copy(ios = layout) else s.copy(nova = layout)

    private fun updateLayout(mode: HomeMode, transform: (DesktopLayout, LauncherSettings) -> DesktopLayout) {
        updateSettings { s -> withLayout(s, mode, transform(layoutOf(s, mode), s)) }
    }

    fun moveItem(mode: HomeMode, id: String, page: Int, col: Float, row: Float) {
        updateLayout(mode) { layout, _ ->
            val item = layout.items.firstOrNull { it.id == id } ?: return@updateLayout layout
            if (page == DOCK_PAGE) {
                layout.withItem(item.copy(page = DOCK_PAGE, col = col, row = 0f, spanX = 1, spanY = 1))
            } else {
                layout.withItem(item.copy(page = page, col = col, row = row))
            }.trimmed()
        }
    }

    fun swapItems(mode: HomeMode, aId: String, bId: String) {
        updateLayout(mode) { layout, _ ->
            val a = layout.items.firstOrNull { it.id == aId } ?: return@updateLayout layout
            val b = layout.items.firstOrNull { it.id == bId } ?: return@updateLayout layout
            layout.copy(
                items = layout.items.map {
                    when (it.id) {
                        aId -> it.copy(page = b.page, col = b.col, row = b.row)
                        bId -> it.copy(page = a.page, col = a.col, row = a.row)
                        else -> it
                    }
                }
            ).trimmed()
        }
    }

    /** Dropping one icon on another makes a folder; dropping on a folder adds to it. */
    fun dropOnItem(mode: HomeMode, draggedId: String, targetId: String) {
        updateSettings { s ->
            val layout = layoutOf(s, mode)
            val dragged = layout.items.firstOrNull { it.id == draggedId } ?: return@updateSettings s
            val target = layout.items.firstOrNull { it.id == targetId } ?: return@updateSettings s
            if (dragged.type != GridItemType.APP) return@updateSettings s
            when (target.type) {
                GridItemType.APP -> {
                    val folder = HomeFolder(
                        id = LayoutSeeder.newId("fld"),
                        name = "Folder",
                        appKeys = listOf(target.ref, dragged.ref).distinct()
                    )
                    val items = layout.items.filterNot { it.id == draggedId }.map {
                        if (it.id == targetId) it.copy(type = GridItemType.FOLDER, ref = folder.id) else it
                    }
                    withLayout(s, mode, layout.copy(items = items).trimmed()).copy(folders = s.folders + folder)
                }
                GridItemType.FOLDER -> {
                    val folders = s.folders.map {
                        if (it.id == target.ref) it.copy(appKeys = (it.appKeys + dragged.ref).distinct()) else it
                    }
                    withLayout(s, mode, layout.withoutItem(draggedId).trimmed()).copy(folders = folders)
                }
                GridItemType.WIDGET, GridItemType.WORKBENCH_SET -> s
            }
        }
    }

    fun removeItem(mode: HomeMode, id: String) {
        updateSettings { s ->
            val layout = layoutOf(s, mode)
            val item = layout.items.firstOrNull { it.id == id } ?: return@updateSettings s
            var out = withLayout(s, mode, layout.withoutItem(id).trimmed())
            when (item.type) {
                GridItemType.APP -> if (mode == HomeMode.IOS) {
                    out = out.copy(iosRemovedFromHome = (out.iosRemovedFromHome + item.ref).distinct())
                }
                GridItemType.FOLDER -> {
                    val keys = s.folders.firstOrNull { it.id == item.ref }?.appKeys.orEmpty()
                    out = out.copy(folders = out.folders.filterNot { it.id == item.ref })
                    if (mode == HomeMode.IOS) {
                        out = out.copy(iosRemovedFromHome = (out.iosRemovedFromHome + keys).distinct())
                    }
                }
                GridItemType.WIDGET -> out = dropWidget(out, item.ref)
                GridItemType.WORKBENCH_SET -> Unit
            }
            out
        }
    }

    fun resizeItem(mode: HomeMode, id: String, spanX: Int, spanY: Int) {
        updateLayout(mode) { layout, _ ->
            val item = layout.items.firstOrNull { it.id == id } ?: return@updateLayout layout
            val sx = spanX.coerceIn(1, layout.columns)
            val sy = spanY.coerceIn(1, layout.rows)
            val col = item.col.coerceAtMost((layout.columns - sx).toFloat())
            val row = item.row.coerceAtMost((layout.rows - sy).toFloat())
            if (layout.isFree(item.page, col, row, sx, sy, ignoreId = id)) {
                layout.withItem(item.copy(col = col, row = row, spanX = sx, spanY = sy))
            } else {
                val spot = layout.findFreeCell(item.page, sx, sy, ignoreId = id)
                if (spot == null) layout
                else layout.withItem(
                    item.copy(page = spot.first, col = spot.second.toFloat(), row = spot.third.toFloat(), spanX = sx, spanY = sy)
                )
            }
        }
    }

    /** Throws away one style's home screen and builds the starter layout again. */
    fun resetHome(mode: HomeMode) {
        viewModelScope.launch {
            prefsRepo.updateSettings { s ->
                fun clearGrid(layout: DesktopLayout, start: LauncherSettings): LauncherSettings {
                    var out = start
                    layout.items.filter { it.type == GridItemType.WIDGET }.forEach { out = dropWidget(out, it.ref) }
                    val folderIds = layout.items.filter { it.type == GridItemType.FOLDER }.map { it.ref }.toSet()
                    return out.copy(folders = out.folders.filterNot { it.id in folderIds })
                }
                when (mode) {
                    HomeMode.GRID -> clearGrid(s.nova, s).copy(nova = DesktopLayout(columns = 5, rows = 6, dockColumns = 5))
                    HomeMode.IOS -> {
                        var out = clearGrid(s.ios, s)
                        s.iosTodayWidgetIds.forEach { out = dropWidget(out, it) }
                        out.copy(ios = DesktopLayout(columns = 4, rows = 6, dockColumns = 4), iosRemovedFromHome = emptyList())
                    }
                    HomeMode.SMART -> {
                        var out = s
                        s.smartWidgetIds.forEach { out = dropWidget(out, it) }
                        out.copy(smartHomeKeys = emptyList(), smartSeeded = false)
                    }
                    HomeMode.WAVE -> {
                        var out = s
                        s.niagaraWidgetIds.forEach { out = dropWidget(out, it) }
                        out.copy(niagaraFavorites = emptyList(), niagaraSeeded = false)
                    }
                }
            }
            refreshInstalledApps()
            showToast("Home screen reset")
        }
    }

    fun addPage(mode: HomeMode) = updateLayout(mode) { layout, _ -> layout.copy(pageCount = layout.pageCount + 1) }

    fun trimPages(mode: HomeMode) = updateLayout(mode) { layout, _ -> layout.trimmed() }

    fun setGridSize(mode: HomeMode, columns: Int, rows: Int) =
        updateLayout(mode) { layout, _ -> layout.reflowed(columns.coerceIn(3, 8), rows.coerceIn(4, 10)) }

    fun setDockColumns(mode: HomeMode, columns: Int) = updateLayout(mode) { layout, s ->
        val c = columns.coerceIn(3, 7)
        // the Nova dock can have several pages; its slots are numbered through all of them
        val keep = if (mode == HomeMode.GRID) c * s.novaConfig.dockPages.coerceIn(1, 3) else c
        val dock = layout.dockItems.take(keep).mapIndexed { i, it -> it.copy(col = i.toFloat()) }
        layout.copy(dockColumns = c, items = layout.items.filter { it.page != DOCK_PAGE } + dock)
    }

    fun addAppToHome(mode: HomeMode, key: String) {
        when (mode) {
            HomeMode.GRID, HomeMode.IOS -> updateSettings { s ->
                val layout = layoutOf(s, mode)
                if (layout.items.any { it.type == GridItemType.APP && it.ref == key && it.page != DOCK_PAGE }) return@updateSettings s
                val out = withLayout(s, mode, layout.placeNew(LayoutSeeder.newId("i"), GridItemType.APP, key, startPage = visibleDesktopPage.coerceIn(0, layout.pageCount - 1)))
                out.copy(iosRemovedFromHome = out.iosRemovedFromHome - key)
            }
            HomeMode.SMART -> updateSettings { s ->
                if (key in s.smartHomeKeys) s else s.copy(smartHomeKeys = (s.smartHomeKeys + key).takeLast(12))
            }
            HomeMode.WAVE -> updateSettings { s ->
                if (key in s.niagaraFavorites) s else s.copy(niagaraFavorites = s.niagaraFavorites + key)
            }
        }
        showToast("Added to home")
    }

    fun removeAppFromHome(mode: HomeMode, key: String) {
        when (mode) {
            HomeMode.GRID, HomeMode.IOS -> updateSettings { s ->
                val layout = layoutOf(s, mode)
                val out = withLayout(s, mode, layout.copy(items = layout.items.filterNot { it.type == GridItemType.APP && it.ref == key }).trimmed())
                if (mode == HomeMode.IOS) out.copy(iosRemovedFromHome = (out.iosRemovedFromHome + key).distinct()) else out
            }
            HomeMode.SMART -> updateSettings { it.copy(smartHomeKeys = it.smartHomeKeys - key) }
            HomeMode.WAVE -> updateSettings { it.copy(niagaraFavorites = it.niagaraFavorites - key) }
        }
    }

    fun isOnHome(mode: HomeMode, key: String): Boolean {
        val s = settings.value
        return when (mode) {
            HomeMode.GRID -> s.nova.items.any { it.type == GridItemType.APP && it.ref == key }
            HomeMode.IOS -> s.ios.items.any { it.type == GridItemType.APP && it.ref == key }
            HomeMode.SMART -> key in s.smartHomeKeys
            HomeMode.WAVE -> key in s.niagaraFavorites
        }
    }

    fun addAppToDock(mode: HomeMode, key: String) {
        updateLayout(mode) { layout, _ ->
            val slot = layout.freeDockSlot()
            if (slot == null) {
                showToast("Dock is full")
                layout
            } else {
                layout.copy(items = layout.items.filterNot { it.type == GridItemType.APP && it.ref == key && it.page == DOCK_PAGE })
                    .withItem(GridItem(LayoutSeeder.newId("i"), GridItemType.APP, key, DOCK_PAGE, slot.toFloat(), 0f))
            }
        }
    }

    fun moveFavorite(mode: HomeMode, key: String, delta: Int) {
        updateSettings { s ->
            val list = (if (mode == HomeMode.SMART) s.smartHomeKeys else s.niagaraFavorites).toMutableList()
            val i = list.indexOf(key)
            val j = i + delta
            if (i < 0 || j < 0 || j >= list.size) return@updateSettings s
            list.removeAt(i)
            list.add(j, key)
            if (mode == HomeMode.SMART) s.copy(smartHomeKeys = list) else s.copy(niagaraFavorites = list)
        }
    }

    // --------------------------------------------------------------- folders

    fun createFolder(mode: HomeMode, name: String, keys: List<String>) {
        if (keys.isEmpty()) return
        updateSettings { s ->
            val folder = HomeFolder(LayoutSeeder.newId("fld"), name.ifBlank { "Folder" }, keys.distinct())
            val layout = layoutOf(s, mode)
            val cleaned = layout.copy(items = layout.items.filterNot { it.type == GridItemType.APP && it.ref in keys && it.page != DOCK_PAGE })
            withLayout(s, mode, cleaned.placeNew(LayoutSeeder.newId("i"), GridItemType.FOLDER, folder.id, startPage = visibleDesktopPage.coerceIn(0, layout.pageCount - 1)))
                .copy(folders = s.folders + folder)
        }
    }

    fun renameFolder(id: String, name: String) = updateSettings { s ->
        s.copy(folders = s.folders.map { if (it.id == id) it.copy(name = name.ifBlank { "Folder" }) else it })
    }

    fun setFolderStyle(id: String, style: FolderStyle?) = updateSettings { s ->
        s.copy(folders = s.folders.map { if (it.id == id) it.copy(style = style) else it })
    }

    /** Takes an app out of a folder and puts it back on the page. The last app dissolves the folder. */
    fun removeFromFolder(mode: HomeMode, folderId: String, key: String) {
        updateSettings { s ->
            val folder = s.folders.firstOrNull { it.id == folderId } ?: return@updateSettings s
            val remaining = folder.appKeys - key
            var layout = layoutOf(s, mode)
            val folderItem = layout.items.firstOrNull { it.type == GridItemType.FOLDER && it.ref == folderId }
            var folders = s.folders.map { if (it.id == folderId) it.copy(appKeys = remaining) else it }
            if (remaining.size <= 1 && folderItem != null) {
                // turn the folder icon back into the one app that is left
                layout = if (remaining.isEmpty()) layout.withoutItem(folderItem.id)
                else layout.withItem(folderItem.copy(type = GridItemType.APP, ref = remaining.first()))
                folders = folders.filterNot { it.id == folderId }
                _openFolderId.value = null
            }
            layout = layout.placeNew(LayoutSeeder.newId("i"), GridItemType.APP, key, startPage = (folderItem?.page ?: 0).coerceAtLeast(0))
            withLayout(s, mode, layout).copy(folders = folders)
        }
    }

    fun deleteFolder(mode: HomeMode, folderId: String) {
        updateSettings { s ->
            val layout = layoutOf(s, mode)
            val keys = s.folders.firstOrNull { it.id == folderId }?.appKeys.orEmpty()
            var out = layout.withoutRef(GridItemType.FOLDER, folderId)
            keys.forEach { k -> out = out.placeNew(LayoutSeeder.newId("i"), GridItemType.APP, k) }
            withLayout(s, mode, out).copy(folders = s.folders.filterNot { it.id == folderId })
        }
        _openFolderId.value = null
    }

    // --------------------------------------------------------------- widgets

    private fun dropWidget(s: LauncherSettings, widgetId: String): LauncherSettings {
        s.widgets.firstOrNull { it.id == widgetId }?.appWidgetId?.let { id ->
            runCatching { appWidgetHost.deleteAppWidgetId(id) }
        }
        return s.copy(
            widgets = s.widgets.filterNot { it.id == widgetId },
            nova = s.nova.withoutRef(GridItemType.WIDGET, widgetId),
            ios = s.ios.withoutRef(GridItemType.WIDGET, widgetId),
            smartWidgetIds = s.smartWidgetIds - widgetId,
            niagaraWidgetIds = s.niagaraWidgetIds - widgetId,
            iosTodayWidgetIds = s.iosTodayWidgetIds - widgetId
        )
    }

    fun removeWidget(widgetId: String) = updateSettings { dropWidget(it, widgetId) }

    fun updateWidget(widget: WidgetInstance) = updateSettings { s ->
        s.copy(widgets = s.widgets.map { if (it.id == widget.id) widget else it })
    }

    /**
     * Adds a widget to wherever the active style keeps widgets.
     * On the grid styles it takes [spanX] x [spanY] cells; [toTodayView] sends it to the iOS Today page.
     */
    fun addWidget(widget: WidgetInstance, spanX: Int, spanY: Int, toTodayView: Boolean = false) {
        updateSettings { s ->
            val base = s.copy(widgets = s.widgets.filterNot { it.id == widget.id } + widget)
            when (s.homeMode) {
                HomeMode.GRID -> base.copy(
                    nova = base.nova.placeNew(
                        LayoutSeeder.newId("i"), GridItemType.WIDGET, widget.id, spanX, spanY,
                        startPage = visibleDesktopPage.coerceIn(0, base.nova.pageCount - 1)
                    )
                )
                HomeMode.IOS -> if (toTodayView) base.copy(iosTodayWidgetIds = base.iosTodayWidgetIds + widget.id)
                else base.copy(
                    ios = base.ios.placeNew(
                        LayoutSeeder.newId("i"), GridItemType.WIDGET, widget.id, spanX, spanY,
                        startPage = visibleDesktopPage.coerceIn(0, base.ios.pageCount - 1)
                    )
                )
                HomeMode.SMART -> base.copy(smartWidgetIds = base.smartWidgetIds + widget.id)
                HomeMode.WAVE -> base.copy(niagaraWidgetIds = base.niagaraWidgetIds + widget.id)
            }
        }
        showToast("Widget added")
    }

    fun addReadyWidget(kind: ReadyWidgetKind, spanX: Int, spanY: Int, style: WidgetStyle = WidgetStyle(), toTodayView: Boolean = false) {
        addWidget(WidgetInstance(id = LayoutSeeder.newId("w"), readyKind = kind, style = style), spanX, spanY, toTodayView)
    }

    fun addExternalAppWidget(appWidgetId: Int, spanX: Int, spanY: Int) {
        addWidget(WidgetInstance(id = "ext_$appWidgetId", appWidgetId = appWidgetId), spanX, spanY)
    }

    fun saveWidgy(config: WidgyWidgetConfig, addToHome: Boolean) {
        updateSettings { s -> s.copy(customWidgyConfigs = s.customWidgyConfigs.filterNot { it.id == config.id } + config) }
        if (addToHome) {
            addWidget(WidgetInstance(id = LayoutSeeder.newId("w"), widgyId = config.id), config.spanCols, config.spanRows)
        } else {
            showToast("Saved ${config.name}")
        }
    }

    fun deleteWidgy(configId: String) = updateSettings { s ->
        var out = s.copy(customWidgyConfigs = s.customWidgyConfigs.filterNot { it.id == configId })
        s.widgets.filter { it.widgyId == configId }.forEach { out = dropWidget(out, it.id) }
        out
    }

    fun importWidgyDesigns(designs: List<WidgyWidgetConfig>) {
        if (designs.isEmpty()) return
        updateSettings { s ->
            val existingIds = s.customWidgyConfigs.map { it.id }.toSet()
            val fresh = designs.filterNot { it.id in existingIds }
            s.copy(customWidgyConfigs = s.customWidgyConfigs + fresh)
        }
        showToast("Imported ${designs.size} design(s)")
    }

    fun duplicateDesktopWidget(mode: HomeMode, itemId: String) {
        updateSettings { s ->
            val layout = layoutOf(s, mode)
            val srcItem = layout.items.firstOrNull { it.id == itemId && it.type == GridItemType.WIDGET } ?: return@updateSettings s
            val srcWidget = s.widgets.firstOrNull { it.id == srcItem.ref } ?: return@updateSettings s
            if (srcWidget.appWidgetId != null) return@updateSettings s
            val copyWidget = srcWidget.copy(id = LayoutSeeder.newId("w"))
            val nextLayout = layout.placeNew(
                LayoutSeeder.newId("i"),
                GridItemType.WIDGET,
                copyWidget.id,
                spanX = srcItem.spanX,
                spanY = srcItem.spanY,
                startPage = srcItem.page.coerceAtLeast(0)
            )
            withLayout(s.copy(widgets = s.widgets + copyWidget), mode, nextLayout)
        }
        showToast("Widget duplicated")
    }

    fun advanceSlideshowIfDue(onUnlock: Boolean, force: Boolean = false) {
        val cur = settings.value.look.slideshow
        if ((!cur.enabled && !force) || cur.uris.isEmpty()) return
        val now = System.currentTimeMillis()
        val elapsedMs = now - cur.lastChangedAt
        val intervalMs = cur.intervalMinutes.coerceAtLeast(1) * 60_000L
        val due = force || (onUnlock && cur.onUnlock) || (!cur.onUnlock && elapsedMs >= intervalMs)
        if (!due) return
        val nextIdx = (cur.currentIndex + 1) % cur.uris.size
        updateSettings { s ->
            val ss = s.look.slideshow
            if (ss.uris.isEmpty()) s
            else s.copy(
                look = s.look.copy(
                    slideshow = ss.copy(
                        currentIndex = nextIdx % ss.uris.size,
                        lastChangedAt = now
                    )
                )
            )
        }
    }

    fun moveListWidget(widgetId: String, delta: Int) = updateSettings { s ->
        fun shift(list: List<String>): List<String> {
            val m = list.toMutableList()
            val i = m.indexOf(widgetId)
            val j = i + delta
            if (i < 0 || j < 0 || j >= m.size) return list
            m.removeAt(i)
            m.add(j, widgetId)
            return m
        }
        s.copy(
            smartWidgetIds = shift(s.smartWidgetIds),
            niagaraWidgetIds = shift(s.niagaraWidgetIds),
            iosTodayWidgetIds = shift(s.iosTodayWidgetIds)
        )
    }

    fun toggleTodo(id: String) = updateSettings { s ->
        s.copy(todoItems = s.todoItems.map { if (it.id == id) it.copy(done = !it.done) else it })
    }

    fun addTodo(text: String) {
        if (text.isBlank()) return
        updateSettings { s -> s.copy(todoItems = s.todoItems + TodoItem("t_${System.currentTimeMillis()}", text.trim(), false)) }
    }

    fun deleteTodo(id: String) = updateSettings { s -> s.copy(todoItems = s.todoItems.filterNot { it.id == id }) }

    // -------------------------------------------------------------- gestures

    fun executeGesture(action: GestureAction, gestureSlot: String? = null) {
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.OPEN_APP -> {
                val targetKey = gestureSlot?.let { settings.value.gestures.appKeys[it] }
                if (!targetKey.isNullOrBlank()) launchKey(targetKey)
            }
            GestureAction.OPEN_WORKBENCH -> {
                if (OmniAccessibilityService.isConnected() && settings.value.workbenchStrip.showHandleInAllApps) {
                    OmniAccessibilityService.expandWorkbenchStrip()
                } else {
                    setWorkbenchOpen(true)
                }
            }
            GestureAction.OPEN_LOCK_PAGE -> setLockPageOpen(true)
            GestureAction.ONE_HAND_MODE -> updateSettings { it.copy(oneHandMode = !it.oneHandMode) }
            GestureAction.OPEN_DRAWER -> _isDrawerOpen.value = true
            GestureAction.OPEN_SEARCH -> setSearchOpen(true)
            GestureAction.OPEN_CONTROL_CENTER -> _isControlCenterOpen.value = true
            GestureAction.LOCK_SCREEN -> {
                if (!OmniAccessibilityService.lockScreen()) {
                    showToast("Turn on OmniHome in Accessibility to lock the screen")
                }
            }
            GestureAction.NOTIFICATION_SHADE -> {
                if (!OmniAccessibilityService.openNotifications()) expandStatusBar(false)
            }
            GestureAction.QUICK_SETTINGS -> {
                if (!OmniAccessibilityService.openQuickSettings()) expandStatusBar(true)
            }
            GestureAction.RECENT_APPS -> {
                if (!OmniAccessibilityService.openRecents()) showToast("Turn on OmniHome in Accessibility for this gesture")
            }
            GestureAction.SCREENSHOT -> {
                if (!OmniAccessibilityService.takeScreenshot()) showToast("Turn on OmniHome in Accessibility for screenshots")
            }
            GestureAction.SWITCH_MODE -> cycleHomeMode()
            GestureAction.OPEN_STUDIO -> _isStudioOpen.value = true
            GestureAction.OPEN_SETTINGS -> _isSettingsOpen.value = true
            GestureAction.TOGGLE_TORCH -> telemetryProvider.toggleTorch()
            GestureAction.HOME_MENU -> _isHomeMenuOpen.value = true
        }
    }

    @SuppressLint("WrongConstant", "PrivateApi")
    private fun expandStatusBar(quickSettings: Boolean) {
        runCatching {
            val service = app.getSystemService("statusbar")
            val cls = Class.forName("android.app.StatusBarManager")
            cls.getMethod(if (quickSettings) "expandSettingsPanel" else "expandNotificationsPanel").invoke(service)
        }
    }

    fun setSystemWideOverlay(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.updateSettings { it.copy(systemWideOverlayEnabled = enabled) }
            runCatching { if (enabled) OmniOverlayService.start(app) else OmniOverlayService.stop(app) }
        }
    }

    suspend fun exportBackupJson(): String = prefsRepo.exportBackupJson()

    fun importBackupJson(raw: String) {
        viewModelScope.launch {
            val res = prefsRepo.importBackupJson(raw)
            showToast(if (res.isSuccess) "Backup restored" else "That is not a valid OmniHome backup")
            if (res.isSuccess) refreshInstalledApps()
        }
    }

    // --------------------------------------------------------------- overlays

    fun setDrawerOpen(open: Boolean) { _isDrawerOpen.value = open }

    fun setSearchOpen(open: Boolean) {
        if (open) updateSearchQuery("")
        _isSearchOpen.value = open
    }

    fun setControlCenterOpen(open: Boolean) { _isControlCenterOpen.value = open }
    fun setStudioOpen(open: Boolean) { _isStudioOpen.value = open }
    fun setSettingsOpen(open: Boolean) {
        if (open) {
            _settingsInitialTab.value = 0
            _settingsInitialCategory.value = null
        }
        _isSettingsOpen.value = open
    }
    fun setHomeMenuOpen(open: Boolean) { _isHomeMenuOpen.value = open }
    fun setOpenFolder(folderId: String?, bounds: Rect? = null) {
        _openFolderBounds.value = bounds
        _openFolderId.value = folderId
    }

    fun openSettingsTab(tabIndex: Int) {
        _settingsInitialCategory.value = null
        _settingsInitialTab.value = tabIndex
        _isSettingsOpen.value = true
    }

    fun openSettingsCategory(categoryId: String) {
        _settingsInitialCategory.value = categoryId
        _isSettingsOpen.value = true
    }

    fun setWorkbenchOpen(open: Boolean) {
        if (open) {
            closeTransientOverlays()
            val stripKeys = settings.value.workbenchStrip.activeKeys
            if (_workbenchDraft.value.appKeys.isEmpty() && stripKeys.isNotEmpty()) {
                _workbenchDraft.value = _workbenchDraft.value.copy(appKeys = stripKeys.take(5))
            }
        }
        _isWorkbenchOpen.value = open
    }

    fun setEdgePanelOpen(open: Boolean) {
        if (open) {
            _appMenu.value = null
            _widgetMenu.value = null
            _openFolderBounds.value = null
            _isHomeMenuOpen.value = false
        }
        _isEdgePanelOpen.value = open
    }

    fun setLockPageOpen(open: Boolean) {
        if (open) closeTransientOverlays()
        _isLockPageOpen.value = open
    }

    fun addToWorkbenchStrip(appKey: String) {
        val entry = appMap.value[appKey]
        if (entry == null || entry.isVirtualSettings) {
            showToast("Cannot add this item to Workbench")
            return
        }
        val current = settings.value.workbenchStrip.activeKeys
        if (appKey in current || current.any { it.substringBefore("/") == entry.packageName }) {
            showToast("${entry.displayName} is already in Workbench")
            return
        }
        if (current.size >= 5) {
            showToast("Workbench strip holds up to 5 apps")
            return
        }
        val updated = (current + appKey).take(5)
        updateSettings { s ->
            s.copy(workbenchStrip = s.workbenchStrip.copy(activeKeys = updated))
        }
        _workbenchDraft.value = _workbenchDraft.value.copy(appKeys = updated)
        if (OmniAccessibilityService.isConnected()) {
            showToast("Added ${entry.displayName} to Workbench (${updated.size}/5)")
        } else {
            showToast("Added ${entry.displayName} (${updated.size}/5) — enable Accessibility for the in-app strip")
        }
    }

    fun openInWorkbench(appKey: String) {
        val cur = _workbenchDraft.value
        val limit = cur.layout.maxApps.coerceAtMost(5)
        val keys = if (appKey in cur.appKeys) cur.appKeys
        else if (cur.appKeys.size < limit) cur.appKeys + appKey
        else cur.appKeys.dropLast(1) + appKey
        _workbenchDraft.value = cur.copy(appKeys = keys)
        updateSettings { s -> s.copy(workbenchStrip = s.workbenchStrip.copy(activeKeys = keys.take(5))) }
        closeTransientOverlays()
        _isWorkbenchOpen.value = true
    }

    fun updateWorkbenchDraft(set: WorkbenchSet) {
        _workbenchDraft.value = set
        val nextKeys = set.appKeys.distinct().take(5)
        if (settings.value.workbenchStrip.activeKeys != nextKeys) {
            updateSettings { s -> s.copy(workbenchStrip = s.workbenchStrip.copy(activeKeys = nextKeys)) }
        }
    }

    fun saveWorkbenchSet(name: String, draft: WorkbenchSet) {
        val cleanName = name.trim().ifEmpty { "Workspace" }
        val isPersisted = settings.value.workbenchSets.any { it.id == draft.id }
        val id = if (isPersisted) draft.id else "wb_${UUID.randomUUID().toString().take(8)}"
        val saved = draft.copy(id = id, name = cleanName, lastUsedAt = System.currentTimeMillis())
        _workbenchDraft.value = saved
        updateSettings { s ->
            val list = s.workbenchSets.filterNot { it.id == id } + saved
            val recent = (listOf(id) + s.recentWorkbenchSetIds.filterNot { it == id }).take(6)
            s.copy(workbenchSets = list, recentWorkbenchSetIds = recent)
        }
    }

    fun renameWorkbenchSet(id: String, name: String) {
        val clean = name.trim().ifEmpty { return }
        if (_workbenchDraft.value.id == id) {
            _workbenchDraft.value = _workbenchDraft.value.copy(name = clean)
        }
        updateSettings { s ->
            s.copy(workbenchSets = s.workbenchSets.map { if (it.id == id) it.copy(name = clean) else it })
        }
    }

    fun deleteWorkbenchSet(id: String) {
        updateSettings { s ->
            s.copy(
                workbenchSets = s.workbenchSets.filterNot { it.id == id },
                recentWorkbenchSetIds = s.recentWorkbenchSetIds.filterNot { it == id },
                nova = s.nova.withoutRef(GridItemType.WORKBENCH_SET, id).trimmed(),
                ios = s.ios.withoutRef(GridItemType.WORKBENCH_SET, id).trimmed()
            )
        }
    }

    fun loadWorkbenchSet(set: WorkbenchSet) {
        _workbenchDraft.value = set
        val nextKeys = set.appKeys.distinct().take(5)
        updateSettings { s -> s.copy(workbenchStrip = s.workbenchStrip.copy(activeKeys = nextKeys)) }
    }

    fun markWorkbenchSetLaunched(set: WorkbenchSet) {
        val stripKeys = set.appKeys.distinct().take(5)
        val now = System.currentTimeMillis()
        updateSettings { s ->
            val hasSet = s.workbenchSets.any { it.id == set.id }
            s.copy(
                workbenchSets = if (hasSet) s.workbenchSets.map { if (it.id == set.id) it.copy(lastUsedAt = now) else it } else s.workbenchSets,
                recentWorkbenchSetIds = if (hasSet) (listOf(set.id) + s.recentWorkbenchSetIds.filterNot { it == set.id }).take(6) else s.recentWorkbenchSetIds,
                workbenchStrip = s.workbenchStrip.copy(activeKeys = stripKeys)
            )
        }
    }

    fun pinWorkbenchSetToHome(set: WorkbenchSet) {
        val mode = if (settings.value.homeMode == HomeMode.IOS) HomeMode.IOS else HomeMode.GRID
        val already = settings.value.workbenchSets.firstOrNull { it.id == set.id }
        val finalSet = already ?: set.copy(id = "wb_${UUID.randomUUID().toString().take(8)}")
        updateSettings { s ->
            val updatedSets = if (already != null) s.workbenchSets else s.workbenchSets + finalSet
            val layout = layoutOf(s, mode)
            val nextLayout = layout.placeNew(
                LayoutSeeder.newId("i"),
                GridItemType.WORKBENCH_SET,
                finalSet.id,
                startPage = visibleDesktopPage.coerceIn(0, layout.pageCount - 1)
            )
            withLayout(s, mode, nextLayout).copy(workbenchSets = updatedSets)
        }
    }

    fun launchWorkbenchSetById(id: String) {
        val set = settings.value.workbenchSets.firstOrNull { it.id == id } ?: run {
            showToast("Saved Workbench set not found")
            return
        }
        val resolved = set.appKeys.mapNotNull { appMap.value[it] }.filterNot { it.isVirtualSettings }
        if (resolved.isEmpty()) {
            _workbenchDraft.value = set
            setWorkbenchOpen(true)
            return
        }
        _workbenchDraft.value = set
        markWorkbenchSetLaunched(set)
        val firstApp = resolved.first()
        launchApp(firstApp)
        showToast("Loaded \"${set.name}\" (${resolved.size} apps) on Workbench strip")
    }

    fun setAtomicCardSize(mode: HomeMode, itemId: String, appKey: String, spanX: Int, spanY: Int) {
        resizeItem(mode, itemId, spanX, spanY)
        updateSettings { s ->
            val cards = s.atomicCards.toMutableMap()
            if (spanX > 1 || spanY > 1) {
                val cur = cards[itemId] ?: cards[appKey] ?: AtomicCardConfig(appKey)
                cards[itemId] = cur
            } else {
                cards.remove(itemId)
            }
            s.copy(atomicCards = cards)
        }
    }

    fun setAtomicCardWidget(itemId: String, appKey: String, kind: ReadyWidgetKind?) {
        updateSettings { s ->
            val cards = s.atomicCards.toMutableMap()
            val cur = cards[itemId] ?: AtomicCardConfig(appKey)
            cards[itemId] = cur.copy(widgetKind = kind)
            s.copy(atomicCards = cards)
        }
    }

    fun toggleBigFolder(mode: HomeMode, folderId: String, itemId: String) {
        val isBig = folderId in settings.value.bigFolders
        val targetSpan = if (isBig) 1 else 2
        resizeItem(mode, itemId, targetSpan, targetSpan)
        updateSettings { s ->
            val next = if (isBig) s.bigFolders - folderId else (s.bigFolders + folderId).distinct()
            s.copy(bigFolders = next)
        }
    }

    fun setFolderCustomIcon(folderId: String, uri: String?) {
        updateSettings { s ->
            val map = s.folderCustomIcons.toMutableMap()
            if (uri.isNullOrBlank()) map.remove(folderId) else map[folderId] = uri
            s.copy(folderCustomIcons = map)
        }
    }

    fun loadSavedHomeLayout(id: String) {
        val target = settings.value.savedLayouts.firstOrNull { it.id == id } ?: return
        updateSettings { LayoutSnapshotHelper.applySavedLayout(it, target) }
        showToast("Switched to \"${target.name}\"")
    }

    fun addTodoToList(text: String, listId: String = "", dueEpochDay: Long = 0L, reminderAtMillis: Long = 0L) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val id = "t_${System.currentTimeMillis()}"
        updateSettings { s ->
            s.copy(
                todoItems = s.todoItems + TodoItem(
                    id = id,
                    text = clean,
                    done = false,
                    dueEpochDay = dueEpochDay,
                    listId = listId,
                    reminderAtMillis = reminderAtMillis
                )
            )
        }
        if (reminderAtMillis > System.currentTimeMillis()) {
            runCatching {
                val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val intent = Intent(app, TodoReminderReceiver::class.java).apply {
                    putExtra(TodoReminderReceiver.EXTRA_TEXT, clean)
                    putExtra(TodoReminderReceiver.EXTRA_ID, id.hashCode())
                }
                val pi = PendingIntent.getBroadcast(
                    app,
                    id.hashCode(),
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminderAtMillis, pi)
            }
        }
    }

    suspend fun fetchCityWeather(city: String) = telemetryProvider.fetchCityWeather(city)

    fun showAppMenu(request: AppMenuRequest) { _appMenu.value = request }
    fun dismissAppMenu() { _appMenu.value = null }
    fun showWidgetMenu(request: WidgetMenuRequest) { _widgetMenu.value = request }
    fun dismissWidgetMenu() { _widgetMenu.value = null }

    fun setEditingApp(key: String?) {
        _appMenu.value = null
        _editingAppKey.value = key
    }

    fun setEditingWidget(id: String?) {
        _widgetMenu.value = null
        _isEdgePanelOpen.value = false
        _openFolderBounds.value = null
        _editingWidgetId.value = id
    }

    fun openWidgetPicker(toToday: Boolean) {
        _isHomeMenuOpen.value = false
        _widgetPickerTarget.value = if (toToday) "today" else "home"
    }

    fun closeWidgetPicker() { _widgetPickerTarget.value = null }

    /** Hidden apps sit behind the launcher PIN. */
    fun requestHiddenVault() {
        _isDrawerOpen.value = false
        _vaultPrompt.value = true
    }

    fun unlockHiddenVault() {
        _vaultPrompt.value = false
        _hiddenVaultOpen.value = true
    }

    fun closeHiddenVault() {
        _vaultPrompt.value = false
        _hiddenVaultOpen.value = false
    }

    /** Things that should go away once an app has been opened. */
    fun closeTransientOverlays() {
        _isDrawerOpen.value = false
        _isSearchOpen.value = false
        _openFolderId.value = null
        _isHomeMenuOpen.value = false
        _hiddenVaultOpen.value = false
        _vaultPrompt.value = false
        _appMenu.value = null
        _widgetMenu.value = null
        _isEdgePanelOpen.value = false
        _openFolderBounds.value = null
    }

    fun closeAllOverlays() {
        closeTransientOverlays()
        _isControlCenterOpen.value = false
        _isStudioOpen.value = false
        _isSettingsOpen.value = false
        _isStylePickerOpen.value = false
        _activeStyleHint.value = null
        _lockedAppPending.value = null
        _editingAppKey.value = null
        _editingWidgetId.value = null
        _widgetPickerTarget.value = null
        _isWorkbenchOpen.value = false
        _isLockPageOpen.value = false
    }

    fun anyOverlayOpen(): Boolean =
        _isDrawerOpen.value || _isSearchOpen.value || _isControlCenterOpen.value || _isStudioOpen.value ||
            _isSettingsOpen.value || _isHomeMenuOpen.value || _isStylePickerOpen.value || _activeStyleHint.value != null ||
            _openFolderId.value != null || _lockedAppPending.value != null ||
            _hiddenVaultOpen.value || _vaultPrompt.value || _appMenu.value != null || _widgetMenu.value != null ||
            _editingAppKey.value != null || _editingWidgetId.value != null || _widgetPickerTarget.value != null || _isWorkbenchOpen.value || _isEdgePanelOpen.value || _isLockPageOpen.value

    /**
     * Back closes whatever is on top. Returns false when nothing was open,
     * so the home screen itself can react (leave edit mode, go to the first page).
     */
    fun onBackPressed(): Boolean {
        when {
            _appMenu.value != null -> _appMenu.value = null
            _widgetMenu.value != null -> _widgetMenu.value = null
            _lockedAppPending.value != null -> _lockedAppPending.value = null
            _vaultPrompt.value -> _vaultPrompt.value = false
            _editingAppKey.value != null -> _editingAppKey.value = null
            _editingWidgetId.value != null -> _editingWidgetId.value = null
            _widgetPickerTarget.value != null -> _widgetPickerTarget.value = null
            _isWorkbenchOpen.value -> _isWorkbenchOpen.value = false
            _isEdgePanelOpen.value -> _isEdgePanelOpen.value = false
            _isLockPageOpen.value -> _isLockPageOpen.value = false
            _activeStyleHint.value != null -> dismissStyleHint()
            _isStylePickerOpen.value -> _isStylePickerOpen.value = false
            _isStudioOpen.value -> _isStudioOpen.value = false
            _isSettingsOpen.value -> _isSettingsOpen.value = false
            _isControlCenterOpen.value -> _isControlCenterOpen.value = false
            _openFolderId.value != null -> _openFolderId.value = null
            _hiddenVaultOpen.value -> _hiddenVaultOpen.value = false
            _isSearchOpen.value -> _isSearchOpen.value = false
            _isHomeMenuOpen.value -> _isHomeMenuOpen.value = false
            _isDrawerOpen.value -> _isDrawerOpen.value = false
            else -> return false
        }
        return true
    }

    /** Home pressed while already on the launcher. */
    fun onHomePressed() {
        if (anyOverlayOpen()) {
            closeAllOverlays()
        } else {
            _homeEvents.tryEmit(Unit)
            val action = settings.value.gestures.homeButton
            if (action != GestureAction.NONE) executeGesture(action, "homeButton")
        }
    }

    // ----------------------------------------------------------------- update

    /**
     * Looks for a newer version. [manual] is the "Check now" button: it always answers,
     * while the quiet check stays silent unless there really is something new.
     */
    fun checkForUpdate(manual: Boolean) {
        if (updateJob?.isActive == true) return
        val before = _updateState.value
        if (before is UpdateState.Installing) return
        updateJob = viewModelScope.launch {
            if (manual) _updateState.value = UpdateState.Checking
            prefsRepo.updateSettings { it.copy(lastUpdateCheck = System.currentTimeMillis()) }
            val info = updateManager.fetchLatest()
            if (info == null) {
                _updateState.value = if (manual) UpdateState.Failed("Could not reach the update page. Check the internet.", null) else before
                return@launch
            }
            if (info.versionCode <= updateManager.installedVersionCode()) {
                updateManager.clearDownloads()
                _updateState.value = if (manual) UpdateState.UpToDate else UpdateState.Idle
                return@launch
            }
            val s = settings.value
            if (!manual && info.versionCode == s.skippedVersionCode) return@launch
            if (updateManager.isUsable(info)) {
                _updateState.value = UpdateState.Ready(info)
                if (!manual && s.updateSilentInstall) runInstall(info, userAsked = false)
                return@launch
            }
            _updateState.value = UpdateState.Available(info)
            // big downloads start by themselves only on Wi-Fi
            if (!manual && s.updateAuto && updateManager.isUnmetered()) runDownload(info, thenInstall = s.updateSilentInstall, userAsked = false)
        }
    }

    private suspend fun runDownload(info: UpdateInfo, thenInstall: Boolean, userAsked: Boolean) {
        _updateState.value = UpdateState.Downloading(info, 0)
        val result = runCatching {
            updateManager.download(info) { percent -> _updateState.value = UpdateState.Downloading(info, percent) }
        }
        if (result.isSuccess) {
            _updateState.value = UpdateState.Ready(info)
            if (thenInstall) runInstall(info, userAsked)
        } else {
            _updateState.value = UpdateState.Failed(result.exceptionOrNull()?.message ?: "Download failed", info)
        }
    }

    /** [userAsked] is false for the automatic path, which must never open a settings page by itself. */
    private suspend fun runInstall(info: UpdateInfo, userAsked: Boolean) {
        if (!updateManager.canInstall()) {
            _updateState.value = UpdateState.Ready(info)
            if (userAsked) {
                // the user has to allow OmniHome to install updates once; carry on when they come back
                installWhenAllowed = true
                _permissionRequests.tryEmit("install_updates")
            }
            return
        }
        _updateState.value = UpdateState.Installing(info)
        runCatching { updateManager.install(info, settings.value.updateSilentInstall) }.onFailure {
            _updateState.value = UpdateState.Ready(info)
            showToast("The update could not be handed to the installer")
        }
    }

    /** The Update button: download if needed, then install. */
    fun startUpdate() {
        if (updateJob?.isActive == true) return
        val info = when (val st = _updateState.value) {
            is UpdateState.Available -> st.info
            is UpdateState.Ready -> st.info
            is UpdateState.Failed -> st.info
            else -> null
        } ?: return
        updateJob = viewModelScope.launch {
            if (updateManager.isUsable(info)) runInstall(info, userAsked = true)
            else runDownload(info, thenInstall = true, userAsked = true)
        }
    }

    fun skipUpdate() {
        val info = when (val st = _updateState.value) {
            is UpdateState.Available -> st.info
            is UpdateState.Ready -> st.info
            is UpdateState.Failed -> st.info
            else -> null
        }
        if (info != null) updateSettings { it.copy(skippedVersionCode = info.versionCode) }
        _updateState.value = UpdateState.Idle
    }

    fun dismissUpdateMessage() {
        val st = _updateState.value
        if (st is UpdateState.UpToDate || (st is UpdateState.Failed && st.info == null)) _updateState.value = UpdateState.Idle
    }

    private val pendingUsage = mutableListOf<Pair<String, Long>>()
    private var usageFlushJob: Job? = null

    private fun flushPendingUsage() {
        if (pendingUsage.isEmpty()) return
        usageFlushJob?.cancel()
        usageFlushJob = viewModelScope.launch {
            delay(1500)
            val batch = pendingUsage.toList()
            pendingUsage.clear()
            if (batch.isEmpty()) return@launch
            prefsRepo.updateSettings { s ->
                var overrides = s.appOverrides
                batch.forEach { (key, time) ->
                    val cur = overrides[key] ?: AppOverride(key)
                    overrides = overrides + (key to cur.copy(usageScore = cur.usageScore + 1, lastUsed = time))
                }
                s.copy(appOverrides = overrides)
            }
        }
    }

    fun onActivityPaused() {
        if (pendingReturnTransition != null || lastLaunchedKey != null) {
            activityPausedForLaunch = true
        }
        if (_appLaunchTransition.value?.isOpening == true) {
            _appLaunchTransition.value = null
        }
    }

    fun onActivityStopped() {
        if (_launchAnimSession.value?.isOpening == true) {
            _launchAnimSession.value = null
            _hiddenAppKey.value = null
        }
    }

    fun onWindowFocused() {
        triggerReturnCloseIfDue()
    }

    private fun triggerReturnCloseIfDue() {
        val pausedForApp = activityPausedForLaunch
        val launchedKey = lastLaunchedKey
        val elapsed = SystemClock.elapsedRealtime() - lastLaunchedAtMs
        val pending = pendingReturnTransition
        if (!pausedForApp || launchedKey == null) return

        activityPausedForLaunch = false
        lastLaunchedKey = null
        pendingReturnTransition = null

        if (elapsed > 10L * 60_000L) {
            return
        }
        val motion = settings.value.motion
        if (motion.reduceMotion || motion.appCloseAnim == AppCloseAnimStyle.NONE) {
            return
        }
        if (motion.appCloseAnim == AppCloseAnimStyle.ICON_ZOOM) {
            _appLaunchTransition.value = null
            val closeToken = SystemClock.elapsedRealtimeNanos()
            _launchAnimSession.value = AppLaunchAnimSession(
                appKey = launchedKey,
                packageName = launchedKey.substringBefore("/"),
                appIcon = lastLaunchedIcon,
                cardColor = lastLaunchedColor,
                startBounds = lastLaunchedBounds,
                iconCornerFraction = iconShapeCornerFraction(settings.value.iconShape),
                isOpening = false,
                token = closeToken,
                speedScale = motion.speedScale,
                reduceMotion = false
            )
            return
        }

        if (pending != null) {
            val closing = pending.copy(isOpening = false, token = System.currentTimeMillis())
            _appLaunchTransition.value = closing
            _pulsingAppKey.value = pending.appKey
            val clearMs = (440f * motion.speedScale.coerceIn(0.5f, 2f)).toLong().coerceIn(220L, 950L)
            viewModelScope.launch {
                delay(clearMs)
                if (_appLaunchTransition.value?.token == closing.token) {
                    _appLaunchTransition.value = null
                }
                if (_pulsingAppKey.value == closing.appKey) {
                    _pulsingAppKey.value = null
                }
            }
        }
    }

    /** Called by the activity every time it returns to the front. */
    fun onActivityResumed() {
        _resumeTick.value += 1
        triggerReturnCloseIfDue()
        flushPendingUsage()
        val s = settings.value
        if (settingsLoaded.value && s.onboardingDone) {
            val state = _updateState.value
            if (installWhenAllowed && state is UpdateState.Ready && updateManager.canInstall()) {
                installWhenAllowed = false
                updateJob = viewModelScope.launch { runInstall(state.info, userAsked = true) }
            } else if (s.updateAuto && System.currentTimeMillis() - s.lastUpdateCheck > UPDATE_CHECK_EVERY_MS &&
                (state is UpdateState.Idle || state is UpdateState.UpToDate)
            ) {
                checkForUpdate(manual = false)
            }
        }
        telemetryProvider.refreshWeatherAsync()
        telemetryProvider.refreshWallpaperPalette()
        advanceSlideshowIfDue(onUnlock = true)
    }

    /** Called after the user answered a permission dialog. */
    fun onPermissionResult() {
        _resumeTick.value += 1
        telemetryProvider.onPermissionsChanged()
    }

    fun changePin(newPin: String) {
        updateSettings { it.copy(appLockPin = newPin) }
        showToast("PIN changed")
    }

    fun showToast(msg: String) { _toastMessage.value = msg }
    fun clearToast() { _toastMessage.value = null }

    private companion object {
        const val UPDATE_CHECK_EVERY_MS = 6 * 60 * 60 * 1000L
    }

    override fun onCleared() {
        super.onCleared()
        catalogRepo.unregisterPackageListener()
        runCatching { appWidgetHost.stopListening() }
    }
}

/** Bump when an update brings a new recommended look worth offering once. */
private const val NEW_LOOK_VERSION = 9

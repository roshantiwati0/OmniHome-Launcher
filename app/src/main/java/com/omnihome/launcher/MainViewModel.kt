package com.omnihome.launcher

import android.app.Application
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.data.repository.IconPackInfo
import com.omnihome.launcher.data.repository.SmartMathEvaluator
import com.omnihome.launcher.services.OmniAccessibilityService
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.services.OmniOverlayService
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as OmniHomeApp
    private val prefsRepo = app.preferencesRepository
    private val catalogRepo = app.appCatalogRepository
    val telemetryProvider = app.telemetryProvider

    val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(application)
    val appWidgetHost: AppWidgetHost = AppWidgetHost(application, 1024).apply {
        runCatching { startListening() }
    }

    val settings: StateFlow<LauncherSettings> = prefsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, LauncherSettings())

    val telemetry: StateFlow<SystemTelemetry> = telemetryProvider.telemetry
    val wallpaperColors: StateFlow<List<Long>> = telemetryProvider.wallpaperColors
    val notifications: StateFlow<List<NotificationPreview>> = OmniNotificationListenerService.notifications
    val mediaState: StateFlow<MediaPlaybackState> = OmniNotificationListenerService.mediaState

    private val _rawApps = MutableStateFlow<List<AppEntry>>(emptyList())
    private val _iconPacks = MutableStateFlow<List<IconPackInfo>>(emptyList())
    val iconPacks: StateFlow<List<IconPackInfo>> = _iconPacks.asStateFlow()

    val apps: StateFlow<List<AppEntry>> = combine(
        _rawApps,
        OmniNotificationListenerService.badgeCounts,
        notifications,
        settings
    ) { list, badges, notifs, cfg ->
        list.map { entry ->
            val latestNotif = notifs.firstOrNull { it.packageName == entry.packageName }
            val ov = cfg.appOverrides[entry.packageName]
            entry.copy(
                customLabel = ov?.customLabel,
                category = ov?.customCategory ?: entry.category,
                customPhotoUri = ov?.customPhotoUri,
                isHidden = ov?.isHidden ?: false,
                isLocked = ov?.isLocked ?: false,
                isFavorite = ov?.isFavorite ?: false,
                isInDock = cfg.dockPackages.contains(entry.packageName),
                swipeUpPackage = ov?.swipeUpPackage,
                usageScore = ov?.usageScore ?: entry.usageScore,
                badgeCount = badges[entry.packageName] ?: 0,
                latestNotificationTitle = latestNotif?.title,
                latestNotificationText = latestNotif?.text
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Overlay UI states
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

    private val _openFolder = MutableStateFlow<HomeFolder?>(null)
    val openFolder: StateFlow<HomeFolder?> = _openFolder.asStateFlow()

    private val _popupWidgetApp = MutableStateFlow<AppEntry?>(null)
    val popupWidgetApp: StateFlow<AppEntry?> = _popupWidgetApp.asStateFlow()

    private val _lockedAppPending = MutableStateFlow<AppEntry?>(null)
    val lockedAppPending: StateFlow<AppEntry?> = _lockedAppPending.asStateFlow()

    private val _hiddenVaultUnlocked = MutableStateFlow(false)
    val hiddenVaultUnlocked: StateFlow<Boolean> = _hiddenVaultUnlocked.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _contactResults = MutableStateFlow<List<ContactSearchResult>>(emptyList())
    val contactResults: StateFlow<List<ContactSearchResult>> = _contactResults.asStateFlow()

    val mathResult: StateFlow<String?> = _searchQuery.map { q ->
        SmartMathEvaluator.tryEvaluate(q)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(2000), null)

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    init {
        refreshInstalledApps()
        refreshIconPacks()
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            val cfg = settings.value
            val loaded = catalogRepo.loadInstalledApps(
                overrides = cfg.appOverrides,
                dockPackages = cfg.dockPackages,
                iconPackPackage = cfg.selectedIconPackPackage
            )
            _rawApps.value = loaded

            // Seed default dock & favorites on first launch if empty
            if (cfg.dockPackages.isEmpty() && loaded.isNotEmpty()) {
                val defaultDock = loaded.take(4).map { it.packageName }
                prefsRepo.updateSettings { s ->
                    val updatedOverrides = s.appOverrides.toMutableMap()
                    loaded.take(7).forEach { entry ->
                        val cur = updatedOverrides[entry.packageName] ?: AppOverride(entry.packageName)
                        updatedOverrides[entry.packageName] = cur.copy(isFavorite = true)
                    }
                    s.copy(dockPackages = defaultDock, appOverrides = updatedOverrides)
                }
            }
        }
    }

    fun refreshIconPacks() {
        viewModelScope.launch {
            _iconPacks.value = catalogRepo.discoverIconPacks()
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        viewModelScope.launch {
            _contactResults.value = catalogRepo.searchContacts(query)
        }
    }

    fun launchApp(entry: AppEntry) {
        if (entry.isLocked) {
            _lockedAppPending.value = entry
            return
        }
        performActualLaunch(entry)
    }

    fun unlockPendingAppAndLaunch() {
        val entry = _lockedAppPending.value ?: return
        _lockedAppPending.value = null
        performActualLaunch(entry)
    }

    fun dismissAppLockPrompt() {
        _lockedAppPending.value = null
    }

    private fun performActualLaunch(entry: AppEntry) {
        catalogRepo.launchApp(entry)
        viewModelScope.launch {
            prefsRepo.updateSettings { s ->
                val cur = s.appOverrides[entry.packageName] ?: AppOverride(entry.packageName)
                val nextMap = s.appOverrides + (entry.packageName to cur.copy(usageScore = cur.usageScore + 1))
                s.copy(appOverrides = nextMap)
            }
        }
    }

    fun launchPackage(pkg: String) {
        val match = apps.value.firstOrNull { it.packageName == pkg }
        if (match != null) {
            launchApp(match)
        } else {
            catalogRepo.launchPackage(pkg)
        }
    }

    fun handleIconSwipeUp(entry: AppEntry) {
        val swipePkg = entry.swipeUpPackage
        if (!swipePkg.isNullOrBlank()) {
            launchPackage(swipePkg)
        } else {
            _popupWidgetApp.value = entry
        }
    }

    fun closePopupWidget() {
        _popupWidgetApp.value = null
    }

    fun callContact(number: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(intent)
        }
    }

    fun webSearch(query: String) {
        runCatching {
            val encoded = Uri.encode(query)
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(intent)
        }
    }

    fun setHomeMode(mode: HomeMode) {
        viewModelScope.launch {
            prefsRepo.updateSettings { it.copy(homeMode = mode) }
        }
    }

    fun cycleHomeMode() {
        val modes = HomeMode.entries
        val next = modes[(modes.indexOf(settings.value.homeMode) + 1) % modes.size]
        setHomeMode(next)
        showToast("Switched to ${next.title}")
    }

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch {
            prefsRepo.updateSettings(transform)
        }
    }

    fun applyThemePack(pack: ThemePack) {
        viewModelScope.launch {
            prefsRepo.updateSettings {
                it.copy(
                    themeStyle = pack.themeStyle,
                    iconShape = pack.iconShape,
                    accentOverrideHex = pack.accentHex,
                    selectedWallpaperPresetId = pack.id
                )
            }
            showToast("Applied ${pack.name} Theme Pack")
        }
    }

    fun selectIconPack(pkg: String?) {
        viewModelScope.launch {
            prefsRepo.updateSettings { it.copy(selectedIconPackPackage = pkg) }
            refreshInstalledApps()
        }
    }

    fun toggleAppFavorite(pkg: String) {
        updateAppOverride(pkg) { it.copy(isFavorite = !it.isFavorite) }
    }

    fun toggleAppHidden(pkg: String) {
        updateAppOverride(pkg) { it.copy(isHidden = !it.isHidden) }
    }

    fun toggleAppLocked(pkg: String) {
        updateAppOverride(pkg) { it.copy(isLocked = !it.isLocked) }
    }

    fun renameApp(pkg: String, customName: String?) {
        updateAppOverride(pkg) { it.copy(customLabel = customName?.takeIf { n -> n.isNotBlank() }) }
    }

    fun setAppSwipeUpShortcut(pkg: String, targetPkg: String?) {
        updateAppOverride(pkg) { it.copy(swipeUpPackage = targetPkg) }
    }

    fun toggleAppInDock(pkg: String) {
        viewModelScope.launch {
            prefsRepo.updateSettings { s ->
                val list = s.dockPackages.toMutableList()
                if (list.contains(pkg)) list.remove(pkg) else if (list.size < 10) list.add(pkg)
                s.copy(dockPackages = list)
            }
        }
    }

    private fun updateAppOverride(pkg: String, transform: (AppOverride) -> AppOverride) {
        viewModelScope.launch {
            prefsRepo.updateSettings { s ->
                val cur = s.appOverrides[pkg] ?: AppOverride(pkg)
                s.copy(appOverrides = s.appOverrides + (pkg to transform(cur)))
            }
        }
    }

    fun createFolder(name: String, packageNames: List<String>) {
        if (packageNames.isEmpty()) return
        viewModelScope.launch {
            val folder = HomeFolder(
                id = "fld_${UUID.randomUUID().toString().take(8)}",
                name = name.ifBlank { "Folder" },
                packageNames = packageNames,
                style = settings.value.folderStyle
            )
            prefsRepo.updateSettings { it.copy(folders = it.folders + folder) }
        }
    }

    fun deleteFolder(id: String) {
        viewModelScope.launch {
            prefsRepo.updateSettings { it.copy(folders = it.folders.filterNot { f -> f.id == id }) }
            if (_openFolder.value?.id == id) _openFolder.value = null
        }
    }

    fun addReadyWidgetToHome(kind: ReadyWidgetKind) {
        viewModelScope.launch {
            val placement = HomeWidgetPlacement(
                id = "hw_${UUID.randomUUID().toString().take(8)}",
                readyKind = kind,
                spanCols = if (kind == ReadyWidgetKind.DUAL_BATTERY || kind == ReadyWidgetKind.STEP_RINGS) 2 else 4,
                spanRows = 2
            )
            prefsRepo.updateSettings { it.copy(homeWidgets = it.homeWidgets + placement) }
            showToast("Added ${kind.title} to Home")
        }
    }

    fun saveAndAddWidgy(config: WidgyWidgetConfig, addToHome: Boolean = true) {
        viewModelScope.launch {
            prefsRepo.updateSettings { s ->
                val list = s.customWidgyConfigs.filterNot { it.id == config.id } + config
                val nextWidgets = if (addToHome && s.homeWidgets.none { it.customWidgyId == config.id }) {
                    s.homeWidgets + HomeWidgetPlacement(
                        id = "hw_${UUID.randomUUID().toString().take(8)}",
                        customWidgyId = config.id,
                        spanCols = config.spanCols,
                        spanRows = config.spanRows
                    )
                } else s.homeWidgets
                s.copy(customWidgyConfigs = list, homeWidgets = nextWidgets)
            }
            showToast("Saved Widgy: ${config.name}")
        }
    }

    fun addExternalAppWidget(appWidgetId: Int) {
        viewModelScope.launch {
            val placement = HomeWidgetPlacement(
                id = "ext_$appWidgetId",
                appWidgetId = appWidgetId,
                spanCols = 4,
                spanRows = 2
            )
            prefsRepo.updateSettings { it.copy(homeWidgets = it.homeWidgets + placement) }
            showToast("Added Android Widget")
        }
    }

    fun removeHomeWidget(placementId: String) {
        viewModelScope.launch {
            val existing = settings.value.homeWidgets.firstOrNull { it.id == placementId }
            existing?.appWidgetId?.let { runCatching { appWidgetHost.deleteAppWidgetId(it) } }
            prefsRepo.updateSettings { it.copy(homeWidgets = it.homeWidgets.filterNot { w -> w.id == placementId }) }
        }
    }

    fun toggleTodo(id: String) {
        viewModelScope.launch {
            prefsRepo.updateSettings { s ->
                s.copy(todoItems = s.todoItems.map { if (it.id == id) it.copy(done = !it.done) else it })
            }
        }
    }

    fun addTodo(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            prefsRepo.updateSettings { s ->
                s.copy(todoItems = s.todoItems + TodoItem("t_${System.currentTimeMillis()}", text.trim(), false))
            }
        }
    }

    fun executeGesture(action: GestureAction) {
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.OPEN_DRAWER -> _isDrawerOpen.value = true
            GestureAction.OPEN_SEARCH -> _isSearchOpen.value = true
            GestureAction.OPEN_CONTROL_CENTER -> _isControlCenterOpen.value = true
            GestureAction.LOCK_SCREEN -> {
                if (!OmniAccessibilityService.lockScreen()) {
                    showToast("Enable OmniHome Accessibility for Double-Tap Lock")
                }
            }
            GestureAction.NOTIFICATION_SHADE -> OmniAccessibilityService.openNotifications()
            GestureAction.RECENT_APPS -> OmniAccessibilityService.openRecents()
            GestureAction.SCREENSHOT -> OmniAccessibilityService.takeScreenshot()
            GestureAction.SWITCH_MODE -> cycleHomeMode()
            GestureAction.OPEN_STUDIO -> _isStudioOpen.value = true
            GestureAction.OPEN_SETTINGS -> _isSettingsOpen.value = true
            GestureAction.TOGGLE_TORCH -> telemetryProvider.toggleTorch()
            GestureAction.OPEN_APP -> Unit
        }
    }

    fun setSystemWideOverlay(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.updateSettings { it.copy(systemWideOverlayEnabled = enabled) }
            if (enabled) OmniOverlayService.start(app) else OmniOverlayService.stop(app)
        }
    }

    suspend fun exportBackupJson(): String = prefsRepo.exportBackupJson()

    fun importBackupJson(raw: String) {
        viewModelScope.launch {
            val res = prefsRepo.importBackupJson(raw)
            showToast(if (res.isSuccess) "Backup restored!" else "Invalid backup JSON")
        }
    }

    fun setDrawerOpen(open: Boolean) { _isDrawerOpen.value = open }
    fun setSearchOpen(open: Boolean) { _isSearchOpen.value = open }
    fun setControlCenterOpen(open: Boolean) { _isControlCenterOpen.value = open }
    fun setStudioOpen(open: Boolean) { _isStudioOpen.value = open }
    fun setSettingsOpen(open: Boolean) { _isSettingsOpen.value = open }
    fun setOpenFolder(folder: HomeFolder?) { _openFolder.value = folder }
    fun setHiddenVaultUnlocked(unlocked: Boolean) { _hiddenVaultUnlocked.value = unlocked }

    fun showToast(msg: String) { _toastMessage.value = msg }
    fun clearToast() { _toastMessage.value = null }

    override fun onCleared() {
        super.onCleared()
        runCatching { appWidgetHost.stopListening() }
    }
}

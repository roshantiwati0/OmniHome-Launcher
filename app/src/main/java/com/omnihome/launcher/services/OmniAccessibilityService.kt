package com.omnihome.launcher.services

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import com.omnihome.launcher.OmniHomeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Enables rootless system actions for Gestures & AssistiveTouch,
 * and hosts the always-available [WorkbenchOverlay] edge strip.
 */
class OmniAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var configJob: Job? = null
    private var workbenchOverlay: WorkbenchOverlay? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        val overlay = WorkbenchOverlay(this, serviceScope)
        workbenchOverlay = overlay
        val app = applicationContext as? OmniHomeApp ?: return
        configJob?.cancel()
        configJob = serviceScope.launch {
            app.preferencesRepository.settingsFlow
                .map { it.workbenchStrip }
                .distinctUntilChanged()
                .collect { cfg ->
                    overlay.updateConfig(cfg)
                }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString() ?: return
            val cls = event.className?.toString()
            // Only a real full-screen activity counts as "the app in front"; popups, keyboards,
            // toasts and the phone's own transition windows would otherwise confuse the handle.
            val isActivity = cls != null && runCatching {
                packageManager.getActivityInfo(android.content.ComponentName(pkg, cls), 0)
            }.isSuccess
            if (isActivity) workbenchOverlay?.onForegroundPackageChanged(pkg)
        }
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        workbenchOverlay?.destroy()
        workbenchOverlay = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        configJob?.cancel()
        workbenchOverlay?.destroy()
        workbenchOverlay = null
        serviceScope.cancel()
        super.onDestroy()
        if (instance === this) instance = null
    }

    companion object {
        private var instance: OmniAccessibilityService? = null

        fun isConnected(): Boolean = instance != null

        fun expandWorkbenchStrip(): Boolean {
            val svc = instance ?: return false
            val overlay = svc.workbenchOverlay ?: return false
            svc.serviceScope.launch { overlay.expandStrip() }
            return true
        }

        fun lockScreen(): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return instance?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) == true
            }
            return false
        }

        fun takeScreenshot(): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return instance?.performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT) == true
            }
            return false
        }

        fun openRecents(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_RECENTS) == true

        fun openNotifications(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) == true

        fun openQuickSettings(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS) == true

        fun performHome(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_HOME) == true

        fun performBack(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_BACK) == true

        fun toggleSplitScreen(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN) == true
    }
}

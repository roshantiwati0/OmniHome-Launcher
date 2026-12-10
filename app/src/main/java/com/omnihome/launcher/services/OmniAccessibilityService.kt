package com.omnihome.launcher.services

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.view.accessibility.AccessibilityEvent

/**
 * Enables rootless system actions for Gestures & AssistiveTouch:
 * Double-tap lock screen, Screenshot, Recents, Notification Shade, Home, Back.
 */
class OmniAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) instance = null
    }

    companion object {
        private var instance: OmniAccessibilityService? = null

        fun isConnected(): Boolean = instance != null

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

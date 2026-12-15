package com.omnihome.launcher.ui.workbench

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.WindowManager
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.services.OmniAccessibilityService
import kotlinx.coroutines.delay

private const val TAG = "WorkbenchLauncher"

data class FreeformCapability(
    val hasSystemFeature: Boolean,
    val developerFreeformEnabled: Boolean,
    val developerForceResizable: Boolean
) {
    val isFreeformReady: Boolean
        get() = hasSystemFeature || developerFreeformEnabled
}

sealed class WorkbenchLaunchResult {
    data class FreeformLaunched(
        val launchedCount: Int,
        val requestedCount: Int,
        val boundsCount: Int
    ) : WorkbenchLaunchResult()

    data class SplitLaunched(
        val appA: String,
        val appB: String,
        val splitToggleWorked: Boolean
    ) : WorkbenchLaunchResult()

    data class NeedsAccessibility(val apps: List<AppEntry>) : WorkbenchLaunchResult()

    data class NeedsFreeformForMulti(
        val apps: List<AppEntry>,
        val isFloating: Boolean
    ) : WorkbenchLaunchResult()

    data class AdjacentFallbackLaunched(
        val launchedCount: Int,
        val showGuide: Boolean
    ) : WorkbenchLaunchResult()

    data class FirstAppFallback(
        val appLabel: String,
        val showGuide: Boolean
    ) : WorkbenchLaunchResult()

    data class Failed(val reason: String) : WorkbenchLaunchResult()
}

object WorkbenchLauncher {

    fun inspectCapability(context: Context): FreeformCapability {
        val hasFeature = runCatching {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)
        }.getOrDefault(false)
        val devFreeform = runCatching {
            Settings.Global.getInt(context.contentResolver, "enable_freeform_support", 0) != 0
        }.getOrDefault(false)
        val forceResizable = runCatching {
            Settings.Global.getInt(context.contentResolver, "force_resizable_activities", 0) != 0
        }.getOrDefault(false)
        return FreeformCapability(
            hasSystemFeature = hasFeature,
            developerFreeformEnabled = devFreeform,
            developerForceResizable = forceResizable
        )
    }

    fun openDeveloperOptions(context: Context): Boolean {
        val intents = listOf(
            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
            Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in intents) {
            val ok = runCatching {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (ok) return true
        }
        return false
    }

    private fun screenDimensionsPx(context: Context): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wm = context.getSystemService(WindowManager::class.java)
            if (wm != null) {
                val b = wm.currentWindowMetrics.bounds
                if (b.width() > 0 && b.height() > 0) {
                    return b.width() to b.height()
                }
            }
        }
        val dm = context.resources.displayMetrics
        return dm.widthPixels.coerceAtLeast(360) to dm.heightPixels.coerceAtLeast(640)
    }

    private fun statusAndNavInsetsPx(context: Context): Pair<Int, Int> {
        val density = context.resources.displayMetrics.density
        val topRes = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        val botRes = context.resources.getIdentifier("navigation_bar_height", "dimen", "android")
        val top = if (topRes > 0) context.resources.getDimensionPixelSize(topRes) else (28 * density).toInt()
        val bot = if (botRes > 0) context.resources.getDimensionPixelSize(botRes) else (44 * density).toInt()
        return top to bot
    }

    private fun buildAppIntent(context: Context, entry: AppEntry): Intent? {
        if (entry.isVirtualSettings) return null
        val launch = context.packageManager.getLaunchIntentForPackage(entry.packageName)
        if (launch != null) {
            return Intent(launch)
        }
        if (entry.activityName.isNotBlank()) {
            return Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(entry.packageName, entry.activityName)
            }
        }
        return null
    }

    suspend fun launchFirstTwoInSplitScreen(context: Context, apps: List<AppEntry>): WorkbenchLaunchResult {
        val pair = apps.filterNot { it.isVirtualSettings }.take(2)
        if (pair.size < 2) {
            return WorkbenchLaunchResult.Failed("Need at least two apps to open split screen.")
        }
        return launchTwoViaAccessibilitySplit(context, pair[0], pair[1])
    }

    private suspend fun launchTwoViaAccessibilitySplit(
        context: Context,
        appA: AppEntry,
        appB: AppEntry
    ): WorkbenchLaunchResult {
        if (!OmniAccessibilityService.isConnected()) {
            Log.i(TAG, "Accessibility service not enabled for 2-app split launch")
            return WorkbenchLaunchResult.NeedsAccessibility(listOf(appA, appB))
        }

        val intentA = buildAppIntent(context, appA)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: run {
            Log.w(TAG, "No launch intent found for first app ${appA.packageName}")
            return WorkbenchLaunchResult.Failed("Could not build launch intent for ${appA.displayName}.")
        }

        val intentB = buildAppIntent(context, appB)?.apply {
            addFlags(
                Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_MULTIPLE_TASK
            )
        } ?: run {
            Log.w(TAG, "No launch intent found for second app ${appB.packageName}")
            return WorkbenchLaunchResult.Failed("Could not build launch intent for ${appB.displayName}.")
        }

        val errA = runCatching { context.startActivity(intentA) }.exceptionOrNull()
        if (errA != null) {
            Log.w(TAG, "Failed starting first split app ${appA.packageName}", errA)
            return WorkbenchLaunchResult.Failed("Could not open ${appA.displayName}: ${errA.localizedMessage ?: errA.javaClass.simpleName}")
        }

        delay(400L)
        val toggled = OmniAccessibilityService.toggleSplitScreen()
        Log.i(TAG, "toggleSplitScreen() -> $toggled")
        if (!toggled) {
            // Some phones (vivo, for one) refuse the split-screen request from other apps.
            // Do not open B full screen and pretend; show Recents so the phone's own split can be used.
            OmniAccessibilityService.openRecents()
            return WorkbenchLaunchResult.Failed(
                "This phone blocks split screen from other apps. In Recents: menu on ${appA.displayName} > Split screen, then pick ${appB.displayName}."
            )
        }
        delay(600L)

        val errB = runCatching { context.startActivity(intentB) }.exceptionOrNull()
        if (errB != null) {
            Log.w(TAG, "Failed starting second split app ${appB.packageName}", errB)
            return WorkbenchLaunchResult.Failed(
                "Opened ${appA.displayName}, but ${appB.displayName} could not open side-by-side: ${errB.localizedMessage ?: errB.javaClass.simpleName}"
            )
        }

        return WorkbenchLaunchResult.SplitLaunched(
            appA = appA.displayName,
            appB = appB.displayName,
            splitToggleWorked = toggled
        )
    }

    suspend fun launchSet(
        context: Context,
        apps: List<AppEntry>,
        layout: WorkbenchLayout,
        splitX: Float,
        splitY: Float,
        floatingRect: WorkbenchRectF
    ): WorkbenchLaunchResult {
        val launchable = apps.filterNot { it.isVirtualSettings }
        if (launchable.isEmpty()) {
            return WorkbenchLaunchResult.Failed("Add at least one launchable app to Workbench.")
        }
        val trimmed = launchable.take(layout.maxApps.coerceAtMost(5))
        if (trimmed.size == 1) {
            val first = trimmed.first()
            val intent = buildAppIntent(context, first)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            } ?: return WorkbenchLaunchResult.Failed("Could not open ${first.displayName}.")
            val err = runCatching { context.startActivity(intent) }.exceptionOrNull()
            if (err != null) {
                Log.w(TAG, "Single app launch failed for ${first.packageName}", err)
                return WorkbenchLaunchResult.Failed("Could not open ${first.displayName}: ${err.localizedMessage ?: err.javaClass.simpleName}")
            }
            return WorkbenchLaunchResult.FirstAppFallback(first.displayName, showGuide = false)
        }

        val capability = inspectCapability(context)
        val isFloating = layout == WorkbenchLayout.FLOATING

        // Main 2-app split-screen path without Developer options:
        if (trimmed.size == 2 && !isFloating && !capability.isFreeformReady) {
            return launchTwoViaAccessibilitySplit(context, trimmed[0], trimmed[1])
        }

        // 3 to 5 apps or Floating layout: use freeform windows with launch bounds when enabled.
        if (!capability.isFreeformReady) {
            Log.i(TAG, "Freeform unavailable for ${trimmed.size} apps in layout ${layout.name}")
            return WorkbenchLaunchResult.NeedsFreeformForMulti(apps = trimmed, isFloating = isFloating)
        }

        val (screenW, screenH) = screenDimensionsPx(context)
        val (topInset, botInset) = statusAndNavInsetsPx(context)
        val gapPx = (8 * context.resources.displayMetrics.density).toInt()
        val boundsList = computeSlotBounds(
            layout = layout,
            count = trimmed.size,
            splitX = splitX,
            splitY = splitY,
            floatingRect = floatingRect,
            screenW = screenW,
            screenH = screenH,
            topInsetPx = topInset,
            bottomInsetPx = botInset,
            gapPx = gapPx
        )

        var launched = 0
        var lastError: String? = null
        trimmed.forEachIndexed { index, entry ->
            val rect = boundsList.getOrNull(index) ?: boundsList.first()
            val intent = buildAppIntent(context, entry)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
            } ?: run {
                lastError = "No launch activity for ${entry.displayName}"
                return@forEachIndexed
            }
            val opts = ActivityOptions.makeBasic().setLaunchBounds(rect)
            val err = runCatching { context.startActivity(intent, opts.toBundle()) }.exceptionOrNull()
            if (err == null) {
                launched++
                if (index < trimmed.lastIndex) delay(80L)
            } else {
                Log.w(TAG, "Freeform window launch failed for ${entry.packageName}", err)
                lastError = err.localizedMessage ?: err.javaClass.simpleName
            }
        }
        return if (launched > 0) {
            WorkbenchLaunchResult.FreeformLaunched(
                launchedCount = launched,
                requestedCount = trimmed.size,
                boundsCount = boundsList.size
            )
        } else {
            WorkbenchLaunchResult.Failed(lastError ?: "Android blocked starting these apps in freeform windows.")
        }
    }
}

package com.omnihome.launcher.ui.workbench

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import com.omnihome.launcher.data.model.AppEntry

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

    fun launchSet(
        context: Context,
        apps: List<AppEntry>,
        layout: WorkbenchLayout,
        splitX: Float,
        splitY: Float,
        floatingRect: WorkbenchRectF
    ): WorkbenchLaunchResult {
        if (apps.isEmpty()) {
            return WorkbenchLaunchResult.Failed("Add at least one app to launch.")
        }
        val trimmed = apps.take(layout.maxApps.coerceAtMost(5))
        if (trimmed.size == 1) {
            val first = trimmed.first()
            val intent = buildAppIntent(context, first)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            } ?: return WorkbenchLaunchResult.Failed("Could not open ${first.label}.")
            val ok = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            return if (ok) {
                WorkbenchLaunchResult.FirstAppFallback(first.label, showGuide = false)
            } else {
                WorkbenchLaunchResult.Failed("Could not open ${first.label}.")
            }
        }

        val capability = inspectCapability(context)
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

        if (capability.isFreeformReady) {
            var launched = 0
            trimmed.forEachIndexed { index, entry ->
                val rect = boundsList.getOrNull(index) ?: boundsList.first()
                val intent = buildAppIntent(context, entry)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                } ?: return@forEachIndexed
                val opts = ActivityOptions.makeBasic().setLaunchBounds(rect)
                val ok = runCatching {
                    context.startActivity(intent, opts.toBundle())
                    true
                }.getOrDefault(false)
                if (ok) launched++
            }
            return if (launched > 0) {
                WorkbenchLaunchResult.FreeformLaunched(
                    launchedCount = launched,
                    requestedCount = trimmed.size,
                    boundsCount = boundsList.size
                )
            } else {
                WorkbenchLaunchResult.Failed("Android blocked starting these apps in windows.")
            }
        }

        // Freeform not enabled on device: try adjacent launch for 2 apps or first app fallback.
        if (trimmed.size == 2) {
            val firstIntent = buildAppIntent(context, trimmed[0])?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
            }
            val secondIntent = buildAppIntent(context, trimmed[1])?.apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                        Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT
                )
            }
            val firstOk = firstIntent != null && runCatching {
                context.startActivity(firstIntent)
                true
            }.getOrDefault(false)
            val secondOk = secondIntent != null && runCatching {
                context.startActivity(secondIntent)
                true
            }.getOrDefault(false)
            val count = (if (firstOk) 1 else 0) + (if (secondOk) 1 else 0)
            if (count > 0) {
                return WorkbenchLaunchResult.AdjacentFallbackLaunched(
                    launchedCount = count,
                    showGuide = true
                )
            }
        }

        val first = trimmed.first()
        val fallbackIntent = buildAppIntent(context, first)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val firstOpened = fallbackIntent != null && runCatching {
            context.startActivity(fallbackIntent)
            true
        }.getOrDefault(false)
        return if (firstOpened) {
            WorkbenchLaunchResult.FirstAppFallback(first.label, showGuide = true)
        } else {
            WorkbenchLaunchResult.Failed("Could not open ${first.label}.")
        }
    }
}
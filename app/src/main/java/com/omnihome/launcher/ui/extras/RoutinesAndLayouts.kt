package com.omnihome.launcher.ui.extras

import com.omnihome.launcher.data.model.LauncherRoutine
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.RoutineTriggerType
import com.omnihome.launcher.data.model.SavedHomeLayout
import com.omnihome.launcher.ui.look.BuiltInWallpaperSets
import java.util.Calendar
import java.util.UUID

object RoutineEngine {

    fun isRoutineActive(
        routine: LauncherRoutine,
        earphonesConnected: Boolean,
        cal: Calendar = Calendar.getInstance()
    ): Boolean {
        if (!routine.enabled) return false
        val dayOfWeek = ((cal.get(Calendar.DAY_OF_WEEK) + 5) % 7) + 1 // 1=Mon .. 7=Sun
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return when (routine.trigger) {
            RoutineTriggerType.EARPHONES -> earphonesConnected
            RoutineTriggerType.DAYS -> routine.days.isEmpty() || dayOfWeek in routine.days
            RoutineTriggerType.TIME_RANGE -> {
                val dayOk = routine.days.isEmpty() || dayOfWeek in routine.days
                if (!dayOk) return false
                val start = routine.startMinute
                val end = routine.endMinute
                if (start <= end) {
                    nowMin in start until end
                } else {
                    nowMin >= start || nowMin < end
                }
            }
        }
    }

    fun activeRoutine(
        routines: List<LauncherRoutine>,
        earphonesConnected: Boolean,
        cal: Calendar = Calendar.getInstance()
    ): LauncherRoutine? = routines.firstOrNull { isRoutineActive(it, earphonesConnected, cal) }

    fun applyRoutineOverlay(
        settings: LauncherSettings,
        routine: LauncherRoutine
    ): LauncherSettings {
        var next = settings
        val setId = routine.targetWallpaperSetId
        if (!setId.isNullOrBlank()) {
            val preset = BuiltInWallpaperSets.sets.firstOrNull { it.id == setId }
            if (preset != null) next = BuiltInWallpaperSets.applySet(next, preset)
        }
        val layoutId = routine.targetLayoutId
        if (!layoutId.isNullOrBlank()) {
            val saved = next.savedLayouts.firstOrNull { it.id == layoutId }
            if (saved != null) next = LayoutSnapshotHelper.applySavedLayout(next, saved)
        }
        if (routine.targetHomeMode != null) {
            next = next.copy(homeMode = routine.targetHomeMode)
        }
        if (routine.targetThemeStyle != null) {
            next = next.copy(themeStyle = routine.targetThemeStyle)
        }
        return next
    }
}

object LayoutSnapshotHelper {

    fun captureCurrentLayout(name: String, settings: LauncherSettings): SavedHomeLayout = SavedHomeLayout(
        id = "layout-${UUID.randomUUID().toString().take(8)}",
        name = name.trim().ifEmpty { "Saved Layout" },
        homeMode = settings.homeMode,
        nova = settings.nova,
        ios = settings.ios,
        smartHomeKeys = settings.smartHomeKeys,
        niagaraFavorites = settings.niagaraFavorites,
        folders = settings.folders,
        widgets = settings.widgets,
        selectedWallpaperPresetId = settings.selectedWallpaperPresetId,
        themeStyle = settings.themeStyle,
        savedAt = System.currentTimeMillis()
    )

    fun applySavedLayout(settings: LauncherSettings, saved: SavedHomeLayout): LauncherSettings = settings.copy(
        homeMode = saved.homeMode,
        nova = saved.nova,
        ios = saved.ios,
        smartHomeKeys = saved.smartHomeKeys,
        niagaraFavorites = saved.niagaraFavorites,
        folders = saved.folders,
        widgets = saved.widgets,
        selectedWallpaperPresetId = saved.selectedWallpaperPresetId,
        themeStyle = saved.themeStyle
    )
}
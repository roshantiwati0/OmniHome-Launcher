package com.omnihome.launcher

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import com.omnihome.launcher.data.model.DayNightSwitchMode
import com.omnihome.launcher.data.model.DayNightWallpaperConfig
import com.omnihome.launcher.data.model.FolderStyle
import com.omnihome.launcher.data.model.GestureAction
import com.omnihome.launcher.data.model.GestureConfig
import com.omnihome.launcher.data.model.HomeFolder
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.IconLookStyle
import com.omnihome.launcher.data.model.IosOptions
import com.omnihome.launcher.data.model.LauncherRoutine
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.LookConfig
import com.omnihome.launcher.data.model.MediaPlaybackState
import com.omnihome.launcher.data.model.NovaPageIndicator
import com.omnihome.launcher.data.model.ReadyWidgetKind
import com.omnihome.launcher.data.model.RoutineTriggerType
import com.omnihome.launcher.data.model.SystemTelemetry
import com.omnihome.launcher.data.model.ThemeStyle
import com.omnihome.launcher.data.model.TimedWidgetRule
import com.omnihome.launcher.data.model.WallpaperSlideshowConfig
import com.omnihome.launcher.data.model.WaveConfig
import com.omnihome.launcher.data.model.WaveIconLook
import com.omnihome.launcher.data.model.WavePopup
import com.omnihome.launcher.data.model.WaveSwipeAction
import com.omnihome.launcher.data.model.WidgetFont
import com.omnihome.launcher.data.model.WidgetInstance
import com.omnihome.launcher.data.model.WidgetStyle
import com.omnihome.launcher.data.model.WidgyChartSource
import com.omnihome.launcher.data.model.WidgyLayer
import com.omnihome.launcher.data.model.WidgyLayerType
import com.omnihome.launcher.data.model.WidgyTextAlign
import com.omnihome.launcher.data.model.WidgyWidgetConfig
import com.omnihome.launcher.data.model.WorkbenchHandleSide
import com.omnihome.launcher.data.model.WorkbenchStripConfig
import com.omnihome.launcher.data.repository.SmartMathEvaluator
import com.omnihome.launcher.ui.components.AppCloseAnimStyle
import com.omnihome.launcher.ui.components.AppLaunchAnimStyle
import com.omnihome.launcher.ui.components.HapticsLevel
import com.omnihome.launcher.ui.components.MotionConfig
import com.omnihome.launcher.ui.components.OmniMotion
import com.omnihome.launcher.ui.extras.LayoutSnapshotHelper
import com.omnihome.launcher.ui.extras.RoutineEngine
import com.omnihome.launcher.ui.home.BigFolderTapResult
import com.omnihome.launcher.ui.home.computeGridIconSizeDp
import com.omnihome.launcher.ui.home.computeIosLayoutMetrics
import com.omnihome.launcher.ui.home.computeWaveLayoutMetrics
import com.omnihome.launcher.ui.home.resolveBigFolderTap
import com.omnihome.launcher.ui.home.smart.SmartConfig
import com.omnihome.launcher.ui.look.BuiltInWallpaperSets
import com.omnihome.launcher.ui.look.computeSunMinutes
import com.omnihome.launcher.ui.look.isNightNow
import com.omnihome.launcher.ui.look.resolveWallpaperLayer
import com.omnihome.launcher.ui.settings.SettingsSearchIndex
import com.omnihome.launcher.ui.studio.decodeDesignBundle
import com.omnihome.launcher.ui.studio.encodeDesignBundle
import com.omnihome.launcher.ui.widgets.DEFAULT_MOON_LAT
import com.omnihome.launcher.ui.widgets.DEFAULT_MOON_LON
import com.omnihome.launcher.ui.widgets.computeMoonTimes
import com.omnihome.launcher.ui.widgets.activeDesign
import com.omnihome.launcher.ui.widgets.decodeWidgetCode
import com.omnihome.launcher.ui.widgets.encodeWidgetCode
import com.omnihome.launcher.ui.widgets.resolveWidgyTags
import com.omnihome.launcher.ui.widgets.weatherRuleMatches
import com.omnihome.launcher.ui.workbench.WorkbenchLayout
import com.omnihome.launcher.ui.workbench.WorkbenchRectF
import com.omnihome.launcher.ui.workbench.computePreviewRects
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar

class LauncherCoreTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun workbenchPreviewRectsCoverAllLayoutsAndClampSplits() {
        assertTrue(computePreviewRects(WorkbenchLayout.SPLIT_LR, 0).isEmpty())
        assertEquals(1, computePreviewRects(WorkbenchLayout.SPLIT_LR, 1).size)

        val lr2 = computePreviewRects(WorkbenchLayout.SPLIT_LR, 2, splitX = 0.99f)
        assertEquals(2, lr2.size)
        assertEquals(0.75f, lr2[0].right, 0.001f)
        assertEquals(0.75f, lr2[1].left, 0.001f)

        val five = computePreviewRects(WorkbenchLayout.FIVE_SPLIT, 5, splitX = 0.5f, splitY = 0.5f)
        assertEquals(5, five.size)
        assertEquals(0f, five[0].left, 0.001f)
        assertEquals(1f, five[4].right, 0.001f)

        val floating = computePreviewRects(
            WorkbenchLayout.FLOATING,
            3,
            floatingRect = WorkbenchRectF(0.4f, 0.2f, 0.9f, 0.6f)
        )
        assertEquals(3, floating.size)
        assertEquals(WorkbenchRectF(0f, 0f, 1f, 1f), floating[0])
        assertTrue(floating[1].right <= 0.971f)
    }

    @Test
    fun bigFolderTapResolutionMatchesThreeByThreeGridAndOverflow() {
        val folder9 = HomeFolder(id = "f1", name = "Social", appKeys = (1..9).map { "app/$it" })
        assertEquals(BigFolderTapResult.OpenFolder, resolveBigFolderTap(folder9, 0.5f, 0.10f))
        assertEquals(BigFolderTapResult.LaunchApp("app/1"), resolveBigFolderTap(folder9, 0.15f, 0.30f))
        assertEquals(BigFolderTapResult.LaunchApp("app/5"), resolveBigFolderTap(folder9, 0.50f, 0.58f))
        assertEquals(BigFolderTapResult.LaunchApp("app/9"), resolveBigFolderTap(folder9, 0.85f, 0.88f))

        val folder12 = HomeFolder(id = "f2", name = "More", appKeys = (1..12).map { "app/$it" })
        assertEquals(BigFolderTapResult.OpenFolder, resolveBigFolderTap(folder12, 0.85f, 0.88f))
    }

    @Test
    fun routineEngineTriggersCorrectlyForTimeOvernightDaysAndEarphones() {
        val calMon10am = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 7, 10, 30, 0) // Monday 10:30
        }
        val workRoutine = LauncherRoutine(
            id = "r1",
            name = "Work",
            enabled = true,
            trigger = RoutineTriggerType.TIME_RANGE,
            startMinute = 9 * 60,
            endMinute = 18 * 60,
            days = listOf(1, 2, 3, 4, 5),
            targetHomeMode = HomeMode.WAVE
        )
        assertTrue(RoutineEngine.isRoutineActive(workRoutine, earphonesConnected = false, cal = calMon10am))

        val nightRoutine = LauncherRoutine(
            id = "r2",
            name = "Night",
            enabled = true,
            trigger = RoutineTriggerType.TIME_RANGE,
            startMinute = 22 * 60,
            endMinute = 6 * 60,
            days = emptyList()
        )
        val cal2330 = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 7, 23, 30, 0) }
        assertTrue(RoutineEngine.isRoutineActive(nightRoutine, earphonesConnected = false, cal = cal2330))
        assertFalse(RoutineEngine.isRoutineActive(nightRoutine, earphonesConnected = false, cal = calMon10am))

        val audioRoutine = LauncherRoutine(
            id = "r3",
            name = "Music",
            enabled = true,
            trigger = RoutineTriggerType.EARPHONES,
            targetThemeStyle = ThemeStyle.AMOLED_DARK
        )
        assertFalse(RoutineEngine.isRoutineActive(audioRoutine, earphonesConnected = false, cal = calMon10am))
        assertTrue(RoutineEngine.isRoutineActive(audioRoutine, earphonesConnected = true, cal = calMon10am))
    }

    @Test
    fun dayNightAndWallpaperSetHelpersWorkDeterministically() {
        val (sunrise, sunset) = computeSunMinutes(latDeg = 28.6)
        assertTrue(sunrise in 240..540)
        assertTrue(sunset in 960..1260)
        assertTrue(sunset > sunrise)

        val cfg = DayNightWallpaperConfig(
            enabled = true,
            mode = DayNightSwitchMode.SCHEDULE,
            dayStartMinute = 7 * 60,
            nightStartMinute = 19 * 60
        )
        val noon = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 7, 12, 0, 0) }
        val evening = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 7, 21, 0, 0) }
        assertFalse(isNightNow(cfg, noon))
        assertTrue(isNightNow(cfg, evening))

        val dotSet = BuiltInWallpaperSets.sets.first { it.id == "midnight_dot" }
        val updated = BuiltInWallpaperSets.applySet(LauncherSettings(), dotSet)
        assertEquals(dotSet.wallpaperId, updated.selectedWallpaperPresetId)
        assertEquals(IconLookStyle.MONOCHROME, updated.look.iconLook)
        assertEquals(WidgetFont.DOT_MATRIX, updated.look.launcherFont)
    }

    @Test
    fun layoutSnapshotRoundTripsModeAndTheme() {
        val initial = LauncherSettings(homeMode = HomeMode.IOS, themeStyle = ThemeStyle.MATERIAL_YOU)
        val snap = LayoutSnapshotHelper.captureCurrentLayout("Travel", initial)
        val modified = initial.copy(homeMode = HomeMode.WAVE, themeStyle = ThemeStyle.AMOLED_DARK)
        val restored = LayoutSnapshotHelper.applySavedLayout(modified, snap)
        assertEquals(HomeMode.IOS, restored.homeMode)
        assertEquals(ThemeStyle.MATERIAL_YOU, restored.themeStyle)
    }

    @Test
    fun smartMathEvaluatorHandlesArithmeticAndUnitConversions() {
        assertEquals("14", SmartMathEvaluator.tryEvaluate("2 + 3 * 4"))
        assertEquals("20", SmartMathEvaluator.tryEvaluate("(2 + 3) x 4"))
        assertEquals("2.5", SmartMathEvaluator.tryEvaluate("10 ÷ 4"))
        assertNull(SmartMathEvaluator.tryEvaluate("10 / 0"))
        assertEquals("6.21 mi", SmartMathEvaluator.tryEvaluate("10 km to mi"))
        assertEquals("212.00 f", SmartMathEvaluator.tryEvaluate("100 c to f"))
        assertEquals("0.00 c", SmartMathEvaluator.tryEvaluate("32 f in c"))
    }

    @Test
    fun settingsSearchIndexMapsEveryEntryToValidEightTabs() {
        assertTrue(SettingsSearchIndex.allEntries.isNotEmpty())
        SettingsSearchIndex.allEntries.forEach { entry ->
            assertTrue("Tab ${entry.tabIndex} out of range for ${entry.title}", entry.tabIndex in 0..7)
        }
        assertTrue(SettingsSearchIndex.filter("glass").any { it.tabIndex == 2 })
        assertTrue(SettingsSearchIndex.filter("edge").any { it.tabIndex == 3 })
        assertTrue(SettingsSearchIndex.filter("routine").any { it.tabIndex == 4 })
        assertTrue(SettingsSearchIndex.filter("backup").any { it.tabIndex == 7 })
        assertTrue(SettingsSearchIndex.filter("workbench").any { it.tabIndex == 1 })
    }

    @Test
    fun launcherSettingsDeserializesLegacyBackupAndRoundTripsNewFields() {
        val legacyJson = """{"homeMode":"SMART","onboardingDone":true,"iconSizePercent":110}"""
        val decodedLegacy = json.decodeFromString<LauncherSettings>(legacyJson)
        assertEquals(HomeMode.SMART, decodedLegacy.homeMode)
        assertTrue(decodedLegacy.onboardingDone)
        assertEquals(110, decodedLegacy.iconSizePercent)
        assertEquals(1f, decodedLegacy.motion.speedScale, 0.001f)
        assertFalse(decodedLegacy.oneHandMode)

        val customized = decodedLegacy.copy(
            motion = MotionConfig(speedScale = 0.7f, reduceMotion = false, hapticsLevel = HapticsLevel.STRONG),
            oneHandMode = true,
            allowLandscape = true
        )
        val encoded = json.encodeToString(customized)
        val roundTripped = json.decodeFromString<LauncherSettings>(encoded)
        assertEquals(0.7f, roundTripped.motion.speedScale, 0.001f)
        assertEquals(HapticsLevel.STRONG, roundTripped.motion.hapticsLevel)
        assertTrue(roundTripped.oneHandMode)
        assertTrue(roundTripped.allowLandscape)
    }

    @Test
    fun motionConfigScalesSpringsAndRespectsReduceMotion() {
        val fast = MotionConfig(speedScale = 0.5f, reduceMotion = false)
        val slow = MotionConfig(speedScale = 2.0f, reduceMotion = false)
        val reduced = MotionConfig(speedScale = 1.0f, reduceMotion = true)

        val fastSpec = fast.spatialSpring<Float>() as SpringSpec<Float>
        val slowSpec = slow.spatialSpring<Float>() as SpringSpec<Float>
        assertTrue(fastSpec.stiffness > slowSpec.stiffness)

        val reducedSpec = reduced.spatialSpring<Float>()
        assertNotNull(reducedSpec as? TweenSpec<Float>)
        assertEquals(60, OmniMotion.durationMs(reduced, 300))
        assertEquals(150, OmniMotion.durationMs(fast, 300))
    }

    @Test
    fun weatherRulesSwitchActiveWidgetDesign() {
        val rainyCold = SystemTelemetry(weatherLoaded = true, weatherCode = 61, weatherTempC = 8)
        val hotClear = SystemTelemetry(weatherLoaded = true, weatherCode = 0, weatherTempC = 34)
        assertTrue(weatherRuleMatches("rain", rainyCold))
        assertTrue(weatherRuleMatches("cold", rainyCold))
        assertFalse(weatherRuleMatches("clear", rainyCold))
        assertTrue(weatherRuleMatches("hot", hotClear))
        assertTrue(weatherRuleMatches("clear", hotClear))
        assertFalse(weatherRuleMatches("rain", null))

        val rainReplacement = WidgetInstance(id = "sub1", readyKind = ReadyWidgetKind.WEATHER_DETAILS, title = "Rain mode")
        val base = WidgetInstance(
            id = "base1",
            readyKind = ReadyWidgetKind.DIGITAL_CLOCK,
            title = "Default",
            timedRules = listOf(
                TimedWidgetRule(id = "r1", enabled = true, weatherRule = "rain", widget = rainReplacement)
            )
        )
        assertEquals("Rain mode", base.activeDesign(minuteOfDay = 600, isoDay = 2, telemetry = rainyCold).title)
        assertEquals("Default", base.activeDesign(minuteOfDay = 600, isoDay = 2, telemetry = hotClear).title)
    }

    @Test
    fun moonTimesComputeRiseAndSetDeterministically() {
        val zone = ZoneId.of("Asia/Kolkata")
        val day = LocalDate.of(2026, 12, 10)
        val times = computeMoonTimes(day, DEFAULT_MOON_LAT, DEFAULT_MOON_LON, zone)
        assertNotNull(times.moonrise)
        assertNotNull(times.moonset)
        val dayStart = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        assertTrue(times.moonrise!! in dayStart until dayEnd)
        assertTrue(times.moonset!! in dayStart until dayEnd)
    }

    @Test
    fun widgetCodeShareRoundTripsStyleTapUrlShortcutAndRules() {
        val original = WidgetInstance(
            id = "w_orig",
            readyKind = ReadyWidgetKind.MOON_PHASE,
            title = "Lunar",
            style = WidgetStyle(textShadow = true, textAlign = WidgyTextAlign.RIGHT),
            tapUrl = "https://example.org",
            tapShortcutPkg = "com.example.app",
            tapShortcutId = "sc_1",
            timedRules = listOf(
                TimedWidgetRule(
                    id = "r_old",
                    weatherRule = "cloudy",
                    widget = WidgetInstance(id = "", readyKind = ReadyWidgetKind.WEATHER_DETAILS)
                )
            )
        )
        val code = encodeWidgetCode(original)
        assertTrue(code.startsWith("OMNIB1:"))
        val decoded = decodeWidgetCode(code)
        assertNotNull(decoded)
        assertEquals(ReadyWidgetKind.MOON_PHASE, decoded!!.readyKind)
        assertTrue(decoded.style.textShadow)
        assertEquals(WidgyTextAlign.RIGHT, decoded.style.textAlign)
        assertEquals("https://example.org", decoded.tapUrl)
        assertEquals("com.example.app", decoded.tapShortcutPkg)
        assertEquals("sc_1", decoded.tapShortcutId)
        assertEquals("cloudy", decoded.timedRules.single().weatherRule)
        assertNull(decodeWidgetCode("not-a-valid-code"))
    }

    @Test
    fun widgyTagsResolveCalcIfAndCountdownWithNesting() {
        val telemetry = SystemTelemetry(batteryPercent = 82, isCharging = true)
        val media = MediaPlaybackState()
        val future = LocalDate.now().plusDays(10).toString()

        assertEquals("28", resolveWidgyTags("{calc: 12 + 8 * 2}", telemetry, media))
        assertEquals("164", resolveWidgyTags("{calc: {battery_num} * 2}", telemetry, media))
        assertEquals("High", resolveWidgyTags("{if: battery >= 50 ? High : Low}", telemetry, media))
        assertEquals("164%", resolveWidgyTags("{if: charging ? {calc: {battery_num} * 2}% : Idle}", telemetry, media))
        assertEquals("10d", resolveWidgyTags("{countdown:$future}d", telemetry, media))
    }

    @Test
    fun widgyBundleRoundTripsAllDesignsAndNewLayerFields() {
        val design = WidgyWidgetConfig(
            id = "d_custom_1",
            name = "Metrics",
            layers = listOf(
                WidgyLayer(
                    id = "l_chart",
                    name = "Steps",
                    type = WidgyLayerType.BAR_CHART,
                    chartSource = WidgyChartSource.STEPS_WEEK,
                    autoShrink = true,
                    blurDp = 8f,
                    imageFilter = "noir"
                )
            )
        )
        val bundle = encodeDesignBundle(listOf(design))
        val decoded = decodeDesignBundle(bundle)
        assertEquals(1, decoded.size)
        val layer = decoded.single().layers.single()
        assertEquals(WidgyChartSource.STEPS_WEEK, layer.chartSource)
        assertTrue(layer.autoShrink)
        assertEquals(8f, layer.blurDp, 0.01f)
        assertEquals("noir", layer.imageFilter)
    }

    @Test
    fun wallpaperSlideshowWrapsIndexAndRespectsPrecedence() {
        val withSlideshow = LauncherSettings(
            look = LookConfig(
                slideshow = WallpaperSlideshowConfig(
                    enabled = true,
                    uris = listOf("preset:ocean", "preset:ember", "preset:midnight"),
                    currentIndex = 4
                ),
                dayNightWallpaper = DayNightWallpaperConfig(enabled = true, dayPresetId = "forest", nightPresetId = "forest")
            )
        )
        val slideResolved = resolveWallpaperLayer(withSlideshow, currentPage = 0)
        assertNotNull(slideResolved)
        assertEquals("slide-1-ember", slideResolved!!.key)

        val perPageOverride = withSlideshow.copy(
            look = withSlideshow.look.copy(
                perPageWallpapersEnabled = true,
                pageWallpapers = mapOf(0 to "preset:ocean")
            )
        )
        val pageResolved = resolveWallpaperLayer(perPageOverride, currentPage = 0)
        assertNotNull(pageResolved)
        assertEquals("page-0-ocean", pageResolved!!.key)
    }

    @Test
    fun newStyleSettingsSerializeAndRoundTrip() {
        val settings = LauncherSettings(
            hideNotificationPreviews = true,
            gestures = GestureConfig(
                appKeys = mapOf("doubleTap" to "com.example/Main", "shake" to "com.cam/Main"),
                shakeAction = GestureAction.OPEN_APP,
                volumeUpHoldAction = GestureAction.TOGGLE_TORCH,
                volumeDownHoldAction = GestureAction.NOTIFICATION_SHADE
            ),
            iosOptions = IosOptions(iosStatusBar = true),
            wave = WaveConfig(
                iconLook = WaveIconLook.THEMED,
                swipeRight = WaveSwipeAction.SHORTCUT,
                popups = listOf(
                    WavePopup(
                        appKey = "com.example/Main",
                        shortcutPkg = "com.example",
                        shortcutId = "new_msg",
                        shortcutLabel = "New message"
                    )
                ),
                quickActions = listOf("torch", "settings")
            ),
            smart = SmartConfig(
                widgetPageCount = 3,
                homeFolders = listOf(HomeFolder("hf1", "Work", listOf("com.a/A"))),
                drawerFolders = listOf(HomeFolder("df1", "Games", listOf("com.g/G")))
            )
        )
        val encoded = json.encodeToString(settings)
        val decoded = json.decodeFromString<LauncherSettings>(encoded)
        assertTrue(decoded.hideNotificationPreviews)
        assertEquals(GestureAction.OPEN_APP, decoded.gestures.shakeAction)
        assertEquals("com.cam/Main", decoded.gestures.appKeys["shake"])
        assertEquals(GestureAction.TOGGLE_TORCH, decoded.gestures.volumeUpHoldAction)
        assertTrue(decoded.iosOptions.iosStatusBar)
        assertEquals(WaveIconLook.THEMED, decoded.wave.iconLook)
        assertEquals(WaveSwipeAction.SHORTCUT, decoded.wave.swipeRight)
        assertEquals("new_msg", decoded.wave.popups.single().shortcutId)
        assertEquals(3, decoded.smart.widgetPageCount)
        assertEquals("Work", decoded.smart.homeFolders.single().name)
        assertEquals("Games", decoded.smart.drawerFolders.single().name)
    }

    @Test
    fun widthProportionalMetricsScaleCleanlyAcrossPhoneWidths() {
        val widths = listOf(360f, 393f, 411f, 480f)
        val iosAll = widths.map { computeIosLayoutMetrics(it) }

        // Exact iPhone 393 pt reference proportions
        val ref = iosAll[1]
        assertEquals(60.13f, ref.iconSizeDp, 0.25f)
        assertEquals(ref.iconSizeDp * 0.225f, ref.iconCornerDp, 0.05f)
        assertEquals(27.12f, ref.pageMarginDp, 0.25f)
        assertEquals(94.32f, ref.rowHeightDp, 0.25f)
        assertEquals(96.28f, ref.dockHeightDp, 0.25f)
        assertEquals(22.0f, ref.widgetCornerDp, 0.25f)

        // Monotonic scaling and exact outer-edge alignment across 360..480 dp
        iosAll.forEachIndexed { idx, m ->
            val w = widths[idx]
            assertTrue(m.iconSizeDp in 45f..80f)
            assertEquals(w, m.desktopSidePadDp * 2f + m.cellWidthDp * 4f, 0.2f)
            assertTrue(m.horizontalGapDp >= 6f)
            if (idx > 0) {
                assertTrue(m.iconSizeDp > iosAll[idx - 1].iconSizeDp)
                assertTrue(m.dockHeightDp > iosAll[idx - 1].dockHeightDp)
            }
        }

        // Nova / Smart / Drawer grid icons grow smoothly with width without fixed dp caps
        val grid4 = widths.map { computeGridIconSizeDp(it, columns = 4, sideMarginDp = 18f) }
        val grid5 = widths.map { computeGridIconSizeDp(it, columns = 5, sideMarginDp = 18f) }
        val waves = widths.map { computeWaveLayoutMetrics(it) }
        for (i in 1 until widths.size) {
            assertTrue(grid4[i] > grid4[i - 1])
            assertTrue(grid5[i] > grid5[i - 1])
            assertTrue(grid4[i] > grid5[i])
            assertTrue(waves[i].favIconDp > waves[i - 1].favIconDp)
            assertTrue(waves[i].listIconDp > waves[i - 1].listIconDp)
        }
    }

    @Test
    fun round3DefaultsAndWorkbenchStripRoundTrip() {
        val fresh = LauncherSettings()
        assertEquals(AppLaunchAnimStyle.ICON_ZOOM, fresh.motion.appLaunchAnim)
        assertEquals(AppCloseAnimStyle.ICON_ZOOM, fresh.motion.appCloseAnim)
        assertEquals(4, fresh.nova.columns)
        assertEquals(4, fresh.nova.dockColumns)
        assertEquals(NovaPageIndicator.PILL, fresh.novaConfig.pageIndicator)
        assertEquals(GestureAction.OPEN_SEARCH, fresh.gestures.swipeDown)
        assertEquals(FolderStyle.IOS_BLUR, fresh.folderStyle)
        assertTrue(fresh.workbenchStrip.showHandleInAllApps)

        val customized = fresh.copy(
            workbenchStrip = WorkbenchStripConfig(
                showHandleInAllApps = false,
                side = WorkbenchHandleSide.RIGHT,
                handleHeightDp = 80,
                handlePositionFraction = 0.62f,
                activeKeys = listOf("com.a/A", "com.b/B")
            )
        )
        val encoded = json.encodeToString(customized)
        val decoded = json.decodeFromString<LauncherSettings>(encoded)
        assertFalse(decoded.workbenchStrip.showHandleInAllApps)
        assertEquals(WorkbenchHandleSide.RIGHT, decoded.workbenchStrip.side)
        assertEquals(80, decoded.workbenchStrip.handleHeightDp)
        assertEquals(0.62f, decoded.workbenchStrip.handlePositionFraction, 0.001f)
        assertEquals(listOf("com.a/A", "com.b/B"), decoded.workbenchStrip.activeKeys)
    }
}

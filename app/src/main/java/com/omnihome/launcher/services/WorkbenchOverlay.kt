package com.omnihome.launcher.services

import android.accessibilityservice.AccessibilityService
import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.palette.graphics.Palette
import com.omnihome.launcher.MainActivity
import com.omnihome.launcher.OmniHomeApp
import com.omnihome.launcher.R
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.WorkbenchHandleSide
import com.omnihome.launcher.data.model.WorkbenchStripConfig
import com.omnihome.launcher.ui.workbench.WorkbenchLaunchResult
import com.omnihome.launcher.ui.workbench.WorkbenchLauncher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

private const val TAG = "WorkbenchOverlay"

/**
 * Always-available Origin-style Workbench edge handle & peeking card stack overlay
 * hosted inside [OmniAccessibilityService] via `TYPE_ACCESSIBILITY_OVERLAY`.
 */
class WorkbenchOverlay(
    private val service: AccessibilityService,
    private val scope: CoroutineScope
) {
    private data class ResolvedCardApp(
        val key: String,
        val packageName: String,
        val activityName: String,
        val label: String,
        val icon: Drawable?,
        val cardColor: Int
    )

    private val wm = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val pm: PackageManager = service.packageManager
    private val density = service.resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(service).scaledTouchSlop
    private val cardMetaCache = ConcurrentHashMap<String, ResolvedCardApp>()

    private var config: WorkbenchStripConfig = WorkbenchStripConfig()
    private var currentForegroundPkg: String? = null
    private var handleView: View? = null
    private var handleParams: WindowManager.LayoutParams? = null
    private var expandedView: FrameLayout? = null
    private var cardsContainer: LinearLayout? = null
    private var headerTitleView: TextView? = null
    private var splitButtonView: TextView? = null
    private var isExpanded = false
    private var hideOnThisApp = false
    private var hideForFullscreen = false

    /** The handle stays out of the way on our own home screen, in full-screen apps (video, games) and in landscape. */
    private fun applyHandleVisibility() {
        val landscape = service.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val hidden = (hideOnThisApp || hideForFullscreen || landscape) && !isExpanded
        val v = handleView ?: return
        val lp = handleParams ?: return
        // Keep the window attached (so it still hears about full-screen changes); just make it see-through and untouchable.
        v.alpha = if (hidden) 0f else 1f
        val newFlags = if (hidden) lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        else lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        if (newFlags != lp.flags) {
            lp.flags = newFlags
            runCatching { wm.updateViewLayout(v, lp) }
        }
    }

    fun updateConfig(newConfig: WorkbenchStripConfig) {
        val prev = config
        config = newConfig
        if (!newConfig.showHandleInAllApps) {
            destroy()
            return
        }
        val sideChanged = prev.side != newConfig.side
        val sizeChanged = prev.handleHeightDp != newConfig.handleHeightDp ||
            abs(prev.handlePositionFraction - newConfig.handlePositionFraction) > 0.01f
        if (handleView == null) {
            attachHandle()
        } else if (sideChanged || sizeChanged) {
            detachHandle()
            attachHandle()
        }
        if (isExpanded) {
            if (sideChanged) {
                collapseImmediate()
                expandStrip()
            } else {
                refreshStripCards()
            }
        }
    }

    fun onForegroundPackageChanged(pkg: String?) {
        if (pkg.isNullOrBlank()) return
        if (pkg == "com.android.systemui" || pkg == "com.android.permissioncontroller") return
        if (currentForegroundPkg == pkg) return
        currentForegroundPkg = pkg
        hideOnThisApp = pkg == service.packageName
        // a new app decides afresh whether it is full screen
        hideForFullscreen = false
        applyHandleVisibility()
        handleView?.requestApplyInsets()
        if (isExpanded) {
            refreshStripCards()
        }
    }

    fun destroy() {
        collapseImmediate()
        detachHandle()
    }

    // ------------------------------------------------------------------ Handle

    private fun attachHandle() {
        if (handleView != null || !config.showHandleInAllApps) return
        val dm = service.resources.displayMetrics
        val touchW = dp(20)
        val heightPx = dp(config.handleHeightDp.coerceIn(40, 120))
        val isLeft = config.side == WorkbenchHandleSide.LEFT
        val yPos = ((dm.heightPixels * config.handlePositionFraction.coerceIn(0.15f, 0.85f)) - heightPx / 2f).toInt()
            .coerceIn(dp(48), (dm.heightPixels - heightPx - dp(48)).coerceAtLeast(dp(48)))

        val params = WindowManager.LayoutParams(
            touchW,
            heightPx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or (if (isLeft) Gravity.START else Gravity.END)
            x = 0
            y = yPos
        }

        val container = FrameLayout(service)
        val pill = View(service).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpF(4)
                setColor(0xD9FFFFFF.toInt())
                setStroke(dp(1), 0x550F172A)
            }
            elevation = dpF(3)
        }
        val pillLp = FrameLayout.LayoutParams(dp(4), ViewGroup.LayoutParams.MATCH_PARENT).apply {
            gravity = if (isLeft) Gravity.START else Gravity.END
            if (isLeft) leftMargin = dp(2) else rightMargin = dp(2)
        }
        container.addView(pill, pillLp)
        container.setOnApplyWindowInsetsListener { _, insets ->
            hideForFullscreen = android.os.Build.VERSION.SDK_INT >= 30 &&
                !insets.isVisible(android.view.WindowInsets.Type.statusBars())
            applyHandleVisibility()
            insets
        }

        var downRawX = 0f
        var downRawY = 0f
        var startY = 0
        var draggingVertical = false
        var swipeFired = false

        container.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = ev.rawX
                    downRawY = ev.rawY
                    startY = params.y
                    draggingVertical = false
                    swipeFired = false
                    pill.animate().scaleX(1.35f).alpha(1f).setDuration(120).start()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (swipeFired) return@setOnTouchListener true
                    val dx = ev.rawX - downRawX
                    val dy = ev.rawY - downRawY
                    val openSwipe = if (isLeft) dx > dpF(24) else dx < -dpF(24)
                    if (!draggingVertical && openSwipe && abs(dx) > abs(dy)) {
                        swipeFired = true
                        pill.animate().scaleX(1f).setDuration(100).start()
                        expandStrip()
                        return@setOnTouchListener true
                    }
                    if (!draggingVertical && abs(dy) > touchSlop * 2f && abs(dy) > abs(dx) * 1.4f) {
                        draggingVertical = true
                    }
                    if (draggingVertical) {
                        val maxY = (dm.heightPixels - heightPx - dp(48)).coerceAtLeast(dp(48))
                        params.y = (startY + dy.toInt()).coerceIn(dp(48), maxY)
                        runCatching { wm.updateViewLayout(container, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    pill.animate().scaleX(1f).setDuration(120).start()
                    if (!swipeFired) {
                        val dx = ev.rawX - downRawX
                        val dy = ev.rawY - downRawY
                        if (draggingVertical) {
                            val newFrac = ((params.y + heightPx / 2f) / dm.heightPixels.coerceAtLeast(1)).coerceIn(0.15f, 0.85f)
                            saveStripConfig { it.copy(handlePositionFraction = newFrac) }
                        } else if (abs(dx) < touchSlop * 1.5f && abs(dy) < touchSlop * 1.5f) {
                            expandStrip()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        handleParams = params
        handleView = container
        runCatching { wm.addView(container, params) }
            .onFailure { Log.w(TAG, "Failed attaching Workbench handle", it) }
        applyHandleVisibility()
    }

    private fun detachHandle() {
        val v = handleView ?: return
        handleView = null
        handleParams = null
        runCatching { wm.removeViewImmediate(v) }
    }

    // ------------------------------------------------------------------ Strip

    fun expandStrip() {
        if (isExpanded) return
        isExpanded = true
        handleView?.visibility = View.GONE

        val isLeft = config.side == WorkbenchHandleSide.LEFT
        val root = FrameLayout(service).apply {
            setBackgroundColor(0x55000000)
            alpha = 0f
            setOnClickListener { collapseStrip() }
        }

        val stripPanel = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            setPadding(dp(10), dp(12), dp(10), dp(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpF(24)
                setColor(0xE8121622.toInt())
                setStroke(dp(1), 0x3DFFFFFF)
            }
            elevation = dpF(12)
        }

        val stripWidth = dp(188)
        val panelLp = FrameLayout.LayoutParams(stripWidth, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.CENTER_VERTICAL or (if (isLeft) Gravity.START else Gravity.END)
            if (isLeft) leftMargin = dp(10) else rightMargin = dp(10)
            topMargin = dp(48)
            bottomMargin = dp(48)
        }

        // Swipe strip back toward edge to collapse
        var stripDownX = 0f
        var stripDownY = 0f
        stripPanel.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    stripDownX = ev.rawX
                    stripDownY = ev.rawY
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - stripDownX
                    val dy = ev.rawY - stripDownY
                    val closeDir = if (isLeft) dx < 0f else dx > 0f
                    if (closeDir && abs(dx) > touchSlop && abs(dx) > abs(dy)) {
                        v.translationX = dx * 0.85f
                        return@setOnTouchListener true
                    }
                    false
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dx = ev.rawX - stripDownX
                    val closeTrigger = if (isLeft) dx < -dpF(48) else dx > dpF(48)
                    if (closeTrigger) {
                        collapseStrip()
                        true
                    } else {
                        v.animate().translationX(0f).setDuration(150).start()
                        false
                    }
                }
                else -> false
            }
        }

        // Header row
        val headerRow = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(2), dp(8))
        }
        val titleView = TextView(service).apply {
            text = "Workbench"
            setTextColor(Color.WHITE)
            textSize = 13f
            paint.isFakeBoldText = true
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        headerTitleView = titleView
        val setsBtn = TextView(service).apply {
            text = "Sets"
            setTextColor(0xFFE2E8F0.toInt())
            textSize = 11f
            setPadding(dp(9), dp(4), dp(9), dp(4))
            background = GradientDrawable().apply {
                cornerRadius = dpF(12)
                setColor(0x28FFFFFF)
            }
            setOnClickListener { openLauncherWorkbenchScreen() }
        }
        headerRow.addView(titleView)
        headerRow.addView(setsBtn)
        stripPanel.addView(headerRow)

        // Vertical stack of peeking cards
        val cardsBox = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
        }
        cardsContainer = cardsBox
        stripPanel.addView(
            cardsBox,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        // Bottom controls: + Current & Split
        val footerRow = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        val addBtn = TextView(service).apply {
            text = "+ Current"
            setTextColor(Color.WHITE)
            textSize = 12f
            gravity = Gravity.CENTER
            paint.isFakeBoldText = true
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dpF(14)
                setColor(0xFF4F46E5.toInt())
            }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
            setOnClickListener { addCurrentForegroundApp() }
        }
        val splitBtn = TextView(service).apply {
            text = "Split"
            setTextColor(Color.WHITE)
            textSize = 12f
            gravity = Gravity.CENTER
            paint.isFakeBoldText = true
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dpF(14)
                setColor(0x30FFFFFF)
            }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { triggerSplitTopTwo() }
        }
        splitButtonView = splitBtn
        footerRow.addView(addBtn)
        footerRow.addView(splitBtn)
        stripPanel.addView(footerRow)

        root.addView(stripPanel, panelLp)
        expandedView = root

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        runCatching { wm.addView(root, params) }
            .onFailure {
                Log.w(TAG, "Failed showing expanded Workbench strip", it)
                isExpanded = false
                expandedView = null
                handleView?.visibility = View.VISIBLE
                return
            }

        refreshStripCards()
        stripPanel.translationX = if (isLeft) -dpF(180) else dpF(180)
        root.animate().alpha(1f).setDuration(180).start()
        stripPanel.animate()
            .translationX(0f)
            .setDuration(240)
            .setInterpolator(OvershootInterpolator(0.75f))
            .start()
    }

    private fun collapseStrip() {
        val root = expandedView ?: return
        if (!isExpanded) return
        isExpanded = false
        val isLeft = config.side == WorkbenchHandleSide.LEFT
        val panel = root.getChildAt(0)
        root.animate().alpha(0f).setDuration(150).withEndAction {
            runCatching { wm.removeViewImmediate(root) }
            if (expandedView === root) {
                expandedView = null
                cardsContainer = null
                headerTitleView = null
                splitButtonView = null
            }
            if (config.showHandleInAllApps) {
                handleView?.visibility = View.VISIBLE
            }
        }.start()
        panel?.animate()
            ?.translationX(if (isLeft) -dpF(180) else dpF(180))
            ?.setDuration(150)
            ?.setInterpolator(DecelerateInterpolator())
            ?.start()
    }

    private fun collapseImmediate() {
        isExpanded = false
        expandedView?.let { runCatching { wm.removeViewImmediate(it) } }
        expandedView = null
        cardsContainer = null
        headerTitleView = null
        splitButtonView = null
        if (config.showHandleInAllApps) {
            handleView?.visibility = View.VISIBLE
        }
    }

    private fun refreshStripCards() {
        val box = cardsContainer ?: return
        val keys = config.activeKeys.distinct().take(5)
        headerTitleView?.text = "Workbench (${keys.size}/5)"
        splitButtonView?.alpha = if (keys.size >= 2) 1f else 0.4f
        splitButtonView?.isEnabled = keys.size >= 2

        box.removeAllViews()
        if (keys.isEmpty()) {
            val emptyView = TextView(service).apply {
                text = "Tap + Current inside any app, or hold an icon -> Add to Workbench."
                setTextColor(0xFF94A3B8.toInt())
                textSize = 12f
                setPadding(dp(8), dp(14), dp(8), dp(14))
            }
            box.addView(emptyView)
            return
        }

        val activePkg = resolveCurrentOpenPackage() ?: currentForegroundPkg
        val isLeft = config.side == WorkbenchHandleSide.LEFT

        scope.launch {
            val resolved = withContext(Dispatchers.Default) {
                keys.mapNotNull { resolveCardApp(it) }
            }
            if (cardsContainer !== box) return@launch
            box.removeAllViews()
            resolved.forEachIndexed { idx, card ->
                val isCurrent = card.packageName == activePkg
                val cardView = buildStripCardView(card, isCurrent, isLeft)
                val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)).apply {
                    if (idx > 0) topMargin = dp(6)
                }
                box.addView(cardView, lp)
            }
        }
    }

    private fun buildStripCardView(
        card: ResolvedCardApp,
        isCurrent: Boolean,
        isLeft: Boolean
    ): View {
        val baseTx = if (isCurrent) (if (isLeft) dpF(8) else -dpF(8)) else 0f
        val row = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            elevation = if (isCurrent) dpF(8) else dpF(4)
            cameraDistance = 14000f * density
            rotationY = if (isLeft) 11f else -11f
            translationX = baseTx
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpF(16)
                setColor(card.cardColor)
                setStroke(
                    dp(if (isCurrent) 2 else 1),
                    if (isCurrent) Color.WHITE else 0x45FFFFFF
                )
            }
        }

        val iconSize = dp(32)
        val iconView = ImageView(service).apply {
            setImageDrawable(card.icon)
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dpF(9))
                }
            }
        }
        row.addView(iconView, LinearLayout.LayoutParams(iconSize, iconSize))

        val labelView = TextView(service).apply {
            text = card.label
            setTextColor(Color.WHITE)
            textSize = 13f
            paint.isFakeBoldText = isCurrent
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(10)
            }
        }
        row.addView(labelView)

        if (isCurrent) {
            val dot = View(service).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(0xFF4ADE80.toInt())
                }
            }
            row.addView(dot, LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginStart = dp(4) })
        }

        var downX = 0f
        var downY = 0f
        var swipingCard = false
        row.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    swipingCard = false
                    v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - downX
                    val dy = ev.rawY - downY
                    if (!swipingCard && abs(dx) > touchSlop && abs(dx) > abs(dy)) {
                        swipingCard = true
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    if (swipingCard) {
                        v.translationX = baseTx + dx
                        v.alpha = (1f - abs(dx) / dpF(110)).coerceIn(0.15f, 1f)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
                    val dx = ev.rawX - downX
                    val dy = ev.rawY - downY
                    if (swipingCard && abs(dx) > dpF(56)) {
                        val exitX = if (dx >= 0f) dpF(180) else -dpF(180)
                        v.animate().translationX(exitX).alpha(0f).setDuration(140).withEndAction {
                            removeCardKey(card.key)
                        }.start()
                    } else if (swipingCard) {
                        v.animate().translationX(baseTx).alpha(1f).setDuration(150).start()
                    } else if (abs(dx) < touchSlop * 1.5f && abs(dy) < touchSlop * 1.5f) {
                        switchToApp(card)
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).translationX(baseTx).alpha(1f).setDuration(120).start()
                    true
                }
                else -> false
            }
        }
        return row
    }

    // ------------------------------------------------------------------ Actions

    private fun resolveCurrentOpenPackage(): String? {
        val rootPkg = runCatching { service.rootInActiveWindow?.packageName?.toString() }.getOrNull()
        if (!rootPkg.isNullOrBlank() && rootPkg != service.packageName && rootPkg != "com.android.systemui") {
            return rootPkg
        }
        return currentForegroundPkg?.takeIf { it != service.packageName }
    }

    private fun addCurrentForegroundApp() {
        val pkg = resolveCurrentOpenPackage()
        if (pkg.isNullOrBlank() || pkg == service.packageName) {
            Toast.makeText(service, "Open an app first, or long-press an icon -> Add to Workbench", Toast.LENGTH_SHORT).show()
            return
        }
        val launchIntent = pm.getLaunchIntentForPackage(pkg)
        val act = launchIntent?.component?.className.orEmpty()
        val key = if (act.isNotBlank()) "$pkg/$act" else pkg
        val existing = config.activeKeys
        if (existing.any { it == key || it.substringBefore("/") == pkg }) {
            Toast.makeText(service, "Already in Workbench strip", Toast.LENGTH_SHORT).show()
            return
        }
        if (existing.size >= 5) {
            Toast.makeText(service, "Workbench strip holds up to 5 apps", Toast.LENGTH_SHORT).show()
            return
        }
        val updated = (existing + key).take(5)
        config = config.copy(activeKeys = updated)
        refreshStripCards()
        saveStripConfig { it.copy(activeKeys = updated) }
    }

    private fun removeCardKey(key: String) {
        val updated = config.activeKeys.filterNot { it == key }
        config = config.copy(activeKeys = updated)
        refreshStripCards()
        saveStripConfig { it.copy(activeKeys = updated) }
    }

    private fun switchToApp(card: ResolvedCardApp) {
        val intent = pm.getLaunchIntentForPackage(card.packageName)?.let { Intent(it) }
            ?: if (card.activityName.isNotBlank()) {
                Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    component = ComponentName(card.packageName, card.activityName)
                }
            } else null

        if (intent == null) {
            Toast.makeText(service, "Could not open ${card.label}", Toast.LENGTH_SHORT).show()
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val opts = runCatching {
            ActivityOptions.makeCustomAnimation(
                service,
                R.anim.omni_card_switch_enter,
                R.anim.omni_card_switch_exit
            ).toBundle()
        }.getOrNull()
        collapseStrip()
        runCatching {
            service.startActivity(intent, opts)
        }.onFailure {
            Log.w(TAG, "Failed switching to ${card.packageName}", it)
            Toast.makeText(service, "Could not open ${card.label}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun triggerSplitTopTwo() {
        val keys = config.activeKeys.take(2)
        if (keys.size < 2) {
            Toast.makeText(service, "Add at least 2 apps for split screen", Toast.LENGTH_SHORT).show()
            return
        }
        collapseStrip()
        scope.launch {
            val entries = withContext(Dispatchers.Default) {
                keys.mapNotNull { k ->
                    val resolved = resolveCardApp(k) ?: return@mapNotNull null
                    AppEntry(
                        packageName = resolved.packageName,
                        activityName = resolved.activityName,
                        label = resolved.label
                    )
                }
            }
            if (entries.size < 2) {
                Toast.makeText(service, "Need 2 launchable apps", Toast.LENGTH_SHORT).show()
                return@launch
            }
            when (val res = WorkbenchLauncher.launchFirstTwoInSplitScreen(service, entries)) {
                is WorkbenchLaunchResult.SplitLaunched -> {
                    if (!res.splitToggleWorked) {
                        Toast.makeText(service, "Opened ${res.appA} & ${res.appB}", Toast.LENGTH_SHORT).show()
                    }
                }
                is WorkbenchLaunchResult.Failed -> {
                    Toast.makeText(service, res.reason, Toast.LENGTH_SHORT).show()
                }
                else -> Unit
            }
        }
    }

    private fun openLauncherWorkbenchScreen() {
        collapseStrip()
        val intent = Intent(service, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra("open_workbench", true)
        }
        runCatching { service.startActivity(intent) }
    }

    private fun saveStripConfig(transform: (WorkbenchStripConfig) -> WorkbenchStripConfig) {
        val app = service.applicationContext as? OmniHomeApp ?: return
        scope.launch {
            runCatching {
                app.preferencesRepository.updateSettings { s ->
                    s.copy(workbenchStrip = transform(s.workbenchStrip))
                }
            }
        }
    }

    private fun resolveCardApp(key: String): ResolvedCardApp? {
        cardMetaCache[key]?.let { return it }
        val pkg = key.substringBefore("/").substringBefore("#")
        val act = key.substringAfter("/", "").substringBefore("#")
        val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: return null
        val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)
        val icon = runCatching { pm.getApplicationIcon(pkg) }.getOrNull()
        val color = extractCardTintColor(icon)
        val resolved = ResolvedCardApp(
            key = key,
            packageName = pkg,
            activityName = act,
            label = label,
            icon = icon,
            cardColor = color
        )
        cardMetaCache[key] = resolved
        return resolved
    }

    private fun extractCardTintColor(drawable: Drawable?): Int {
        val fallback = 0xFF1A2236.toInt()
        if (drawable == null) return fallback
        return runCatching {
            val bmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, 48, 48)
            drawable.draw(canvas)
            val palette = Palette.from(bmp).clearFilters().maximumColorCount(12).generate()
            bmp.recycle()
            val rgb = palette.vibrantSwatch?.rgb
                ?: palette.dominantSwatch?.rgb
                ?: palette.mutedSwatch?.rgb
                ?: fallback
            blendColor(rgb, 0xFF0E1320.toInt(), 0.50f)
        }.getOrDefault(fallback)
    }

    private fun blendColor(c1: Int, c2: Int, ratioToC2: Float): Int {
        val inv = 1f - ratioToC2
        val r = (Color.red(c1) * inv + Color.red(c2) * ratioToC2).toInt().coerceIn(0, 255)
        val g = (Color.green(c1) * inv + Color.green(c2) * ratioToC2).toInt().coerceIn(0, 255)
        val b = (Color.blue(c1) * inv + Color.blue(c2) * ratioToC2).toInt().coerceIn(0, 255)
        return Color.argb(242, r, g, b)
    }

    private fun dp(v: Int): Int = (v * density).toInt()
    private fun dpF(v: Int): Float = v * density
}

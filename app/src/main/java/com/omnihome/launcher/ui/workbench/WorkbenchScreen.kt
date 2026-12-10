package com.omnihome.launcher.ui.workbench

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.ui.components.AppIconImage
import com.omnihome.launcher.ui.components.LocalOmniMotion
import com.omnihome.launcher.ui.components.OmniHapticKind
import com.omnihome.launcher.ui.components.OmniMotion
import com.omnihome.launcher.ui.components.rememberOmniHaptic
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import kotlin.math.abs
import kotlin.math.roundToInt

private data class ActiveWorkbenchDrag(
    val appKey: String,
    val sourceSlotIndex: Int?,
    val pointerRoot: Offset
)

@Composable
fun WorkbenchScreen(
    apps: List<AppEntry>,
    appMap: Map<String, AppEntry>,
    activeSet: WorkbenchSet,
    savedSets: List<WorkbenchSet>,
    recentSets: List<WorkbenchSet>,
    guideShown: Boolean,
    onUpdateDraft: (WorkbenchSet) -> Unit,
    onSaveSet: (name: String, set: WorkbenchSet) -> Unit,
    onRenameSet: (id: String, name: String) -> Unit,
    onDeleteSet: (id: String) -> Unit,
    onLoadSet: (WorkbenchSet) -> Unit,
    onPinSetToHome: (WorkbenchSet) -> Unit,
    onMarkSetLaunched: (WorkbenchSet) -> Unit,
    onMarkGuideShown: () -> Unit,
    onShowMessage: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalOmniTokens.current
    val motion = LocalOmniMotion.current
    val haptic = rememberOmniHaptic()
    val density = LocalDensity.current

    var capability by remember { mutableStateOf(WorkbenchLauncher.inspectCapability(context)) }
    var showGuideDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<WorkbenchSet?>(null) }
    var showSavedSetsDialog by remember { mutableStateOf(false) }
    var showAppPickerForSlot by remember { mutableStateOf<Int?>(null) }
    var showBrowseAllDialog by remember { mutableStateOf(false) }

    var workspaceBounds by remember { mutableStateOf(Rect.Zero) }
    var slotBoundsMap by remember { mutableStateOf<Map<Int, Rect>>(emptyMap()) }
    var activeDrag by remember { mutableStateOf<ActiveWorkbenchDrag?>(null) }

    val draftState by rememberUpdatedState(activeSet)
    val workspaceBoundsState by rememberUpdatedState(workspaceBounds)
    val slotBoundsState by rememberUpdatedState(slotBoundsMap)

    LaunchedEffect(Unit) {
        capability = WorkbenchLauncher.inspectCapability(context)
    }

    val stripApps = remember(apps) {
        apps.sortedWith(
            compareByDescending<AppEntry> { it.lastUsed }
                .thenByDescending { it.usageScore }
                .thenBy { it.displayName.lowercase() }
        ).take(28)
    }

    val dragOutsideWorkspace = remember(activeDrag, workspaceBounds) {
        val d = activeDrag ?: return@remember false
        d.sourceSlotIndex != null && !workspaceBounds.contains(d.pointerRoot)
    }

    val hoverTargetSlot = remember(activeDrag, slotBoundsMap) {
        val d = activeDrag ?: return@remember null
        slotBoundsMap.entries.firstOrNull { (k, r) -> k in activeSet.appKeys.indices && r.contains(d.pointerRoot) }?.key
    }

    fun addOrReplaceApp(appKey: String, slotIndex: Int? = null) {
        val current = draftState
        val mutable = current.appKeys.toMutableList()
        if (slotIndex != null && slotIndex in mutable.indices) {
            val existingIdx = mutable.indexOf(appKey)
            if (existingIdx >= 0 && existingIdx != slotIndex) {
                val tmp = mutable[slotIndex]
                mutable[slotIndex] = appKey
                mutable[existingIdx] = tmp
            } else {
                mutable[slotIndex] = appKey
            }
        } else {
            val existingIdx = mutable.indexOf(appKey)
            if (existingIdx >= 0) {
                onShowMessage("${appMap[appKey]?.displayName ?: "App"} is already in this set")
                return
            }
            val limit = current.layout.maxApps.coerceAtMost(5)
            if (mutable.size < limit) mutable.add(appKey) else mutable[mutable.lastIndex] = appKey
        }
        haptic(OmniHapticKind.SNAP)
        onUpdateDraft(current.copy(appKeys = mutable))
    }

    fun removeSlot(index: Int) {
        val current = draftState
        if (index !in current.appKeys.indices) return
        val mutable = current.appKeys.toMutableList()
        mutable.removeAt(index)
        haptic(OmniHapticKind.TAP)
        onUpdateDraft(current.copy(appKeys = mutable))
    }

    fun swapSlots(a: Int, b: Int) {
        if (a == b) return
        val current = draftState
        val mutable = current.appKeys.toMutableList()
        if (a !in mutable.indices || b !in mutable.indices) return
        val tmp = mutable[a]
        mutable[a] = mutable[b]
        mutable[b] = tmp
        haptic(OmniHapticKind.SNAP)
        onUpdateDraft(current.copy(appKeys = mutable))
    }

    fun handleLaunch(targetSet: WorkbenchSet = activeSet) {
        val resolved = targetSet.appKeys.mapNotNull { appMap[it] }
        if (resolved.isEmpty()) {
            onShowMessage("Add apps to Workbench first")
            return
        }
        val cap = WorkbenchLauncher.inspectCapability(context)
        capability = cap
        onMarkSetLaunched(targetSet)
        when (val result = WorkbenchLauncher.launchSet(
            context = context,
            apps = resolved,
            layout = targetSet.layout,
            splitX = targetSet.splitX,
            splitY = targetSet.splitY,
            floatingRect = targetSet.floatingRect
        )) {
            is WorkbenchLaunchResult.FreeformLaunched -> {
                haptic(OmniHapticKind.SUCCESS)
                onShowMessage("Launched ${result.launchedCount}/${result.requestedCount} windows")
            }
            is WorkbenchLaunchResult.AdjacentFallbackLaunched -> {
                onShowMessage("Opened ${result.launchedCount} apps side-by-side (freeform windows off)")
                if (result.showGuide && !guideShown) showGuideDialog = true
            }
            is WorkbenchLaunchResult.FirstAppFallback -> {
                onShowMessage("Freeform off on this phone - opened ${result.appLabel}")
                if (result.showGuide && !guideShown) showGuideDialog = true
            }
            is WorkbenchLaunchResult.Failed -> onShowMessage(result.reason)
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xEE090D16), Color(0xE8101829), Color(0xF0080B12))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = tokens.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = activeSet.name.ifBlank { "Workbench" },
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (capability.isFreeformReady) Color(0x284ADE80)
                            else Color(0x28FBBF24)
                        )
                        .clickable {
                            capability = WorkbenchLauncher.inspectCapability(context)
                            showGuideDialog = true
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = if (capability.isFreeformReady) Color(0xFF4ADE80) else Color(0xFFFBBF24),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (capability.isFreeformReady) "Freeform Ready" else "Enable Multi-Window",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(Modifier.width(6.dp))

                IconButton(onClick = { showSavedSetsDialog = true }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.History, contentDescription = "Saved sets", tint = Color.White)
                }
                IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Workbench", tint = Color.White)
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Apps (tap or hold & drag)",
                    color = Color(0x99FFFFFF),
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x1EFFFFFF))
                        .clickable { showBrowseAllDialog = true }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.Apps, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("All Apps", color = Color.White, fontSize = 11.sp)
                }
            }

            Spacer(Modifier.height(6.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(stripApps, key = { it.key }) { app ->
                    var itemBounds by remember { mutableStateOf(Rect.Zero) }
                    val inUse = app.key in activeSet.appKeys
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (inUse) tokens.accent.copy(alpha = 0.22f) else Color.Transparent)
                            .onGloballyPositioned { itemBounds = it.boundsInRoot() }
                            .clickable { addOrReplaceApp(app.key) }
                            .pointerInput(app.key) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { offset ->
                                        haptic(OmniHapticKind.LONG_PRESS)
                                        activeDrag = ActiveWorkbenchDrag(
                                            appKey = app.key,
                                            sourceSlotIndex = null,
                                            pointerRoot = itemBounds.topLeft + offset
                                        )
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val cur = activeDrag ?: return@detectDragGesturesAfterLongPress
                                        activeDrag = cur.copy(pointerRoot = cur.pointerRoot + dragAmount)
                                    },
                                    onDragEnd = {
                                        val drop = activeDrag
                                        activeDrag = null
                                        if (drop != null && workspaceBoundsState.contains(drop.pointerRoot)) {
                                            val hitSlot = slotBoundsState.entries
                                                .firstOrNull { (k, r) -> k in draftState.appKeys.indices && r.contains(drop.pointerRoot) }?.key
                                            addOrReplaceApp(drop.appKey, hitSlot)
                                        }
                                    },
                                    onDragCancel = { activeDrag = null }
                                )
                            }
                            .padding(vertical = 4.dp, horizontal = 2.dp)
                    ) {
                        AppIconImage(app = app, size = 42.dp, shape = RoundedCornerShape(12.dp))
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = app.displayName,
                            color = Color.White,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                items(WorkbenchLayout.entries) { layoutOption ->
                    val selected = activeSet.layout == layoutOption
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) tokens.accent else Color(0x1EFFFFFF))
                            .clickable {
                                haptic(OmniHapticKind.TAP)
                                val trimmed = activeSet.appKeys.take(layoutOption.maxApps)
                                onUpdateDraft(activeSet.copy(layout = layoutOption, appKeys = trimmed))
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = layoutOption.title,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0x1AFFFFFF))
                    .border(
                        width = if (dragOutsideWorkspace) 2.dp else 1.dp,
                        color = if (dragOutsideWorkspace) Color(0xFFEF4444) else Color(0x33FFFFFF),
                        shape = RoundedCornerShape(24.dp)
                    )
                    .onGloballyPositioned { workspaceBounds = it.boundsInRoot() }
            ) {
                val canvasW = maxWidth
                val canvasH = maxHeight
                val canvasWPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val canvasHPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                if (activeSet.appKeys.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize().padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AspectRatio,
                            contentDescription = null,
                            tint = Color(0x66FFFFFF),
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Tap or hold-and-drag up to ${activeSet.layout.maxApps} apps here",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Drag dividers to resize splits - Drag a card onto another to swap - Drag outside to remove",
                            color = Color(0x99FFFFFF),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(14.dp))
                        OutlinedButton(onClick = { showAppPickerForSlot = 0 }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text("Pick First App", color = Color.White)
                        }
                    }
                } else {
                    val slotRects = computePreviewRects(
                        layout = activeSet.layout,
                        count = activeSet.appKeys.size,
                        splitX = activeSet.splitX,
                        splitY = activeSet.splitY,
                        floatingRect = activeSet.floatingRect
                    )

                    slotRects.forEachIndexed { idx, normRect ->
                        val appKey = activeSet.appKeys.getOrNull(idx)
                        val app = appKey?.let { appMap[it] }
                        val xDp = canvasW * normRect.left
                        val yDp = canvasH * normRect.top
                        val wDp = canvasW * (normRect.right - normRect.left)
                        val hDp = canvasH * (normRect.bottom - normRect.top)
                        val isFloatingCard = activeSet.layout == WorkbenchLayout.FLOATING && idx > 0
                        val isHovered = hoverTargetSlot == idx && activeDrag?.sourceSlotIndex != idx
                        val cardScale by animateFloatAsState(
                            targetValue = if (isHovered) 1.04f else 1f,
                            animationSpec = OmniMotion.snappy(motion),
                            label = "wb_slot_scale"
                        )
                        var localBounds by remember(idx) { mutableStateOf(Rect.Zero) }

                        Box(
                            modifier = Modifier
                                .offset(x = xDp, y = yDp)
                                .width(wDp)
                                .height(hDp)
                                .padding(5.dp)
                                .graphicsLayer {
                                    scaleX = cardScale
                                    scaleY = cardScale
                                }
                                .clip(RoundedCornerShape(if (isFloatingCard) 18.dp else 20.dp))
                                .background(
                                    if (isFloatingCard) Color(0xEE182235) else Color(0x9E161E2E)
                                )
                                .border(
                                    width = if (isHovered) 2.5.dp else 1.2.dp,
                                    color = if (isHovered) tokens.accent else Color(0x40FFFFFF),
                                    shape = RoundedCornerShape(if (isFloatingCard) 18.dp else 20.dp)
                                )
                                .onGloballyPositioned { coords ->
                                    val r = coords.boundsInRoot()
                                    localBounds = r
                                    slotBoundsMap = slotBoundsMap.toMutableMap().apply { put(idx, r) }
                                }
                                .pointerInput(idx, appKey) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            if (appKey != null) {
                                                haptic(OmniHapticKind.LONG_PRESS)
                                                activeDrag = ActiveWorkbenchDrag(
                                                    appKey = appKey,
                                                    sourceSlotIndex = idx,
                                                    pointerRoot = localBounds.topLeft + offset
                                                )
                                            }
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            val cur = activeDrag ?: return@detectDragGestures
                                            activeDrag = cur.copy(pointerRoot = cur.pointerRoot + dragAmount)
                                        },
                                        onDragEnd = {
                                            val drop = activeDrag
                                            activeDrag = null
                                            if (drop?.sourceSlotIndex != null) {
                                                val from = drop.sourceSlotIndex
                                                if (!workspaceBoundsState.contains(drop.pointerRoot)) {
                                                    removeSlot(from)
                                                } else {
                                                    val target = slotBoundsState.entries
                                                        .firstOrNull { (k, r) -> k in draftState.appKeys.indices && r.contains(drop.pointerRoot) }?.key
                                                    if (target != null && target != from) {
                                                        swapSlots(from, target)
                                                    }
                                                }
                                            }
                                        },
                                        onDragCancel = { activeDrag = null }
                                    )
                                }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable { showAppPickerForSlot = idx }
                                    .padding(8.dp)
                            ) {
                                AppIconImage(
                                    app = app,
                                    size = if (wDp < 130.dp || hDp < 130.dp) 40.dp else 52.dp,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = app?.displayName ?: "Choose app",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = if (isFloatingCard) "Floating #$idx" else "Window ${idx + 1}",
                                    color = Color(0x88FFFFFF),
                                    fontSize = 10.sp
                                )
                            }

                            IconButton(
                                onClick = { removeSlot(idx) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x55000000))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove app",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }

                            if (activeSet.appKeys.size >= 2) {
                                val nextIdx = (idx + 1) % activeSet.appKeys.size
                                IconButton(
                                    onClick = { swapSlots(idx, nextIdx) },
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(4.dp)
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x55000000))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapHoriz,
                                        contentDescription = "Swap",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            if (activeSet.layout == WorkbenchLayout.FLOATING && idx == 1) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(tokens.accent.copy(alpha = 0.85f))
                                        .pointerInput(canvasWPx, canvasHPx) {
                                            detectDragGestures { change, drag ->
                                                change.consume()
                                                val f = draftState.floatingRect
                                                val w = f.right - f.left
                                                val h = f.bottom - f.top
                                                val nl = (f.left + drag.x / canvasWPx).coerceIn(0.03f, 0.97f - w)
                                                val nt = (f.top + drag.y / canvasHPx).coerceIn(0.04f, 0.96f - h)
                                                onUpdateDraft(
                                                    draftState.copy(
                                                        floatingRect = WorkbenchRectF(nl, nt, nl + w, nt + h)
                                                    )
                                                )
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text("Move", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                }

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.28f))
                                        .pointerInput(canvasWPx, canvasHPx) {
                                            detectDragGestures { change, drag ->
                                                change.consume()
                                                val f = draftState.floatingRect
                                                val nr = (f.right + drag.x / canvasWPx).coerceIn(f.left + 0.32f, 0.97f)
                                                val nb = (f.bottom + drag.y / canvasHPx).coerceIn(f.top + 0.24f, 0.96f)
                                                onUpdateDraft(
                                                    draftState.copy(floatingRect = f.copy(right = nr, bottom = nb))
                                                )
                                            }
                                        }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AspectRatio,
                                        contentDescription = "Resize",
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                    val count = activeSet.appKeys.size
                    val needsVerticalDivider = count >= 2 && activeSet.layout != WorkbenchLayout.FLOATING &&
                        (activeSet.layout != WorkbenchLayout.SPLIT_TB || count >= 3)
                    val needsHorizontalDivider = count >= 2 && activeSet.layout != WorkbenchLayout.FLOATING &&
                        (activeSet.layout == WorkbenchLayout.SPLIT_TB || count >= 3)

                    if (needsVerticalDivider) {
                        var crossedMidX by remember { mutableStateOf(false) }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .offset(x = canvasW * activeSet.splitX - 16.dp, y = canvasH * 0.5f - 28.dp)
                                .width(32.dp)
                                .height(56.dp)
                                .pointerInput(canvasWPx) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        val next = (draftState.splitX + drag.x / canvasWPx).coerceIn(0.25f, 0.75f)
                                        val nearMid = abs(next - 0.5f) < 0.015f
                                        if (nearMid && !crossedMidX) {
                                            haptic(OmniHapticKind.SNAP)
                                            crossedMidX = true
                                        } else if (!nearMid) {
                                            crossedMidX = false
                                        }
                                        onUpdateDraft(draftState.copy(splitX = if (nearMid) 0.5f else next))
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(6.dp)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.85f))
                                    .border(1.dp, Color(0x66000000), RoundedCornerShape(50))
                            )
                        }
                    }

                    if (needsHorizontalDivider) {
                        var crossedMidY by remember { mutableStateOf(false) }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .offset(x = canvasW * 0.5f - 28.dp, y = canvasH * activeSet.splitY - 16.dp)
                                .width(56.dp)
                                .height(32.dp)
                                .pointerInput(canvasHPx) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        val next = (draftState.splitY + drag.y / canvasHPx).coerceIn(0.25f, 0.75f)
                                        val nearMid = abs(next - 0.5f) < 0.015f
                                        if (nearMid && !crossedMidY) {
                                            haptic(OmniHapticKind.SNAP)
                                            crossedMidY = true
                                        } else if (!nearMid) {
                                            crossedMidY = false
                                        }
                                        onUpdateDraft(draftState.copy(splitY = if (nearMid) 0.5f else next))
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(38.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.85f))
                                    .border(1.dp, Color(0x66000000), RoundedCornerShape(50))
                            )
                        }
                    }

                    if (activeSet.appKeys.size < activeSet.layout.maxApps.coerceAtMost(5)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xCC0F172A))
                                .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(50))
                                .clickable { showAppPickerForSlot = activeSet.appKeys.size }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Add app (${activeSet.appKeys.size}/${activeSet.layout.maxApps})",
                                    color = Color.White,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = dragOutsideWorkspace,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xDDDC2626))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Release outside canvas to remove app",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (recentSets.isNotEmpty() || savedSets.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                val quickSets = remember(recentSets, savedSets) {
                    (recentSets + savedSets).distinctBy { it.id }.take(8)
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(quickSets, key = { it.id }) { set ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x1CFFFFFF))
                                .clickable {
                                    haptic(OmniHapticKind.TAP)
                                    onLoadSet(set)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            set.appKeys.take(3).forEach { key ->
                                AppIconImage(app = appMap[key], size = 16.dp, shape = RoundedCornerShape(4.dp))
                            }
                            Text(
                                text = set.name,
                                color = Color.White,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { showSaveDialog = true },
                    enabled = activeSet.appKeys.isNotEmpty(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save", color = Color.White, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        if (activeSet.appKeys.isEmpty()) {
                            onShowMessage("Add apps before pinning")
                        } else {
                            onPinSetToHome(activeSet)
                            onShowMessage("Pinned \"${activeSet.name}\" to Home")
                        }
                    },
                    enabled = activeSet.appKeys.isNotEmpty(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.Home, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Pin", color = Color.White, fontSize = 12.sp)
                }
                Button(
                    onClick = { handleLaunch(activeSet) },
                    enabled = activeSet.appKeys.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (activeSet.appKeys.size <= 1) "Open" else "Launch ${activeSet.appKeys.size} Apps",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        val drag = activeDrag
        if (drag != null) {
            val iconSizePx = with(density) { 54.dp.toPx() }
            Box(
                modifier = Modifier.offset {
                    IntOffset(
                        (drag.pointerRoot.x - iconSizePx / 2f).roundToInt(),
                        (drag.pointerRoot.y - iconSizePx / 2f).roundToInt()
                    )
                }
            ) {
                AppIconImage(app = appMap[drag.appKey], size = 54.dp, shape = RoundedCornerShape(16.dp))
            }
        }
    }

    val slotToPick = showAppPickerForSlot

    BackHandler(
        enabled = showGuideDialog || showSaveDialog || renameTarget != null ||
            showSavedSetsDialog || slotToPick != null || showBrowseAllDialog
    ) {
        when {
            showBrowseAllDialog -> showBrowseAllDialog = false
            slotToPick != null -> showAppPickerForSlot = null
            renameTarget != null -> renameTarget = null
            showSaveDialog -> showSaveDialog = false
            showSavedSetsDialog -> showSavedSetsDialog = false
            showGuideDialog -> showGuideDialog = false
        }
    }

    if (showGuideDialog) {
        FreeformGuideDialog(
            capability = capability,
            onRefresh = { capability = WorkbenchLauncher.inspectCapability(context) },
            onDismiss = { dontAskAgain ->
                if (dontAskAgain) onMarkGuideShown()
                showGuideDialog = false
            }
        )
    }
    if (showSaveDialog) {
        SaveWorkbenchSetDialog(
            initialName = activeSet.name.ifBlank { "Workspace" },
            title = "Save Workbench Set",
            onSave = { name ->
                onSaveSet(name, activeSet)
                showSaveDialog = false
                onShowMessage("Saved \"$name\"")
            },
            onDismiss = { showSaveDialog = false }
        )
    }
    val renameTargetSet = renameTarget
    if (renameTargetSet != null) {
        SaveWorkbenchSetDialog(
            initialName = renameTargetSet.name,
            title = "Rename Workbench Set",
            onSave = { name ->
                onRenameSet(renameTargetSet.id, name)
                renameTarget = null
            },
            onDismiss = { renameTarget = null }
        )
    }
    if (showSavedSetsDialog) {
        SavedWorkbenchSetsDialog(
            sets = savedSets,
            appMap = appMap,
            onLoadSet = {
                onLoadSet(it)
                showSavedSetsDialog = false
            },
            onLaunchSet = {
                showSavedSetsDialog = false
                onLoadSet(it)
                handleLaunch(it)
            },
            onRenameSet = { renameTarget = it },
            onPinSet = {
                onPinSetToHome(it)
                onShowMessage("Pinned \"${it.name}\" to Home")
            },
            onDeleteSet = { onDeleteSet(it.id) },
            onDismiss = { showSavedSetsDialog = false }
        )
    }
    if (slotToPick != null) {
        WorkbenchAppPickerDialog(
            apps = apps,
            title = "Pick App for Window ${slotToPick + 1}",
            onPick = { app ->
                addOrReplaceApp(app.key, slotToPick)
                showAppPickerForSlot = null
            },
            onDismiss = { showAppPickerForSlot = null }
        )
    }
    if (showBrowseAllDialog) {
        WorkbenchAppPickerDialog(
            apps = apps,
            title = "Add App to Workbench",
            onPick = { app ->
                addOrReplaceApp(app.key, null)
                showBrowseAllDialog = false
            },
            onDismiss = { showBrowseAllDialog = false }
        )
    }
}
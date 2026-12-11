package com.omnihome.launcher.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import com.omnihome.launcher.ui.look.omniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniLiquidGlass
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.AppMenuRequest
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.NovaFolderSort
import com.omnihome.launcher.data.model.NovaFolderWindow
import com.omnihome.launcher.ui.home.computeGridIconSizeDp
import com.omnihome.launcher.ui.home.computeIosLayoutMetrics
import com.omnihome.launcher.ui.home.iosSquircleShapeFor
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.iconShapeToCompose
import kotlinx.coroutines.delay

/**
 * An opened folder: its name on top (tap to rename) and the apps in a rounded card.
 * In the Nova style it also opens drawer folders and follows Nova's folder settings:
 * background, window style, columns, sorting, night mode and "Edit apps".
 */
@Composable
fun FolderOverlay(vm: MainViewModel, settings: LauncherSettings, appMap: Map<String, AppEntry>, iosStyle: Boolean) {
    val folderId by vm.openFolderId.collectAsState()
    val novaMode = settings.homeMode == HomeMode.GRID && !iosStyle
    val nova = settings.novaConfig
    val drawerFolder = if (novaMode) nova.drawerFolders.firstOrNull { it.id == folderId } else null
    val folder = drawerFolder ?: settings.folders.firstOrNull { it.id == folderId }
    if (folder == null) {
        if (folderId != null) LaunchedEffect(folderId) { vm.setOpenFolder(null) }
        return
    }
    val tokens = LocalOmniTokens.current
    val focusManager = LocalFocusManager.current
    val sort = if (novaMode) nova.folderSort else NovaFolderSort.MANUAL
    val apps = remember(folder.appKeys, appMap, sort) {
        val list = folder.appKeys.mapNotNull { appMap[it] }
        when (sort) {
            NovaFolderSort.MANUAL -> list
            NovaFolderSort.NAME -> list.sortedBy { it.displayName.lowercase() }
            NovaFolderSort.MOST_USED -> list.sortedByDescending { it.usageScore }
        }
    }
    var name by remember(folder.id) { mutableStateOf(folder.name) }
    var shown by remember(folder.id) { mutableStateOf(false) }
    var editingApps by remember(folder.id) { mutableStateOf(false) }
    LaunchedEffect(folder.id) { shown = true }
    val motion = LocalOmniMotion.current
    val liquid = LocalOmniLiquidGlass.current
    val originBounds by vm.openFolderBounds.collectAsState()
    val scale by animateFloatAsState(if (shown) 1f else 0.48f, OmniMotion.fluid(motion), label = "folderScale")
    val alpha by animateFloatAsState(if (shown) 1f else 0f, OmniMotion.sheet(motion), label = "folderAlpha")
    val columns = when {
        novaMode && nova.folderColumns in 3..5 -> nova.folderColumns
        iosStyle || apps.size <= 9 -> 3
        else -> 4
    }
    val palette = if (novaMode) novaPalette(nova, nova.nightFolders) else NovaDarkPalette
    val cardColor = when {
        iosStyle -> Color(0x66FFFFFF)
        !novaMode -> tokens.glassSurface.copy(alpha = 0.92f)
        nova.folderBgColor != 0L -> Color(nova.folderBgColor).copy(alpha = nova.folderBgAlpha.coerceIn(0.2f, 1f))
        palette.dark -> tokens.glassSurface.copy(alpha = nova.folderBgAlpha.coerceIn(0.2f, 1f))
        else -> palette.background.copy(alpha = nova.folderBgAlpha.coerceIn(0.2f, 1f))
    }
    val immersive = novaMode && nova.folderWindow == NovaFolderWindow.IMMERSIVE
    val lightCard = cardColor.luminance() > 0.55f
    val labelColor = if (lightCard) Color(0xFF111827) else Color.White
    val titleColor = if (immersive && lightCard) Color(0xFF111827) else Color.White

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(if (immersive) cardColor else Color(0x8C000000))
            .pointerInput(Unit) {
                detectTapGestures {
                    focusManager.clearFocus()
                    vm.setOpenFolder(null)
                }
            }
            .imePadding()
    ) {
        val w = maxWidth
        val h = maxHeight
        val density = androidx.compose.ui.platform.LocalDensity.current
        val rootCenter = remember(w, h, density) {
            with(density) { androidx.compose.ui.geometry.Offset(w.toPx() / 2f, h.toPx() / 2f) }
        }
        val horizPad = when {
            iosStyle -> (w * 0.076f).coerceIn(22.dp, 38.dp)
            immersive -> (w * 0.025f).coerceIn(8.dp, 16.dp)
            else -> (w * 0.061f).coerceIn(18.dp, 32.dp)
        }
        val cardInnerHPad = (w * 0.031f).coerceIn(10.dp, 18.dp)
        val cardShape = RoundedCornerShape(
            if (iosStyle) (w * 0.096f).coerceIn(28.dp, 46.dp)
            else (w * 0.071f).coerceIn(22.dp, 34.dp)
        )
        val iosMetrics = if (iosStyle) {
            computeIosLayoutMetrics(w.value, h.value, columns = columns, dockColumns = 4, iconSizePercent = settings.iconSizePercent)
        } else null
        val cellAvail = ((w - horizPad * 2 - cardInnerHPad * 2) / columns - 10.dp).coerceAtLeast(24.dp)
        val folderIconSize = if (iosMetrics != null) {
            minOf(iosMetrics.iconSizeDp.dp, cellAvail)
        } else {
            minOf(
                computeGridIconSizeDp(
                    widthDp = w.value,
                    columns = columns,
                    sideMarginDp = horizPad.value + cardInnerHPad.value,
                    iconSizePercent = settings.iconSizePercent
                ).dp,
                cellAvail
            )
        }
        val folderIconShape = if (iosStyle) iosSquircleShapeFor(folderIconSize) else iconShapeToCompose(settings.iconShape)
        val folderRowGap = (w * 0.046f).coerceIn(14.dp, 24.dp)
        val pagerGridH = (h * 0.40f).coerceIn(280.dp, 420.dp)
        val maxGridH = (h * (if (immersive) 0.65f else 0.52f)).coerceIn(300.dp, 560.dp)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(horizontal = horizPad)
                .graphicsLayer {
                    val ob = originBounds
                    if (ob != null && !shown) {
                        translationX = ob.center.x - rootCenter.x
                        translationY = ob.center.y - rootCenter.y
                    }
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                }
        ) {
            BasicTextField(
                value = name,
                onValueChange = {
                    name = it.take(30)
                    if (novaMode) vm.novaRenameFolder(folder.id, name) else vm.renameFolder(folder.id, name)
                },
                singleLine = true,
                textStyle = TextStyle(
                    color = titleColor,
                    fontSize = if (iosStyle) 30.sp else 22.sp,
                    fontWeight = if (iosStyle) FontWeight.Normal else FontWeight.SemiBold,
                    textAlign = if (iosStyle) TextAlign.Start else TextAlign.Center,
                    shadow = if (titleColor == Color.White) LabelShadow else null
                ),
                cursorBrush = SolidColor(titleColor),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = cardInnerHPad, vertical = 12.dp)
            )
            val paged = !immersive && apps.size > 9
            val pages = remember(apps, paged) { if (paged) apps.chunked(9) else listOf(apps) }
            val folderPagerState = rememberPagerState(pageCount = { pages.size })
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (immersive) Modifier
                        else Modifier.omniLiquidGlass(
                            shape = cardShape,
                            tokens = tokens,
                            liquidGlass = liquid,
                            surfaceAlpha = cardColor.alpha
                        )
                    )
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(horizontal = cardInnerHPad, vertical = (w * 0.051f).coerceIn(14.dp, 24.dp))
            ) {
                if (paged) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        HorizontalPager(
                            state = folderPagerState,
                            modifier = Modifier.fillMaxWidth().heightIn(max = pagerGridH + 20.dp)
                        ) { p ->
                            val slice = pages[p]
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(columns),
                                verticalArrangement = Arrangement.spacedBy(folderRowGap),
                                modifier = Modifier.fillMaxWidth().height(pagerGridH)
                            ) {
                                items(slice, key = { it.key }) { app ->
                                    AppIconButton(
                                        app = app,
                                        settings = settings,
                                        iconSize = folderIconSize,
                                        showLabel = true,
                                        shape = folderIconShape,
                                        onClick = { vm.launchApp(app) },
                                        onClickWithBounds = { rect -> vm.launchApp(app, rect) },
                                        onLongClick = {
                                            vm.showAppMenu(AppMenuRequest(app.key, it, folderId = if (drawerFolder == null) folder.id else null))
                                        },
                                        labelColor = labelColor
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(pages.size) { idx ->
                                Box(
                                    modifier = Modifier
                                        .size(if (folderPagerState.currentPage == idx) 7.dp else 5.dp)
                                        .clip(CircleShape)
                                        .background(if (folderPagerState.currentPage == idx) labelColor else labelColor.copy(alpha = 0.35f))
                                )
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        verticalArrangement = Arrangement.spacedBy(folderRowGap),
                        modifier = Modifier.heightIn(max = maxGridH)
                    ) {
                        items(apps, key = { it.key }) { app ->
                            AppIconButton(
                                app = app,
                                settings = settings,
                                iconSize = folderIconSize,
                                showLabel = true,
                                shape = folderIconShape,
                                onClick = { vm.launchApp(app) },
                                onClickWithBounds = { rect -> vm.launchApp(app, rect) },
                                onLongClick = {
                                    // a drawer folder is not on the desktop, so it gets the plain app menu
                                    vm.showAppMenu(AppMenuRequest(app.key, it, folderId = if (drawerFolder == null) folder.id else null))
                                },
                                labelColor = labelColor
                            )
                        }
                    }
                }
            }
            if (novaMode) {
                Text(
                    "Edit apps",
                    color = titleColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .clip(CircleShape)
                        .background(if (titleColor == Color.White) Color(0x33FFFFFF) else Color(0x1A000000))
                        .clickable { editingApps = true }
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
            if (drawerFolder == null) {
                Text(
                    "Hold an app to move it out",
                    color = titleColor.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        }
    }

    if (editingApps) {
        val choices = remember(appMap, folder.appKeys) {
            appMap.values.filter { !it.isHidden || it.key in folder.appKeys }.sortedBy { it.displayName.lowercase() }
        }
        MultiAppPickerDialog(
            title = "Apps in this folder",
            apps = choices,
            initial = folder.appKeys,
            settings = settings,
            onDismiss = { editingApps = false },
            onDone = { _, keys ->
                editingApps = false
                vm.novaSetFolderApps(folder.id, keys)
            }
        )
    }
}

/**
 * Number pad that asks for the launcher PIN. It never shows the PIN itself.
 * [onBiometric] is null when fingerprint or face unlock is turned off.
 */
@Composable
fun PinPromptOverlay(
    title: String,
    subtitle: String,
    pin: String,
    onUnlocked: () -> Unit,
    onCancel: () -> Unit,
    onBiometric: (() -> Unit)?
) {
    var entered by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    val expected = pin.ifBlank { "1234" }

    LaunchedEffect(Unit) { onBiometric?.invoke() }
    LaunchedEffect(entered) {
        if (entered.length >= expected.length) {
            if (entered == expected) {
                onUnlocked()
            } else {
                wrong = true
                delay(450)
                entered = ""
            }
        } else if (entered.isNotEmpty()) {
            wrong = false
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF2080A10))
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
    ) {
        Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(34.dp))
        Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
        Text(
            if (wrong) "Wrong PIN, try again" else subtitle,
            color = if (wrong) Color(0xFFFF6B6B) else Color(0xB3FFFFFF),
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 4.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(vertical = 26.dp)) {
            repeat(expected.length) { i ->
                Box(
                    Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(if (i < entered.length) Color.White else Color.Transparent)
                        .border(1.5.dp, if (wrong) Color(0xFFFF6B6B) else Color.White, CircleShape)
                )
            }
        }
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("bio", "0", "del"))
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp), modifier = Modifier.padding(vertical = 9.dp)) {
                row.forEach { key ->
                    val enabled = key != "bio" || onBiometric != null
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(if (key.length == 1) Color(0x26FFFFFF) else Color.Transparent)
                            .clickable(
                                enabled = enabled,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                when (key) {
                                    "bio" -> onBiometric?.invoke()
                                    "del" -> entered = entered.dropLast(1)
                                    else -> if (entered.length < expected.length) entered += key
                                }
                            }
                    ) {
                        when (key) {
                            "bio" -> if (onBiometric != null) Icon(Icons.Rounded.Fingerprint, "Use fingerprint", tint = Color.White, modifier = Modifier.size(30.dp))
                            "del" -> Icon(Icons.Rounded.Backspace, "Delete", tint = Color.White, modifier = Modifier.size(26.dp))
                            else -> Text(key, color = Color.White, fontSize = 28.sp)
                        }
                    }
                }
            }
        }
        Text(
            "Cancel",
            color = Color.White,
            fontSize = 15.sp,
            modifier = Modifier
                .padding(top = 18.dp)
                .clip(CircleShape)
                .clickable(onClick = onCancel)
                .padding(horizontal = 22.dp, vertical = 10.dp)
        )
    }
}

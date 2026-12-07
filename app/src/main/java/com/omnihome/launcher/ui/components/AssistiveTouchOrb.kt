package com.omnihome.launcher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.services.OmniAccessibilityService
import com.omnihome.launcher.ui.theme.omniGlassCard
import kotlin.math.roundToInt

@Composable
fun AssistiveTouchOrb(
    onOpenControlCenter: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenStudio: () -> Unit,
    onSwitchMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var offsetX by remember { mutableFloatStateOf(with(density) { 280.dp.toPx() }) }
    var offsetY by remember { mutableFloatStateOf(with(density) { 460.dp.toPx() }) }
    var menuExpanded by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        // Radial/Grid Menu Overlay
        AnimatedVisibility(
            visible = menuExpanded,
            enter = scaleIn(),
            exit = scaleOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { menuExpanded = false }
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(260.dp)
                        .omniGlassCard(32.dp, 0.88f)
                        .clickable(enabled = false) {}
                        .padding(18.dp)
                ) {
                    Text("AssistiveTouch", color = Color.White, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        OrbMenuBtn(Icons.Rounded.Home, "Home") {
                            menuExpanded = false
                            OmniAccessibilityService.performHome()
                        }
                        OrbMenuBtn(Icons.Rounded.ArrowBack, "Back") {
                            menuExpanded = false
                            OmniAccessibilityService.performBack()
                        }
                        OrbMenuBtn(Icons.Rounded.ViewCarousel, "Recents") {
                            menuExpanded = false
                            OmniAccessibilityService.openRecents()
                        }
                    }
                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        OrbMenuBtn(Icons.Rounded.Tune, "Control") {
                            menuExpanded = false
                            onOpenControlCenter()
                        }
                        OrbMenuBtn(Icons.Rounded.Screenshot, "Shot") {
                            menuExpanded = false
                            OmniAccessibilityService.takeScreenshot()
                        }
                        OrbMenuBtn(Icons.Rounded.Lock, "Lock") {
                            menuExpanded = false
                            OmniAccessibilityService.lockScreen()
                        }
                    }
                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        OrbMenuBtn(Icons.Rounded.Search, "Search") {
                            menuExpanded = false
                            onOpenSearch()
                        }
                        OrbMenuBtn(Icons.Rounded.Widgets, "Studio") {
                            menuExpanded = false
                            onOpenStudio()
                        }
                        OrbMenuBtn(Icons.Rounded.SwapHoriz, "Mode") {
                            menuExpanded = false
                            onSwitchMode()
                        }
                    }
                }
            }
        }

        // Draggable Floating Orb
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .size(50.dp)
                .clip(CircleShape)
                .background(Color(0x99111827))
                .border(1.5.dp, Color(0x66FFFFFF), CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount.x).coerceAtLeast(12f)
                        offsetY = (offsetY + dragAmount.y).coerceAtLeast(60f)
                    }
                }
                .clickable { menuExpanded = !menuExpanded }
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(0xCCFFFFFF))
            )
        }
    }
}

@Composable
private fun OrbMenuBtn(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color(0x26FFFFFF))
        ) {
            Icon(icon, label, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color(0xFFCBD5E1), fontSize = 10.sp)
    }
}

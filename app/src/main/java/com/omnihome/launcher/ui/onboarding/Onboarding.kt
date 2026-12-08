package com.omnihome.launcher.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.ui.components.SectionCard
import com.omnihome.launcher.ui.settings.PermissionRows
import com.omnihome.launcher.ui.settings.StyleCards

/** First run: choose a launcher style, then allow what you want. */
@Composable
fun OnboardingScreen(vm: MainViewModel, settings: LauncherSettings) {
    var step by remember { mutableIntStateOf(0) }
    var mode by remember { mutableStateOf(settings.homeMode) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090B12))
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 28.dp, bottom = 12.dp)
        ) {
            if (step == 0) {
                Text("Welcome to OmniHome", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Four launchers in one. Pick the one to start with. You can switch any time from Settings or a long press on the home screen.",
                    color = Color(0xFF94A3B8), fontSize = 14.sp, lineHeight = 20.sp
                )
                StyleCards(mode) { mode = it }
            } else {
                Text("Allow what you want", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Each one switches on a single feature. Skip any of them, you can allow it later in Settings.",
                    color = Color(0xFF94A3B8), fontSize = 14.sp, lineHeight = 20.sp
                )
                SectionCard { PermissionRows(vm) }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp)
        ) {
            if (step == 1) {
                Text(
                    "Back",
                    color = Color.White, fontSize = 15.sp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { step = 0 }
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                if (step == 0) "Next" else "Start using OmniHome",
                color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable { if (step == 0) step = 1 else vm.finishOnboarding(mode) }
                    .padding(horizontal = 26.dp, vertical = 13.dp)
            )
        }
    }
}

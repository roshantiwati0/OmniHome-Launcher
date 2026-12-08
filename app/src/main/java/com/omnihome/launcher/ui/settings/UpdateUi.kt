package com.omnihome.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.update.UpdateInfo
import com.omnihome.launcher.data.update.UpdateState
import com.omnihome.launcher.ui.components.ClickRow
import com.omnihome.launcher.ui.components.SectionCard
import com.omnihome.launcher.ui.components.SwitchRow
import java.text.DateFormat
import java.util.Date

private fun sizeText(info: UpdateInfo): String =
    if (info.sizeBytes > 0) "%.1f MB".format(info.sizeBytes / 1048576f) else ""

@Composable
private fun Pill(text: String, filled: Boolean, onClick: () -> Unit) {
    Text(
        text,
        color = if (filled) Color.Black else Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (filled) Color.White else Color(0x29FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

/** The update part of Settings: what is installed, what is new, and how updates should arrive. */
@Composable
fun UpdateSection(vm: MainViewModel, settings: LauncherSettings) {
    val state by vm.updateState.collectAsState()
    val installed = remember { vm.updateManager.installedVersionName() }

    SectionCard("Update") {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val st = state
            val title = when (st) {
                is UpdateState.Available -> "Version ${st.info.versionName} is out"
                is UpdateState.Downloading -> "Downloading ${st.info.versionName}  •  ${st.percent}%"
                is UpdateState.Ready -> "Version ${st.info.versionName} is ready to install"
                is UpdateState.Installing -> "Installing ${st.info.versionName}…"
                is UpdateState.Failed -> st.message
                UpdateState.Checking -> "Checking…"
                UpdateState.UpToDate -> "You have the newest version"
                UpdateState.Idle -> "OmniHome $installed"
            }
            Text(title, color = if (st is UpdateState.Failed) Color(0xFFFF6B6B) else Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            val info = when (st) {
                is UpdateState.Available -> st.info
                is UpdateState.Downloading -> st.info
                is UpdateState.Ready -> st.info
                is UpdateState.Failed -> st.info
                else -> null
            }
            Text(
                if (info == null) {
                    if (settings.lastUpdateCheck > 0L) {
                        "Installed: $installed  •  Last checked " +
                            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(settings.lastUpdateCheck))
                    } else "Installed: $installed"
                } else {
                    listOf("Installed: $installed", sizeText(info)).filter { it.isNotBlank() }.joinToString("  •  ")
                },
                color = Color(0xFF94A3B8), fontSize = 12.sp
            )
            if (info != null && info.notes.isNotBlank()) {
                Text("What is new", color = Color(0xFF94A3B8), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(info.notes.trim(), color = Color.White, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 12, overflow = TextOverflow.Ellipsis)
            }
            if (st is UpdateState.Downloading) {
                LinearProgressIndicator(progress = { st.percent / 100f }, modifier = Modifier.fillMaxWidth())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                when (st) {
                    is UpdateState.Available -> {
                        Pill("Download and install", true) { vm.startUpdate() }
                        Pill("Skip this one", false) { vm.skipUpdate() }
                    }
                    is UpdateState.Ready -> {
                        Pill("Install now", true) { vm.startUpdate() }
                        Pill("Skip this one", false) { vm.skipUpdate() }
                    }
                    is UpdateState.Failed -> {
                        if (st.info != null) Pill("Try again", true) { vm.startUpdate() }
                        Pill("Check again", st.info == null) { vm.checkForUpdate(manual = true) }
                    }
                    is UpdateState.Downloading, is UpdateState.Installing, UpdateState.Checking -> Unit
                    UpdateState.Idle, UpdateState.UpToDate -> Pill("Check now", true) { vm.checkForUpdate(manual = true) }
                }
            }
        }
        SwitchRow(
            "Update by itself", settings.updateAuto,
            "Looks for a new version a few times a day and downloads it on Wi-Fi"
        ) { on -> vm.updateSettings { it.copy(updateAuto = on) } }
        SwitchRow(
            "Install without asking", settings.updateSilentInstall,
            "The screen blinks once while OmniHome restarts. The first update still asks."
        ) { on -> vm.updateSettings { it.copy(updateSilentInstall = on) } }
        if (!remember(vm.resumeTick.collectAsState().value) { vm.updateManager.canInstall() }) {
            ClickRow("Allow OmniHome to install updates", "Needed once, in the phone's settings") {
                vm.requestPermission("install_updates")
            }
        }
    }
}

/** Small card on the home screen when a new version is waiting. "Later" hides it until the next start. */
@Composable
fun UpdateBanner(vm: MainViewModel, modifier: Modifier = Modifier) {
    val state by vm.updateState.collectAsState()
    var hiddenFor by remember { mutableLongStateOf(0L) }
    val (info, ready) = when (val st = state) {
        is UpdateState.Available -> st.info to false
        is UpdateState.Ready -> st.info to true
        else -> return
    }
    if (hiddenFor == info.versionCode) return

    Box(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xF2141824))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(24.dp))
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                if (ready) "OmniHome ${info.versionName} is ready" else "OmniHome ${info.versionName} is out",
                color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold
            )
            if (info.notes.isNotBlank()) {
                Text(
                    info.notes.trim(), color = Color(0xFFCBD5E1), fontSize = 12.sp, lineHeight = 16.sp,
                    maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp)
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            ) {
                Pill("Later", false) { hiddenFor = info.versionCode }
                Pill(if (ready) "Install" else "Download  ${sizeText(info)}".trim(), true) { vm.startUpdate() }
            }
        }
    }
}

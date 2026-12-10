package com.omnihome.launcher.ui.settings

import android.Manifest
import android.app.AppOpsManager
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.services.OmniAccessibilityService

class PermissionItem(val kind: String, val title: String, val why: String)

val AllPermissionItems = listOf(
    PermissionItem("default_home", "Default home app", "So the Home button opens OmniHome"),
    PermissionItem("notification_access", "Notification access", "Badges on icons, notifications in the list, music controls"),
    PermissionItem("location", "Location", "Weather for where you are"),
    PermissionItem("calendar", "Calendar", "Your next event on widgets"),
    PermissionItem("contacts", "Contacts", "Find people in search"),
    PermissionItem("steps", "Physical activity", "Step counter widget"),
    PermissionItem("bluetooth", "Nearby devices", "Battery of connected earbuds"),
    PermissionItem("accessibility", "Accessibility", "Double tap to lock, 2-app split screen, screenshot and recent apps"),
    PermissionItem("write_settings", "Change system settings", "Brightness slider in Control Center"),
    PermissionItem("overlay", "Show over other apps", "Floating button over other apps"),
    PermissionItem("usage_stats", "App usage access", "Shows screen time hints on list items"),
    PermissionItem("notifications", "Post notifications", "Task reminders from your to-do lists"),
    PermissionItem("install_updates", "Install updates", "Lets OmniHome update itself")
)

private fun has(context: Context, permission: String) =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

fun isPermissionGranted(context: Context, kind: String): Boolean = runCatching {
    when (kind) {
        "location" -> has(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        "calendar" -> has(context, Manifest.permission.READ_CALENDAR)
        "contacts" -> has(context, Manifest.permission.READ_CONTACTS)
        "steps" -> has(context, Manifest.permission.ACTIVITY_RECOGNITION)
        "bluetooth" -> Build.VERSION.SDK_INT < Build.VERSION_CODES.S || has(context, Manifest.permission.BLUETOOTH_CONNECT)
        "notifications" -> Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || has(context, Manifest.permission.POST_NOTIFICATIONS)
        "notification_access" -> context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)
        "accessibility" -> OmniAccessibilityService.isConnected() ||
            (Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: "")
                .contains(context.packageName)
        "write_settings" -> Settings.System.canWrite(context)
        "overlay" -> Settings.canDrawOverlays(context)
        "usage_stats" -> {
            val mgr = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            mgr.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) ==
                AppOpsManager.MODE_ALLOWED
        }
        "install_updates" -> context.packageManager.canRequestPackageInstalls()
        "default_home" -> context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_HOME) == true
        else -> false
    }
}.getOrDefault(false)

/** One row per permission with what it is for, and an Allow button until it is granted. */
@Composable
fun PermissionRows(vm: MainViewModel, items: List<PermissionItem> = AllPermissionItems) {
    val context = LocalContext.current
    val tick by vm.resumeTick.collectAsState()
    items.forEach { item ->
        val granted = remember(tick, item.kind) { isPermissionGranted(context, item.kind) }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !granted) { vm.requestPermission(item.kind) }
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(item.title, color = Color.White, fontSize = 15.sp)
                Text(item.why, color = Color(0xFF94A3B8), fontSize = 12.sp, lineHeight = 16.sp)
            }
            Spacer(Modifier.width(10.dp))
            if (granted) {
                Icon(Icons.Rounded.CheckCircle, "Allowed", tint = Color(0xFF34C759), modifier = Modifier.size(24.dp))
            } else {
                Text(
                    "Allow",
                    color = Color.Black,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }
    }
}

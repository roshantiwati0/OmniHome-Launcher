package com.omnihome.launcher.ui.home.ios

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.ui.components.ChoiceRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A wallpaper drawn in code: three colours and how they blend. kind: 0 diagonal, 1 top to bottom, 2 glow. */
class IosWallpaper(val id: String, val name: String, val colors: List<Long>, val kind: Int)

val IosWallpapers: List<IosWallpaper> = listOf(
    IosWallpaper("dawn", "Dawn", listOf(0xFF1B2A6B, 0xFFB14A8B, 0xFFFFB37A), 1),
    IosWallpaper("ocean", "Ocean", listOf(0xFF031A3D, 0xFF0B5FA5, 0xFF4FD1E8), 0),
    IosWallpaper("forest", "Forest", listOf(0xFF05210F, 0xFF14613A, 0xFF9BD27A), 1),
    IosWallpaper("ember", "Ember", listOf(0xFFFFC14D, 0xFFE2483B, 0xFF3A0C2E), 2),
    IosWallpaper("violet", "Violet", listOf(0xFF140A33, 0xFF5B2BC4, 0xFFE68AE6), 0),
    IosWallpaper("midnight", "Midnight", listOf(0xFF3B4C8A, 0xFF10162E, 0xFF000000), 2),
    IosWallpaper("sand", "Sand", listOf(0xFFF6E7C8, 0xFFE0B48A, 0xFFB3706A), 1),
    IosWallpaper("mint", "Mint", listOf(0xFFE4FFF3, 0xFF7FE0C0, 0xFF2C8C99), 0),
    IosWallpaper("rose", "Rose", listOf(0xFFFFD6E0, 0xFFFF7A9C, 0xFF8A2A5A), 2),
    IosWallpaper("graphite", "Graphite", listOf(0xFF4A4E57, 0xFF1F2227, 0xFF0A0B0D), 1),
    IosWallpaper("sky", "Sky", listOf(0xFFBEE3FF, 0xFF6BA8FF, 0xFF3550C9), 1),
    IosWallpaper("black", "Pure black", listOf(0xFF000000, 0xFF000000, 0xFF000000), 1)
)

private fun previewBrush(w: IosWallpaper): Brush {
    val colors = w.colors.map { Color(it) }
    return when (w.kind) {
        0 -> Brush.linearGradient(colors)
        1 -> Brush.verticalGradient(colors)
        else -> Brush.radialGradient(colors, center = Offset(120f, 120f), radius = 520f)
    }
}

fun wallpaperBrush(w: IosWallpaper): Brush = previewBrush(w)

private fun renderWallpaper(w: IosWallpaper, width: Int, height: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val colors = w.colors.map { it.toInt() }.toIntArray()
    val shader: Shader = when (w.kind) {
        0 -> LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), colors, null, Shader.TileMode.CLAMP)
        1 -> LinearGradient(0f, 0f, 0f, height.toFloat(), colors, null, Shader.TileMode.CLAMP)
        else -> RadialGradient(width * 0.3f, height * 0.25f, height * 0.9f, colors, null, Shader.TileMode.CLAMP)
    }
    val paint = Paint()
    paint.shader = shader
    Canvas(bitmap).drawPaint(paint)
    return bitmap
}

private fun whichFlags(target: Int): Int = when (target) {
    0 -> WallpaperManager.FLAG_SYSTEM
    1 -> WallpaperManager.FLAG_LOCK
    else -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
}

private suspend fun applyPreset(context: Context, w: IosWallpaper, target: Int): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val metrics = context.resources.displayMetrics
        val bitmap = renderWallpaper(w, metrics.widthPixels.coerceAtLeast(320), metrics.heightPixels.coerceAtLeast(480))
        WallpaperManager.getInstance(context).setBitmap(bitmap, null, true, whichFlags(target))
        bitmap.recycle()
    }.isSuccess
}

private suspend fun applyPhoto(context: Context, uri: Uri, target: Int): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val stream = context.contentResolver.openInputStream(uri) ?: return@runCatching false
        stream.use { WallpaperManager.getInstance(context).setStream(it, null, true, whichFlags(target)) }
        true
    }.getOrDefault(false)
}

/** Full-screen wallpaper chooser: code-drawn gradients, a photo of your own, or the phone's picker. */
@Composable
fun IosWallpaperSheet(vm: MainViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var target by remember { mutableIntStateOf(2) }
    var busy by remember { mutableStateOf(false) }
    val targetState = rememberUpdatedState(target)
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                val ok = applyPhoto(context, uri, targetState.value)
                busy = false
                vm.showToast(if (ok) "Wallpaper set" else "Could not set that photo")
            }
        }
    }
    BackHandler { onClose() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF7090B12))
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(modifier = Modifier.padding(start = 20.dp, end = 10.dp, top = 46.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Wallpaper", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(if (busy) "Setting wallpaper..." else "Tap one to use it", color = Color(0xFF94A3B8), fontSize = 13.sp)
            }
            TextButton(onClick = onClose) { Text("Done", color = Color.White, fontSize = 15.sp) }
        }
        ChoiceRow("Use for", listOf(0, 1, 2), target, { if (it == 0) "Home Screen" else if (it == 1) "Lock Screen" else "Both" }) { target = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            TextButton(onClick = { runCatching { photoPicker.launch("image/*") }.onFailure { vm.showToast("No photo app found") } }) {
                Text("Choose a photo")
            }
            TextButton(onClick = {
                runCatching {
                    context.startActivity(
                        Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }.onFailure { vm.showToast("No wallpaper app found") }
            }) { Text("Phone's wallpapers") }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 30.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(IosWallpapers, key = { it.id }) { w ->
                Column {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.56f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(previewBrush(w))
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
                            .clickable(enabled = !busy) {
                                busy = true
                                scope.launch {
                                    val ok = applyPreset(context, w, target)
                                    busy = false
                                    vm.showToast(if (ok) "${w.name} wallpaper set" else "Could not set the wallpaper")
                                }
                            }
                    )
                    Text(w.name, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, start = 4.dp))
                }
            }
        }
    }
}

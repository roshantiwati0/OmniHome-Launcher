package com.omnihome.launcher.ui.studio

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.omnihome.launcher.data.model.LayoutSeeder
import com.omnihome.launcher.data.model.WidgyLayer
import com.omnihome.launcher.data.model.WidgyWidgetConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** Start of every share code, so a pasted text can be told apart from anything else. */
private const val CODE_PREFIX = "OMNIW1:"

private val shareJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
    coerceInputValues = true
}

/** Photos live on this phone only, so they are left out of what gets shared. */
private fun WidgyWidgetConfig.withoutLocalFiles(): WidgyWidgetConfig = copy(
    bgPhotoUri = null,
    layers = layers.map { it.copy(photoUri = null) },
    darkVariant = darkVariant?.withoutLocalFiles()
)

/** Packs a design into one short line of text that can be pasted into any chat. */
fun encodeDesignCode(config: WidgyWidgetConfig): String {
    val json = shareJson.encodeToString(config.withoutLocalFiles())
    val bytes = ByteArrayOutputStream()
    GZIPOutputStream(bytes).use { it.write(json.toByteArray(Charsets.UTF_8)) }
    return CODE_PREFIX + Base64.encodeToString(bytes.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP)
}

/** Reads a share code, or the plain design text older versions copied. Returns null when it is neither. */
fun decodeDesignCode(raw: String): WidgyWidgetConfig? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    val json = if (text.contains(CODE_PREFIX)) {
        val body = text.substringAfter(CODE_PREFIX).takeWhile { !it.isWhitespace() }
        runCatching {
            val packed = Base64.decode(body, Base64.URL_SAFE or Base64.NO_WRAP)
            GZIPInputStream(ByteArrayInputStream(packed)).use { String(it.readBytes(), Charsets.UTF_8) }
        }.getOrNull() ?: return null
    } else text
    val parsed = runCatching { shareJson.decodeFromString<WidgyWidgetConfig>(json) }.getOrNull() ?: return null
    if (parsed.layers.isEmpty() && parsed.darkVariant == null) return null
    return parsed.asNewDesign()
}

/** A copy with fresh ids, so it never overwrites the design it came from. */
fun WidgyWidgetConfig.asNewDesign(newName: String? = null): WidgyWidgetConfig {
    fun fresh(layers: List<WidgyLayer>): List<WidgyLayer> {
        val groupIds = HashMap<String, String>()
        return layers.map { layer ->
            val group = layer.groupId?.let { old -> groupIds.getOrPut(old) { LayoutSeeder.newId("g") } }
            layer.copy(id = LayoutSeeder.newId("l"), groupId = group)
        }
    }
    val newId = LayoutSeeder.newId("widgy")
    return copy(
        id = newId,
        name = newName ?: name,
        layers = fresh(layers),
        darkVariant = darkVariant?.let { it.copy(id = newId + "_dark", layers = fresh(it.layers), darkVariant = null) }
    )
}

fun shareDesignText(context: Context, config: WidgyWidgetConfig) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_SUBJECT, config.name)
        .putExtra(Intent.EXTRA_TEXT, encodeDesignCode(config))
    runCatching {
        context.startActivity(Intent.createChooser(send, "Share design").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

fun writeDesignFile(context: Context, uri: Uri, config: WidgyWidgetConfig): Boolean = runCatching {
    val out = context.contentResolver.openOutputStream(uri) ?: return false
    out.use { it.write(encodeDesignCode(config).toByteArray(Charsets.UTF_8)) }
    true
}.getOrDefault(false)

fun readDesignFile(context: Context, uri: Uri): WidgyWidgetConfig? = runCatching {
    val input = context.contentResolver.openInputStream(uri) ?: return null
    // a design is a few kilobytes; anything huge is not one
    val text = input.use { String(it.readBytes().take(400_000).toByteArray(), Charsets.UTF_8) }
    decodeDesignCode(text)
}.getOrNull()

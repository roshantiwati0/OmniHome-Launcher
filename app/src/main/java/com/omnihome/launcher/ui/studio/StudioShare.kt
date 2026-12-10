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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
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

private val bundleJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
    coerceInputValues = true
    prettyPrint = true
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

/** Encodes a list of designs into a pretty-printed JSON bundle (omitting device-local file URIs). */
fun encodeDesignBundle(configs: List<WidgyWidgetConfig>): String =
    bundleJson.encodeToString(configs.map { it.withoutLocalFiles() })

/** Decodes a JSON bundle array, wrapper object, single JSON design, or OMNIW1: share code. */
fun decodeDesignBundle(raw: String): List<WidgyWidgetConfig> {
    val text = raw.trim()
    if (text.isEmpty()) return emptyList()
    if (text.contains(CODE_PREFIX) && !text.startsWith("[") && !text.startsWith("{")) {
        return listOfNotNull(decodeDesignCode(text))
    }
    val element = runCatching { shareJson.parseToJsonElement(text) }.getOrNull() ?: return emptyList()
    val parsed = when (element) {
        is JsonArray -> element.mapNotNull { item ->
            runCatching { shareJson.decodeFromJsonElement<WidgyWidgetConfig>(item) }.getOrNull()
        }
        is JsonObject -> {
            val designsEl = element["designs"]
            if (designsEl is JsonArray) {
                designsEl.mapNotNull { item ->
                    runCatching { shareJson.decodeFromJsonElement<WidgyWidgetConfig>(item) }.getOrNull()
                }
            } else {
                listOfNotNull(runCatching { shareJson.decodeFromJsonElement<WidgyWidgetConfig>(element) }.getOrNull())
            }
        }
        else -> emptyList()
    }
    return parsed
        .filter { it.layers.isNotEmpty() || it.darkVariant != null }
        .map { if (it.id.isBlank()) it.asNewDesign() else it }
}

fun shareDesignBundleText(context: Context, configs: List<WidgyWidgetConfig>) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_SUBJECT, "OmniHome widget designs (${configs.size})")
        .putExtra(Intent.EXTRA_TEXT, encodeDesignBundle(configs))
    runCatching {
        context.startActivity(Intent.createChooser(send, "Export all designs").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

fun writeDesignBundleFile(context: Context, uri: Uri, configs: List<WidgyWidgetConfig>): Boolean = runCatching {
    val out = context.contentResolver.openOutputStream(uri) ?: return false
    out.use { it.write(encodeDesignBundle(configs).toByteArray(Charsets.UTF_8)) }
    true
}.getOrDefault(false)

fun readDesignBundleFile(context: Context, uri: Uri): List<WidgyWidgetConfig> = runCatching {
    val input = context.contentResolver.openInputStream(uri) ?: return emptyList()
    val text = input.use { String(it.readBytes().take(2_000_000).toByteArray(), Charsets.UTF_8) }
    decodeDesignBundle(text)
}.getOrDefault(emptyList())

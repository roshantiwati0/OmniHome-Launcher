package com.omnihome.launcher.ui.home.smart

import android.content.Intent
import android.net.Uri
import android.text.Html
import android.text.format.DateUtils
import android.util.Xml
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.ui.components.LabelShadow
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.widgets.TextEntryDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class SmartFeedItem(
    val title: String,
    val link: String,
    val source: String,
    val time: Long,
    val summary: String
)

/**
 * Reads the RSS or Atom feeds the user added, straight from those sites.
 * There is no server of ours in between and nothing is loaded until a feed was added.
 */
object SmartFeedStore {
    val items = MutableStateFlow<List<SmartFeedItem>>(emptyList())
    val loading = MutableStateFlow(false)
    val problem = MutableStateFlow<String?>(null)
    private var loadedUrls: List<String> = emptyList()
    private var loadedAt = 0L

    fun needsLoad(feeds: List<SmartFeed>): Boolean =
        feeds.map { it.url } != loadedUrls || System.currentTimeMillis() - loadedAt > 30 * 60 * 1000L

    fun clear() {
        items.value = emptyList()
        problem.value = null
        loadedUrls = emptyList()
        loadedAt = 0L
    }

    suspend fun refresh(feeds: List<SmartFeed>) {
        if (loading.value) return
        loading.value = true
        try {
            val failed = ArrayList<String>()
            val all = withContext(Dispatchers.IO) {
                feeds.flatMap { feed ->
                    runCatching { fetch(feed) }.getOrElse {
                        failed.add(feed.url.substringAfter("://").substringBefore("/"))
                        emptyList()
                    }
                }
            }
            items.value = all.distinctBy { it.link }.sortedByDescending { it.time }.take(80)
            problem.value = if (failed.isEmpty()) null else "Could not load ${failed.joinToString()}"
            loadedUrls = feeds.map { it.url }
            loadedAt = System.currentTimeMillis()
        } finally {
            loading.value = false
        }
    }

    private fun fetch(feed: SmartFeed): List<SmartFeedItem> {
        val conn = URL(feed.url).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 10000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) FeedReader")
        conn.setRequestProperty("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml, */*")
        try {
            if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP ${conn.responseCode}")
            return conn.inputStream.use { parse(it, feed) }
        } finally {
            conn.disconnect()
        }
    }

    private fun readText(parser: XmlPullParser): String = runCatching { parser.nextText() }.getOrDefault("")

    private fun clean(raw: String): String {
        if (raw.isBlank()) return ""
        val text = runCatching { Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString() }.getOrDefault(raw)
        return text.replace('￼', ' ').replace(Regex("\\s+"), " ").trim()
    }

    private fun parse(stream: InputStream, feed: SmartFeed): List<SmartFeedItem> {
        val parser = Xml.newPullParser()
        runCatching { parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false) }
        runCatching { parser.setFeature("http://xmlpull.org/v1/doc/features.html#relaxed", true) }
        parser.setInput(stream, null)
        val out = ArrayList<SmartFeedItem>()
        var source = feed.title
        var inItem = false
        var title = ""
        var link = ""
        var date = ""
        var summary = ""
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && out.size < 40) {
            if (event == XmlPullParser.START_TAG) {
                val tag = (parser.name ?: "").lowercase()
                when {
                    tag == "item" || tag == "entry" -> {
                        inItem = true
                        title = ""
                        link = ""
                        date = ""
                        summary = ""
                    }
                    inItem && tag == "title" -> title = readText(parser)
                    inItem && tag == "link" -> {
                        val href = parser.getAttributeValue(null, "href")
                        if (href != null) {
                            val rel = parser.getAttributeValue(null, "rel")
                            if (link.isEmpty() || rel == "alternate") link = href
                        } else {
                            val text = readText(parser)
                            if (text.isNotBlank()) link = text
                        }
                    }
                    inItem && (tag == "pubdate" || tag == "updated" || tag == "published" || tag == "dc:date") -> {
                        val text = readText(parser)
                        if (date.isEmpty()) date = text
                    }
                    inItem && (tag == "description" || tag == "summary") -> summary = readText(parser)
                    !inItem && tag == "title" && source.isBlank() -> source = clean(readText(parser))
                }
            } else if (event == XmlPullParser.END_TAG) {
                val tag = (parser.name ?: "").lowercase()
                if (inItem && (tag == "item" || tag == "entry")) {
                    inItem = false
                    val url = link.trim()
                    val name = clean(title)
                    if (name.isNotEmpty() && (url.startsWith("https://") || url.startsWith("http://"))) {
                        out.add(
                            SmartFeedItem(
                                title = name,
                                link = url,
                                source = source.ifBlank { feed.url.substringAfter("://").substringBefore("/") },
                                time = parseDate(date.trim()),
                                summary = clean(summary).take(200)
                            )
                        )
                    }
                }
            }
            event = parser.next()
        }
        return out
    }

    private val datePatterns = listOf(
        "EEE, dd MMM yyyy HH:mm:ss Z",
        "EEE, dd MMM yyyy HH:mm:ss zzz",
        "EEE, dd MMM yyyy HH:mm Z",
        "dd MMM yyyy HH:mm:ss Z",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd"
    )

    private fun parseDate(text: String): Long {
        if (text.isEmpty()) return 0L
        for (pattern in datePatterns) {
            val time = runCatching {
                val format = SimpleDateFormat(pattern, Locale.US)
                if (pattern.endsWith("'Z'") || pattern == "yyyy-MM-dd") format.timeZone = TimeZone.getTimeZone("UTC")
                format.parse(text)?.time
            }.getOrNull()
            if (time != null) return time
        }
        return 0L
    }
}

/** Turns what the user typed into a feed address, or null when it cannot be one. */
fun smartFeedUrl(input: String): String? {
    var url = input.trim()
    if (url.isEmpty() || url.contains(' ')) return null
    if (url.startsWith("http://")) url = "https://" + url.removePrefix("http://")
    if (!url.startsWith("https://")) url = "https://$url"
    val host = url.removePrefix("https://").substringBefore("/")
    return if (host.contains('.') && host.length >= 4) url else null
}

/** Add and remove the feeds of the news page. */
@Composable
fun SmartFeedsDialog(vm: MainViewModel, settings: LauncherSettings, onDismiss: () -> Unit) {
    val feeds = settings.smart.feeds
    var adding by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("News feeds", fontSize = 18.sp) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    "Add the RSS or Atom address of any news site or blog. Headlines are read straight from that site, nothing else is sent anywhere.",
                    fontSize = 13.sp, lineHeight = 17.sp, color = Color(0xFF94A3B8)
                )
                Spacer(Modifier.padding(top = 6.dp))
                feeds.forEach { feed ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            feed.url.removePrefix("https://"), fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 8.dp)
                        )
                        Icon(
                            Icons.Rounded.Close, "Remove",
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable {
                                    vm.updateSettings { s -> SmartOps.update(s) { it.copy(feeds = it.feeds.filterNot { f -> f.url == feed.url }) } }
                                }
                                .padding(8.dp)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { adding = true }
                        .padding(vertical = 12.dp)
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Add a feed", fontSize = 15.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
    if (adding) {
        TextEntryDialog(
            title = "Feed address",
            initial = "https://",
            singleLine = true,
            onDismiss = { adding = false },
            onSave = { typed ->
                val url = smartFeedUrl(typed)
                when {
                    url == null -> vm.showToast("That is not a web address")
                    feeds.any { it.url == url } -> {
                        vm.showToast("That feed is already in the list")
                        adding = false
                    }
                    feeds.size >= 12 -> vm.showToast("12 feeds is the most")
                    else -> {
                        vm.updateSettings { s -> SmartOps.update(s) { it.copy(feeds = it.feeds + SmartFeed(url)) } }
                        adding = false
                    }
                }
            }
        )
    }
}

@Composable
private fun HeaderButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Icon(
        icon, description, tint = Color.White,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(9.dp)
    )
}

/** The news page: newest headlines of the user's feeds. A tap opens the article in the browser. */
@Composable
fun SmartFeedPage(vm: MainViewModel, settings: LauncherSettings) {
    val context = LocalContext.current
    val tokens = LocalOmniTokens.current
    val scope = rememberCoroutineScope()
    val feeds = settings.smart.feeds
    val items by SmartFeedStore.items.collectAsState()
    val loading by SmartFeedStore.loading.collectAsState()
    val problem by SmartFeedStore.problem.collectAsState()
    var managing by remember { mutableStateOf(false) }

    LaunchedEffect(feeds) {
        if (feeds.isEmpty()) SmartFeedStore.clear()
        else if (SmartFeedStore.needsLoad(feeds)) SmartFeedStore.refresh(feeds)
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 10.dp, top = 14.dp, bottom = 6.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text("News", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, style = TextStyle(shadow = LabelShadow))
                Text(
                    when {
                        feeds.isEmpty() -> "No feeds yet"
                        loading -> "Loading"
                        else -> "${items.size} headlines"
                    },
                    color = Color(0xCCFFFFFF), fontSize = 12.sp
                )
            }
            if (feeds.isNotEmpty()) {
                HeaderButton(Icons.Rounded.Refresh, "Refresh") { scope.launch { SmartFeedStore.refresh(feeds) } }
            }
            HeaderButton(Icons.Rounded.Tune, "Feeds") { managing = true }
        }

        if (feeds.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp)
            ) {
                Icon(Icons.Rounded.RssFeed, null, tint = Color.White, modifier = Modifier.size(44.dp))
                Text(
                    "Add the feed of a news site or blog and its headlines show up here.",
                    color = Color(0xE6FFFFFF), fontSize = 14.sp, lineHeight = 19.sp,
                    style = TextStyle(shadow = LabelShadow),
                    modifier = Modifier.padding(top = 14.dp, bottom = 18.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x33FFFFFF))
                        .clickable { managing = true }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add a feed", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 90.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                val note = problem
                if (note != null) {
                    item(key = "problem") { Text(note, color = Color(0xFFFFB4A8), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp)) }
                }
                if (items.isEmpty() && !loading && note == null) {
                    item(key = "empty") {
                        Text("These feeds have no headlines right now.", color = Color(0xCCFFFFFF), fontSize = 13.sp, modifier = Modifier.padding(8.dp))
                    }
                }
                items(items, key = { it.link }) { item ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(tokens.glassSurface.copy(alpha = 0.72f))
                            .clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }.onFailure { vm.showToast("No browser found") }
                            }
                            .padding(horizontal = 16.dp, vertical = 13.dp)
                    ) {
                        Column {
                            Text(
                                item.source + if (item.time > 0L) {
                                    "  •  " + DateUtils.getRelativeTimeSpanString(item.time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
                                } else "",
                                color = tokens.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                item.title, color = tokens.textPrimary, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold,
                                maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp)
                            )
                            if (item.summary.isNotBlank()) {
                                Text(
                                    item.summary, color = tokens.textSecondary, fontSize = 12.sp, lineHeight = 16.sp,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (managing) SmartFeedsDialog(vm, settings) { managing = false }
}

package com.omnihome.launcher.services

import android.app.Notification
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.omnihome.launcher.data.model.NotificationActionItem
import com.omnihome.launcher.data.model.MediaPlaybackState
import com.omnihome.launcher.data.model.NotificationPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Feeds notification badges, inline notification previews with reply,
 * and the now-playing state used by the island, control center and widgets.
 */
class OmniNotificationListenerService : NotificationListenerService() {

    private var sessionListener: MediaSessionManager.OnActiveSessionsChangedListener? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publishMedia()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publishMedia()
        override fun onSessionDestroyed() = refreshMediaControllers()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        _connected.value = true
        refreshActiveNotifications()
        runCatching {
            val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val comp = ComponentName(this, OmniNotificationListenerService::class.java)
            val l = MediaSessionManager.OnActiveSessionsChangedListener { refreshMediaControllers() }
            msm.addOnActiveSessionsChangedListener(l, comp)
            sessionListener = l
        }
        refreshMediaControllers()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        runCatching {
            val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            sessionListener?.let { msm.removeOnActiveSessionsChangedListener(it) }
        }
        sessionListener = null
        if (instance === this) instance = null
        _connected.value = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshActiveNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshActiveNotifications()
    }

    private fun refreshActiveNotifications() {
        val list = runCatching { activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
        val pm = packageManager
        val previews = mutableListOf<NotificationPreview>()
        val badges = mutableMapOf<String, Int>()
        val cache = HashMap<String, StatusBarNotification>()
        val actCache = HashMap<String, Notification.Action>()

        for (sbn in list) {
            if (sbn.isOngoing) continue
            val pkg = sbn.packageName ?: continue
            if (pkg == packageName) continue
            val n = sbn.notification ?: continue
            // group summaries would double count
            if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) continue
            badges[pkg] = (badges[pkg] ?: 0) + 1
            val extras = n.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            val canReply = n.actions?.any { it.remoteInputs?.isNotEmpty() == true } == true
            val appName = runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg)

            val actionItems = ArrayList<NotificationActionItem>()
            n.actions?.forEachIndexed { idx, act ->
                val actTitle = act.title?.toString()?.trim().orEmpty()
                if (act.remoteInputs.isNullOrEmpty() && actTitle.isNotBlank() && act.actionIntent != null) {
                    val actId = "${sbn.key}#$idx"
                    actCache[actId] = act
                    actionItems.add(NotificationActionItem(title = actTitle, actionId = actId))
                }
            }
            val avatarImg = extractAvatar(n)

            if (title.isNotBlank() || text.isNotBlank()) {
                previews.add(
                    NotificationPreview(
                        packageName = pkg,
                        appName = appName,
                        title = title,
                        text = text,
                        timestampMillis = sbn.postTime,
                        canReply = canReply,
                        key = sbn.key,
                        actions = actionItems.take(3),
                        avatar = avatarImg
                    )
                )
            }
            cache[sbn.key] = sbn
        }

        sbnCache = cache
        actionCache = actCache
        _badgeCounts.value = badges
        _notifications.value = previews.sortedByDescending { it.timestampMillis }
    }

    private fun extractAvatar(n: Notification): ImageBitmap? = runCatching {
        val largeIcon = n.getLargeIcon() ?: return@runCatching null
        val drawable = largeIcon.loadDrawable(this) ?: return@runCatching null
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(Canvas(bmp))
        bmp.asImageBitmap()
    }.getOrNull()

    fun refreshMediaControllers() {
        runCatching {
            val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
            val comp = ComponentName(this, OmniNotificationListenerService::class.java)
            val controllers = msm.getActiveSessions(comp)
            val active = controllers.firstOrNull {
                it.playbackState?.state == PlaybackState.STATE_PLAYING
            } ?: controllers.firstOrNull()

            if (activeController?.sessionToken != active?.sessionToken) {
                runCatching { activeController?.unregisterCallback(controllerCallback) }
                activeController = active
                runCatching { active?.registerCallback(controllerCallback) }
            }
            publishMedia()
        }
    }

    private fun publishMedia() {
        val active = activeController
        if (active == null) {
            _mediaState.value = MediaPlaybackState()
            return
        }
        val meta = active.metadata
        val pb = active.playbackState
        val art: Bitmap? = runCatching {
            meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        }.getOrNull()
        _mediaState.value = MediaPlaybackState(
            isPlaying = pb?.state == PlaybackState.STATE_PLAYING,
            hasSession = true,
            title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
                ?: "Media",
            artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: "",
            packageName = active.packageName,
            positionMs = pb?.position ?: 0L,
            durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L,
            artwork = runCatching { art?.asImageBitmap() }.getOrNull()
        )
    }

    companion object {
        private var instance: OmniNotificationListenerService? = null
        private var sbnCache: Map<String, StatusBarNotification> = emptyMap()
        private var actionCache: Map<String, Notification.Action> = emptyMap()
        private var activeController: MediaController? = null

        private val _connected = MutableStateFlow(false)
        val connected: StateFlow<Boolean> = _connected.asStateFlow()

        private val _badgeCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
        val badgeCounts: StateFlow<Map<String, Int>> = _badgeCounts.asStateFlow()

        private val _notifications = MutableStateFlow<List<NotificationPreview>>(emptyList())
        val notifications: StateFlow<List<NotificationPreview>> = _notifications.asStateFlow()

        private val _mediaState = MutableStateFlow(MediaPlaybackState())
        val mediaState: StateFlow<MediaPlaybackState> = _mediaState.asStateFlow()

        fun isConnected(): Boolean = instance != null

        fun dismissNotification(key: String) {
            runCatching { instance?.cancelNotification(key) }
        }

        /** Runs the notification's own tap action, e.g. opens the chat. */
        fun openNotification(key: String): Boolean {
            val sbn = sbnCache[key] ?: return false
            return runCatching {
                sbn.notification.contentIntent?.send() ?: return false
                if ((sbn.notification.flags and Notification.FLAG_AUTO_CANCEL) != 0) {
                    instance?.cancelNotification(key)
                }
                true
            }.getOrDefault(false)
        }

        fun sendInlineReply(key: String, replyText: String): Boolean {
            val sbn = sbnCache[key] ?: return false
            val action = sbn.notification.actions?.firstOrNull { it.remoteInputs?.isNotEmpty() == true } ?: return false
            val inputs = action.remoteInputs
            return runCatching {
                val intent = Intent()
                val bundle = Bundle()
                inputs.forEach { bundle.putCharSequence(it.resultKey, replyText) }
                RemoteInput.addResultsToIntent(inputs, intent, bundle)
                action.actionIntent.send(instance, 0, intent)
                true
            }.getOrDefault(false)
        }

        fun triggerNotificationAction(actionId: String): Boolean {
            val act = actionCache[actionId] ?: return false
            return runCatching {
                act.actionIntent.send()
                true
            }.getOrDefault(false)
        }

        fun togglePlayPause() {
            val ctrl = activeController ?: return
            val playing = ctrl.playbackState?.state == PlaybackState.STATE_PLAYING
            runCatching { if (playing) ctrl.transportControls.pause() else ctrl.transportControls.play() }
        }

        fun skipNext() {
            runCatching { activeController?.transportControls?.skipToNext() }
        }

        fun skipPrevious() {
            runCatching { activeController?.transportControls?.skipToPrevious() }
        }

        fun seekTo(positionMs: Long) {
            runCatching { activeController?.transportControls?.seekTo(positionMs) }
        }
    }
}

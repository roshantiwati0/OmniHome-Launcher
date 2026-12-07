package com.omnihome.launcher.services

import android.app.Notification
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.omnihome.launcher.data.model.MediaPlaybackState
import com.omnihome.launcher.data.model.NotificationPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Powers three OmniHome features simultaneously:
 * 1. Nova-style numeric & dot unread badges
 * 2. Niagara-style inline notification previews + direct inline reply
 * 3. iOS Dynamic Island live alerts & active media playback controls
 */
class OmniNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        refreshActiveNotifications()
        refreshMediaControllers()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (instance === this) instance = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshActiveNotifications()
        refreshMediaControllers()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshActiveNotifications()
        refreshMediaControllers()
    }

    private fun refreshActiveNotifications() {
        val list = runCatching { activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
        val pm = packageManager
        val previews = mutableListOf<NotificationPreview>()
        val badges = mutableMapOf<String, Int>()

        for (sbn in list) {
            if (sbn.isOngoing) continue
            val pkg = sbn.packageName ?: continue
            badges[pkg] = (badges[pkg] ?: 0) + 1
            val extras = sbn.notification.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            val canReply = sbn.notification.actions?.any { it.remoteInputs?.isNotEmpty() == true } == true
            val appName = runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg)

            if (title.isNotBlank() || text.isNotBlank()) {
                previews.add(
                    NotificationPreview(
                        packageName = pkg,
                        appName = appName,
                        title = title,
                        text = text,
                        timestampMillis = sbn.postTime,
                        canReply = canReply,
                        key = sbn.key
                    )
                )
            }
            sbnCache[sbn.key] = sbn
        }

        _badgeCounts.value = badges
        _notifications.value = previews.sortedByDescending { it.timestampMillis }
    }

    fun refreshMediaControllers() {
        runCatching {
            val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
            val comp = ComponentName(this, OmniNotificationListenerService::class.java)
            val controllers = msm.getActiveSessions(comp)
            val active = controllers.firstOrNull {
                it.playbackState?.state == PlaybackState.STATE_PLAYING
            } ?: controllers.firstOrNull()

            activeController = active
            if (active == null) {
                _mediaState.value = MediaPlaybackState()
                return
            }
            val meta = active.metadata
            val pb = active.playbackState
            _mediaState.value = MediaPlaybackState(
                isPlaying = pb?.state == PlaybackState.STATE_PLAYING,
                title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Playing Media",
                artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: active.packageName,
                packageName = active.packageName,
                positionMs = pb?.position ?: 0L,
                durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(1L) ?: 100L
            )
        }
    }

    companion object {
        private var instance: OmniNotificationListenerService? = null
        private val sbnCache = mutableMapOf<String, StatusBarNotification>()
        private var activeController: MediaController? = null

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

        fun sendInlineReply(key: String, replyText: String): Boolean {
            val sbn = sbnCache[key] ?: return false
            val action = sbn.notification.actions?.firstOrNull { it.remoteInputs?.isNotEmpty() == true } ?: return false
            val remoteInput = action.remoteInputs.first()
            return runCatching {
                val intent = Intent()
                val bundle = Bundle().apply { putCharSequence(remoteInput.resultKey, replyText) }
                RemoteInput.addResultsToIntent(arrayOf(remoteInput), intent, bundle)
                action.actionIntent.send(instance, 0, intent)
                true
            }.getOrDefault(false)
        }

        fun togglePlayPause() {
            val ctrl = activeController ?: return
            val playing = ctrl.playbackState?.state == PlaybackState.STATE_PLAYING
            if (playing) ctrl.transportControls.pause() else ctrl.transportControls.play()
            instance?.refreshMediaControllers()
        }

        fun skipNext() {
            activeController?.transportControls?.skipToNext()
            instance?.refreshMediaControllers()
        }

        fun skipPrevious() {
            activeController?.transportControls?.skipToPrevious()
            instance?.refreshMediaControllers()
        }
    }
}

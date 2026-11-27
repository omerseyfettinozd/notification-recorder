package com.omer.bildirimkaydedici.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.omer.bildirimkaydedici.data.media.NotificationMediaStore
import com.omer.bildirimkaydedici.data.repo.NotificationRepository
import com.omer.bildirimkaydedici.domain.NotificationExtractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

class NotificationCatchService : NotificationListenerService() {

    private val tag = "NotifCatchService"
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()
    private lateinit var repository: NotificationRepository
    private lateinit var mediaStore: NotificationMediaStore

    override fun onCreate() {
        super.onCreate()
        repository = NotificationRepository(applicationContext)
        mediaStore = NotificationMediaStore(applicationContext)
        ListenerHealthController.ensureWatchdogScheduled(applicationContext)
        Log.d(tag, "Service created")
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        ListenerHealthController.onConnected(applicationContext)
        Log.d(tag, "Listener connected")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isConnected.value = false
        Log.d(tag, "Listener disconnected")
        ListenerHealthController.onUnexpectedDisconnect(applicationContext, "onListenerDisconnected")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        val statusBarNotif = sbn ?: return
        val pkg = statusBarNotif.packageName ?: return
        val notif = statusBarNotif.notification ?: return
        val isDiagnostic = notif.channelId == DIAGNOSTIC_CHANNEL_ID
        val isSummary = (notif.flags and Notification.FLAG_GROUP_SUMMARY) != 0

        notif.contentIntent?.let { pendingIntent ->
            val key = statusBarNotif.key
            if (!key.isNullOrBlank()) {
                cacheContentIntent(key, pendingIntent)
            }
        }

        // Check live sibling notifications synchronously before dispatching async IO
        val hasActiveGroupChildren = if (isSummary) {
            runCatching { activeNotifications }.getOrNull()?.any { sibling ->
                sibling.packageName == pkg &&
                    (sibling.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0 &&
                    (statusBarNotif.groupKey == null || sibling.groupKey == statusBarNotif.groupKey)
            } == true
        } else {
            false
        }

        serviceScope.launch {
            if (!isDiagnostic && !repository.shouldRecordPackage(pkg)) {
                return@launch
            }
            // Grab media streams immediately while transient URI grants are fresh,
            // then serialize DB writes so concurrent chats/groups never race.
            val mediaSnapshot = mediaStore.captureFromNotification(statusBarNotif)
            val extracted = NotificationExtractor.extractFromStatusBarNotification(
                sbn = statusBarNotif,
                mediaSnapshot = mediaSnapshot,
                hasActiveGroupChildren = hasActiveGroupChildren
            ) ?: return@launch

            writeMutex.withLock {
                repository.saveExtractedNotification(extracted)
            }
            Log.d(
                tag,
                "Saved [${extracted.styleType}] pkg=$pkg conv=${extracted.conversationTitle} msgs=${extracted.messages.size} media=${extracted.mediaPaths.size} viewOnce=${extracted.isViewOnce}"
            )
        }
    }

    override fun onNotificationRemoved(
        sbn: StatusBarNotification?,
        rankingMap: RankingMap?,
        reason: Int
    ) {
        super.onNotificationRemoved(sbn, rankingMap, reason)
        val statusBarNotif = sbn ?: return
        val key = statusBarNotif.key ?: return
        val removedTime = System.currentTimeMillis()

        serviceScope.launch {
            writeMutex.withLock {
                repository.markNotificationRemoved(
                    notificationKey = key,
                    reason = reason,
                    removedTime = removedTime
                )
            }
        }
    }

    override fun onDestroy() {
        val wasConnected = _isConnected.value
        _isConnected.value = false
        serviceScope.cancel()
        if (wasConnected || ListenerHealthController.isListenerPermissionGranted(applicationContext)) {
            ListenerHealthController.onUnexpectedDisconnect(applicationContext, "onDestroy")
        }
        super.onDestroy()
    }

    companion object {
        const val DIAGNOSTIC_CHANNEL_ID = "diagnostic_test"

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val contentIntentCache = ConcurrentHashMap<String, PendingIntent>()

        internal fun cacheContentIntent(notificationKey: String, intent: PendingIntent) {
            if (contentIntentCache.size > 200) {
                val firstKey = contentIntentCache.keys().nextElement()
                contentIntentCache.remove(firstKey)
            }
            contentIntentCache[notificationKey] = intent
        }

        fun getContentIntent(notificationKey: String): PendingIntent? =
            contentIntentCache[notificationKey]

        fun requestRebind(context: Context, manual: Boolean = false) {
            ListenerHealthController.triggerHealAsync(
                context = context,
                reason = if (manual) "manual_rebind" else "requestRebind",
                manual = manual
            )
        }
    }
}

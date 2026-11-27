package com.omer.bildirimkaydedici.service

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

class NotificationCatchService : NotificationListenerService() {

    private val tag = "NotifCatchService"
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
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
        val isDiagnostic = statusBarNotif.notification?.channelId == DIAGNOSTIC_CHANNEL_ID

        serviceScope.launch {
            if (!isDiagnostic && !repository.shouldRecordPackage(pkg)) {
                return@launch
            }
            val mediaSnapshot = mediaStore.captureFromNotification(statusBarNotif)
            val extracted = NotificationExtractor.extractFromStatusBarNotification(
                statusBarNotif,
                mediaSnapshot
            ) ?: return@launch

            repository.saveExtractedNotification(extracted)
            Log.d(
                tag,
                "Saved [${extracted.styleType}] pkg=$pkg msgs=${extracted.messages.size} media=${extracted.mediaPaths.size} viewOnce=${extracted.isViewOnce} title=${extracted.title}"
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
            repository.markNotificationRemoved(
                notificationKey = key,
                reason = reason,
                removedTime = removedTime
            )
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

        fun requestRebind(context: Context, manual: Boolean = false) {
            ListenerHealthController.triggerHealAsync(
                context = context,
                reason = if (manual) "manual_rebind" else "requestRebind",
                manual = manual
            )
        }
    }
}

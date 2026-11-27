package com.omer.bildirimkaydedici.service

import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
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

    override fun onCreate() {
        super.onCreate()
        repository = NotificationRepository(applicationContext)
        Log.d(tag, "Service created")
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        Log.d(tag, "Listener connected")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isConnected.value = false
        Log.d(tag, "Listener disconnected")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        val statusBarNotif = sbn ?: return
        val pkg = statusBarNotif.packageName ?: return

        val extracted = NotificationExtractor.extractFromStatusBarNotification(statusBarNotif) ?: return
        val isDiagnostic = statusBarNotif.notification?.channelId == DIAGNOSTIC_CHANNEL_ID

        serviceScope.launch {
            if (!isDiagnostic && !repository.shouldRecordPackage(pkg)) {
                return@launch
            }
            repository.saveExtractedNotification(extracted)
            Log.d(
                tag,
                "Saved [${extracted.styleType}] pkg=$pkg msgs=${extracted.messages.size} title=${extracted.title}"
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
        _isConnected.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val DIAGNOSTIC_CHANNEL_ID = "diagnostic_test"

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun requestRebind(context: Context) {
            runCatching {
                val cn = ComponentName(context, NotificationCatchService::class.java)
                NotificationListenerService.requestRebind(cn)
            }
        }
    }
}

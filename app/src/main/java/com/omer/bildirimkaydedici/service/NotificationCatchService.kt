package com.omer.bildirimkaydedici.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.omer.bildirimkaydedici.room.AppDatabase
import com.omer.bildirimkaydedici.room.NotificationEntity
import com.omer.bildirimkaydedici.util.NotificationParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class NotificationCatchService : NotificationListenerService() {

    private val tag = "NotifCatchService"
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var database: AppDatabase

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getDatabase(applicationContext)
        Log.d(tag, "Service Created")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        val statusBarNotif = sbn ?: return
        val notification = statusBarNotif.notification ?: return
        val extras = notification.extras ?: return

        val isSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()

        val parsed = NotificationParser.parse(
            packageName = statusBarNotif.packageName,
            title = title,
            text = text,
            bigText = bigText,
            postTime = statusBarNotif.postTime,
            isGroupSummary = isSummary
        ) ?: return

        serviceScope.launch {
            val dao = database.notificationDao()
            val latest = dao.getLatestNotification()
            if (NotificationParser.isDuplicate(latest, parsed)) {
                return@launch
            }
            dao.insert(
                NotificationEntity(
                    packageName = parsed.packageName,
                    title = parsed.title,
                    text = parsed.text,
                    postTime = parsed.postTime
                )
            )
            Log.d(tag, "Saved Notification - Pkg: ${parsed.packageName}, Title: ${parsed.title}")
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}

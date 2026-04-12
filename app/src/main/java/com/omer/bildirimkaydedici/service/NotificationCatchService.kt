package com.omer.bildirimkaydedici.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.omer.bildirimkaydedici.room.AppDatabase
import com.omer.bildirimkaydedici.room.NotificationEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationCatchService : NotificationListenerService() {

    private val TAG = "NotifCatchService"
    private lateinit var database: AppDatabase

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getDatabase(applicationContext)
        Log.d(TAG, "Service Created")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        
        sbn?.let {
            val packageName = it.packageName
            val notification = it.notification
            val extras = notification.extras

            val title = extras.getString("android.title")
            val text = extras.getCharSequence("android.text")?.toString()

            // Filtreleme örneği: Sadece belirli mesajlar veya hepsi
            if (title != null && text != null) {
                // Ignore "Checking for new messages" stuff from Whatsapp usually marked as summary
                if (text == "Checking for new messages" || text == "Yeni mesajlar kontrol ediliyor") {
                    return
                }
                
                val newNotif = NotificationEntity(
                    packageName = packageName,
                    title = title,
                    text = text,
                    postTime = it.postTime
                )

                CoroutineScope(Dispatchers.IO).launch {
                    database.notificationDao().insert(newNotif)
                }

                Log.d(TAG, "Saved Notification - Title: $title, Text: $text, Pkg: $packageName")
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        // Mesaj silindiğinde bir şey yapmamıza gerek yok
        // Çünkü biz o bildirimi gelir gelmez kendi veritabanımıza kaydettik
    }
}

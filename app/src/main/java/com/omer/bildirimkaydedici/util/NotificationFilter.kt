package com.omer.bildirimkaydedici.util

import com.omer.bildirimkaydedici.room.NotificationEntity
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object NotificationFilter {
    private val KNOWN_APPS = mapOf(
        "com.whatsapp" to "WhatsApp",
        "com.whatsapp.w4b" to "WhatsApp Business",
        "org.telegram.messenger" to "Telegram",
        "com.instagram.android" to "Instagram",
        "com.google.android.gm" to "Gmail",
        "com.android.mms" to "Mesajlar",
        "com.google.android.apps.messaging" to "Mesajlar",
        "com.twitter.android" to "X",
        "com.discord" to "Discord"
    )

    fun friendlyAppName(packageName: String): String {
        KNOWN_APPS[packageName]?.let { return it }
        val lastSegment = packageName.substringAfterLast('.').ifBlank { packageName }
        return lastSegment.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
        }
    }

    fun filter(
        items: List<NotificationEntity>,
        query: String,
        selectedPackage: String?
    ): List<NotificationEntity> {
        val cleanQuery = query.trim().lowercase(Locale.getDefault())
        return items.filter { item ->
            val matchesPkg = selectedPackage == null || item.packageName == selectedPackage
            if (!matchesPkg) return@filter false
            if (cleanQuery.isEmpty()) return@filter true

            val appName = friendlyAppName(item.packageName).lowercase(Locale.getDefault())
            val title = item.title?.lowercase(Locale.getDefault()).orEmpty()
            val text = item.text?.lowercase(Locale.getDefault()).orEmpty()
            val pkg = item.packageName.lowercase(Locale.getDefault())

            title.contains(cleanQuery) ||
                text.contains(cleanQuery) ||
                appName.contains(cleanQuery) ||
                pkg.contains(cleanQuery)
        }
    }

    fun countToday(items: List<NotificationEntity>, nowMs: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDay = cal.timeInMillis
        return items.count { it.postTime >= startOfDay }
    }

    fun exportAsJson(items: List<NotificationEntity>): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val arr = JSONArray()
        for (item in items) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("app", friendlyAppName(item.packageName))
                put("packageName", item.packageName)
                put("title", item.title ?: "")
                put("text", item.text ?: "")
                put("postTime", item.postTime)
                put("formattedTime", formatter.format(Date(item.postTime)))
            }
            arr.put(obj)
        }
        return arr.toString(2)
    }
}

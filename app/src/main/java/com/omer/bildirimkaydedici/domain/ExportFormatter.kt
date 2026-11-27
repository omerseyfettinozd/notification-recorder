package com.omer.bildirimkaydedici.domain

import com.omer.bildirimkaydedici.data.db.NotificationRecordEntity
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportFormatter {
    fun toJson(records: List<NotificationRecordEntity>): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val arr = JSONArray()
        for (item in records) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("appName", item.appName)
                put("packageName", item.packageName)
                put("styleType", item.styleType)
                put("conversationTitle", item.conversationTitle)
                put("senderName", item.senderName)
                put("title", item.title)
                put("body", item.body)
                put("messageCount", item.messageCount)
                put("isGroup", item.isGroup)
                put("isRemoved", item.isRemoved)
                put("removedReason", item.removedReason ?: "")
                put("recalledSummary", item.recalledSummary ?: "")
                put("isViewOnce", item.isViewOnce)
                put("mediaPaths", JSONArray(item.mediaPathsJson))
                put("postTime", item.postTime)
                put("formattedTime", formatter.format(Date(item.postTime)))
                put("messages", JSONArray(item.messagesJson))
            }
            arr.put(obj)
        }
        return arr.toString(2)
    }

    fun toCsv(records: List<NotificationRecordEntity>): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("id,formattedTime,appName,packageName,styleType,conversationTitle,senderName,title,body,messageCount,isRemoved,removedReason")
        for (item in records) {
            val row = listOf(
                item.id.toString(),
                formatter.format(Date(item.postTime)),
                item.appName,
                item.packageName,
                item.styleType,
                item.conversationTitle,
                item.senderName,
                item.title,
                item.body,
                item.messageCount.toString(),
                item.isRemoved.toString(),
                item.removedReason ?: ""
            ).joinToString(",") { escapeCsv(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }

    internal fun escapeCsv(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        if (!needsQuote) return value
        return "\"${value.replace("\"", "\"\"")}\""
    }
}

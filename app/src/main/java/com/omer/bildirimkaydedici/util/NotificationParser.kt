package com.omer.bildirimkaydedici.util

import com.omer.bildirimkaydedici.room.NotificationEntity

data class ParsedNotification(
    val packageName: String,
    val title: String,
    val text: String,
    val postTime: Long
)

object NotificationParser {
    private val IGNORED_TEXTS = setOf(
        "Checking for new messages",
        "Yeni mesajlar kontrol ediliyor",
        "WhatsApp Web is currently active",
        "WhatsApp Web şu anda etkin"
    )

    fun parse(
        packageName: String?,
        title: String?,
        text: String?,
        bigText: String?,
        postTime: Long,
        isGroupSummary: Boolean = false
    ): ParsedNotification? {
        if (packageName.isNullOrBlank() || isGroupSummary) return null
        val cleanTitle = title?.trim().orEmpty()
        val chosenText = bigText?.takeIf { it.isNotBlank() } ?: text
        val cleanText = chosenText?.trim().orEmpty()

        if (cleanTitle.isEmpty() || cleanText.isEmpty()) return null
        if (cleanText in IGNORED_TEXTS) return null

        return ParsedNotification(
            packageName = packageName,
            title = cleanTitle,
            text = cleanText,
            postTime = postTime
        )
    }

    fun isDuplicate(latest: NotificationEntity?, candidate: ParsedNotification, windowMs: Long = 3_000L): Boolean {
        if (latest == null) return false
        val sameContent = latest.packageName == candidate.packageName &&
            latest.title == candidate.title &&
            latest.text == candidate.text
        val withinWindow = kotlin.math.abs(candidate.postTime - latest.postTime) <= windowMs
        return sameContent && withinWindow
    }
}

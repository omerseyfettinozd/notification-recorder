package com.omer.bildirimkaydedici.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "contacts",
    indices = [
        Index(value = ["packageName", "isGroup", "normalizedName"], unique = true),
        Index(value = ["packageName"]),
        Index(value = ["lastActivityAt"])
    ]
)
data class ContactEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val packageName: String,
    val displayName: String,
    val normalizedName: String,
    val isGroup: Boolean,
    val stableKey: String? = null,
    val createdAt: Long,
    val lastActivityAt: Long
)

@Entity(
    tableName = "contact_aliases",
    indices = [
        Index(value = ["contactId"])
    ]
)
data class ContactAliasEntity(
    @PrimaryKey
    val aliasKey: String,
    val contactId: Long
)

@Entity(
    tableName = "notification_records",
    indices = [
        Index(value = ["packageName"]),
        Index(value = ["postTime"]),
        Index(value = ["notificationKey"]),
        Index(value = ["contactId"])
    ]
)
data class NotificationRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val notificationKey: String,
    val packageName: String,
    val appName: String,
    val conversationTitle: String,
    val senderName: String,
    val title: String,
    val body: String,
    val subText: String?,
    val bigText: String?,
    val styleType: String,
    val messageCount: Int,
    val messagesJson: String,
    val isGroup: Boolean,
    val postTime: Long,
    val isRemoved: Boolean = false,
    val isAppRecalled: Boolean = false,
    val removedReason: String? = null,
    val removedTime: Long? = null,
    val fingerprint: String,
    val mediaPathsJson: String = "[]",
    val isViewOnce: Boolean = false,
    val recalledSummary: String? = null,
    val contactId: Long? = null
)

@Entity(
    tableName = "chat_messages",
    indices = [
        Index(value = ["conversationKey"]),
        Index(value = ["packageName"]),
        Index(value = ["messageTimestamp"]),
        Index(value = ["uniqueFingerprint"], unique = true)
    ]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val notificationKey: String,
    val conversationKey: String,
    val conversationTitle: String,
    val packageName: String,
    val appName: String,
    val senderName: String,
    val body: String,
    val messageTimestamp: Long,
    val isGroup: Boolean,
    val isHistoric: Boolean,
    val isRecalled: Boolean = false,
    val uniqueFingerprint: String,
    val mediaPath: String? = null,
    val isViewOnce: Boolean = false
)

@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey
    val packageName: String,
    val appName: String,
    val isSelected: Boolean,
    val isSystemApp: Boolean
)

data class ConversationSummary(
    val conversationKey: String,
    val conversationTitle: String,
    val packageName: String,
    val appName: String,
    val isGroup: Boolean,
    val lastSender: String,
    val lastMessage: String,
    val lastTimestamp: Long,
    val messageCount: Int,
    val recalledCount: Int,
    val mediaCount: Int = 0,
    val contactId: Long? = null,
    val stableKey: String? = null
)

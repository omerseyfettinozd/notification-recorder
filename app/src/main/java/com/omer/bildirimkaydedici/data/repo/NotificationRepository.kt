package com.omer.bildirimkaydedici.data.repo

import android.content.Context
import android.content.pm.PackageManager
import com.omer.bildirimkaydedici.data.db.AppDatabase
import com.omer.bildirimkaydedici.data.db.AppRuleEntity
import com.omer.bildirimkaydedici.data.db.ChatMessageEntity
import com.omer.bildirimkaydedici.data.db.ConversationSummary
import com.omer.bildirimkaydedici.data.db.NotificationRecordEntity
import com.omer.bildirimkaydedici.data.prefs.MonitorPreferences
import com.omer.bildirimkaydedici.domain.AppFilterPolicy
import com.omer.bildirimkaydedici.domain.ExtractedMessage
import com.omer.bildirimkaydedici.domain.ExtractedNotification
import com.omer.bildirimkaydedici.domain.MonitorMode
import com.omer.bildirimkaydedici.domain.RemovalReason
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

class NotificationRepository(private val context: Context) {
    private val db = AppDatabase.getDatabase(context)
    private val recordDao = db.notificationRecordDao()
    private val chatDao = db.chatMessageDao()
    private val ruleDao = db.appRuleDao()
    private val prefs = MonitorPreferences.getInstance(context)

    fun observeAllRecords(): Flow<List<NotificationRecordEntity>> = recordDao.observeAll()

    fun observeConversations(): Flow<List<ConversationSummary>> = chatDao.observeConversations()

    fun observeConversationMessages(conversationKey: String): Flow<List<ChatMessageEntity>> =
        chatDao.observeMessagesForConversation(conversationKey)

    fun observeAppRules(): Flow<List<AppRuleEntity>> = ruleDao.observeAllRules()

    suspend fun shouldRecordPackage(packageName: String): Boolean {
        val mode = prefs.currentMonitorMode()
        val ignoreOwn = prefs.currentIgnoreOwn()
        val selected = ruleDao.getSelectedPackagesOnce().toSet()
        return AppFilterPolicy.shouldRecord(
            packageName = packageName,
            ownPackageName = context.packageName,
            mode = mode,
            selectedPackages = selected,
            ignoreOwnNotifications = ignoreOwn
        )
    }

    suspend fun saveExtractedNotification(extracted: ExtractedNotification) {
        val appName = resolveAppName(extracted.packageName)
        val fingerprint = extracted.recordFingerprint()
        val activeMatch = recordDao.getActiveByKey(extracted.notificationKey)
            ?: if (extracted.isGroupConversation) {
                recordDao.getActiveGroupByConversation(
                    extracted.packageName,
                    extracted.conversationTitle
                )
            } else {
                null
            }

        if (activeMatch != null) {
            val previousMsgs = deserializeMessages(activeMatch.messagesJson)
            val mergedMsgs = mergeMessages(
                packageName = extracted.packageName,
                conversationTitle = extracted.conversationTitle,
                existing = previousMsgs,
                incoming = extracted.messages
            )
            val mergedSummary = if (mergedMsgs.size == 1) {
                if (extracted.isGroupConversation) {
                    "${mergedMsgs.first().sender}: ${mergedMsgs.first().body}"
                } else {
                    mergedMsgs.first().body
                }
            } else {
                mergedMsgs.joinToString("\n") { "${it.sender}: ${it.body}" }
            }
            val latestMsg = mergedMsgs.lastOrNull()
            val recalledNow = activeMatch.isAppRecalled || extracted.isDeletedMarker
            recordDao.update(
                activeMatch.copy(
                    notificationKey = extracted.notificationKey,
                    appName = appName,
                    conversationTitle = extracted.conversationTitle,
                    senderName = latestMsg?.sender ?: extracted.senderName,
                    title = if (extracted.isGroupConversation) extracted.conversationTitle else extracted.title,
                    body = mergedSummary,
                    subText = extracted.subText ?: activeMatch.subText,
                    bigText = extracted.bigText ?: activeMatch.bigText,
                    styleType = extracted.styleType.name,
                    messageCount = mergedMsgs.size,
                    messagesJson = serializeMessages(mergedMsgs),
                    isGroup = extracted.isGroupConversation || activeMatch.isGroup,
                    isAppRecalled = recalledNow,
                    removedReason = if (recalledNow && activeMatch.removedReason == null) {
                        "Mesaj silindi veya geri çekildi"
                    } else {
                        activeMatch.removedReason
                    },
                    postTime = maxOf(activeMatch.postTime, extracted.postTime),
                    fingerprint = fingerprint
                )
            )
        } else {
            val latest = recordDao.getLatestForPackage(extracted.packageName)
            val isRecentDuplicate = latest != null &&
                latest.fingerprint == fingerprint &&
                abs(extracted.postTime - latest.postTime) <= 3_000L

            if (!isRecentDuplicate) {
                recordDao.insert(
                    NotificationRecordEntity(
                        notificationKey = extracted.notificationKey,
                        packageName = extracted.packageName,
                        appName = appName,
                        conversationTitle = extracted.conversationTitle,
                        senderName = extracted.senderName,
                        title = extracted.title,
                        body = extracted.summaryBody,
                        subText = extracted.subText,
                        bigText = extracted.bigText,
                        styleType = extracted.styleType.name,
                        messageCount = extracted.messages.size,
                        messagesJson = serializeMessages(extracted.messages),
                        isGroup = extracted.isGroupConversation,
                        isAppRecalled = extracted.isDeletedMarker,
                        removedReason = if (extracted.isDeletedMarker) "Mesaj silindi veya geri çekildi" else null,
                        postTime = extracted.postTime,
                        fingerprint = fingerprint
                    )
                )
            }
        }

        val convKey = extracted.conversationKey()
        val chatEntities = extracted.messages.map { msg ->
            ChatMessageEntity(
                notificationKey = extracted.notificationKey,
                conversationKey = convKey,
                conversationTitle = extracted.conversationTitle,
                packageName = extracted.packageName,
                appName = appName,
                senderName = msg.sender,
                body = msg.body,
                messageTimestamp = msg.timestamp,
                isGroup = extracted.isGroupConversation,
                isHistoric = msg.isHistoric,
                isRecalled = extracted.isDeletedMarker,
                uniqueFingerprint = msg.fingerprint(extracted.packageName, extracted.conversationTitle)
            )
        }
        if (chatEntities.isNotEmpty()) {
            chatDao.insertAllIgnore(chatEntities)
        }

        applyRetentionCleanup()
    }

    suspend fun markNotificationRemoved(notificationKey: String, reason: Int, removedTime: Long) {
        val label = RemovalReason.describe(reason)
        recordDao.markRemovedByKey(
            key = notificationKey,
            isAppRecalled = false,
            reason = label,
            removedTime = removedTime
        )
    }

    suspend fun deleteRecord(id: Long) {
        recordDao.deleteById(id)
    }

    suspend fun deleteConversation(conversationKey: String) {
        chatDao.deleteConversation(conversationKey)
    }

    suspend fun clearAll() {
        recordDao.deleteAll()
        chatDao.deleteAll()
    }

    suspend fun setAppSelected(packageName: String, appName: String, isSystemApp: Boolean, selected: Boolean) {
        ruleDao.upsert(
            AppRuleEntity(
                packageName = packageName,
                appName = appName,
                isSelected = selected,
                isSystemApp = isSystemApp
            )
        )
    }

    suspend fun setAllAppsSelected(selected: Boolean) {
        ruleDao.setAllSelected(selected)
    }

    suspend fun selectPopularMessagingApps() {
        ruleDao.setAllSelected(false)
        for (pkg in AppFilterPolicy.POPULAR_MESSAGING_PACKAGES) {
            ruleDao.setSelected(pkg, true)
        }
        prefs.setMonitorMode(MonitorMode.ALLOWLIST)
    }

    suspend fun excludePackageCleanly(packageName: String, appName: String) {
        if (prefs.currentMonitorMode() == MonitorMode.ALLOWLIST) {
            setAppSelected(packageName, appName, isSystemApp = false, selected = false)
        } else {
            if (prefs.currentMonitorMode() == MonitorMode.ALL) {
                ruleDao.setAllSelected(false)
                prefs.setMonitorMode(MonitorMode.BLOCKLIST)
            }
            setAppSelected(packageName, appName, isSystemApp = false, selected = true)
        }
    }

    suspend fun applyRetentionCleanup(): Int {
        val days = prefs.settings.value.retention.days
        if (days <= 0) return 0
        val cutoff = System.currentTimeMillis() - days * 86_400_000L
        val deletedRecords = recordDao.deleteOlderThan(cutoff)
        chatDao.deleteOlderThan(cutoff)
        return deletedRecords
    }

    fun resolveAppName(packageName: String): String {
        val pm = context.packageManager
        return try {
            val info = pm.getApplicationInfo(packageName, PackageManager.GET_META_DATA)
            pm.getApplicationLabel(info).toString().ifBlank { fallbackLabel(packageName) }
        } catch (_: Exception) {
            fallbackLabel(packageName)
        }
    }

    private fun fallbackLabel(packageName: String): String {
        return when (packageName) {
            "com.whatsapp" -> "WhatsApp"
            "com.whatsapp.w4b" -> "WhatsApp Business"
            "org.telegram.messenger" -> "Telegram"
            "com.instagram.android" -> "Instagram"
            else -> packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }

    companion object {
        fun mergeMessages(
            packageName: String,
            conversationTitle: String,
            existing: List<ExtractedMessage>,
            incoming: List<ExtractedMessage>
        ): List<ExtractedMessage> {
            val seen = LinkedHashMap<String, ExtractedMessage>()
            for (m in existing) {
                seen[m.fingerprint(packageName, conversationTitle)] = m
            }
            for (m in incoming) {
                val fp = m.fingerprint(packageName, conversationTitle)
                seen.putIfAbsent(fp, m)
            }
            return seen.values.sortedBy { it.timestamp }
        }

        fun serializeMessages(messages: List<ExtractedMessage>): String {
            val arr = JSONArray()
            for (m in messages) {
                arr.put(
                    JSONObject().apply {
                        put("sender", m.sender)
                        put("body", m.body)
                        put("timestamp", m.timestamp)
                        put("isHistoric", m.isHistoric)
                    }
                )
            }
            return arr.toString()
        }

        fun deserializeMessages(json: String): List<ExtractedMessage> {
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).mapNotNull { idx ->
                    val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                    ExtractedMessage(
                        sender = obj.optString("sender", ""),
                        body = obj.optString("body", ""),
                        timestamp = obj.optLong("timestamp", 0L),
                        isHistoric = obj.optBoolean("isHistoric", false)
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

package com.omer.bildirimkaydedici.data.repo

import android.content.Context
import android.content.pm.PackageManager
import com.omer.bildirimkaydedici.data.db.AppDatabase
import com.omer.bildirimkaydedici.data.db.AppRuleEntity
import com.omer.bildirimkaydedici.data.db.ChatMessageEntity
import com.omer.bildirimkaydedici.data.db.ConversationSummary
import com.omer.bildirimkaydedici.data.db.NotificationRecordEntity
import com.omer.bildirimkaydedici.data.media.NotificationMediaStore
import com.omer.bildirimkaydedici.data.prefs.MonitorPreferences
import com.omer.bildirimkaydedici.domain.AppFilterPolicy
import com.omer.bildirimkaydedici.domain.ExtractedMessage
import com.omer.bildirimkaydedici.domain.ExtractedNotification
import com.omer.bildirimkaydedici.domain.MonitorMode
import com.omer.bildirimkaydedici.domain.NotificationExtractor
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
        val convKey = extracted.conversationKey()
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
            val missingOriginals = if (extracted.isDeletedMarker) {
                findDeletedOriginalsFromActiveDiff(
                    packageName = extracted.packageName,
                    conversationTitle = extracted.conversationTitle,
                    existing = previousMsgs,
                    incoming = extracted.messages
                )
            } else {
                emptyList()
            }

            val missingFingerprints = missingOriginals
                .map { it.fingerprint(extracted.packageName, extracted.conversationTitle) }
                .toSet()

            val markedPrevious = previousMsgs.map { prev ->
                val fp = prev.fingerprint(extracted.packageName, extracted.conversationTitle)
                if (fp in missingFingerprints) prev.copy(isDeleted = true) else prev
            }

            for (fp in missingFingerprints) {
                chatDao.markRecalledByFingerprint(fp)
            }

            val fallbackRecalledNote = if (extracted.isDeletedMarker && missingOriginals.isEmpty()) {
                findAndMarkRecentChatDeletion(convKey, extracted)
            } else {
                null
            }

            val recalledNote = buildRecalledSummary(missingOriginals)
                ?: fallbackRecalledNote
                ?: activeMatch.recalledSummary

            val mergedMsgs = mergeMessages(
                packageName = extracted.packageName,
                conversationTitle = extracted.conversationTitle,
                existing = markedPrevious,
                incoming = extracted.messages
            )
            val mergedMediaPaths = (
                deserializeMediaPaths(activeMatch.mediaPathsJson) +
                    extracted.mediaPaths +
                    mergedMsgs.mapNotNull { it.mediaPath }
                ).distinct()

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
            val viewOnceNow = activeMatch.isViewOnce || extracted.isViewOnce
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
                    removedReason = when {
                        recalledNote != null -> recalledNote
                        recalledNow && activeMatch.removedReason == null -> "Mesaj silindi veya geri çekildi"
                        else -> activeMatch.removedReason
                    },
                    postTime = maxOf(activeMatch.postTime, extracted.postTime),
                    fingerprint = fingerprint,
                    mediaPathsJson = serializeMediaPaths(mergedMediaPaths),
                    isViewOnce = viewOnceNow,
                    recalledSummary = recalledNote
                )
            )
        } else {
            val fallbackRecalledNote = if (extracted.isDeletedMarker) {
                findAndMarkRecentChatDeletion(convKey, extracted)
            } else {
                null
            }
            val allMedia = (
                extracted.mediaPaths +
                    extracted.messages.mapNotNull { it.mediaPath }
                ).distinct()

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
                        removedReason = when {
                            fallbackRecalledNote != null -> fallbackRecalledNote
                            extracted.isDeletedMarker -> "Mesaj silindi veya geri çekildi"
                            else -> null
                        },
                        postTime = extracted.postTime,
                        fingerprint = fingerprint,
                        mediaPathsJson = serializeMediaPaths(allMedia),
                        isViewOnce = extracted.isViewOnce,
                        recalledSummary = fallbackRecalledNote
                    )
                )
            }
        }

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
                isRecalled = msg.isDeleted || extracted.isDeletedMarker,
                uniqueFingerprint = msg.fingerprint(extracted.packageName, extracted.conversationTitle),
                mediaPath = msg.mediaPath,
                isViewOnce = msg.isViewOnce || extracted.isViewOnce
            )
        }
        if (chatEntities.isNotEmpty()) {
            chatDao.insertAllIgnore(chatEntities)
        }

        applyRetentionCleanup()
    }

    private suspend fun findAndMarkRecentChatDeletion(
        conversationKey: String,
        extracted: ExtractedNotification
    ): String? {
        val deletedSenders = extracted.messages
            .filter { it.isDeleted || NotificationExtractor.isDeletedText(it.body) }
            .map { it.sender.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

        val recent = chatDao.getRecentNonRecalledForConversation(conversationKey)
            .filter { !NotificationExtractor.isDeletedText(it.body) }
        if (recent.isEmpty()) return null

        val matched = recent.firstOrNull { candidate ->
            candidate.senderName.trim() in deletedSenders
        } ?: if (!extracted.isGroupConversation) recent.first() else null

        matched ?: return null
        chatDao.markRecalledById(matched.id)
        val preview = if (!matched.mediaPath.isNullOrBlank() && matched.body == "[Fotoğraf]") {
            "[Fotoğraf]"
        } else {
            "\"${matched.body}\""
        }
        return "Silinmeden önce (${matched.senderName}): $preview"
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
        cleanupUnusedMediaFiles()
    }

    suspend fun deleteConversation(conversationKey: String) {
        chatDao.deleteConversation(conversationKey)
        cleanupUnusedMediaFiles()
    }

    suspend fun clearAll() {
        recordDao.deleteAll()
        chatDao.deleteAll()
        NotificationMediaStore(context).cleanupOrphanFiles(emptySet())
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
        if (deletedRecords > 0) {
            cleanupUnusedMediaFiles()
        }
        return deletedRecords
    }

    private suspend fun cleanupUnusedMediaFiles() {
        val referenced = linkedSetOf<String>()
        for (json in recordDao.getAllMediaPathsJson()) {
            referenced.addAll(deserializeMediaPaths(json))
        }
        referenced.addAll(chatDao.getAllMediaPaths())
        NotificationMediaStore(context).cleanupOrphanFiles(referenced)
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
        fun findDeletedOriginalsFromActiveDiff(
            packageName: String,
            conversationTitle: String,
            existing: List<ExtractedMessage>,
            incoming: List<ExtractedMessage>
        ): List<ExtractedMessage> {
            val survivingFps = incoming
                .filterNot { it.isDeleted || NotificationExtractor.isDeletedText(it.body) }
                .map { it.fingerprint(packageName, conversationTitle) }
                .toSet()

            val deletedSenders = incoming
                .filter { it.isDeleted || NotificationExtractor.isDeletedText(it.body) }
                .map { it.sender.trim() }
                .filter { it.isNotEmpty() }
                .toSet()

            val missing = existing.filter { prev ->
                !prev.isDeleted &&
                    !NotificationExtractor.isDeletedText(prev.body) &&
                    prev.fingerprint(packageName, conversationTitle) !in survivingFps
            }
            if (missing.isEmpty()) return emptyList()

            val sameSender = missing.filter { it.sender.trim() in deletedSenders }
            return sameSender.ifEmpty { missing }
        }

        fun buildRecalledSummary(originals: List<ExtractedMessage>): String? {
            if (originals.isEmpty()) return null
            val rendered = originals.joinToString(" | ") { msg ->
                val content = if (!msg.mediaPath.isNullOrBlank() && msg.body == "[Fotoğraf]") {
                    "[Fotoğraf]"
                } else {
                    "\"${msg.body}\""
                }
                "${msg.sender}: $content"
            }
            return "Silinen içerik: $rendered"
        }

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
                val prev = seen[fp]
                if (prev == null) {
                    seen[fp] = m
                } else {
                    seen[fp] = prev.copy(
                        mediaPath = prev.mediaPath ?: m.mediaPath,
                        mediaMimeType = prev.mediaMimeType ?: m.mediaMimeType,
                        isViewOnce = prev.isViewOnce || m.isViewOnce,
                        isDeleted = prev.isDeleted || m.isDeleted
                    )
                }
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
                        if (!m.mediaPath.isNullOrBlank()) put("mediaPath", m.mediaPath)
                        if (!m.mediaMimeType.isNullOrBlank()) put("mediaMimeType", m.mediaMimeType)
                        if (m.isViewOnce) put("isViewOnce", true)
                        if (m.isDeleted) put("isDeleted", true)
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
                        isHistoric = obj.optBoolean("isHistoric", false),
                        mediaPath = obj.optString("mediaPath", "").takeIf { it.isNotBlank() },
                        mediaMimeType = obj.optString("mediaMimeType", "").takeIf { it.isNotBlank() },
                        isViewOnce = obj.optBoolean("isViewOnce", false),
                        isDeleted = obj.optBoolean("isDeleted", false)
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun serializeMediaPaths(paths: List<String>): String {
            val arr = JSONArray()
            paths.distinct().forEach { path ->
                if (path.isNotBlank()) arr.put(path)
            }
            return arr.toString()
        }

        fun deserializeMediaPaths(json: String?): List<String> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                (0 until arr.length())
                    .mapNotNull { arr.optString(it, "").takeIf { p -> p.isNotBlank() } }
                    .distinct()
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

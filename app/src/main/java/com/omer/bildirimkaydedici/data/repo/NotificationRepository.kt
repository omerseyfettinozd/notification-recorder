package com.omer.bildirimkaydedici.data.repo

import android.content.Context
import android.content.pm.PackageManager
import androidx.room.withTransaction
import com.omer.bildirimkaydedici.data.db.AppDatabase
import com.omer.bildirimkaydedici.data.db.AppRuleEntity
import com.omer.bildirimkaydedici.data.db.ChatMessageEntity
import com.omer.bildirimkaydedici.data.db.ContactAliasEntity
import com.omer.bildirimkaydedici.data.db.ContactDao
import com.omer.bildirimkaydedici.data.db.ContactEntity
import com.omer.bildirimkaydedici.data.db.ConversationSummary
import com.omer.bildirimkaydedici.data.db.NotificationRecordEntity
import com.omer.bildirimkaydedici.data.media.NotificationMediaStore
import com.omer.bildirimkaydedici.data.prefs.MonitorPreferences
import com.omer.bildirimkaydedici.domain.AppFilterPolicy
import com.omer.bildirimkaydedici.domain.ContactRecord
import com.omer.bildirimkaydedici.domain.ContactResolveRequest
import com.omer.bildirimkaydedici.domain.ContactResolver
import com.omer.bildirimkaydedici.domain.ContactStore
import com.omer.bildirimkaydedici.domain.ExtractedMessage
import com.omer.bildirimkaydedici.domain.ExtractedNotification
import com.omer.bildirimkaydedici.domain.MonitorMode
import com.omer.bildirimkaydedici.domain.NotificationExtractor
import com.omer.bildirimkaydedici.domain.NotificationStyleType
import com.omer.bildirimkaydedici.domain.RemovalReason
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

class NotificationRepository(private val context: Context) {
    private val db = AppDatabase.getDatabase(context)
    private val contactDao = db.contactDao()
    private val recordDao = db.notificationRecordDao()
    private val chatDao = db.chatMessageDao()
    private val ruleDao = db.appRuleDao()
    private val prefs = MonitorPreferences.getInstance(context)
    private val contactResolver = ContactResolver(RoomContactStore(contactDao))

    fun observeAllRecords(): Flow<List<NotificationRecordEntity>> = recordDao.observeAll()

    fun observeConversations(): Flow<List<ConversationSummary>> = chatDao.observeConversations()

    fun observeAllContacts(): Flow<List<ContactEntity>> = contactDao.observeAllContacts()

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

        // Multi-chat summary notifications (e.g. title "WhatsApp" with lines "Mehmet: ..." and "Au: Ali: ...")
        // never create a bogus "WhatsApp" conversation; distribute lines to their real contacts/groups.
        if (isMultiChatSummary(extracted, appName)) {
            val rawLines = extracted.rawTextLines.ifEmpty {
                extracted.summaryBody.lines().map { it.trim() }.filter { it.isNotEmpty() }
            }
            val distributed = contactResolver.resolveSummaryLines(
                packageName = extracted.packageName,
                lines = rawLines,
                baseTimestamp = extracted.postTime,
                fallbackMediaPath = extracted.mediaPaths.firstOrNull()
            )
            if (distributed.isNotEmpty()) {
                val groupedByContact = distributed.groupBy { it.contact.id }
                for ((_, entries) in groupedByContact) {
                    val contact = entries.first().contact
                    val msgs = entries.map { entry ->
                        ExtractedMessage(
                            sender = entry.senderName,
                            body = entry.body,
                            timestamp = entry.timestamp,
                            isHistoric = false,
                            mediaPath = entry.mediaPath,
                            mediaMimeType = entry.mediaMimeType,
                            isViewOnce = entry.isViewOnce || extracted.isViewOnce,
                            isDeleted = entry.isDeleted
                        )
                    }
                    val last = msgs.last()
                    val summaryText = if (msgs.size == 1) {
                        if (contact.isGroup) "${last.sender}: ${last.body}" else last.body
                    } else {
                        msgs.joinToString("\n") { "${it.sender}: ${it.body}" }
                    }
                    val media = msgs.mapNotNull { it.mediaPath }.distinct()
                    val perContactNotification = ExtractedNotification(
                        notificationKey = "${extracted.notificationKey}#c${contact.id}",
                        packageName = extracted.packageName,
                        conversationTitle = contact.displayName,
                        senderName = last.sender,
                        title = contact.displayName,
                        summaryBody = summaryText,
                        subText = extracted.subText,
                        bigText = null,
                        styleType = extracted.styleType,
                        isGroupConversation = contact.isGroup,
                        isDeletedMarker = msgs.any { it.isDeleted },
                        messages = msgs,
                        postTime = last.timestamp,
                        mediaPaths = media,
                        isViewOnce = msgs.any { it.isViewOnce }
                    )
                    saveResolvedNotification(perContactNotification, contact, appName)
                }
                applyRetentionCleanup()
                return
            }
        }

        val resolved = contactResolver.resolveOrCreate(
            ContactResolveRequest(
                packageName = extracted.packageName,
                rawTitle = extracted.title,
                conversationTitle = extracted.conversationTitle,
                // After a reply from the notification the newest sender is the owner ("Siz");
                // hand the resolver the chat partner instead.
                senderName = if (ContactResolver.isSelfName(extracted.senderName)) {
                    extracted.messages.lastOrNull { !ContactResolver.isSelfName(it.sender) }?.sender
                        ?: extracted.senderName
                } else {
                    extracted.senderName
                },
                shortcutId = extracted.shortcutId,
                notificationTag = extracted.notificationTag,
                personKey = extracted.personKey,
                personUri = extracted.personUri,
                isGroupHint = extracted.isGroupConversation,
                timestamp = extracted.postTime
            )
        )

        val normalizedMessages = if (resolved.isGroup) {
            extracted.messages.map { msg ->
                val cleanSender = msg.sender.trim().ifEmpty { resolved.resolvedSenderName }
                msg.copy(sender = cleanSender)
            }
        } else {
            extracted.messages
        }

        val normalizedExtracted = extracted.copy(
            conversationTitle = resolved.contact.displayName,
            title = if (resolved.isGroup) resolved.contact.displayName else resolved.contact.displayName,
            isGroupConversation = resolved.isGroup,
            messages = normalizedMessages
        )

        saveResolvedNotification(normalizedExtracted, resolved.contact, appName)
        applyRetentionCleanup()
    }

    private fun isMultiChatSummary(extracted: ExtractedNotification, appName: String): Boolean {
        val titleMatchesApp = ContactResolver.isAppSummaryTitle(
            title = extracted.conversationTitle.ifBlank { extracted.title },
            appName = appName,
            packageName = extracted.packageName
        )
        if (!titleMatchesApp) return false
        if (extracted.styleType == NotificationStyleType.MESSAGING) return false
        val lines = extracted.rawTextLines.ifEmpty {
            extracted.summaryBody.lines().map { it.trim() }.filter { it.isNotEmpty() }
        }
        return lines.any { ContactResolver.parseSummaryLine(it) != null }
    }

    private suspend fun saveResolvedNotification(
        extracted: ExtractedNotification,
        contact: ContactRecord,
        appName: String
    ) {
        val convKey = contact.conversationKey
        val fingerprint = extracted.recordFingerprint()
        val activeMatch = recordDao.getActiveByKey(extracted.notificationKey)
            ?: recordDao.getActiveByContactId(contact.id)

        if (activeMatch != null) {
            val previousMsgs = deserializeMessages(activeMatch.messagesJson)
            val missingOriginals = if (extracted.isDeletedMarker) {
                findDeletedOriginalsFromActiveDiff(
                    contactId = contact.id,
                    existing = previousMsgs,
                    incoming = extracted.messages
                )
            } else {
                emptyList()
            }

            val missingFingerprints = missingOriginals
                .map { it.fingerprintForContact(contact.id) }
                .toSet()

            val markedPrevious = previousMsgs.map { prev ->
                val fp = prev.fingerprintForContact(contact.id)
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
                contactId = contact.id,
                existing = markedPrevious,
                incoming = extracted.messages
            )
            val mergedMediaPaths = (
                deserializeMediaPaths(activeMatch.mediaPathsJson) +
                    extracted.mediaPaths +
                    mergedMsgs.mapNotNull { it.mediaPath }
                ).distinct()

            val mergedSummary = if (mergedMsgs.size == 1) {
                if (contact.isGroup) {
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
                    conversationTitle = contact.displayName,
                    senderName = latestMsg?.sender ?: extracted.senderName,
                    title = contact.displayName,
                    body = mergedSummary,
                    subText = extracted.subText ?: activeMatch.subText,
                    bigText = extracted.bigText ?: activeMatch.bigText,
                    styleType = extracted.styleType.name,
                    messageCount = mergedMsgs.size,
                    messagesJson = serializeMessages(mergedMsgs),
                    isGroup = contact.isGroup || activeMatch.isGroup,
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
                    recalledSummary = recalledNote,
                    contactId = contact.id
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
                latest.contactId == contact.id &&
                abs(extracted.postTime - latest.postTime) <= 3_000L

            if (!isRecentDuplicate) {
                recordDao.insert(
                    NotificationRecordEntity(
                        notificationKey = extracted.notificationKey,
                        packageName = extracted.packageName,
                        appName = appName,
                        conversationTitle = contact.displayName,
                        senderName = extracted.senderName,
                        title = contact.displayName,
                        body = extracted.summaryBody,
                        subText = extracted.subText,
                        bigText = extracted.bigText,
                        styleType = extracted.styleType.name,
                        messageCount = extracted.messages.size,
                        messagesJson = serializeMessages(extracted.messages),
                        isGroup = contact.isGroup,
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
                        recalledSummary = fallbackRecalledNote,
                        contactId = contact.id
                    )
                )
            }
        }

        val chatEntities = extracted.messages.map { msg ->
            ChatMessageEntity(
                notificationKey = extracted.notificationKey,
                conversationKey = convKey,
                conversationTitle = contact.displayName,
                packageName = extracted.packageName,
                appName = appName,
                senderName = msg.sender,
                body = msg.body,
                messageTimestamp = msg.timestamp,
                isGroup = contact.isGroup,
                isHistoric = msg.isHistoric,
                isRecalled = msg.isDeleted || extracted.isDeletedMarker,
                uniqueFingerprint = msg.fingerprintForContact(contact.id),
                mediaPath = msg.mediaPath,
                isViewOnce = msg.isViewOnce || extracted.isViewOnce
            )
        }
        if (chatEntities.isNotEmpty()) {
            chatDao.insertAllIgnore(chatEntities)
        }
    }

    /**
     * Merges [sourceContactId] into [targetContactId]: all messages, aliases, and notification
     * records are moved to [targetContactId], duplicate message fingerprints are deduplicated
     * while preserving recalled/media metadata, and [sourceContactId] is deleted.
     */
    suspend fun mergeContacts(sourceContactId: Long, targetContactId: Long) {
        if (sourceContactId == targetContactId) return
        db.withTransaction {
            val source = contactDao.getByIdSync(sourceContactId) ?: return@withTransaction
            val target = contactDao.getByIdSync(targetContactId) ?: return@withTransaction

            val sourceKey = ContactRecord.conversationKeyFor(sourceContactId)
            val targetKey = ContactRecord.conversationKeyFor(targetContactId)

            // 1. Reassign all aliases from source -> target, plus ensure source's name alias points to target
            contactDao.reassignAliases(sourceContactId, targetContactId)
            contactDao.upsertAliasSync(
                ContactAliasEntity(
                    aliasKey = ContactResolver.nameAliasKey(source.packageName, source.isGroup, source.normalizedName),
                    contactId = targetContactId
                )
            )
            if (!source.isGroup) {
                contactDao.upsertAliasSync(
                    ContactAliasEntity(
                        aliasKey = "${source.packageName}|name:${source.normalizedName}",
                        contactId = targetContactId
                    )
                )
            }

            // 2. Move chat messages from source to target, deduplicating fingerprints
            val targetFingerprints = chatDao.getFingerprintsForConversation(targetKey).toMutableSet()
            val sourceMessages = chatDao.getMessagesForConversationOnce(sourceKey)
            for (msg in sourceMessages) {
                val newFp = ExtractedMessage(
                    sender = msg.senderName,
                    body = msg.body,
                    timestamp = msg.messageTimestamp,
                    mediaPath = msg.mediaPath
                ).fingerprintForContact(targetContactId)

                if (newFp in targetFingerprints) {
                    chatDao.mergeDuplicateMetadata(
                        fingerprint = newFp,
                        mediaPath = msg.mediaPath,
                        isRecalled = msg.isRecalled
                    )
                    chatDao.deleteById(msg.id)
                } else {
                    targetFingerprints.add(newFp)
                    chatDao.moveMessageToContact(
                        id = msg.id,
                        newKey = targetKey,
                        newTitle = target.displayName,
                        isGroup = target.isGroup,
                        newFingerprint = newFp
                    )
                }
            }

            // 3. Reassign notification_records
            recordDao.reassignContact(sourceContactId, targetContactId, target.displayName)

            // 4. Update target metadata and remove source contact
            val updatedTarget = target.copy(
                lastActivityAt = maxOf(target.lastActivityAt, source.lastActivityAt),
                stableKey = target.stableKey ?: source.stableKey
            )
            contactDao.updateSync(updatedTarget)
            contactDao.deleteContactById(sourceContactId)
        }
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

    suspend fun deleteRecordsByIds(ids: List<Long>) {
        if (ids.isEmpty()) return
        recordDao.deleteByIds(ids)
        cleanupUnusedMediaFiles()
    }

    suspend fun deleteConversation(conversationKey: String) {
        chatDao.deleteConversation(conversationKey)
        ContactRecord.parseContactId(conversationKey)?.let { contactId ->
            contactDao.deleteAliasesForContact(contactId)
            contactDao.deleteContactById(contactId)
        }
        cleanupUnusedMediaFiles()
    }

    suspend fun clearAll() {
        recordDao.deleteAll()
        chatDao.deleteAll()
        contactDao.deleteAllAliases()
        contactDao.deleteAllContacts()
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
            return findDeletedOriginalsByKey(
                existing = existing,
                incoming = incoming,
                keySelector = { it.fingerprint(packageName, conversationTitle) }
            )
        }

        fun findDeletedOriginalsFromActiveDiff(
            contactId: Long,
            existing: List<ExtractedMessage>,
            incoming: List<ExtractedMessage>
        ): List<ExtractedMessage> {
            return findDeletedOriginalsByKey(
                existing = existing,
                incoming = incoming,
                keySelector = { it.fingerprintForContact(contactId) }
            )
        }

        private fun findDeletedOriginalsByKey(
            existing: List<ExtractedMessage>,
            incoming: List<ExtractedMessage>,
            keySelector: (ExtractedMessage) -> String
        ): List<ExtractedMessage> {
            val survivingFps = incoming
                .filterNot { it.isDeleted || NotificationExtractor.isDeletedText(it.body) }
                .map(keySelector)
                .toSet()

            val deletedSenders = incoming
                .filter { it.isDeleted || NotificationExtractor.isDeletedText(it.body) }
                .map { it.sender.trim() }
                .filter { it.isNotEmpty() }
                .toSet()

            val missing = existing.filter { prev ->
                !prev.isDeleted &&
                    !NotificationExtractor.isDeletedText(prev.body) &&
                    keySelector(prev) !in survivingFps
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
            return mergeMessagesByKey(existing, incoming) {
                it.fingerprint(packageName, conversationTitle)
            }
        }

        fun mergeMessages(
            contactId: Long,
            existing: List<ExtractedMessage>,
            incoming: List<ExtractedMessage>
        ): List<ExtractedMessage> {
            return mergeMessagesByKey(existing, incoming) {
                it.fingerprintForContact(contactId)
            }
        }

        private fun mergeMessagesByKey(
            existing: List<ExtractedMessage>,
            incoming: List<ExtractedMessage>,
            keySelector: (ExtractedMessage) -> String
        ): List<ExtractedMessage> {
            val seen = LinkedHashMap<String, ExtractedMessage>()
            for (m in existing) {
                seen[keySelector(m)] = m
            }
            for (m in incoming) {
                val fp = keySelector(m)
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

internal class RoomContactStore(private val dao: ContactDao) : ContactStore {
    override fun findContactIdByAlias(aliasKey: String): Long? =
        dao.findContactIdByAliasSync(aliasKey)

    override fun getContactById(id: Long): ContactRecord? =
        dao.getByIdSync(id)?.toDomain()

    override fun findByPackageAndNormalizedName(
        packageName: String,
        isGroup: Boolean,
        normalizedName: String
    ): ContactRecord? =
        dao.findByPackageAndNormalizedNameSync(packageName, isGroup, normalizedName)?.toDomain()

    override fun insertContact(contact: ContactRecord): Long =
        dao.insertSync(contact.toEntity())

    override fun updateContact(contact: ContactRecord) {
        dao.updateSync(contact.toEntity())
    }

    override fun upsertAlias(aliasKey: String, contactId: Long) {
        dao.upsertAliasSync(ContactAliasEntity(aliasKey = aliasKey, contactId = contactId))
    }

    private fun ContactEntity.toDomain() = ContactRecord(
        id = id,
        packageName = packageName,
        displayName = displayName,
        normalizedName = normalizedName,
        isGroup = isGroup,
        stableKey = stableKey,
        createdAt = createdAt,
        lastActivityAt = lastActivityAt
    )

    private fun ContactRecord.toEntity() = ContactEntity(
        id = id,
        packageName = packageName,
        displayName = displayName,
        normalizedName = normalizedName,
        isGroup = isGroup,
        stableKey = stableKey,
        createdAt = createdAt,
        lastActivityAt = lastActivityAt
    )
}

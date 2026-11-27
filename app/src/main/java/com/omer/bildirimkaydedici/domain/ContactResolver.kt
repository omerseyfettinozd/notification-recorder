package com.omer.bildirimkaydedici.domain

import java.util.Locale

data class ContactRecord(
    val id: Long,
    val packageName: String,
    val displayName: String,
    val normalizedName: String,
    val isGroup: Boolean,
    val stableKey: String? = null,
    val createdAt: Long = 0L,
    val lastActivityAt: Long = 0L
) {
    val conversationKey: String
        get() = conversationKeyFor(id)

    companion object {
        fun conversationKeyFor(contactId: Long): String = "contact:$contactId"

        fun parseContactId(conversationKey: String): Long? {
            if (!conversationKey.startsWith("contact:")) return null
            return conversationKey.removePrefix("contact:").toLongOrNull()
        }
    }
}

data class ContactResolveRequest(
    val packageName: String,
    val rawTitle: String,
    val conversationTitle: String? = null,
    val senderName: String? = null,
    val shortcutId: String? = null,
    val notificationTag: String? = null,
    val personKey: String? = null,
    val personUri: String? = null,
    val isGroupHint: Boolean = false,
    val timestamp: Long = 0L
)

data class ResolvedContact(
    val contact: ContactRecord,
    val resolvedSenderName: String,
    val isGroup: Boolean
)

data class SummaryLineTarget(
    val conversationName: String,
    val senderName: String,
    val body: String,
    val isGroup: Boolean
)

data class ResolvedSummaryEntry(
    val contact: ContactRecord,
    val senderName: String,
    val body: String,
    val isGroup: Boolean,
    val timestamp: Long,
    val mediaPath: String? = null,
    val mediaMimeType: String? = null,
    val isViewOnce: Boolean = false,
    val isDeleted: Boolean = false
)

interface ContactStore {
    fun findContactIdByAlias(aliasKey: String): Long?
    fun getContactById(id: Long): ContactRecord?
    fun findByPackageAndNormalizedName(packageName: String, isGroup: Boolean, normalizedName: String): ContactRecord?
    fun insertContact(contact: ContactRecord): Long
    fun updateContact(contact: ContactRecord)
    fun upsertAlias(aliasKey: String, contactId: Long)
}

class InMemoryContactStore : ContactStore {
    private var nextId = 1L
    private val contacts = linkedMapOf<Long, ContactRecord>()
    private val aliases = linkedMapOf<String, Long>()

    override fun findContactIdByAlias(aliasKey: String): Long? = aliases[aliasKey]

    override fun getContactById(id: Long): ContactRecord? = contacts[id]

    override fun findByPackageAndNormalizedName(
        packageName: String,
        isGroup: Boolean,
        normalizedName: String
    ): ContactRecord? {
        return contacts.values.firstOrNull {
            it.packageName == packageName &&
                it.isGroup == isGroup &&
                it.normalizedName == normalizedName
        }
    }

    override fun insertContact(contact: ContactRecord): Long {
        val id = nextId++
        contacts[id] = contact.copy(id = id)
        return id
    }

    override fun updateContact(contact: ContactRecord) {
        contacts[contact.id] = contact
    }

    override fun upsertAlias(aliasKey: String, contactId: Long) {
        aliases[aliasKey] = contactId
    }

    fun allContacts(): List<ContactRecord> = contacts.values.toList()
    fun allAliases(): Map<String, Long> = aliases.toMap()
}

class ContactResolver(private val store: ContactStore) {

    fun resolveOrCreate(request: ContactResolveRequest): ResolvedContact {
        val pkg = request.packageName.trim()
        val now = if (request.timestamp > 0L) request.timestamp else System.currentTimeMillis()

        val tag = request.notificationTag?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) }
        val isJidTag = isJidLikeTag(tag)
        val isOpaqueTag = !isJidTag && isOpaqueChatTag(tag)
        val isGroupJid = tag?.contains("@g.us", ignoreCase = true) == true
        val isDirectUserJid = tag?.contains("@s.whatsapp.net", ignoreCase = true) == true

        val cleanedRawTitle = stripMessageCountSuffix(cleanInvisibleChars(request.rawTitle))
        val cleanedConvTitle = request.conversationTitle
            ?.let { stripMessageCountSuffix(cleanInvisibleChars(it)) }
            ?.takeIf { it.isNotEmpty() }
        val cleanedSenderHint = request.senderName
            ?.let { stripMessageCountSuffix(cleanInvisibleChars(it)) }
            ?.takeIf { it.isNotEmpty() }

        val isExplicitSingleContactWithColon = !request.isGroupHint &&
            !isGroupJid &&
            cleanedSenderHint != null &&
            cleanedSenderHint.equals(cleanedRawTitle, ignoreCase = true)

        val convSplit = if (!isExplicitSingleContactWithColon && !isDirectUserJid && cleanedConvTitle != null) {
            splitGroupAndSender(cleanedConvTitle)
        } else {
            null
        }
        val titleSplit = if (!isExplicitSingleContactWithColon && !isDirectUserJid) {
            splitGroupAndSender(cleanedRawTitle)
        } else {
            null
        }

        var isGroup = request.isGroupHint || isGroupJid || convSplit != null || titleSplit != null
        val rawDisplayName = when {
            convSplit != null -> convSplit.first
            cleanedConvTitle != null -> cleanedConvTitle
            titleSplit != null -> titleSplit.first
            cleanedRawTitle.isNotEmpty() -> cleanedRawTitle
            cleanedSenderHint != null -> cleanedSenderHint
            else -> pkg
        }
        // A reply sent from the notification makes WhatsApp title the 1:1 chat "Siz"/"You".
        // That is the device owner, never the chat partner: fall back to the other participant.
        val titleIsSelf = !isGroup && isSelfName(rawDisplayName)
        val displayName = if (titleIsSelf && cleanedSenderHint != null && !isSelfName(cleanedSenderHint)) {
            cleanedSenderHint
        } else {
            rawDisplayName
        }
        val nameIsSelf = !isGroup && isSelfName(displayName)
        val resolvedSender = when {
            cleanedSenderHint != null &&
                !cleanedSenderHint.equals(cleanedRawTitle, ignoreCase = true) &&
                !isMessageCountOnly(cleanedSenderHint) -> cleanedSenderHint
            convSplit != null -> convSplit.second
            titleSplit != null -> titleSplit.second
            cleanedSenderHint != null -> cleanedSenderHint
            else -> displayName
        }

        val normalized = normalizeName(displayName).ifEmpty { pkg.lowercase(TR_LOCALE) }

        val shortcutAlias = request.shortcutId?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { "$pkg|shortcut:$it" }
        val tagAlias = when {
            isJidTag && tag != null -> "$pkg|tag:${tag.lowercase(TR_LOCALE)}"
            // Newer WhatsApp builds hash the chat JID into the tag; it is still stable per chat
            // and case-sensitive (base64), so keep it verbatim.
            isOpaqueTag && tag != null -> "$pkg|tag:$tag"
            else -> null
        }
        val personKeyAlias = request.personKey?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { "$pkg|person:$it" }
        val personUriAlias = request.personUri?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { "$pkg|uri:$it" }

        val stableCandidates = listOfNotNull(
            shortcutAlias,
            tagAlias,
            personKeyAlias,
            personUriAlias
        )
        val primaryStableKey = stableCandidates.firstOrNull()

        val nameAlias = nameAliasKey(pkg, isGroup, normalized)
        val directNameAlias = "$pkg|name:$normalized"

        // Priority 1-3: Stable identifiers (shortcutId -> JID tag -> Person key/uri)
        var existing: ContactRecord? = null
        for (alias in stableCandidates) {
            val foundId = store.findContactIdByAlias(alias)
            if (foundId != null) {
                existing = store.getContactById(foundId)
                if (existing != null) break
            }
        }

        // Priority 4: Normalized name alias or unique index lookup (never for a self name:
        // "Siz" would otherwise glue every reply to whichever chat last used it).
        if (existing == null && !nameIsSelf) {
            val foundByAliasId = store.findContactIdByAlias(nameAlias)
                ?: if (isGroup) null else store.findContactIdByAlias(directNameAlias)
            if (foundByAliasId != null) {
                existing = store.getContactById(foundByAliasId)
            }
        }
        if (existing == null && !nameIsSelf) {
            existing = store.findByPackageAndNormalizedName(pkg, isGroup, normalized)
        }

        // Cross-check group vs non-group if no conflicting JID:
        // e.g. "Au (5 mesaj)" arrived without group flag after "Au: Mehmet" created group "Au".
        if (existing == null && !isGroup && !isDirectUserJid) {
            val existingGroup = store.findByPackageAndNormalizedName(pkg, true, normalized)
            if (existingGroup != null) {
                existing = existingGroup
                isGroup = true
            }
        } else if (existing == null && isGroup) {
            val existingNonGroup = store.findByPackageAndNormalizedName(pkg, false, normalized)
            if (existingNonGroup != null && existingNonGroup.stableKey?.contains("@s.whatsapp.net") != true) {
                // Upgrade to group when group evidence arrives and no group conflict exists
                val upgraded = existingNonGroup.copy(
                    isGroup = true,
                    lastActivityAt = maxOf(existingNonGroup.lastActivityAt, now),
                    stableKey = existingNonGroup.stableKey ?: primaryStableKey
                )
                store.updateContact(upgraded)
                existing = upgraded
            }
        }

        val finalContact = if (existing != null) {
            val betterDisplay = if (nameIsSelf) existing.displayName
            else chooseBetterDisplayName(existing.displayName, displayName)
            val updated = existing.copy(
                displayName = betterDisplay,
                isGroup = existing.isGroup || isGroup,
                stableKey = existing.stableKey ?: primaryStableKey,
                lastActivityAt = maxOf(existing.lastActivityAt, now)
            )
            if (updated != existing) {
                store.updateContact(updated)
            }
            isGroup = updated.isGroup
            updated
        } else {
            val created = ContactRecord(
                id = 0L,
                packageName = pkg,
                displayName = displayName,
                normalizedName = normalized,
                isGroup = isGroup,
                stableKey = primaryStableKey,
                createdAt = now,
                lastActivityAt = now
            )
            val newId = store.insertContact(created)
            created.copy(id = newId)
        }

        // Persist all discovered aliases pointing to this contact so future notifications
        // arriving with only a display name (or only a shortcut/tag) resolve to the same contact.
        for (alias in stableCandidates) {
            store.upsertAlias(alias, finalContact.id)
        }
        if (!nameIsSelf) {
            store.upsertAlias(nameAliasKey(pkg, finalContact.isGroup, normalized), finalContact.id)
            if (!finalContact.isGroup) {
                store.upsertAlias(directNameAlias, finalContact.id)
            }
        }
        val existingNorm = finalContact.normalizedName
        if (existingNorm != normalized && !isSelfName(existingNorm)) {
            store.upsertAlias(nameAliasKey(pkg, finalContact.isGroup, existingNorm), finalContact.id)
        }

        return ResolvedContact(
            contact = finalContact,
            resolvedSenderName = resolvedSender.ifBlank { finalContact.displayName },
            isGroup = finalContact.isGroup
        )
    }

    /**
     * Distributes a multi-chat summary notification (e.g. title "WhatsApp" with lines like
     * "Mehmet: selam" and "Au: Ali: geliyoz") into per-contact resolved entries so the app
     * never creates a bogus "WhatsApp" conversation.
     */
    fun resolveSummaryLines(
        packageName: String,
        lines: List<String>,
        baseTimestamp: Long,
        fallbackMediaPath: String? = null
    ): List<ResolvedSummaryEntry> {
        val result = mutableListOf<ResolvedSummaryEntry>()
        val cleaned = lines.map { cleanInvisibleChars(it).trim() }.filter { it.isNotEmpty() }
        cleaned.forEachIndexed { idx, line ->
            val target = parseSummaryLine(line) ?: return@forEachIndexed
            val ts = baseTimestamp + idx
            val resolved = resolveOrCreate(
                ContactResolveRequest(
                    packageName = packageName,
                    rawTitle = target.conversationName,
                    conversationTitle = target.conversationName,
                    senderName = target.senderName,
                    isGroupHint = target.isGroup,
                    timestamp = ts
                )
            )
            val mediaPath = if (idx == cleaned.lastIndex) fallbackMediaPath else null
            result.add(
                ResolvedSummaryEntry(
                    contact = resolved.contact,
                    senderName = resolved.resolvedSenderName,
                    body = target.body,
                    isGroup = resolved.isGroup,
                    timestamp = ts,
                    mediaPath = mediaPath,
                    isViewOnce = NotificationExtractor.isViewOnceText(target.body),
                    isDeleted = NotificationExtractor.isDeletedText(target.body)
                )
            )
        }
        return result
    }

    companion object {
        val TR_LOCALE: Locale = Locale("tr", "TR")

        private val INVISIBLE_AND_VS_REGEX = Regex(
            "[\\u200B-\\u200F\\u202A-\\u202E\\u2060-\\u206F\\uFE0E\\uFE0F\\uFEFF\\u00AD]"
        )
        private val MULTI_SPACE_REGEX = Regex("\\s+")

        // Matches count suffixes like:
        // " (2 mesaj)", " (2 messages)", " (2 yeni mesaj)", " (2 new messages)",
        // ": 3 yeni mesaj", ": 3 mesaj", ": 3 new messages", " 3 new messages", " 3 yeni mesaj"
        private val TRAILING_COUNT_PATTERNS = listOf(
            Regex("""\s*\(\s*\d+\s+(?:new\s+|unread\s+|yeni\s+|okunmamış\s+)?(?:messages?|mesaj)\s*\)\s*$""", RegexOption.IGNORE_CASE),
            Regex("""\s*[:\-·]\s*\d+\s+(?:new\s+|unread\s+|yeni\s+|okunmamış\s+)?(?:messages?|mesaj)\s*$""", RegexOption.IGNORE_CASE),
            Regex("""\s+\d+\s+(?:new\s+|unread\s+|yeni\s+|okunmamış\s+)(?:messages?|mesaj)\s*$""", RegexOption.IGNORE_CASE)
        )

        private val COUNT_ONLY_REGEX = Regex(
            """^\d+\s+(?:new\s+|unread\s+|yeni\s+|okunmamış\s+)?(?:messages?|mesaj)(?:\s+from\s+\d+\s+chats?)?$|^\d+\s+sohbetten\s+\d+\s+mesaj$""",
            RegexOption.IGNORE_CASE
        )

        private val JID_REGEX = Regex("""^[\w.+:-]+@(?:s\.whatsapp\.net|g\.us|lid|c\.us|broadcast|newsletter|[\w.-]+\.[a-z]{2,})$""", RegexOption.IGNORE_CASE)

        private val KNOWN_SUMMARY_TITLES = setOf(
            "whatsapp",
            "whatsapp business",
            "telegram",
            "instagram",
            "messenger",
            "signal",
            "discord",
            "viber",
            "line",
            "mesajlar",
            "messages"
        )

        fun cleanInvisibleChars(raw: String): String {
            return raw
                .replace('\u00A0', ' ')
                .replace(INVISIBLE_AND_VS_REGEX, "")
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()
        }

        fun stripMessageCountSuffix(raw: String): String {
            var current = cleanInvisibleChars(raw)
            var changed = true
            while (changed) {
                changed = false
                for (pattern in TRAILING_COUNT_PATTERNS) {
                    val next = current.replace(pattern, "").trim()
                    if (next != current && next.isNotEmpty()) {
                        current = next
                        changed = true
                    }
                }
            }
            return current
        }

        fun normalizeName(raw: String): String {
            val cleaned = stripMessageCountSuffix(cleanInvisibleChars(raw))
            return cleaned
                .lowercase(TR_LOCALE)
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()
        }

        fun isMessageCountOnly(text: String): Boolean {
            return COUNT_ONLY_REGEX.matches(cleanInvisibleChars(text))
        }

        fun isJidLikeTag(tag: String?): Boolean {
            if (tag.isNullOrBlank()) return false
            val trimmed = tag.trim()
            if (trimmed.contains("@s.whatsapp.net", ignoreCase = true) ||
                trimmed.contains("@g.us", ignoreCase = true) ||
                trimmed.contains("@lid", ignoreCase = true) ||
                trimmed.contains("@c.us", ignoreCase = true) ||
                trimmed.contains("@broadcast", ignoreCase = true)
            ) {
                return true
            }
            return JID_REGEX.matches(trimmed)
        }

        private val SELF_NAMES = setOf("siz", "sen", "ben", "you", "me", "kendim", "yourself")
        private val OPAQUE_TAG_REGEX = Regex("""^[A-Za-z0-9+/_=-]{16,}$""")

        /** "Siz", "You"… : how messaging apps label the device owner. */
        fun isSelfName(name: String?): Boolean {
            if (name.isNullOrBlank()) return false
            return normalizeName(name) in SELF_NAMES
        }

        /** Hashed per-chat notification tag (e.g. WhatsApp's base64 tag). */
        fun isOpaqueChatTag(tag: String?): Boolean {
            if (tag.isNullOrBlank()) return false
            val trimmed = tag.trim()
            if (trimmed.equals("null", ignoreCase = true)) return false
            return OPAQUE_TAG_REGEX.matches(trimmed)
        }

        /** The tag segment of a StatusBarNotification key: "user|pkg|id|tag|uid". */
        fun tagFromNotificationKey(notificationKey: String): String? {
            val parts = notificationKey.split('|')
            if (parts.size < 5) return null
            val tag = parts.subList(3, parts.size - 1).joinToString("|").trim()
            return tag.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
        }

        fun nameAliasKey(packageName: String, isGroup: Boolean, normalizedName: String): String {
            return if (isGroup) {
                "$packageName|group:$normalizedName"
            } else {
                "$packageName|name:$normalizedName"
            }
        }

        /**
         * Splits group titles of the form:
         * - "Au: Mehmet"
         * - "Au (5 mesaj): Mehmet"
         * - "Mehmet @ Au"
         * - "Au · Mehmet"
         */
        fun splitGroupAndSender(rawTitle: String): Pair<String, String>? {
            val cleaned = stripMessageCountSuffix(cleanInvisibleChars(rawTitle))
            if (cleaned.isEmpty()) return null

            val atIdx = cleaned.indexOf(" @ ")
            if (atIdx > 0 && atIdx + 3 < cleaned.length) {
                val sender = stripMessageCountSuffix(cleaned.substring(0, atIdx))
                val group = stripMessageCountSuffix(cleaned.substring(atIdx + 3))
                if (group.isNotEmpty() && sender.isNotEmpty()) {
                    return group to sender
                }
            }

            val dotIdx = cleaned.indexOf(" · ")
            if (dotIdx > 0 && dotIdx + 3 < cleaned.length) {
                val group = stripMessageCountSuffix(cleaned.substring(0, dotIdx))
                val sender = stripMessageCountSuffix(cleaned.substring(dotIdx + 3))
                if (group.isNotEmpty() && sender.isNotEmpty() && !isMessageCountOnly(sender)) {
                    return group to sender
                }
            }

            val colonIdx = cleaned.indexOf(':')
            if (colonIdx > 0 && colonIdx < cleaned.length - 1) {
                val left = stripMessageCountSuffix(cleaned.substring(0, colonIdx))
                val right = stripMessageCountSuffix(cleaned.substring(colonIdx + 1))
                if (left.isNotEmpty() && right.isNotEmpty() && !isMessageCountOnly(right)) {
                    // Guard against times like "10:30" or URLs like "https://..."
                    if (left.last().isDigit() && right.first().isDigit()) return null
                    if (right.startsWith("//")) return null
                    return left to right
                }
            }
            return null
        }

        /**
         * Returns true when a notification title is just the app's own name (e.g. "WhatsApp")
         * acting as a multi-chat summary container rather than a real contact.
         */
        fun isAppSummaryTitle(title: String, appName: String? = null, packageName: String? = null): Boolean {
            val normTitle = normalizeName(title)
            if (normTitle.isEmpty()) return false
            if (appName != null && normTitle == normalizeName(appName)) return true
            if (normTitle in KNOWN_SUMMARY_TITLES) return true
            if (packageName != null) {
                val pkgTail = packageName.substringAfterLast('.').lowercase(TR_LOCALE)
                if (pkgTail.length >= 4 && normTitle == pkgTail) return true
            }
            return false
        }

        /**
         * Parses a single line from a multi-chat summary notification:
         * - "Au: Ali: selam" -> group "Au", sender "Ali", body "selam"
         * - "Au (5 mesaj): Ali: selam" -> group "Au", sender "Ali", body "selam"
         * - "Ali @ Au: selam" -> group "Au", sender "Ali", body "selam"
         * - "Au · Ali: selam" -> group "Au", sender "Ali", body "selam"
         * - "Mehmet: yarın gel" -> person "Mehmet", sender "Mehmet", body "yarın gel"
         */
        fun parseSummaryLine(rawLine: String): SummaryLineTarget? {
            val line = cleanInvisibleChars(rawLine)
            if (line.isEmpty() || isMessageCountOnly(line)) return null
            if (NotificationExtractor.isNoiseText(line)) return null

            val firstColon = line.indexOf(':')
            if (firstColon <= 0 || firstColon >= line.length - 1) return null

            val leftRaw = line.substring(0, firstColon).trim()
            val restRaw = line.substring(firstColon + 1).trim()
            if (leftRaw.isEmpty() || restRaw.isEmpty()) return null
            if (leftRaw.contains("http", ignoreCase = true)) return null

            // Case 1: Left side itself encodes "Sender @ Group" or "Group · Sender"
            val atIdx = leftRaw.indexOf(" @ ")
            if (atIdx > 0 && atIdx + 3 < leftRaw.length) {
                val sender = stripMessageCountSuffix(leftRaw.substring(0, atIdx))
                val group = stripMessageCountSuffix(leftRaw.substring(atIdx + 3))
                if (group.isNotEmpty() && sender.isNotEmpty()) {
                    return SummaryLineTarget(
                        conversationName = group,
                        senderName = sender,
                        body = restRaw,
                        isGroup = true
                    )
                }
            }

            val dotIdx = leftRaw.indexOf(" · ")
            if (dotIdx > 0 && dotIdx + 3 < leftRaw.length) {
                val group = stripMessageCountSuffix(leftRaw.substring(0, dotIdx))
                val sender = stripMessageCountSuffix(leftRaw.substring(dotIdx + 3))
                if (group.isNotEmpty() && sender.isNotEmpty()) {
                    return SummaryLineTarget(
                        conversationName = group,
                        senderName = sender,
                        body = restRaw,
                        isGroup = true
                    )
                }
            }

            val leftClean = stripMessageCountSuffix(leftRaw)
            if (leftClean.isEmpty()) return null

            // Case 2: "Group: Sender: body"
            val secondColon = restRaw.indexOf(':')
            if (secondColon in 1..40 && secondColon < restRaw.length - 1) {
                val candidateSender = restRaw.substring(0, secondColon).trim()
                val bodyAfterSecond = restRaw.substring(secondColon + 1).trim()
                if (isPlausibleGroupSender(candidateSender, bodyAfterSecond)) {
                    return SummaryLineTarget(
                        conversationName = leftClean,
                        senderName = stripMessageCountSuffix(candidateSender),
                        body = bodyAfterSecond,
                        isGroup = true
                    )
                }
            }

            // Case 3: "Contact: body"
            return SummaryLineTarget(
                conversationName = leftClean,
                senderName = leftClean,
                body = restRaw,
                isGroup = false
            )
        }

        private fun isPlausibleGroupSender(candidate: String, trailingBody: String): Boolean {
            if (candidate.isEmpty() || trailingBody.isEmpty()) return false
            if (trailingBody.startsWith("//")) return false
            if (candidate.contains("http", ignoreCase = true)) return false
            // Guard against clock times like "saat 22:15"
            if (candidate.last().isDigit() && trailingBody.first().isDigit()) return false
            if (candidate.split(' ').size > 4) return false
            if (candidate.contains('\n') || candidate.contains('?') || candidate.contains('!')) return false
            return true
        }

        private fun chooseBetterDisplayName(existing: String, incoming: String): String {
            val cleanExisting = stripMessageCountSuffix(existing)
            val cleanIncoming = stripMessageCountSuffix(incoming)
            if (cleanIncoming.isBlank()) return cleanExisting.ifBlank { existing }
            if (cleanExisting.isBlank()) return cleanIncoming
            // If existing is all-lowercase and incoming has capitalization, prefer incoming
            val existingAllLower = cleanExisting == cleanExisting.lowercase(TR_LOCALE)
            val incomingHasUpper = cleanIncoming != cleanIncoming.lowercase(TR_LOCALE)
            if (existingAllLower && incomingHasUpper && normalizeName(cleanExisting) == normalizeName(cleanIncoming)) {
                return cleanIncoming
            }
            return cleanExisting
        }
    }
}

package com.omer.bildirimkaydedici.domain

import android.app.Notification
import android.os.Build
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.omer.bildirimkaydedici.data.media.NotificationMediaStore

enum class NotificationStyleType {
    MESSAGING,
    INBOX,
    BIG_TEXT,
    STANDARD
}

data class ExtractedMessage(
    val sender: String,
    val body: String,
    val timestamp: Long,
    val isHistoric: Boolean = false,
    val mediaPath: String? = null,
    val mediaMimeType: String? = null,
    val isViewOnce: Boolean = false,
    val isDeleted: Boolean = false
) {
    fun fingerprint(packageName: String, conversationTitle: String): String {
        val bucket = timestamp / 2_000L
        val mediaTag = mediaPath?.substringAfterLast('/').orEmpty()
        return "$packageName|${conversationTitle.trim().lowercase()}|${sender.trim()}|${body.trim()}|$mediaTag|$bucket"
    }

    fun fingerprintForContact(contactId: Long): String {
        val bucket = timestamp / 2_000L
        val mediaTag = mediaPath?.substringAfterLast('/').orEmpty()
        return "contact:$contactId|${sender.trim()}|${body.trim()}|$mediaTag|$bucket"
    }
}

data class RawMessageInput(
    val sender: String?,
    val body: String?,
    val timestamp: Long,
    val isHistoric: Boolean = false,
    val mediaPath: String? = null,
    val mediaMimeType: String? = null,
    val senderKey: String? = null,
    val senderUri: String? = null
)

data class RawNotificationPayload(
    val notificationKey: String,
    val packageName: String?,
    val notificationTag: String? = null,
    val shortcutId: String? = null,
    val title: String?,
    val bigTitle: String?,
    val text: String?,
    val bigText: String?,
    val subText: String?,
    val conversationTitle: String?,
    val isGroupConversation: Boolean,
    val isGroupSummary: Boolean,
    val postTime: Long,
    val messagingMessages: List<RawMessageInput> = emptyList(),
    val textLines: List<String> = emptyList(),
    val extraMediaPaths: List<String> = emptyList(),
    val hasActiveGroupChildren: Boolean = false
)

data class ExtractedNotification(
    val notificationKey: String,
    val packageName: String,
    val conversationTitle: String,
    val senderName: String,
    val title: String,
    val summaryBody: String,
    val subText: String?,
    val bigText: String?,
    val styleType: NotificationStyleType,
    val isGroupConversation: Boolean,
    val isDeletedMarker: Boolean,
    val messages: List<ExtractedMessage>,
    val postTime: Long,
    val mediaPaths: List<String> = emptyList(),
    val isViewOnce: Boolean = false,
    val shortcutId: String? = null,
    val notificationTag: String? = null,
    val personKey: String? = null,
    val personUri: String? = null,
    val isGroupSummary: Boolean = false,
    val rawTextLines: List<String> = emptyList()
) {
    fun recordFingerprint(): String {
        val lastMsg = messages.lastOrNull()?.body.orEmpty()
        val mediaKey = mediaPaths.joinToString(",") { it.substringAfterLast('/') }
        return "$packageName|${conversationTitle.trim().lowercase()}|${summaryBody.trim()}|${messages.size}|$lastMsg|$mediaKey|$isViewOnce"
    }

    fun conversationKey(): String {
        val conv = conversationTitle.ifBlank { title }
        return "$packageName::${conv.trim().lowercase()}"
    }
}

object NotificationExtractor {
    private val IGNORED_EXACT_TEXTS = setOf(
        "checking for new messages",
        "yeni mesajlar kontrol ediliyor",
        "whatsapp web is currently active",
        "whatsapp web şu anda etkin",
        "backup in progress",
        "yedekleme devam ediyor"
    )

    private val DELETED_MESSAGE_MARKERS = setOf(
        "bu mesaj silindi",
        "bu ileti silindi",
        "mesaj silindi",
        "bu mesaj geri çekildi",
        "this message was deleted",
        "you deleted this message",
        "this message has been deleted",
        "bu mesajı sildiniz",
        "deleted message"
    )

    private val DELETED_MESSAGE_SUBSTRINGS = listOf(
        "bu mesaj silindi",
        "bu ileti silindi",
        "this message was deleted",
        "bir mesajın gönderimini geri aldı",
        "gönderimini geri aldı",
        "unsent a message",
        "removed a message"
    )

    private val VIEW_ONCE_SUBSTRINGS = listOf(
        "bir kez görüntülen",
        "1 kez görüntülen",
        "bir kez goruntulen",
        "tek gönderimlik",
        "tek seferlik",
        "view once",
        "disappearing photo",
        "disappearing video",
        "kaybolan mesaj",
        "kaybolan fotoğraf",
        "süreli fotoğraf",
        "süreli video",
        "vanish mode"
    )

    private val SUMMARY_COUNTER_REGEX = Regex(
        pattern = """^(\d+\s+(new\s+messages?|unread\s+messages?|messages?(\s+from\s+\d+\s+chats?)?|yeni\s+mesaj|okunmamış\s+mesaj|mesaj)|(\d+\s+sohbetten\s+\d+\s+mesaj))$""",
        option = RegexOption.IGNORE_CASE
    )

    private val TRAILING_MSG_COUNT_REGEX = Regex(
        pattern = """\s*\(\d+\s+(new\s+)?(messages?|yeni\s+mesaj|mesaj)\)\s*$""",
        option = RegexOption.IGNORE_CASE
    )

    fun extractFromStatusBarNotification(
        sbn: StatusBarNotification,
        mediaSnapshot: NotificationMediaStore.SbnMediaSnapshot? = null,
        hasActiveGroupChildren: Boolean = false
    ): ExtractedNotification? {
        val notification = sbn.notification ?: return null
        val extras = notification.extras ?: return null

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val bigTitle = extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()

        val compatMessaging = NotificationCompat.MessagingStyle
            .extractMessagingStyleFromNotification(notification)

        val convTitle = compatMessaging?.conversationTitle?.toString()
            ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
            } else {
                null
            }

        val isGroup = compatMessaging?.isGroupConversation == true ||
            extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)

        val messagingInputs = if (compatMessaging != null) {
            val combined = compatMessaging.historicMessages.map { it to true } +
                compatMessaging.messages.map { it to false }
            combined.mapIndexed { idx, (msg, historic) ->
                val capturedMedia = mediaSnapshot?.messageMediaByIndex?.get(idx)
                RawMessageInput(
                    sender = msg.person?.name?.toString(),
                    body = msg.text?.toString(),
                    timestamp = if (msg.timestamp > 0) msg.timestamp else sbn.postTime,
                    isHistoric = historic,
                    mediaPath = capturedMedia?.filePath,
                    mediaMimeType = capturedMedia?.mimeType,
                    senderKey = msg.person?.key,
                    senderUri = msg.person?.uri
                )
            }
        } else {
            emptyList()
        }

        val rawLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()

        val isSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        val shortcutId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification.shortcutId?.takeIf { it.isNotBlank() }
        } else {
            null
        }

        val payload = RawNotificationPayload(
            notificationKey = sbn.key ?: "${sbn.packageName}:${sbn.id}:${sbn.postTime}",
            packageName = sbn.packageName,
            notificationTag = sbn.tag,
            shortcutId = shortcutId,
            title = title,
            bigTitle = bigTitle,
            text = text,
            bigText = bigText,
            subText = subText,
            conversationTitle = convTitle,
            isGroupConversation = isGroup,
            isGroupSummary = isSummary,
            postTime = sbn.postTime,
            messagingMessages = messagingInputs,
            textLines = rawLines,
            extraMediaPaths = mediaSnapshot?.notificationMediaPaths.orEmpty(),
            hasActiveGroupChildren = hasActiveGroupChildren
        )

        return extractFromPayload(payload)
    }

    fun extractFromPayload(payload: RawNotificationPayload): ExtractedNotification? {
        val pkg = payload.packageName?.trim().orEmpty()
        if (pkg.isEmpty()) return null

        // When multiple chats/groups arrive simultaneously on WhatsApp/Telegram/Signal,
        // the OS group summary combines lines from all of them into one mixed notification.
        // Skip redundant summaries whenever per-chat child notifications exist so chats never mix.
        if (payload.isGroupSummary && payload.hasActiveGroupChildren && payload.messagingMessages.isEmpty()) {
            return null
        }

        val primaryTitle = payload.bigTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: payload.title?.trim()?.takeIf { it.isNotEmpty() }
            ?: payload.conversationTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null

        val hasGroupJidTag = payload.notificationTag?.contains("@g.us") == true
        val messagingSenderNames = payload.messagingMessages
            .mapNotNull { it.sender?.trim()?.takeIf { s -> s.isNotEmpty() } }
        val isExplicitSingleContactWithColon = !payload.isGroupConversation &&
            !hasGroupJidTag &&
            messagingSenderNames.isNotEmpty() &&
            messagingSenderNames.all { it.equals(primaryTitle, ignoreCase = true) }

        val parsedTitleParts = if (isExplicitSingleContactWithColon) null else splitGroupAndSender(primaryTitle)
        val rawConvTitle = payload.conversationTitle?.trim()?.takeIf { it.isNotEmpty() }
        val parsedConvParts = if (!isExplicitSingleContactWithColon && rawConvTitle != null) {
            splitGroupAndSender(rawConvTitle)
        } else {
            null
        }
        val convPartsMatchingSender = parsedConvParts?.takeIf { (_, second) ->
            payload.isGroupConversation ||
                hasGroupJidTag ||
                messagingSenderNames.any { it.equals(second, ignoreCase = true) } ||
                rawConvTitle?.contains(" @ ") == true
        }

        val cleanConvTitle = when {
            convPartsMatchingSender != null -> convPartsMatchingSender.first
            rawConvTitle != null -> stripTrailingMessageCount(rawConvTitle)
            parsedTitleParts != null -> parsedTitleParts.first
            else -> stripTrailingMessageCount(primaryTitle)
        }
        val fallbackSender = convPartsMatchingSender?.second
            ?: parsedTitleParts?.second
            ?: cleanConvTitle
        val detectedGroup = payload.isGroupConversation ||
            parsedTitleParts != null ||
            convPartsMatchingSender != null ||
            hasGroupJidTag

        val payloadViewOnce = listOfNotNull(
            payload.text,
            payload.bigText,
            payload.subText,
            payload.title
        ).any { isViewOnceText(it) }

        // 1. MessagingStyle (WhatsApp, Telegram, Signal, Google Messages, etc.)
        val extractedMessaging = payload.messagingMessages.mapNotNull { msg ->
            val rawBody = msg.body?.trim().orEmpty()
            val hasMedia = !msg.mediaPath.isNullOrBlank()
            val body = if (rawBody.isEmpty() && hasMedia) {
                mediaPlaceholderFor(msg.mediaPath, msg.mediaMimeType)
            } else {
                rawBody
            }
            if (body.isEmpty() || (!hasMedia && isNoiseText(body))) return@mapNotNull null
            val sender = msg.sender?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackSender
            val msgViewOnce = payloadViewOnce || isViewOnceText(body)
            ExtractedMessage(
                sender = sender,
                body = body,
                timestamp = if (msg.timestamp > 0) msg.timestamp else payload.postTime,
                isHistoric = msg.isHistoric,
                mediaPath = msg.mediaPath,
                mediaMimeType = msg.mediaMimeType,
                isViewOnce = msgViewOnce,
                isDeleted = isDeletedText(body)
            )
        }

        val allMediaPaths = (
            payload.extraMediaPaths +
                extractedMessaging.mapNotNull { it.mediaPath }
            ).distinct()

        if (extractedMessaging.isNotEmpty()) {
            // If notification-level extra media exists without being bound to a message (e.g. BigPicture),
            // attach it to the newest message so it renders inline cleanly too.
            val enrichedMessages = if (allMediaPaths.isNotEmpty() && extractedMessaging.none { it.mediaPath != null }) {
                val lastIdx = extractedMessaging.lastIndex
                extractedMessaging.mapIndexed { idx, item ->
                    if (idx == lastIdx) item.copy(mediaPath = allMediaPaths.first()) else item
                }
            } else {
                extractedMessaging
            }
            val latest = enrichedMessages.last()
            val hasDeleted = enrichedMessages.any { it.isDeleted || isDeletedText(it.body) }
            val hasViewOnce = payloadViewOnce || enrichedMessages.any { it.isViewOnce }
            val summary = if (enrichedMessages.size == 1) {
                if (detectedGroup) "${latest.sender}: ${latest.body}" else latest.body
            } else {
                enrichedMessages.joinToString("\n") { "${it.sender}: ${it.body}" }
            }
            val directPersonKey = if (!detectedGroup) {
                payload.messagingMessages.lastOrNull { !it.senderKey.isNullOrBlank() }?.senderKey
            } else {
                null
            }
            val directPersonUri = if (!detectedGroup) {
                payload.messagingMessages.lastOrNull { !it.senderUri.isNullOrBlank() }?.senderUri
            } else {
                null
            }
            return ExtractedNotification(
                notificationKey = payload.notificationKey,
                packageName = pkg,
                conversationTitle = cleanConvTitle,
                senderName = latest.sender,
                title = if (detectedGroup) cleanConvTitle else primaryTitle,
                summaryBody = summary,
                subText = payload.subText?.trim()?.takeIf { it.isNotEmpty() },
                bigText = payload.bigText?.trim()?.takeIf { it.isNotEmpty() },
                styleType = NotificationStyleType.MESSAGING,
                isGroupConversation = detectedGroup,
                isDeletedMarker = hasDeleted,
                messages = enrichedMessages,
                postTime = payload.postTime,
                mediaPaths = allMediaPaths,
                isViewOnce = hasViewOnce,
                shortcutId = payload.shortcutId,
                notificationTag = payload.notificationTag,
                personKey = directPersonKey,
                personUri = directPersonUri,
                isGroupSummary = payload.isGroupSummary,
                rawTextLines = payload.textLines
            )
        }

        // 2. InboxStyle (EXTRA_TEXT_LINES) — captures bundled multi-line notifications
        val cleanedLines = payload.textLines
            .map { it.trim() }
            .filter { it.isNotEmpty() && !isNoiseText(it) }

        if (cleanedLines.isNotEmpty()) {
            val lineMessages = cleanedLines.mapIndexed { idx, line ->
                val parsed = parseInboxLine(line, fallbackSender, payload.postTime + idx)
                val lineMedia = if (idx == cleanedLines.lastIndex) allMediaPaths.firstOrNull() else null
                parsed.copy(
                    mediaPath = lineMedia,
                    isViewOnce = payloadViewOnce || isViewOnceText(parsed.body),
                    isDeleted = isDeletedText(parsed.body)
                )
            }
            val hasDeleted = lineMessages.any { it.isDeleted }
            val hasViewOnce = payloadViewOnce || lineMessages.any { it.isViewOnce }
            return ExtractedNotification(
                notificationKey = payload.notificationKey,
                packageName = pkg,
                conversationTitle = cleanConvTitle,
                senderName = lineMessages.last().sender,
                title = if (detectedGroup) cleanConvTitle else primaryTitle,
                summaryBody = cleanedLines.joinToString("\n"),
                subText = payload.subText?.trim()?.takeIf { it.isNotEmpty() },
                bigText = payload.bigText?.trim()?.takeIf { it.isNotEmpty() },
                styleType = NotificationStyleType.INBOX,
                isGroupConversation = detectedGroup,
                isDeletedMarker = hasDeleted,
                messages = lineMessages,
                postTime = payload.postTime,
                mediaPaths = allMediaPaths,
                isViewOnce = hasViewOnce,
                shortcutId = payload.shortcutId,
                notificationTag = payload.notificationTag,
                isGroupSummary = payload.isGroupSummary,
                rawTextLines = cleanedLines
            )
        }

        // 3. BigTextStyle / BigPicture / Standard fallback
        val big = payload.bigText?.trim()?.takeIf { it.isNotEmpty() }
        val short = payload.text?.trim()?.takeIf { it.isNotEmpty() }
        val chosenBody = big ?: short ?: if (allMediaPaths.isNotEmpty()) {
            mediaPlaceholderFor(allMediaPaths.first(), null)
        } else {
            return null
        }

        if (allMediaPaths.isEmpty() && isNoiseText(chosenBody)) return null
        if (allMediaPaths.isEmpty() && payload.isGroupSummary && SUMMARY_COUNTER_REGEX.matches(chosenBody)) {
            return null
        }

        val hasDeleted = isDeletedText(chosenBody)
        val hasViewOnce = payloadViewOnce || isViewOnceText(chosenBody)
        val singleMsg = ExtractedMessage(
            sender = fallbackSender,
            body = chosenBody,
            timestamp = payload.postTime,
            isHistoric = false,
            mediaPath = allMediaPaths.firstOrNull(),
            isViewOnce = hasViewOnce,
            isDeleted = hasDeleted
        )

        return ExtractedNotification(
            notificationKey = payload.notificationKey,
            packageName = pkg,
            conversationTitle = cleanConvTitle,
            senderName = fallbackSender,
            title = if (detectedGroup) cleanConvTitle else primaryTitle,
            summaryBody = if (detectedGroup && !chosenBody.startsWith("$fallbackSender:")) {
                "$fallbackSender: $chosenBody"
            } else {
                chosenBody
            },
            subText = payload.subText?.trim()?.takeIf { it.isNotEmpty() },
            bigText = big,
            styleType = if (big != null) NotificationStyleType.BIG_TEXT else NotificationStyleType.STANDARD,
            isGroupConversation = detectedGroup,
            isDeletedMarker = hasDeleted,
            messages = listOf(singleMsg),
            postTime = payload.postTime,
            mediaPaths = allMediaPaths,
            isViewOnce = hasViewOnce,
            shortcutId = payload.shortcutId,
            notificationTag = payload.notificationTag,
            isGroupSummary = payload.isGroupSummary,
            rawTextLines = payload.textLines
        )
    }

    internal fun mediaPlaceholderFor(path: String?, mimeType: String?): String {
        val m = mimeType?.lowercase().orEmpty()
        return when {
            m.startsWith("video/") || NotificationMediaStore.isVideoPath(path) -> "[Video]"
            m.startsWith("audio/") || NotificationMediaStore.isAudioPath(path) -> "[Sesli Mesaj]"
            else -> "[Fotoğraf]"
        }
    }

    internal fun stripTrailingMessageCount(title: String): String {
        return title.replace(TRAILING_MSG_COUNT_REGEX, "").trim()
    }

    /**
     * Parses common WhatsApp/chat group title formats:
     * - "Group Name: Sender"
     * - "Group Name (4 mesaj): Sender"
     * - "Sender @ Group Name"
     */
    internal fun splitGroupAndSender(title: String): Pair<String, String>? {
        val atIdx = title.indexOf(" @ ")
        if (atIdx > 0 && atIdx + 3 < title.length) {
            val senderPart = title.substring(0, atIdx).trim()
            val groupPart = stripTrailingMessageCount(title.substring(atIdx + 3))
            if (senderPart.isNotEmpty() && groupPart.isNotEmpty()) {
                return groupPart to senderPart
            }
        }

        val colonIdx = title.indexOf(':')
        if (colonIdx > 0 && colonIdx < title.length - 1) {
            val groupPart = stripTrailingMessageCount(title.substring(0, colonIdx))
            val senderPart = title.substring(colonIdx + 1).trim()
            if (groupPart.isNotEmpty() && senderPart.isNotEmpty()) {
                return groupPart to senderPart
            }
        }
        return null
    }

    internal fun parseInboxLine(line: String, fallbackTitle: String, timestamp: Long): ExtractedMessage {
        val colonIdx = line.indexOf(':')
        if (colonIdx in 1..40) {
            val possibleSender = line.substring(0, colonIdx).trim()
            val body = line.substring(colonIdx + 1).trim()
            if (possibleSender.isNotEmpty() && body.isNotEmpty() && !possibleSender.contains("http")) {
                return ExtractedMessage(
                    sender = possibleSender,
                    body = body,
                    timestamp = timestamp,
                    isHistoric = false
                )
            }
        }
        return ExtractedMessage(
            sender = fallbackTitle,
            body = line,
            timestamp = timestamp,
            isHistoric = false
        )
    }

    internal fun isNoiseText(text: String): Boolean {
        return text.trim().lowercase() in IGNORED_EXACT_TEXTS
    }

    internal fun isDeletedText(text: String): Boolean {
        val normalized = text.trim()
            .trimEnd('.', '!', '?')
            .lowercase()
        if (normalized in DELETED_MESSAGE_MARKERS) return true
        return DELETED_MESSAGE_SUBSTRINGS.any { normalized.contains(it) }
    }

    internal fun isViewOnceText(text: String): Boolean {
        val normalized = text.trim().lowercase()
        return VIEW_ONCE_SUBSTRINGS.any { normalized.contains(it) }
    }
}

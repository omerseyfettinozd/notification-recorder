package com.omer.bildirimkaydedici.domain

import android.app.Notification
import android.os.Build
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat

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
    val isHistoric: Boolean = false
) {
    fun fingerprint(packageName: String, conversationTitle: String): String {
        val bucket = timestamp / 2_000L
        return "$packageName|${conversationTitle.trim().lowercase()}|${sender.trim()}|${body.trim()}|$bucket"
    }
}

data class RawMessageInput(
    val sender: String?,
    val body: String?,
    val timestamp: Long,
    val isHistoric: Boolean = false
)

data class RawNotificationPayload(
    val notificationKey: String,
    val packageName: String?,
    val notificationTag: String? = null,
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
    val textLines: List<String> = emptyList()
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
    val postTime: Long
) {
    fun recordFingerprint(): String {
        val lastMsg = messages.lastOrNull()?.body.orEmpty()
        return "$packageName|${conversationTitle.trim().lowercase()}|${summaryBody.trim()}|${messages.size}|$lastMsg"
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
        "this message was deleted",
        "you deleted this message",
        "bu mesajı sildiniz"
    )

    private val SUMMARY_COUNTER_REGEX = Regex(
        pattern = """^(\d+\s+(new\s+messages?|unread\s+messages?|messages?(\s+from\s+\d+\s+chats?)?|yeni\s+mesaj|okunmamış\s+mesaj|mesaj)|(\d+\s+sohbetten\s+\d+\s+mesaj))$""",
        option = RegexOption.IGNORE_CASE
    )

    private val TRAILING_MSG_COUNT_REGEX = Regex(
        pattern = """\s*\(\d+\s+(new\s+)?(messages?|yeni\s+mesaj|mesaj)\)\s*$""",
        option = RegexOption.IGNORE_CASE
    )

    fun extractFromStatusBarNotification(sbn: StatusBarNotification): ExtractedNotification? {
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
            val historic = compatMessaging.historicMessages.map { msg ->
                RawMessageInput(
                    sender = msg.person?.name?.toString(),
                    body = msg.text?.toString(),
                    timestamp = if (msg.timestamp > 0) msg.timestamp else sbn.postTime,
                    isHistoric = true
                )
            }
            val current = compatMessaging.messages.map { msg ->
                RawMessageInput(
                    sender = msg.person?.name?.toString(),
                    body = msg.text?.toString(),
                    timestamp = if (msg.timestamp > 0) msg.timestamp else sbn.postTime,
                    isHistoric = false
                )
            }
            historic + current
        } else {
            emptyList()
        }

        val rawLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()

        val isSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0

        val payload = RawNotificationPayload(
            notificationKey = sbn.key ?: "${sbn.packageName}:${sbn.id}:${sbn.postTime}",
            packageName = sbn.packageName,
            notificationTag = sbn.tag,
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
            textLines = rawLines
        )

        return extractFromPayload(payload)
    }

    fun extractFromPayload(payload: RawNotificationPayload): ExtractedNotification? {
        val pkg = payload.packageName?.trim().orEmpty()
        if (pkg.isEmpty()) return null

        val primaryTitle = payload.bigTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: payload.title?.trim()?.takeIf { it.isNotEmpty() }
            ?: payload.conversationTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null

        val parsedTitleParts = splitGroupAndSender(primaryTitle)
        val rawConvTitle = payload.conversationTitle?.trim()?.takeIf { it.isNotEmpty() }
        val cleanConvTitle = when {
            rawConvTitle != null -> stripTrailingMessageCount(rawConvTitle)
            parsedTitleParts != null -> parsedTitleParts.first
            else -> stripTrailingMessageCount(primaryTitle)
        }
        val fallbackSender = parsedTitleParts?.second ?: cleanConvTitle
        val detectedGroup = payload.isGroupConversation ||
            parsedTitleParts != null ||
            (payload.notificationTag?.contains("@g.us") == true)

        // 1. MessagingStyle (WhatsApp, Telegram, Signal, Google Messages, etc.)
        val extractedMessaging = payload.messagingMessages.mapNotNull { msg ->
            val body = msg.body?.trim().orEmpty()
            if (body.isEmpty() || isNoiseText(body)) return@mapNotNull null
            val sender = msg.sender?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackSender
            ExtractedMessage(
                sender = sender,
                body = body,
                timestamp = if (msg.timestamp > 0) msg.timestamp else payload.postTime,
                isHistoric = msg.isHistoric
            )
        }

        if (extractedMessaging.isNotEmpty()) {
            val latest = extractedMessaging.last()
            val hasDeleted = extractedMessaging.any { isDeletedText(it.body) }
            val summary = if (extractedMessaging.size == 1) {
                if (detectedGroup) "${latest.sender}: ${latest.body}" else latest.body
            } else {
                extractedMessaging.joinToString("\n") { "${it.sender}: ${it.body}" }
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
                messages = extractedMessaging,
                postTime = payload.postTime
            )
        }

        // 2. InboxStyle (EXTRA_TEXT_LINES) — captures bundled multi-line notifications
        val cleanedLines = payload.textLines
            .map { it.trim() }
            .filter { it.isNotEmpty() && !isNoiseText(it) }

        if (cleanedLines.isNotEmpty()) {
            val lineMessages = cleanedLines.mapIndexed { idx, line ->
                parseInboxLine(line, fallbackSender, payload.postTime + idx)
            }
            val hasDeleted = lineMessages.any { isDeletedText(it.body) }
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
                postTime = payload.postTime
            )
        }

        // 3. BigTextStyle / Standard fallback
        val big = payload.bigText?.trim()?.takeIf { it.isNotEmpty() }
        val short = payload.text?.trim()?.takeIf { it.isNotEmpty() }
        val chosenBody = big ?: short ?: return null

        if (isNoiseText(chosenBody)) return null
        if (payload.isGroupSummary && SUMMARY_COUNTER_REGEX.matches(chosenBody)) {
            return null
        }

        val singleMsg = ExtractedMessage(
            sender = fallbackSender,
            body = chosenBody,
            timestamp = payload.postTime,
            isHistoric = false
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
            isDeletedMarker = isDeletedText(chosenBody),
            messages = listOf(singleMsg),
            postTime = payload.postTime
        )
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
        return text.trim().lowercase() in DELETED_MESSAGE_MARKERS
    }
}

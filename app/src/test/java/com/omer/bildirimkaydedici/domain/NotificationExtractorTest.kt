package com.omer.bildirimkaydedici.domain

import android.service.notification.NotificationListenerService
import com.omer.bildirimkaydedici.data.repo.NotificationRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationExtractorTest {

    @Test
    fun extractsAllMessagesFromMessagingStyleGroupBundle() {
        val payload = RawNotificationPayload(
            notificationKey = "0|com.whatsapp|1|null|101",
            packageName = "com.whatsapp",
            title = "4 yeni mesaj",
            bigTitle = null,
            text = "Süper, akşam görüşürüz!",
            bigText = null,
            subText = "4 mesaj",
            conversationTitle = "Aile Grubu",
            isGroupConversation = true,
            isGroupSummary = false,
            postTime = 1_700_000_040_000L,
            messagingMessages = listOf(
                RawMessageInput("Ahmet", "Marketten ekmek alalım mı?", 1_700_000_010_000L, isHistoric = true),
                RawMessageInput("Ayşe", "2 tane al lütfen", 1_700_000_020_000L, isHistoric = false),
                RawMessageInput("Ahmet", "Tamam süt de alıyorum", 1_700_000_030_000L, isHistoric = false),
                RawMessageInput("Mehmet", "Süper, akşam görüşürüz!", 1_700_000_040_000L, isHistoric = false)
            )
        )

        val extracted = NotificationExtractor.extractFromPayload(payload)
        assertNotNull(extracted)
        requireNotNull(extracted)

        assertEquals(NotificationStyleType.MESSAGING, extracted.styleType)
        assertEquals("Aile Grubu", extracted.conversationTitle)
        assertTrue(extracted.isGroupConversation)
        assertEquals(4, extracted.messages.size)
        assertEquals("Ahmet", extracted.messages[0].sender)
        assertEquals("Marketten ekmek alalım mı?", extracted.messages[0].body)
        assertEquals("Ayşe", extracted.messages[1].sender)
        assertEquals("Mehmet", extracted.senderName)
        assertTrue(extracted.summaryBody.contains("2 tane al lütfen"))
        assertTrue(extracted.summaryBody.contains("Tamam süt de alıyorum"))
    }

    @Test
    fun extractsInboxStyleLinesAndResolvesSenders() {
        val payload = RawNotificationPayload(
            notificationKey = "0|com.whatsapp|2|null|101",
            packageName = "com.whatsapp",
            title = "WhatsApp",
            bigTitle = null,
            text = "2 yeni mesaj",
            bigText = null,
            subText = null,
            conversationTitle = null,
            isGroupConversation = false,
            isGroupSummary = true,
            postTime = 50_000L,
            textLines = listOf(
                "Can: Dosyayı attım",
                "Zeynep: İndiriyorum şimdi"
            )
        )

        val extracted = NotificationExtractor.extractFromPayload(payload)
        assertNotNull(extracted)
        requireNotNull(extracted)

        assertEquals(NotificationStyleType.INBOX, extracted.styleType)
        assertEquals(2, extracted.messages.size)
        assertEquals("Can", extracted.messages[0].sender)
        assertEquals("Dosyayı attım", extracted.messages[0].body)
        assertEquals("Zeynep", extracted.messages[1].sender)
        assertEquals("İndiriyorum şimdi", extracted.messages[1].body)
    }

    @Test
    fun ignoresSummaryCounterWithoutLinesAndNoiseText() {
        val summaryCounterOnly = RawNotificationPayload(
            notificationKey = "k1",
            packageName = "com.whatsapp",
            title = "WhatsApp",
            bigTitle = null,
            text = "4 yeni mesaj",
            bigText = null,
            subText = null,
            conversationTitle = null,
            isGroupConversation = false,
            isGroupSummary = true,
            postTime = 1_000L
        )
        assertNull(NotificationExtractor.extractFromPayload(summaryCounterOnly))

        val noiseOnly = summaryCounterOnly.copy(
            isGroupSummary = false,
            text = "Yeni mesajlar kontrol ediliyor"
        )
        assertNull(NotificationExtractor.extractFromPayload(noiseOnly))
    }

    @Test
    fun bigTextTakesPrecedenceOverShortText() {
        val payload = RawNotificationPayload(
            notificationKey = "k2",
            packageName = "com.google.android.gm",
            title = "Fatura Bildirimi",
            bigTitle = null,
            text = "Kısa önizleme...",
            bigText = "Detaylı fatura metni burada yer alıyor.",
            subText = "hesap@gmail.com",
            conversationTitle = null,
            isGroupConversation = false,
            isGroupSummary = false,
            postTime = 2_000L
        )

        val extracted = NotificationExtractor.extractFromPayload(payload)
        assertNotNull(extracted)
        assertEquals(NotificationStyleType.BIG_TEXT, extracted?.styleType)
        assertEquals("Detaylı fatura metni burada yer alıyor.", extracted?.summaryBody)
        assertEquals("hesap@gmail.com", extracted?.subText)
    }

    @Test
    fun messageFingerprintDeduplicatesWithinTwoSecondBucket() {
        val m1 = ExtractedMessage("Ali", "Selam", 1_700_000_000_200L)
        val m2 = ExtractedMessage("Ali", "Selam", 1_700_000_001_800L)
        val m3 = ExtractedMessage("Ali", "Selam", 1_700_000_005_000L)

        assertEquals(
            m1.fingerprint("com.whatsapp", "Ali"),
            m2.fingerprint("com.whatsapp", "Ali")
        )
        assertFalse(
            m1.fingerprint("com.whatsapp", "Ali") == m3.fingerprint("com.whatsapp", "Ali")
        )
    }

    @Test
    fun removalReasonFlagsAppRecalls() {
        assertTrue(RemovalReason.isAppRecalled(NotificationListenerService.REASON_APP_CANCEL))
        assertTrue(RemovalReason.isAppRecalled(NotificationListenerService.REASON_APP_CANCEL_ALL))
        assertFalse(RemovalReason.isAppRecalled(NotificationListenerService.REASON_CANCEL))
        assertTrue(RemovalReason.describe(NotificationListenerService.REASON_APP_CANCEL).contains("geri çekildi"))
    }

    @Test
    fun mergeMessagesPreservesDeletedPreviousMessagesWithoutDuplicates() {
        val m1 = ExtractedMessage("Ahmet", "İlk mesaj", 10_000L)
        val m2 = ExtractedMessage("Ahmet", "Sonradan silinen mesaj", 20_000L)
        val m3 = ExtractedMessage("Ahmet", "Üçüncü mesaj", 30_000L)

        // Incoming bundle dropped m2 (e.g., sender deleted it) and added m3
        val merged = NotificationRepository.mergeMessages(
            packageName = "com.whatsapp",
            conversationTitle = "Ahmet",
            existing = listOf(m1, m2),
            incoming = listOf(m1, m3)
        )

        assertEquals(3, merged.size)
        assertEquals(listOf("İlk mesaj", "Sonradan silinen mesaj", "Üçüncü mesaj"), merged.map { it.body })
    }

    @Test
    fun whatsappGroupMessagesFromDifferentSendersShareSingleConversationKey() {
        val msgFromAhmet = NotificationExtractor.extractFromPayload(
            RawNotificationPayload(
                notificationKey = "0|com.whatsapp|1|120363999@g.us|101",
                packageName = "com.whatsapp",
                notificationTag = "120363999@g.us",
                title = "Proje Grubu: Ahmet",
                bigTitle = null,
                text = "Akşam hazır mıyız?",
                bigText = null,
                subText = null,
                conversationTitle = null,
                isGroupConversation = false,
                isGroupSummary = false,
                postTime = 10_000L
            )
        )
        val msgFromAyse = NotificationExtractor.extractFromPayload(
            RawNotificationPayload(
                notificationKey = "0|com.whatsapp|1|120363999@g.us|101",
                packageName = "com.whatsapp",
                notificationTag = "120363999@g.us",
                title = "Proje Grubu (2 mesaj): Ayşe",
                bigTitle = null,
                text = "Evet hazırım!",
                bigText = null,
                subText = null,
                conversationTitle = "Proje Grubu (2 mesaj)",
                isGroupConversation = true,
                isGroupSummary = false,
                postTime = 20_000L
            )
        )

        assertNotNull(msgFromAhmet)
        assertNotNull(msgFromAyse)
        requireNotNull(msgFromAhmet)
        requireNotNull(msgFromAyse)

        assertEquals(msgFromAhmet.conversationKey(), msgFromAyse.conversationKey())
        assertEquals("Proje Grubu", msgFromAhmet.conversationTitle)
        assertEquals("Proje Grubu", msgFromAyse.conversationTitle)
        assertEquals("Ahmet", msgFromAhmet.senderName)
        assertEquals("Ayşe", msgFromAyse.senderName)
        assertTrue(msgFromAhmet.isGroupConversation)
        assertTrue(msgFromAyse.isGroupConversation)
    }
}

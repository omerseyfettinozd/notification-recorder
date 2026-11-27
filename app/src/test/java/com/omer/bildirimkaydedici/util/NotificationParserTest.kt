package com.omer.bildirimkaydedici.util

import com.omer.bildirimkaydedici.room.NotificationEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationParserTest {

    @Test
    fun parse_prefersBigTextOverShortText() {
        val parsed = NotificationParser.parse(
            packageName = "com.whatsapp",
            title = "Ahmet",
            text = "Kısa...",
            bigText = "Uzun mesaj içeriği burada",
            postTime = 1_000L,
            isGroupSummary = false
        )
        assertNotNull(parsed)
        assertEquals("Uzun mesaj içeriği burada", parsed?.text)
    }

    @Test
    fun parse_ignoresSummaryAndCheckingMessages() {
        assertNull(
            NotificationParser.parse(
                packageName = "com.whatsapp",
                title = "WhatsApp",
                text = "2 mesaj",
                bigText = null,
                postTime = 1_000L,
                isGroupSummary = true
            )
        )
        assertNull(
            NotificationParser.parse(
                packageName = "com.whatsapp",
                title = "WhatsApp",
                text = "Yeni mesajlar kontrol ediliyor",
                bigText = null,
                postTime = 1_000L
            )
        )
    }

    @Test
    fun isDuplicate_detectsRepeatedPostWithinWindow() {
        val latest = NotificationEntity(
            id = 1,
            packageName = "com.whatsapp",
            title = "Ali",
            text = "Selam",
            postTime = 10_000L
        )
        val sameSoon = ParsedNotification("com.whatsapp", "Ali", "Selam", 11_500L)
        val sameLater = ParsedNotification("com.whatsapp", "Ali", "Selam", 20_000L)
        val different = ParsedNotification("com.whatsapp", "Ali", "Naber", 11_500L)

        assertTrue(NotificationParser.isDuplicate(latest, sameSoon))
        assertFalse(NotificationParser.isDuplicate(latest, sameLater))
        assertFalse(NotificationParser.isDuplicate(latest, different))
    }
}

package com.omer.bildirimkaydedici.util

import com.omer.bildirimkaydedici.room.NotificationEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationFilterTest {

    private val sample = listOf(
        NotificationEntity(1, "com.whatsapp", "Ahmet", "Akşam buluşalım mı?", 100_000L),
        NotificationEntity(2, "org.telegram.messenger", "Kanal", "Yeni duyuru", 100_500L),
        NotificationEntity(3, "com.example.customapp", "Sistem", "Güncelleme hazır", 50_000L)
    )

    @Test
    fun friendlyAppName_resolvesKnownAndFallbackPackages() {
        assertEquals("WhatsApp", NotificationFilter.friendlyAppName("com.whatsapp"))
        assertEquals("Telegram", NotificationFilter.friendlyAppName("org.telegram.messenger"))
        assertEquals("Customapp", NotificationFilter.friendlyAppName("com.example.customapp"))
    }

    @Test
    fun filter_matchesQueryAndPackage() {
        val byQuery = NotificationFilter.filter(sample, "buluşalım", null)
        assertEquals(listOf(1), byQuery.map { it.id })

        val byApp = NotificationFilter.filter(sample, "", "org.telegram.messenger")
        assertEquals(listOf(2), byApp.map { it.id })

        val byAppName = NotificationFilter.filter(sample, "telegram", null)
        assertEquals(listOf(2), byAppName.map { it.id })
    }

    @Test
    fun countToday_countsOnlyItemsFromCurrentDay() {
        val now = 1_700_000_000_000L
        val items = listOf(
            NotificationEntity(1, "com.whatsapp", "A", "Bugün", now - 1_000L),
            NotificationEntity(2, "com.whatsapp", "B", "Eski", now - 2 * 86_400_000L)
        )
        assertEquals(1, NotificationFilter.countToday(items, now))
    }

    @Test
    fun exportAsJson_containsFriendlyAppAndText() {
        val json = NotificationFilter.exportAsJson(listOf(sample.first()))
        assertTrue(json.contains("\"app\": \"WhatsApp\""))
        assertTrue(json.contains("Akşam buluşalım mı?"))
    }
}

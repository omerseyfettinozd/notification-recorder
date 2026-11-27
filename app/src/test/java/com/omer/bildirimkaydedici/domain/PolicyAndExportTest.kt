package com.omer.bildirimkaydedici.domain

import com.omer.bildirimkaydedici.data.db.NotificationRecordEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PolicyAndExportTest {

    @Test
    fun appFilterPolicy_handlesAllThreeModesAndSelfPackage() {
        val own = "com.omer.bildirimkaydedici"
        val selected = setOf("com.whatsapp", "org.telegram.messenger")

        assertFalse(AppFilterPolicy.shouldRecord(own, own, MonitorMode.ALL, selected))
        assertTrue(AppFilterPolicy.shouldRecord("com.instagram.android", own, MonitorMode.ALL, selected))

        assertTrue(AppFilterPolicy.shouldRecord("com.whatsapp", own, MonitorMode.ALLOWLIST, selected))
        assertFalse(AppFilterPolicy.shouldRecord("com.instagram.android", own, MonitorMode.ALLOWLIST, selected))

        assertFalse(AppFilterPolicy.shouldRecord("com.whatsapp", own, MonitorMode.BLOCKLIST, selected))
        assertTrue(AppFilterPolicy.shouldRecord("com.instagram.android", own, MonitorMode.BLOCKLIST, selected))
    }

    @Test
    fun exportFormatter_producesValidJsonAndEscapedCsv() {
        val record = NotificationRecordEntity(
            id = 7,
            notificationKey = "k7",
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            conversationTitle = "Ahmet",
            senderName = "Ahmet",
            title = "Ahmet",
            body = "Selam, \"naber\"?\nİkinci satır",
            subText = null,
            bigText = null,
            styleType = "MESSAGING",
            messageCount = 2,
            messagesJson = """[{"sender":"Ahmet","body":"Selam","timestamp":1000}]""",
            isGroup = false,
            postTime = 1_700_000_000_000L,
            isRemoved = true,
            isAppRecalled = true,
            removedReason = "Uygulama tarafından geri çekildi",
            removedTime = 1_700_000_010_000L,
            fingerprint = "fp7"
        )

        val json = ExportFormatter.toJson(listOf(record))
        assertTrue(json.contains("\"appName\": \"WhatsApp\""))
        assertTrue(json.contains("\"isRemoved\": true"))
        assertTrue(json.contains("\"messageCount\": 2"))

        val csv = ExportFormatter.toCsv(listOf(record))
        assertTrue(csv.startsWith("id,formattedTime,appName"))
        assertTrue(csv.contains("\"Selam, \"\"naber\"\"?\nİkinci satır\""))
        assertEquals("\"a,b\"", ExportFormatter.escapeCsv("a,b"))
        assertEquals("plain", ExportFormatter.escapeCsv("plain"))
    }
}

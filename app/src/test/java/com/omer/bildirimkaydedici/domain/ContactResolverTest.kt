package com.omer.bildirimkaydedici.domain

import com.omer.bildirimkaydedici.data.repo.NotificationRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactResolverTest {

    @Test
    fun normalizesMessageCountSuffixesWhitespaceAndCaseToSingleContact() {
        val store = InMemoryContactStore()
        val resolver = ContactResolver(store)

        val r1 = resolver.resolveOrCreate(
            ContactResolveRequest(
                packageName = "com.whatsapp",
                rawTitle = "Mehmet",
                timestamp = 1_000L
            )
        )
        val r2 = resolver.resolveOrCreate(
            ContactResolveRequest(
                packageName = "com.whatsapp",
                rawTitle = "Mehmet (2 mesaj)",
                timestamp = 2_000L
            )
        )
        val r3 = resolver.resolveOrCreate(
            ContactResolveRequest(
                packageName = "com.whatsapp",
                rawTitle = "mehmet ",
                timestamp = 3_000L
            )
        )
        val r4 = resolver.resolveOrCreate(
            ContactResolveRequest(
                packageName = "com.whatsapp",
                rawTitle = "Mehmet: 3 yeni mesaj",
                timestamp = 4_000L
            )
        )
        val r5 = resolver.resolveOrCreate(
            ContactResolveRequest(
                packageName = "com.whatsapp",
                rawTitle = "\u200EMehmet\uFE0F (4 messages)",
                timestamp = 5_000L
            )
        )

        assertEquals(r1.contact.id, r2.contact.id)
        assertEquals(r1.contact.id, r3.contact.id)
        assertEquals(r1.contact.id, r4.contact.id)
        assertEquals(r1.contact.id, r5.contact.id)
        assertEquals("Mehmet", r5.contact.displayName)
        assertEquals("contact:${r1.contact.id}", r5.contact.conversationKey)
        assertEquals(1, store.allContacts().size)
    }

    @Test
    fun sameShortcutIdResolvesToSameContactEvenWhenDisplayNameChanges() {
        val store = InMemoryContactStore()
        val resolver = ContactResolver(store)

        val first = resolver.resolveOrCreate(
            ContactResolveRequest(
                packageName = "com.whatsapp",
                rawTitle = "Mehmet",
                shortcutId = "wa_chat_905551112233",
                timestamp = 1_000L
            )
        )
        val renamedWithShortcut = resolver.resolveOrCreate(
            ContactResolveRequest(
                packageName = "com.whatsapp",
                rawTitle = "Mehmet (İş)",
                shortcutId = "wa_chat_905551112233",
                timestamp = 2_000L
            )
        )
        // Later notification arriving with only the new name and no shortcutId should still resolve via saved alias
        val nameOnlyFollowUp = resolver.resolveOrCreate(
            ContactResolveRequest(
                packageName = "com.whatsapp",
                rawTitle = "Mehmet (İş)",
                timestamp = 3_000L
            )
        )

        assertEquals(first.contact.id, renamedWithShortcut.contact.id)
        assertEquals(first.contact.id, nameOnlyFollowUp.contact.id)
        assertEquals(1, store.allContacts().size)
    }

    @Test
    fun resolvesGroupTitleWithSenderIntoSingleGroupAndSender() {
        val store = InMemoryContactStore()
        val resolver = ContactResolver(store)

        val r1 = resolver.resolveOrCreate(
            ContactResolveRequest(
                packageName = "com.whatsapp",
                rawTitle = "Au: Mehmet",
                timestamp = 10_000L
            )
        )
        val r2 = resolver.resolveOrCreate(
            ContactResolveRequest(
                packageName = "com.whatsapp",
                rawTitle = "Au (5 mesaj)",
                timestamp = 11_000L
            )
        )
        val r3 = resolver.resolveOrCreate(
            ContactResolveRequest(
                packageName = "com.whatsapp",
                rawTitle = "Ali @ Au",
                timestamp = 12_000L
            )
        )

        assertTrue(r1.isGroup)
        assertEquals("Au", r1.contact.displayName)
        assertEquals("Mehmet", r1.resolvedSenderName)
        assertEquals(r1.contact.id, r2.contact.id)
        assertEquals(r1.contact.id, r3.contact.id)
        assertEquals("Ali", r3.resolvedSenderName)
        assertEquals(1, store.allContacts().size)
    }

    @Test
    fun distributesWhatsAppSummaryLinesToIndividualContactsAndGroups() {
        val store = InMemoryContactStore()
        val resolver = ContactResolver(store)

        assertTrue(ContactResolver.isAppSummaryTitle("WhatsApp", appName = "WhatsApp", packageName = "com.whatsapp"))

        val entries = resolver.resolveSummaryLines(
            packageName = "com.whatsapp",
            lines = listOf(
                "Mehmet: Tamamdır hacı",
                "Au: Ali: selam",
                "Mehmet (2 mesaj): saat 22:15 gel",
                "Au (5 mesaj): Mehmet: fotoğraf attım"
            ),
            baseTimestamp = 20_000L
        )

        assertEquals(4, entries.size)
        // Must have created only 2 contacts: Mehmet (1-1) and Au (group) — never "WhatsApp"
        assertEquals(2, store.allContacts().size)
        assertFalse(store.allContacts().any { it.normalizedName == "whatsapp" })

        val mehmetEntries = entries.filter { !it.isGroup }
        val auEntries = entries.filter { it.isGroup }
        assertEquals(2, mehmetEntries.size)
        assertEquals(2, auEntries.size)

        assertEquals("Mehmet", mehmetEntries[0].contact.displayName)
        assertEquals("Mehmet", mehmetEntries[0].senderName)
        assertEquals("Tamamdır hacı", mehmetEntries[0].body)
        assertEquals("saat 22:15 gel", mehmetEntries[1].body)
        assertEquals(mehmetEntries[0].contact.id, mehmetEntries[1].contact.id)

        assertEquals("Au", auEntries[0].contact.displayName)
        assertEquals("Ali", auEntries[0].senderName)
        assertEquals("selam", auEntries[0].body)
        assertEquals("Mehmet", auEntries[1].senderName)
        assertEquals("fotoğraf attım", auEntries[1].body)
        assertEquals(auEntries[0].contact.id, auEntries[1].contact.id)
    }

    @Test
    fun sameNameInDifferentPackagesResolvesToSeparateContacts() {
        val store = InMemoryContactStore()
        val resolver = ContactResolver(store)

        val whatsappMehmet = resolver.resolveOrCreate(
            ContactResolveRequest(
                packageName = "com.whatsapp",
                rawTitle = "Mehmet",
                timestamp = 1_000L
            )
        )
        val telegramMehmet = resolver.resolveOrCreate(
            ContactResolveRequest(
                packageName = "org.telegram.messenger",
                rawTitle = "Mehmet",
                timestamp = 2_000L
            )
        )

        assertNotEquals(whatsappMehmet.contact.id, telegramMehmet.contact.id)
        assertEquals("com.whatsapp", whatsappMehmet.contact.packageName)
        assertEquals("org.telegram.messenger", telegramMehmet.contact.packageName)
        assertEquals(2, store.allContacts().size)
    }

    @Test
    fun jidTagDetectsGroupAndTurkishCaseNormalizationWorks() {
        val store = InMemoryContactStore()
        val resolver = ContactResolver(store)

        val groupByJid = resolver.resolveOrCreate(
            ContactResolveRequest(
                packageName = "com.whatsapp",
                rawTitle = "İstanbul Ekibi",
                notificationTag = "120363000123456789@g.us",
                timestamp = 1_000L
            )
        )
        val groupByLowerName = resolver.resolveOrCreate(
            ContactResolveRequest(
                packageName = "com.whatsapp",
                rawTitle = "istanbul ekibi (3 mesaj)",
                timestamp = 2_000L
            )
        )

        assertTrue(groupByJid.isGroup)
        assertEquals(groupByJid.contact.id, groupByLowerName.contact.id)

        // Contact-based fingerprint keeps deletion diff intact across title variations
        val contactId = groupByJid.contact.id
        val m1 = ExtractedMessage("Ali", "İlk mesaj", 10_000L)
        val m2 = ExtractedMessage("Ali", "Silinecek gizli mesaj", 15_000L)
        val deletedMarker = ExtractedMessage("Ali", "Bu mesaj silindi", 20_000L, isDeleted = true)

        val deleted = NotificationRepository.findDeletedOriginalsFromActiveDiff(
            contactId = contactId,
            existing = listOf(m1, m2),
            incoming = listOf(m1, deletedMarker)
        )
        assertEquals(1, deleted.size)
        assertEquals("Silinecek gizli mesaj", deleted.first().body)
    }

    @Test
    fun replyFromNotificationTitledSizLandsInPartnerChatViaHashedTag() {
        val store = InMemoryContactStore()
        val resolver = ContactResolver(store)
        val civiiTag = "Rz7N9oC90AXnDStqBE1C+VFxuhD8k8nLMPY8OmLUSqs=\n"
        val mehmetTag = "A/g5ggUr4v9t1G35Z/E+olzQzyMopmHiUfOwIqzJVWY="

        val civii = resolver.resolveOrCreate(
            ContactResolveRequest("com.whatsapp", rawTitle = "Çivii", senderName = "Çivii", notificationTag = civiiTag, timestamp = 1L)
        )
        val mehmet = resolver.resolveOrCreate(
            ContactResolveRequest("com.whatsapp", rawTitle = "Mehmet", senderName = "Mehmet", notificationTag = mehmetTag, timestamp = 2L)
        )
        // WhatsApp re-posts the chat titled "Siz" after a reply from the notification.
        val replyToCivii = resolver.resolveOrCreate(
            ContactResolveRequest("com.whatsapp", rawTitle = "Siz", senderName = "Siz", notificationTag = civiiTag, timestamp = 3L)
        )
        val replyToMehmet = resolver.resolveOrCreate(
            ContactResolveRequest("com.whatsapp", rawTitle = "Siz", senderName = "Siz", notificationTag = mehmetTag, timestamp = 4L)
        )

        assertEquals(civii.contact.id, replyToCivii.contact.id)
        assertEquals("Çivii", replyToCivii.contact.displayName)
        assertEquals(mehmet.contact.id, replyToMehmet.contact.id)
        assertEquals("Mehmet", replyToMehmet.contact.displayName)
        assertEquals(2, store.allContacts().size)
        assertFalse(store.allAliases().keys.any { it.endsWith("name:siz") })
    }

    @Test
    fun selfTitleWithoutTagFallsBackToPartnerSender() {
        val store = InMemoryContactStore()
        val resolver = ContactResolver(store)
        val civii = resolver.resolveOrCreate(
            ContactResolveRequest("com.whatsapp", rawTitle = "Çivii", timestamp = 1L)
        )
        val reply = resolver.resolveOrCreate(
            ContactResolveRequest("com.whatsapp", rawTitle = "Siz", senderName = "Çivii", timestamp = 2L)
        )
        assertEquals(civii.contact.id, reply.contact.id)
        assertTrue(ContactResolver.isSelfName("You"))
        assertFalse(ContactResolver.isSelfName("Sena"))
        assertEquals(
            "Rz7N9oC90AXnDStqBE1C+VFxuhD8k8nLMPY8OmLUSqs=",
            ContactResolver.tagFromNotificationKey("0|com.whatsapp|1|Rz7N9oC90AXnDStqBE1C+VFxuhD8k8nLMPY8OmLUSqs=\n|10262")
        )
        assertEquals(null, ContactResolver.tagFromNotificationKey("0|com.whatsapp|1|null|10262"))
    }
}

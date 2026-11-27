package com.omer.bildirimkaydedici

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.omer.bildirimkaydedici.data.db.AppDatabase
import com.omer.bildirimkaydedici.data.db.AppRuleEntity
import com.omer.bildirimkaydedici.data.db.ChatMessageEntity
import com.omer.bildirimkaydedici.data.db.NotificationRecordEntity
import com.omer.bildirimkaydedici.data.media.NotificationMediaStore
import com.omer.bildirimkaydedici.data.repo.NotificationRepository
import com.omer.bildirimkaydedici.domain.ExtractedMessage
import com.omer.bildirimkaydedici.domain.ExtractedNotification
import com.omer.bildirimkaydedici.domain.NotificationStyleType
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class DatabaseInstrumentedTest {

    private lateinit var db: AppDatabase

    @Before
    fun setup() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun deduplicatesRepeatedChatMessagesAndTracksRecall() = runBlocking {
        val chatDao = db.chatMessageDao()
        val recordDao = db.notificationRecordDao()
        val key = "0|com.whatsapp|123"

        recordDao.insert(
            NotificationRecordEntity(
                notificationKey = key,
                packageName = "com.whatsapp",
                appName = "WhatsApp",
                conversationTitle = "Test Grubu",
                senderName = "Ali",
                title = "Test Grubu",
                body = "Ali: Merhaba\nVeli: Selam",
                subText = null,
                bigText = null,
                styleType = "MESSAGING",
                messageCount = 2,
                messagesJson = "[]",
                isGroup = true,
                postTime = 10_000L,
                fingerprint = "fp1"
            )
        )

        val msg1 = ChatMessageEntity(
            notificationKey = key,
            conversationKey = "com.whatsapp::Test Grubu",
            conversationTitle = "Test Grubu",
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            senderName = "Ali",
            body = "Merhaba",
            messageTimestamp = 10_000L,
            isGroup = true,
            isHistoric = false,
            uniqueFingerprint = "com.whatsapp|Test Grubu|Ali|Merhaba|5"
        )
        val msg2 = msg1.copy(
            senderName = "Veli",
            body = "Selam",
            messageTimestamp = 11_000L,
            uniqueFingerprint = "com.whatsapp|Test Grubu|Veli|Selam|5"
        )

        // Insert twice to verify unique index prevents duplicate chat messages
        chatDao.insertAllIgnore(listOf(msg1, msg2))
        chatDao.insertAllIgnore(listOf(msg1, msg2))

        val storedMessages = chatDao.observeMessagesForConversation("com.whatsapp::Test Grubu").first()
        assertEquals(2, storedMessages.size)

        // Simulate app recall
        recordDao.markRemovedByKey(key, isAppRecalled = true, reason = "Geri çekildi", removedTime = 15_000L)
        chatDao.markRecalledByKey(key)

        val records = recordDao.observeAll().first()
        assertTrue(records.first().isRemoved)
        assertTrue(records.first().isAppRecalled)

        val conversations = chatDao.observeConversations().first()
        assertEquals(1, conversations.size)
        assertEquals(2, conversations.first().messageCount)
        assertEquals(2, conversations.first().recalledCount)
    }

    @Test
    fun appRuleDaoPersistsSelectionState() = runBlocking {
        val ruleDao = db.appRuleDao()
        ruleDao.upsertAll(
            listOf(
                AppRuleEntity("com.whatsapp", "WhatsApp", isSelected = true, isSystemApp = false),
                AppRuleEntity("com.android.systemui", "System UI", isSelected = false, isSystemApp = true)
            )
        )
        val selected = ruleDao.getSelectedPackagesOnce()
        assertEquals(listOf("com.whatsapp"), selected)
    }

    @Test
    fun capturesAndDeduplicatesRealBitmapMediaAndCleansOrphans() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = NotificationMediaStore(ctx)
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.CYAN)
        }
        val path1 = store.saveBitmap(bmp)
        val path2 = store.saveBitmap(bmp)
        assertNotNull(path1)
        assertEquals(path1, path2)
        assertTrue(File(path1!!).exists())

        store.cleanupOrphanFiles(emptySet())
        assertFalse(File(path1).exists())
    }

    @Test
    fun repositoryTracksExactDeletedContentAcrossBothActiveUpdateAndDismissedNotice() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val repo = NotificationRepository(ctx)
        repo.clearAll()

        // 1. Active notification updated with "Bu mesaj silindi" -> diff shows exact deleted content
        val activeKey = "0|com.whatsapp|diff|1"
        repo.saveExtractedNotification(
            ExtractedNotification(
                notificationKey = activeKey,
                packageName = "com.whatsapp",
                conversationTitle = "Selin",
                senderName = "Selin",
                title = "Selin",
                summaryBody = "Selam, şifre 9876",
                subText = null,
                bigText = null,
                styleType = NotificationStyleType.MESSAGING,
                isGroupConversation = false,
                isDeletedMarker = false,
                messages = listOf(ExtractedMessage("Selin", "Selam, şifre 9876", 100_000L)),
                postTime = 100_000L
            )
        )
        repo.saveExtractedNotification(
            ExtractedNotification(
                notificationKey = activeKey,
                packageName = "com.whatsapp",
                conversationTitle = "Selin",
                senderName = "Selin",
                title = "Selin",
                summaryBody = "Bu mesaj silindi",
                subText = null,
                bigText = null,
                styleType = NotificationStyleType.MESSAGING,
                isGroupConversation = false,
                isDeletedMarker = true,
                messages = listOf(ExtractedMessage("Selin", "Bu mesaj silindi", 105_000L, isDeleted = true)),
                postTime = 105_000L
            )
        )

        val recordsAfterActiveDiff = repo.observeAllRecords().first()
        assertEquals(1, recordsAfterActiveDiff.size)
        val rec = recordsAfterActiveDiff.first()
        assertTrue(rec.isAppRecalled)
        assertTrue(rec.recalledSummary?.contains("Selam, şifre 9876") == true)

        // 2. Dismissed first, then fresh "Bu mesaj silindi" notification arrives
        repo.markNotificationRemoved(activeKey, reason = 1, removedTime = 110_000L)
        repo.saveExtractedNotification(
            ExtractedNotification(
                notificationKey = "0|com.whatsapp|new_group|1",
                packageName = "com.whatsapp",
                conversationTitle = "Gizli Grup",
                senderName = "Burak",
                title = "Gizli Grup",
                summaryBody = "Burak: Saat 23:00'te oradayım",
                subText = null,
                bigText = null,
                styleType = NotificationStyleType.MESSAGING,
                isGroupConversation = true,
                isDeletedMarker = false,
                messages = listOf(ExtractedMessage("Burak", "Saat 23:00'te oradayım", 200_000L)),
                postTime = 200_000L
            )
        )
        repo.markNotificationRemoved("0|com.whatsapp|new_group|1", reason = 1, removedTime = 205_000L)
        repo.saveExtractedNotification(
            ExtractedNotification(
                notificationKey = "0|com.whatsapp|new_group|2",
                packageName = "com.whatsapp",
                conversationTitle = "Gizli Grup",
                senderName = "Burak",
                title = "Gizli Grup",
                summaryBody = "Burak: Bu mesaj silindi",
                subText = null,
                bigText = null,
                styleType = NotificationStyleType.MESSAGING,
                isGroupConversation = true,
                isDeletedMarker = true,
                messages = listOf(ExtractedMessage("Burak", "Bu mesaj silindi", 210_000L, isDeleted = true)),
                postTime = 210_000L
            )
        )

        val allAfterFallback = repo.observeAllRecords().first()
        val deletedRecord = allAfterFallback.first { it.notificationKey == "0|com.whatsapp|new_group|2" }
        assertTrue(deletedRecord.recalledSummary?.contains("Saat 23:00'te oradayım") == true)
        repo.clearAll()
    }

    @Test
    fun concurrentMultiPersonAndMultiGroupWithVideoAndPhotoStayIsolated() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val repo = NotificationRepository(ctx)
        val store = NotificationMediaStore(ctx)
        repo.clearAll()

        // Create tiny valid video & audio files via streaming Uri capture (FileProvider self-read test)
        val srcVideo = File(ctx.cacheDir, "sample_test.mp4").apply {
            writeBytes(byteArrayOf(0, 0, 0, 24, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(), 'm'.code.toByte(), 'p'.code.toByte(), '4'.code.toByte(), '2'.code.toByte(), 0, 0, 0, 0))
        }
        val savedVideo = store.saveMediaFromUri(android.net.Uri.fromFile(srcVideo), "video/mp4")
        assertNotNull(savedVideo)
        assertTrue(savedVideo!!.filePath.endsWith(".mp4"))

        val items = listOf(
            ExtractedNotification(
                notificationKey = "0|com.whatsapp|1|userA@s.whatsapp.net|101",
                packageName = "com.whatsapp",
                conversationTitle = "Emre",
                senderName = "Emre",
                title = "Emre",
                summaryBody = "Selam fotoğraf yolladım",
                subText = null,
                bigText = null,
                styleType = NotificationStyleType.MESSAGING,
                isGroupConversation = false,
                isDeletedMarker = false,
                messages = listOf(ExtractedMessage("Emre", "Selam fotoğraf yolladım", 300_000L)),
                postTime = 300_000L
            ),
            ExtractedNotification(
                notificationKey = "0|com.whatsapp|1|group1@g.us|101",
                packageName = "com.whatsapp",
                conversationTitle = "Ekip Grubu",
                senderName = "Deniz",
                title = "Ekip Grubu",
                summaryBody = "Deniz: [Video]",
                subText = null,
                bigText = null,
                styleType = NotificationStyleType.MESSAGING,
                isGroupConversation = true,
                isDeletedMarker = false,
                messages = listOf(
                    ExtractedMessage("Deniz", "[Video]", 301_000L, mediaPath = savedVideo.filePath, mediaMimeType = "video/mp4")
                ),
                postTime = 301_000L,
                mediaPaths = listOf(savedVideo.filePath)
            ),
            ExtractedNotification(
                notificationKey = "0|com.whatsapp|1|group2@g.us|101",
                packageName = "com.whatsapp",
                conversationTitle = "Aile Grubu",
                senderName = "Can",
                title = "Aile Grubu",
                summaryBody = "Can: Eve geldim",
                subText = null,
                bigText = null,
                styleType = NotificationStyleType.MESSAGING,
                isGroupConversation = true,
                isDeletedMarker = false,
                messages = listOf(ExtractedMessage("Can", "Eve geldim", 302_000L)),
                postTime = 302_000L
            )
        )

        coroutineScope {
            items.map { item ->
                async { repo.saveExtractedNotification(item) }
            }.awaitAll()
        }

        val conversations = repo.observeConversations().first()
        assertEquals(3, conversations.size)
        assertTrue(conversations.any { it.conversationTitle == "Emre" && !it.isGroup })
        assertTrue(conversations.any { it.conversationTitle == "Ekip Grubu" && it.isGroup && it.mediaCount == 1 })
        assertTrue(conversations.any { it.conversationTitle == "Aile Grubu" && it.isGroup })

        srcVideo.delete()
        repo.clearAll()
    }
}

package com.omer.bildirimkaydedici

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.omer.bildirimkaydedici.data.db.AppDatabase
import com.omer.bildirimkaydedici.data.db.AppRuleEntity
import com.omer.bildirimkaydedici.data.db.ChatMessageEntity
import com.omer.bildirimkaydedici.data.db.NotificationRecordEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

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
}

package com.omer.bildirimkaydedici

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.omer.bildirimkaydedici.data.repo.NotificationRepository
import com.omer.bildirimkaydedici.domain.ExtractedMessage
import com.omer.bildirimkaydedici.domain.ExtractedNotification
import com.omer.bildirimkaydedici.domain.NotificationStyleType
import com.omer.bildirimkaydedici.ui.MainActivity
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityComposeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun navigationTabsAndControlsWorkProperly() {
        composeRule.onNodeWithText("Bildirim Akışı").assertIsDisplayed()

        composeRule.onNodeWithText("Sohbetler").performClick()
        composeRule.onNodeWithText("Sohbet Geçmişi").assertIsDisplayed()

        composeRule.onNodeWithText("Uygulamalar").performClick()
        composeRule.onNodeWithText("Uygulama Kuralları").assertIsDisplayed()
        composeRule.onNodeWithText("Sadece Seçilenler").performClick()
        composeRule.onNodeWithText("Mesajlaşmalar").performClick()
        composeRule.onNodeWithText("Tüm Uygulamalar").performClick()
        composeRule.onNodeWithText("Tüm Uygulamalar İzleniyor").assertIsDisplayed()

        composeRule.onNodeWithText("Ayarlar").performClick()
        composeRule.onNodeWithText("Ayarlar & Tanılama").assertIsDisplayed()
        composeRule.onNodeWithText("7 Gün").performClick()
        composeRule.onNodeWithText("Sınırsız").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Bildirim İzni Ayarları").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun multiMessageNotificationAppearsInTimelineDetailAndConversations() {
        val repo = NotificationRepository(composeRule.activity.applicationContext)
        runBlocking {
            repo.clearAll()
            val now = System.currentTimeMillis()
            repo.saveExtractedNotification(
                ExtractedNotification(
                    notificationKey = "test|key|group",
                    packageName = "com.whatsapp",
                    conversationTitle = "UI Test Grubu",
                    senderName = "Ayşe",
                    title = "UI Test Grubu",
                    summaryBody = "Ahmet: Selam\nAyşe: Akşam hazır mıyız?",
                    subText = "2 mesaj",
                    bigText = null,
                    styleType = NotificationStyleType.MESSAGING,
                    isGroupConversation = true,
                    isDeletedMarker = false,
                    messages = listOf(
                        ExtractedMessage("Ahmet", "Selam", now - 2_000L),
                        ExtractedMessage("Ayşe", "Akşam hazır mıyız?", now - 1_000L)
                    ),
                    postTime = now
                )
            )
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("UI Test Grubu").fetchSemanticsNodes().isNotEmpty()
        }
        // Open detail bottom sheet
        composeRule.onNodeWithText("UI Test Grubu").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("TAM İÇERİK (2 mesaj / satır)").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Akşam hazır mıyız?").assertIsDisplayed()

        // Close sheet via close button and inspect Chats tab
        composeRule.onNodeWithContentDescription("Detayı Kapat").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sohbetler").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("UI Test Grubu").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("UI Test Grubu").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Selam").fetchSemanticsNodes().isNotEmpty()
        }

        runBlocking { repo.clearAll() }
    }
}

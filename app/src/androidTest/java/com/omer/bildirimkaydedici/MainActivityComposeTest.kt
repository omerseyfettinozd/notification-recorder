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
        composeRule.onNodeWithText("Tüm uygulamalar izleniyor").assertIsDisplayed()

        composeRule.onNodeWithText("Sohbetler").performClick()
        composeRule.onNodeWithText("Sohbetler").assertIsDisplayed()

        composeRule.onNodeWithText("Uygulamalar").performClick()
        composeRule.onNodeWithText("Hangi uygulamaların bildirimleri kaydedilsin?").assertIsDisplayed()
        composeRule.onNodeWithText("Sadece seçtiklerim").performClick()
        composeRule.onNodeWithText("Mesajlaşma uygulamaları").performClick()
        composeRule.onNodeWithText("Hepsi").performClick()

        composeRule.onNodeWithText("Ayarlar").performClick()
        composeRule.onNodeWithText("Kayıtları sakla").assertIsDisplayed()
        composeRule.onNodeWithText("7 gün").performClick()
        composeRule.onNodeWithText("Süresiz").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Servisi yeniden bağla").fetchSemanticsNodes().isNotEmpty()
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
            composeRule.onAllNodesWithText("UI Test Grubu", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        // Open detail bottom sheet
        composeRule.onNodeWithText("UI Test Grubu", substring = true).performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Tüm sohbeti aç").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Akşam hazır mıyız?").assertIsDisplayed()

        // Open full conversation via CTA button
        composeRule.onNodeWithText("Tüm sohbeti aç").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Selam").fetchSemanticsNodes().isNotEmpty()
        }

        // Navigate back
        composeRule.onNodeWithContentDescription("Geri").performClick()
        composeRule.waitForIdle()

        runBlocking { repo.clearAll() }
    }
}

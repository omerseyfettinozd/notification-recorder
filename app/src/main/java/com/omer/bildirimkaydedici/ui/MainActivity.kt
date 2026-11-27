package com.omer.bildirimkaydedici.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omer.bildirimkaydedici.ui.screens.AppSelectorScreen
import com.omer.bildirimkaydedici.ui.screens.ConversationDetailScreen
import com.omer.bildirimkaydedici.ui.screens.ConversationsScreen
import com.omer.bildirimkaydedici.ui.screens.SettingsScreen
import com.omer.bildirimkaydedici.ui.screens.TimelineScreen
import com.omer.bildirimkaydedici.ui.theme.CardOutline
import com.omer.bildirimkaydedici.ui.theme.KremaSurface
import com.omer.bildirimkaydedici.ui.theme.KurabiyeContainer
import com.omer.bildirimkaydedici.ui.theme.MutedText
import com.omer.bildirimkaydedici.ui.theme.NotificationRecorderTheme
import com.omer.bildirimkaydedici.ui.theme.NunitoFontFamily
import com.omer.bildirimkaydedici.ui.theme.OnPrimaryContainerBrown
import com.omer.bildirimkaydedici.ui.theme.SutBackground

enum class MainTab(val label: String, val icon: ImageVector) {
    TIMELINE("Akış", Icons.Rounded.NotificationsNone),
    CONVERSATIONS("Sohbetler", Icons.Rounded.ChatBubbleOutline),
    APPS("Uygulamalar", Icons.Rounded.GridView),
    SETTINGS("Ayarlar", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val statusBar = SystemBarStyle.light(SutBackground.toArgb(), SutBackground.toArgb())
        val navBar = SystemBarStyle.light(KremaSurface.toArgb(), KremaSurface.toArgb())
        enableEdgeToEdge(statusBarStyle = statusBar, navigationBarStyle = navBar)

        setContent {
            NotificationRecorderTheme {
                MainScaffold(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSystemHealth()
    }
}

@Composable
fun MainScaffold(viewModel: MainViewModel) {
    var activeTab by rememberSaveable { mutableStateOf(MainTab.TIMELINE) }
    var activeConversationKey by rememberSaveable { mutableStateOf<String?>(null) }

    val openConversationKey = activeConversationKey
    if (openConversationKey != null) {
        // Bottom navigation is hidden on ConversationDetailScreen
        ConversationDetailScreen(
            conversationKey = openConversationKey,
            viewModel = viewModel,
            onBack = { activeConversationKey = null }
        )
        return
    }

    Scaffold(
        containerColor = SutBackground,
        bottomBar = {
            SutluBottomNavigationBar(
                activeTab = activeTab,
                onSelectTab = { activeTab = it }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (activeTab) {
                MainTab.TIMELINE -> TimelineScreen(
                    viewModel = viewModel,
                    onOpenConversation = { key -> activeConversationKey = key }
                )
                MainTab.CONVERSATIONS -> ConversationsScreen(
                    viewModel = viewModel,
                    onOpenConversation = { key -> activeConversationKey = key }
                )
                MainTab.APPS -> AppSelectorScreen(viewModel = viewModel)
                MainTab.SETTINGS -> SettingsScreen(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun SutluBottomNavigationBar(
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(KremaSurface)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 1.dp, color = CardOutline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val interactionSource = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onSelectTab(tab) }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .height(32.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) KurabiyeContainer else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) OnPrimaryContainerBrown else MutedText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = tab.label,
                        fontFamily = NunitoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (selected) OnPrimaryContainerBrown else MutedText,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

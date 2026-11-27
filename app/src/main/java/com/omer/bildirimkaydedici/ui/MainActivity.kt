package com.omer.bildirimkaydedici.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import com.omer.bildirimkaydedici.ui.screens.AppSelectorScreen
import com.omer.bildirimkaydedici.ui.screens.ConversationsScreen
import com.omer.bildirimkaydedici.ui.screens.SettingsScreen
import com.omer.bildirimkaydedici.ui.screens.TimelineScreen
import com.omer.bildirimkaydedici.ui.theme.AccentBlue
import com.omer.bildirimkaydedici.ui.theme.AccentCyan
import com.omer.bildirimkaydedici.ui.theme.BgMain
import com.omer.bildirimkaydedici.ui.theme.BgSurface
import com.omer.bildirimkaydedici.ui.theme.NotificationRecorderTheme
import com.omer.bildirimkaydedici.ui.theme.TextMuted

enum class MainTab(val label: String, val icon: ImageVector) {
    TIMELINE("Akış", Icons.Rounded.Notifications),
    CONVERSATIONS("Sohbetler", Icons.AutoMirrored.Rounded.Chat),
    APPS("Uygulamalar", Icons.Rounded.Apps),
    SETTINGS("Ayarlar", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val darkBar = SystemBarStyle.dark(BgMain.toArgb())
        enableEdgeToEdge(statusBarStyle = darkBar, navigationBarStyle = darkBar)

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

    Scaffold(
        containerColor = BgMain,
        bottomBar = {
            NavigationBar(
                containerColor = BgSurface
            ) {
                MainTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { activeTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AccentCyan,
                            selectedTextColor = AccentCyan,
                            indicatorColor = AccentBlue.copy(alpha = 0.22f),
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (activeTab) {
                MainTab.TIMELINE -> TimelineScreen(viewModel)
                MainTab.CONVERSATIONS -> ConversationsScreen(viewModel)
                MainTab.APPS -> AppSelectorScreen(viewModel)
                MainTab.SETTINGS -> SettingsScreen(viewModel)
            }
        }
    }
}

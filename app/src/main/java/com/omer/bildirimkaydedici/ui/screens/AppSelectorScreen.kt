package com.omer.bildirimkaydedici.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omer.bildirimkaydedici.data.db.AppRuleEntity
import com.omer.bildirimkaydedici.domain.MonitorMode
import com.omer.bildirimkaydedici.ui.AppListTab
import com.omer.bildirimkaydedici.ui.MainViewModel
import com.omer.bildirimkaydedici.ui.components.AppPackageIcon
import com.omer.bildirimkaydedici.ui.components.EmptyStateView
import com.omer.bildirimkaydedici.ui.theme.AccentBlue
import com.omer.bildirimkaydedici.ui.theme.AccentCyan
import com.omer.bildirimkaydedici.ui.theme.AccentGreen
import com.omer.bildirimkaydedici.ui.theme.BgInput
import com.omer.bildirimkaydedici.ui.theme.BgSurface
import com.omer.bildirimkaydedici.ui.theme.BgSurfaceAlt
import com.omer.bildirimkaydedici.ui.theme.StrokeSubtle
import com.omer.bildirimkaydedici.ui.theme.TextMuted
import com.omer.bildirimkaydedici.ui.theme.TextPrimary

@Composable
fun AppSelectorScreen(viewModel: MainViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val filteredApps by viewModel.filteredAppRules.collectAsStateWithLifecycle()
    val allRules by viewModel.appRules.collectAsStateWithLifecycle()
    val searchQuery by viewModel.appSearchQuery.collectAsStateWithLifecycle()
    val activeTab by viewModel.appListTab.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncingApps.collectAsStateWithLifecycle()

    val selectedCount = allRules.count { it.isSelected }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Uygulama Kuralları",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = if (settings.monitorMode == MonitorMode.ALL) {
                        "Tüm uygulamalardan bildirim alınıyor"
                    } else {
                        "Seçili: $selectedCount uygulama"
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (isSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = AccentCyan,
                    strokeWidth = 2.dp
                )
            } else {
                IconButton(onClick = viewModel::syncInstalledApps) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Uygulamaları Yenile",
                        tint = AccentCyan
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 3 Monitor Mode Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MonitorMode.entries.forEach { mode ->
                val active = settings.monitorMode == mode
                Surface(
                    color = if (active) AccentBlue.copy(alpha = 0.2f) else BgSurface,
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(
                        width = if (active) 1.5.dp else 1.dp,
                        color = if (active) AccentCyan else StrokeSubtle
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { viewModel.setMonitorMode(mode) }
                ) {
                    Text(
                        text = mode.label,
                        color = if (active) TextPrimary else TextMuted,
                        fontSize = 11.5.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 2,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (settings.monitorMode == MonitorMode.ALL) {
            Surface(
                color = BgSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, StrokeSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AccentGreen)
                        Text(
                            text = "Tüm Uygulamalar İzleniyor",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    Text(
                        text = "Şu anda cihazdaki tüm uygulamalardan gelen bildirimler kaydediliyor. Belirli uygulamaları seçmek veya engellemek için yukarıdan bir filtre modu seç.",
                        color = TextMuted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.setMonitorMode(MonitorMode.ALLOWLIST) },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Uygulama Seç", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = viewModel::selectPopularMessagingApps,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.6f))
                        ) {
                            Text("Mesajlaşmalar", fontSize = 12.sp, color = AccentCyan)
                        }
                    }
                }
            }
            return
        }

        // Sub-tabs: Selected Only vs All Installed Apps
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = activeTab == AppListTab.SELECTED_ONLY,
                onClick = { viewModel.setAppListTab(AppListTab.SELECTED_ONLY) },
                label = { Text("Seçtiklerim ($selectedCount)", fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = BgSurface,
                    labelColor = TextMuted,
                    selectedContainerColor = AccentBlue.copy(alpha = 0.24f),
                    selectedLabelColor = AccentCyan
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = activeTab == AppListTab.SELECTED_ONLY,
                    borderColor = StrokeSubtle,
                    selectedBorderColor = AccentCyan
                )
            )

            FilterChip(
                selected = activeTab == AppListTab.ALL_APPS,
                onClick = { viewModel.setAppListTab(AppListTab.ALL_APPS) },
                label = { Text("Yüklü Uygulamalar", fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = BgSurface,
                    labelColor = TextMuted,
                    selectedContainerColor = AccentBlue.copy(alpha = 0.24f),
                    selectedLabelColor = AccentCyan
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = activeTab == AppListTab.ALL_APPS,
                    borderColor = StrokeSubtle,
                    selectedBorderColor = AccentCyan
                )
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = viewModel::updateAppSearchQuery,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Uygulama veya paket adı ara...", color = TextMuted, fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextMuted) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.updateAppSearchQuery("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Temizle", tint = TextMuted)
                    }
                }
            },
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = BgInput,
                unfocusedContainerColor = BgInput,
                focusedBorderColor = AccentCyan,
                unfocusedBorderColor = StrokeSubtle,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            )
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Quick Actions + System Apps Switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = viewModel::selectPopularMessagingApps,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, StrokeSubtle),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Mesajlaşmalar", fontSize = 11.sp, color = AccentCyan, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { viewModel.setAllAppsSelected(false) },
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, StrokeSubtle),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Seçimi Temizle", fontSize = 11.sp, color = TextMuted, maxLines = 1)
                }
            }

            if (activeTab == AppListTab.ALL_APPS) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Sistem", color = TextMuted, fontSize = 11.sp, maxLines = 1)
                    Switch(
                        checked = settings.showSystemApps,
                        onCheckedChange = viewModel::setShowSystemApps,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = AccentBlue
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (filteredApps.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.Apps,
                title = if (activeTab == AppListTab.SELECTED_ONLY) {
                    "Henüz seçili uygulama yok"
                } else {
                    "Uygulama bulunamadı"
                },
                subtitle = if (activeTab == AppListTab.SELECTED_ONLY) {
                    "\"Yüklü Uygulamalar\" sekmesine geçip izlemek veya engellemek istediğin uygulamaları işaretle."
                } else {
                    "Aramayı temizle veya sağ üstten uygulamaları yenile."
                }
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filteredApps, key = { it.packageName }) { rule ->
                    AppRuleRow(
                        rule = rule,
                        onToggle = { viewModel.toggleAppSelected(rule) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppRuleRow(
    rule: AppRuleEntity,
    onToggle: () -> Unit
) {
    Surface(
        color = BgSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (rule.isSelected) AccentCyan.copy(alpha = 0.55f) else StrokeSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppPackageIcon(
                packageName = rule.packageName,
                fallbackLabel = rule.appName,
                size = 38.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rule.appName,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = rule.packageName,
                    color = TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = rule.isSelected,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = AccentBlue,
                    uncheckedTrackColor = BgSurfaceAlt
                )
            )
        }
    }
}

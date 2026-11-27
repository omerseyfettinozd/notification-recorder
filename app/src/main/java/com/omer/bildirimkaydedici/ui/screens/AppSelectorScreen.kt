package com.omer.bildirimkaydedici.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omer.bildirimkaydedici.data.db.AppRuleEntity
import com.omer.bildirimkaydedici.domain.MonitorMode
import com.omer.bildirimkaydedici.ui.MainViewModel
import com.omer.bildirimkaydedici.ui.components.AppPackageIcon
import com.omer.bildirimkaydedici.ui.components.EmptyStateView
import com.omer.bildirimkaydedici.ui.components.LatteSearchBar
import com.omer.bildirimkaydedici.ui.components.SutluSectionHeader
import com.omer.bildirimkaydedici.ui.components.SutluSegmentedControl
import com.omer.bildirimkaydedici.ui.components.SutluSwitch
import com.omer.bildirimkaydedici.ui.theme.CardOutline
import com.omer.bildirimkaydedici.ui.theme.ChipBorder
import com.omer.bildirimkaydedici.ui.theme.DividerLine
import com.omer.bildirimkaydedici.ui.theme.EspressoText
import com.omer.bildirimkaydedici.ui.theme.KahvePrimary
import com.omer.bildirimkaydedici.ui.theme.KremaSurface
import com.omer.bildirimkaydedici.ui.theme.KurabiyeContainer
import com.omer.bildirimkaydedici.ui.theme.MutedText
import com.omer.bildirimkaydedici.ui.theme.NunitoFontFamily
import com.omer.bildirimkaydedici.ui.theme.OnPrimaryContainerBrown
import com.omer.bildirimkaydedici.ui.theme.OnPrimaryCream
import com.omer.bildirimkaydedici.ui.theme.SecondaryText
import com.omer.bildirimkaydedici.ui.theme.SutBackground

@Composable
fun AppSelectorScreen(viewModel: MainViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val filteredApps by viewModel.filteredAppRules.collectAsStateWithLifecycle()
    val allRules by viewModel.appRules.collectAsStateWithLifecycle()
    val searchQuery by viewModel.appSearchQuery.collectAsStateWithLifecycle()
    val todayCounts by viewModel.todayCountByPackage.collectAsStateWithLifecycle()

    val selectedCount = remember(allRules) { allRules.count { it.isSelected } }
    val selectedList = remember(filteredApps) { filteredApps.filter { it.isSelected } }
    val otherList = remember(filteredApps) { filteredApps.filterNot { it.isSelected } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SutBackground),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item(key = "header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Uygulamalar",
                        style = MaterialTheme.typography.displaySmall,
                        color = EspressoText
                    )
                    Text(
                        text = "Hangi uygulamaların bildirimleri kaydedilsin?",
                        fontFamily = NunitoFontFamily,
                        fontSize = 14.sp,
                        color = MutedText
                    )
                }

                // 3-way segmented control: Hepsi / Sadece seçtiklerim / Hariç tut
                SutluSegmentedControl(
                    items = listOf(MonitorMode.ALL, MonitorMode.ALLOWLIST, MonitorMode.BLOCKLIST),
                    selectedItem = settings.monitorMode,
                    labelProvider = { mode ->
                        when (mode) {
                            MonitorMode.ALL -> "Hepsi"
                            MonitorMode.ALLOWLIST -> "Sadece seçtiklerim"
                            MonitorMode.BLOCKLIST -> "Hariç tut"
                        }
                    },
                    onSelect = viewModel::setMonitorMode
                )

                // Kurabiye summary callout
                Surface(
                    color = KurabiyeContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = OnPrimaryContainerBrown,
                            modifier = Modifier.size(22.dp)
                        )
                        val summaryAnnotated = buildAnnotatedString {
                            when (settings.monitorMode) {
                                MonitorMode.ALL -> {
                                    withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) {
                                        append("Tüm uygulamalar")
                                    }
                                    append(" kaydediliyor. İstediğin uygulamaları aşağıdan seçebilirsin.")
                                }
                                MonitorMode.ALLOWLIST -> {
                                    withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) {
                                        append("$selectedCount uygulama")
                                    }
                                    append(" kaydediliyor. Diğerlerinin bildirimleri yok sayılır.")
                                }
                                MonitorMode.BLOCKLIST -> {
                                    withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) {
                                        append("$selectedCount uygulama")
                                    }
                                    append(" hariç tutuluyor. Diğer tüm bildirimler kaydedilir.")
                                }
                            }
                        }
                        Text(
                            text = summaryAnnotated,
                            fontFamily = NunitoFontFamily,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = OnPrimaryContainerBrown
                        )
                    }
                }

                // Search bar
                LatteSearchBar(
                    value = searchQuery,
                    onValueChange = viewModel::updateAppSearchQuery,
                    placeholder = "Uygulama ara"
                )

                // Chips: + Mesajlaşma uygulamaları, Sistem
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, ChipBorder),
                        modifier = Modifier
                            .height(36.dp)
                            .clickable(onClick = viewModel::selectPopularMessagingApps)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = SecondaryText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Mesajlaşma uygulamaları",
                                fontFamily = NunitoFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = SecondaryText
                            )
                        }
                    }

                    val sysSelected = settings.showSystemApps
                    Surface(
                        color = if (sysSelected) KahvePrimary else Color.Transparent,
                        shape = RoundedCornerShape(18.dp),
                        border = if (sysSelected) null else BorderStroke(1.dp, ChipBorder),
                        modifier = Modifier
                            .height(36.dp)
                            .clickable { viewModel.setShowSystemApps(!sysSelected) }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Sistem",
                                fontFamily = NunitoFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (sysSelected) OnPrimaryCream else SecondaryText
                            )
                        }
                    }
                }
            }
        }

        if (filteredApps.isEmpty()) {
            item(key = "empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                ) {
                    EmptyStateView(
                        icon = Icons.Rounded.Apps,
                        title = "Uygulama bulunamadı",
                        subtitle = "Arama metnini temizle veya Sistem filtresini aç."
                    )
                }
            }
        } else {
            if (selectedList.isNotEmpty()) {
                item(key = "selected_section") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SutluSectionHeader(text = "SEÇİLENLER · ${selectedList.size}")
                        Surface(
                            color = KremaSurface,
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, CardOutline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                selectedList.forEachIndexed { idx, rule ->
                                    val todayCnt = todayCounts[rule.packageName] ?: 0
                                    AppRuleItemRow(
                                        rule = rule,
                                        subtitle = if (todayCnt > 0) "Bugün $todayCnt bildirim" else "Henüz bildirim yok",
                                        onToggle = { viewModel.toggleAppSelected(rule) }
                                    )
                                    if (idx < selectedList.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 66.dp),
                                            thickness = 1.dp,
                                            color = DividerLine
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (otherList.isNotEmpty()) {
                item(key = "other_section") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SutluSectionHeader(text = "DİĞER UYGULAMALAR")
                        Surface(
                            color = KremaSurface,
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, CardOutline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                otherList.forEachIndexed { idx, rule ->
                                    val todayCnt = todayCounts[rule.packageName] ?: 0
                                    AppRuleItemRow(
                                        rule = rule,
                                        subtitle = if (todayCnt > 0) "Bugün $todayCnt bildirim" else rule.packageName,
                                        onToggle = { viewModel.toggleAppSelected(rule) }
                                    )
                                    if (idx < otherList.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 66.dp),
                                            thickness = 1.dp,
                                            color = DividerLine
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRuleItemRow(
    rule: AppRuleEntity,
    subtitle: String,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppPackageIcon(
            packageName = rule.packageName,
            fallbackLabel = rule.appName,
            size = 40.dp,
            cornerRadius = 12.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = rule.appName,
                fontFamily = NunitoFontFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = EspressoText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontFamily = NunitoFontFamily,
                fontSize = 13.sp,
                color = MutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        SutluSwitch(
            checked = rule.isSelected,
            onCheckedChange = { onToggle() }
        )
    }
}

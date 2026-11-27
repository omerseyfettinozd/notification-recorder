package com.omer.bildirimkaydedici.ui.screens

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omer.bildirimkaydedici.domain.ExportFormatter
import com.omer.bildirimkaydedici.domain.MonitorMode
import com.omer.bildirimkaydedici.service.NotificationCatchService
import com.omer.bildirimkaydedici.ui.MainViewModel
import com.omer.bildirimkaydedici.ui.TimelineContactRow
import com.omer.bildirimkaydedici.ui.TimelineFilterChip
import com.omer.bildirimkaydedici.ui.components.CapturedMediaStrip
import com.omer.bildirimkaydedici.ui.components.ContactAvatarWithBadge
import com.omer.bildirimkaydedici.ui.components.EmptyStateView
import com.omer.bildirimkaydedici.ui.components.FullScreenMediaDialog
import com.omer.bildirimkaydedici.ui.components.LatteSearchBar
import com.omer.bildirimkaydedici.ui.components.SutluBadge
import com.omer.bildirimkaydedici.ui.components.SutluSectionHeader
import com.omer.bildirimkaydedici.ui.components.TimelineMediaGrid
import com.omer.bildirimkaydedici.ui.components.cleanDisplayMessageText
import com.omer.bildirimkaydedici.ui.components.copyToClipboard
import com.omer.bildirimkaydedici.ui.components.formatTimeHHmm
import com.omer.bildirimkaydedici.ui.theme.BubbleWhite
import com.omer.bildirimkaydedici.ui.theme.CardOutline
import com.omer.bildirimkaydedici.ui.theme.CayContainer
import com.omer.bildirimkaydedici.ui.theme.CayMedia
import com.omer.bildirimkaydedici.ui.theme.CayOnContainer
import com.omer.bildirimkaydedici.ui.theme.ChipBorder
import com.omer.bildirimkaydedici.ui.theme.DividerLine
import com.omer.bildirimkaydedici.ui.theme.ErrorRed
import com.omer.bildirimkaydedici.ui.theme.EspressoText
import com.omer.bildirimkaydedici.ui.theme.FrauncesFontFamily
import com.omer.bildirimkaydedici.ui.theme.HealthyContainer
import com.omer.bildirimkaydedici.ui.theme.HealthyGreen
import com.omer.bildirimkaydedici.ui.theme.HealthyOnContainer
import com.omer.bildirimkaydedici.ui.theme.KahvePrimary
import com.omer.bildirimkaydedici.ui.theme.KremaSurface
import com.omer.bildirimkaydedici.ui.theme.MutedText
import com.omer.bildirimkaydedici.ui.theme.NunitoFontFamily
import com.omer.bildirimkaydedici.ui.theme.OnPrimaryCream
import com.omer.bildirimkaydedici.ui.theme.SecondaryButtonBg
import com.omer.bildirimkaydedici.ui.theme.SecondaryText
import com.omer.bildirimkaydedici.ui.theme.SectionHeaderColor
import com.omer.bildirimkaydedici.ui.theme.SubtleHintText
import com.omer.bildirimkaydedici.ui.theme.SutBackground
import com.omer.bildirimkaydedici.ui.theme.TarcinBodyText
import com.omer.bildirimkaydedici.ui.theme.TarcinContainer
import com.omer.bildirimkaydedici.ui.theme.TarcinDark
import com.omer.bildirimkaydedici.ui.theme.TarcinText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineScreen(
    viewModel: MainViewModel,
    onOpenConversation: (String) -> Unit
) {
    val context = LocalContext.current
    val allRecords by viewModel.allRecords.collectAsStateWithLifecycle()
    val dayGroups by viewModel.timelineDayGroups.collectAsStateWithLifecycle()
    val stats by viewModel.timelineStats.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val activeChip by viewModel.timelineChip.collectAsStateWithLifecycle()
    val selectedPkg by viewModel.selectedPackageFilter.collectAsStateWithLifecycle()
    val health by viewModel.healthState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val appRules by viewModel.appRules.collectAsStateWithLifecycle()

    var inspectingRow by remember { mutableStateOf<TimelineContactRow?>(null) }
    var fullScreenImagePath by remember { mutableStateOf<String?>(null) }
    var appMenuExpanded by remember { mutableStateOf(false) }

    val distinctApps = remember(allRecords) {
        allRecords
            .distinctBy { it.packageName }
            .map { it.packageName to it.appName }
            .sortedBy { it.second.lowercase() }
    }
    val selectedAppLabel = remember(selectedPkg, distinctApps) {
        distinctApps.firstOrNull { it.first == selectedPkg }?.second
    }
    val selectedRuleCount = remember(appRules) { appRules.count { it.isSelected } }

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Akış",
                            style = MaterialTheme.typography.displaySmall,
                            color = EspressoText
                        )
                        val subtitle = when (settings.monitorMode) {
                            MonitorMode.ALL -> "Tüm uygulamalar izleniyor"
                            MonitorMode.ALLOWLIST -> "$selectedRuleCount uygulama izleniyor"
                            MonitorMode.BLOCKLIST -> "$selectedRuleCount uygulama hariç tutuluyor"
                        }
                        Text(
                            text = subtitle,
                            fontFamily = NunitoFontFamily,
                            fontSize = 14.sp,
                            color = MutedText
                        )
                    }

                    ListeningStatusPill(
                        granted = health.listenerPermissionGranted,
                        connected = health.listenerServiceConnected,
                        reconnecting = health.listenerReconnecting,
                        onClick = {
                            if (!health.listenerPermissionGranted) {
                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            } else if (!health.listenerServiceConnected) {
                                viewModel.rebindListenerService()
                                Toast.makeText(context, "Servise yeniden bağlanılıyor...", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }

                LatteSearchBar(
                    value = searchQuery,
                    onValueChange = viewModel::updateSearchQuery,
                    placeholder = "Mesaj, kişi veya uygulama ara"
                )

                // 3-up statistics strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCard(
                        value = stats.todayCount.toString(),
                        label = "bugün",
                        valueColor = KahvePrimary,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        value = stats.recalledCount.toString(),
                        label = "kurtarıldı",
                        valueColor = TarcinText,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        value = stats.mediaCount.toString(),
                        label = "medya",
                        valueColor = CayMedia,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Horizontal filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TimelineFilterChip.entries.forEach { chip ->
                        val isSelected = activeChip == chip
                        TimelineChipButton(
                            label = chip.label,
                            selected = isSelected,
                            leadingDotColor = if (chip == TimelineFilterChip.RECALLED && !isSelected) TarcinText else null,
                            onClick = { viewModel.updateTimelineChip(chip) }
                        )
                    }

                    Box {
                        val isAppFiltered = selectedPkg != null
                        TimelineChipButton(
                            label = selectedAppLabel ?: "Uygulama",
                            selected = isAppFiltered,
                            showDropdownChevron = true,
                            onClick = {
                                if (distinctApps.isEmpty()) {
                                    Toast.makeText(context, "Henüz kayıtlı uygulama yok", Toast.LENGTH_SHORT).show()
                                } else {
                                    appMenuExpanded = true
                                }
                            }
                        )
                        DropdownMenu(
                            expanded = appMenuExpanded,
                            onDismissRequest = { appMenuExpanded = false },
                            containerColor = KremaSurface
                        ) {
                            if (selectedPkg != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Tüm uygulamalar",
                                            fontFamily = NunitoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = KahvePrimary
                                        )
                                    },
                                    onClick = {
                                        viewModel.updatePackageFilter(null)
                                        appMenuExpanded = false
                                    }
                                )
                            }
                            distinctApps.forEach { (pkg, name) ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = name,
                                            fontFamily = NunitoFontFamily,
                                            fontWeight = if (pkg == selectedPkg) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = if (pkg == selectedPkg) KahvePrimary else EspressoText
                                        )
                                    },
                                    onClick = {
                                        viewModel.updatePackageFilter(pkg)
                                        appMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (dayGroups.isEmpty()) {
            item(key = "empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                ) {
                    EmptyStateView(
                        icon = Icons.Rounded.NotificationsNone,
                        title = if (allRecords.isEmpty()) "Henüz bildirim kaydedilmedi" else "Eşleşen kayıt bulunamadı",
                        subtitle = if (allRecords.isEmpty()) {
                            "Bildirim izni aktifken gelen tüm mesaj ve bildirimler kişi bazlı burada toplanır."
                        } else {
                            "Arama metnini veya aktif filtreleri değiştirerek tekrar dene."
                        }
                    )
                }
            }
        } else {
            items(dayGroups, key = { it.dayKey }) { group ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SutluSectionHeader(text = group.dayHeader)

                    Surface(
                        color = KremaSurface,
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, CardOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            group.rows.forEachIndexed { idx, row ->
                                TimelinePersonRow(
                                    row = row,
                                    onClick = { inspectingRow = row },
                                    onMediaClick = { path -> fullScreenImagePath = path }
                                )
                                if (idx < group.rows.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 70.dp),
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

    inspectingRow?.let { row ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { inspectingRow = null },
            sheetState = sheetState,
            containerColor = KremaSurface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(top = 10.dp, bottom = 6.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(ChipBorder)
                )
            }
        ) {
            val contentIntent = remember(row.latestRecord.notificationKey) {
                NotificationCatchService.getContentIntent(row.latestRecord.notificationKey)
            }
            val launchIntent = remember(row.packageName) {
                context.packageManager.getLaunchIntentForPackage(row.packageName)
            }

            NotificationDetailSheet(
                row = row,
                currentMode = settings.monitorMode,
                canOpenInApp = contentIntent != null || launchIntent != null,
                onOpenConversation = {
                    inspectingRow = null
                    onOpenConversation(row.conversationKey)
                },
                onCopy = {
                    val content = if (row.messagesToday.size > 1) {
                        row.messagesToday.joinToString("\n") {
                            "${it.sender}: ${cleanDisplayMessageText(it.body)}"
                        }
                    } else {
                        "${row.displayName}\n${cleanDisplayMessageText(row.messagesToday.lastOrNull()?.body ?: row.latestRecord.body)}"
                    }
                    copyToClipboard(context, row.displayName, content)
                },
                onShare = {
                    val json = ExportFormatter.toJson(listOf(row.latestRecord))
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "${row.appName} - ${row.displayName}")
                        putExtra(Intent.EXTRA_TEXT, json)
                    }
                    context.startActivity(Intent.createChooser(intent, "Bildirimi Paylaş"))
                },
                onOpenInApp = {
                    val opened = if (contentIntent != null) {
                        runCatching { contentIntent.send(); true }.getOrElse { false }
                    } else {
                        false
                    }
                    if (!opened && launchIntent != null) {
                        runCatching { context.startActivity(launchIntent) }
                    } else if (!opened) {
                        Toast.makeText(context, "Uygulama açılamadı", Toast.LENGTH_SHORT).show()
                    }
                },
                onExcludeApp = {
                    viewModel.excludePackageFromMonitor(row.packageName, row.appName)
                    inspectingRow = null
                },
                onDelete = {
                    viewModel.deleteRecordsByIds(row.recordIds)
                    inspectingRow = null
                },
                onMediaClick = { path -> fullScreenImagePath = path },
                onClose = { inspectingRow = null }
            )
        }
    }

    fullScreenImagePath?.let { imgPath ->
        FullScreenMediaDialog(
            path = imgPath,
            onDismiss = { fullScreenImagePath = null }
        )
    }
}

@Composable
private fun ListeningStatusPill(
    granted: Boolean,
    connected: Boolean,
    reconnecting: Boolean,
    onClick: () -> Unit
) {
    val isHealthy = granted && connected
    val bgColor = if (isHealthy) HealthyContainer else TarcinContainer
    val textColor = if (isHealthy) HealthyOnContainer else TarcinDark
    val dotColor = if (isHealthy) HealthyGreen else TarcinText
    val label = when {
        !granted -> "İzin yok"
        connected -> "Dinliyor"
        reconnecting -> "Bağlanıyor"
        else -> "Beklemede"
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .height(36.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(dotColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = label,
                color = textColor,
                fontFamily = NunitoFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun StatCard(
    value: String,
    label: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = KremaSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CardOutline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                fontFamily = FrauncesFontFamily,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1
            )
            Text(
                text = label,
                fontFamily = NunitoFontFamily,
                fontSize = 12.5.sp,
                color = MutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TimelineChipButton(
    label: String,
    selected: Boolean,
    leadingDotColor: Color? = null,
    showDropdownChevron: Boolean = false,
    onClick: () -> Unit
) {
    val bg = if (selected) KahvePrimary else Color.Transparent
    val fg = if (selected) OnPrimaryCream else SecondaryText
    val border = if (selected) null else BorderStroke(1.dp, ChipBorder)

    Surface(
        color = bg,
        shape = RoundedCornerShape(18.dp),
        border = border,
        modifier = Modifier
            .height(36.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (selected) 16.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leadingDotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(leadingDotColor)
                )
            }
            Text(
                text = label,
                color = fg,
                fontFamily = NunitoFontFamily,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1
            )
            if (showDropdownChevron) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun TimelinePersonRow(
    row: TimelineContactRow,
    onClick: () -> Unit,
    onMediaClick: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        ContactAvatarWithBadge(
            displayName = row.displayName,
            packageName = row.packageName,
            appName = row.appName,
            colorSeed = row.contactId ?: row.conversationKey.hashCode().toLong(),
            isGroup = row.isGroup,
            avatarSize = 44.dp,
            badgeSize = 20.dp
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                color = EspressoText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        ) {
                            append(row.displayName)
                        }
                        if (row.isGroup) {
                            withStyle(
                                SpanStyle(
                                    color = MutedText,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            ) {
                                append(" · grup")
                            }
                        }
                    },
                    fontFamily = NunitoFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Text(
                    text = formatTimeHHmm(row.latestTimestamp),
                    fontFamily = NunitoFontFamily,
                    fontSize = 13.sp,
                    color = MutedText
                )
            }

            // Recent messages preview
            val previewMessages = remember(row.messagesToday) {
                row.messagesToday
                    .filterNot { it.isDeleted && row.recoveredDeletedText != null }
                    .takeLast(2)
                    .ifEmpty { row.messagesToday.takeLast(2) }
            }
            if (previewMessages.isNotEmpty()) {
                val annotatedPreview = buildAnnotatedString {
                    previewMessages.forEachIndexed { idx, msg ->
                        if (idx > 0) {
                            withStyle(SpanStyle(color = MutedText)) {
                                append(" · ")
                            }
                        }
                        if (row.isGroup && msg.sender.isNotBlank()) {
                            withStyle(SpanStyle(color = MutedText)) {
                                append("${msg.sender}: ")
                            }
                        }
                        withStyle(SpanStyle(color = SecondaryText)) {
                            append(cleanDisplayMessageText(msg.body))
                        }
                    }
                }
                Text(
                    text = annotatedPreview,
                    fontFamily = NunitoFontFamily,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Media thumbnails grid (4-column square)
            if (row.mediaPaths.isNotEmpty()) {
                Spacer(modifier = Modifier.height(3.dp))
                TimelineMediaGrid(
                    paths = row.mediaPaths,
                    onMediaClick = onMediaClick
                )
            }

            // Recovered deleted message box (Tarçın)
            if (row.hasDeleted) {
                Spacer(modifier = Modifier.height(3.dp))
                Surface(
                    color = TarcinContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = TarcinText,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(16.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "Silinen mesaj kurtarıldı",
                                fontFamily = NunitoFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TarcinDark
                            )
                            val recoveredBody = row.recoveredDeletedText?.takeIf { it.isNotBlank() }
                            if (recoveredBody != null) {
                                Text(
                                    text = "“$recoveredBody”",
                                    fontFamily = NunitoFontFamily,
                                    fontSize = 14.sp,
                                    color = TarcinBodyText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Summary badges: "bugün 9 mesaj", "5 medya"
            val showCountBadge = row.totalMessageCount > 1
            val showMediaBadge = row.mediaPaths.isNotEmpty()
            if (showCountBadge || showMediaBadge) {
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (showCountBadge) {
                        val dayPrefix = row.dayLabel.lowercase()
                        val badgeText = if (row.isGroup && row.uniqueSenderCount > 1) {
                            "$dayPrefix ${row.totalMessageCount} mesaj · ${row.uniqueSenderCount} kişi"
                        } else {
                            "$dayPrefix ${row.totalMessageCount} mesaj"
                        }
                        SutluBadge(
                            text = badgeText,
                            backgroundColor = SecondaryButtonBg,
                            contentColor = MutedText
                        )
                    }
                    if (showMediaBadge) {
                        SutluBadge(
                            text = "${row.mediaPaths.size} medya",
                            backgroundColor = CayContainer,
                            contentColor = CayOnContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationDetailSheet(
    row: TimelineContactRow,
    currentMode: MonitorMode,
    canOpenInApp: Boolean,
    onOpenConversation: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onOpenInApp: () -> Unit,
    onExcludeApp: () -> Unit,
    onDelete: () -> Unit,
    onMediaClick: (String) -> Unit,
    onClose: () -> Unit
) {
    val displayedMessages = remember(row.messagesToday) {
        row.messagesToday.takeLast(6)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header: Avatar + Name + Subtitle + Close
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ContactAvatarWithBadge(
                displayName = row.displayName,
                packageName = row.packageName,
                appName = row.appName,
                colorSeed = row.contactId ?: row.conversationKey.hashCode().toLong(),
                isGroup = row.isGroup,
                avatarSize = 48.dp,
                badgeSize = 22.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.displayName,
                    fontFamily = FrauncesFontFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = EspressoText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${row.appName} · ${row.dayLabel} ${formatTimeHHmm(row.latestTimestamp)} · ${row.totalMessageCount} mesaj",
                    fontFamily = NunitoFontFamily,
                    fontSize = 14.sp,
                    color = MutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(SecondaryButtonBg)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Kapat",
                    tint = SecondaryText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Message bubbles box on Süt background
        Surface(
            color = SutBackground,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                displayedMessages.forEach { msg ->
                    val isDeleted = msg.isDeleted
                    Surface(
                        color = if (isDeleted) TarcinContainer else BubbleWhite,
                        shape = RoundedCornerShape(
                            topStart = 4.dp,
                            topEnd = 18.dp,
                            bottomEnd = 18.dp,
                            bottomStart = 18.dp
                        ),
                        border = BorderStroke(1.dp, if (isDeleted) TarcinText.copy(alpha = 0.5f) else CardOutline),
                        modifier = Modifier.widthIn(max = 290.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (row.isGroup && msg.sender.isNotBlank()) {
                                Text(
                                    text = msg.sender,
                                    fontFamily = NunitoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = SectionHeaderColor
                                )
                            }
                            if (isDeleted) {
                                Text(
                                    text = "Gönderen sildi · kurtarıldı",
                                    fontFamily = NunitoFontFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TarcinDark
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = cleanDisplayMessageText(msg.body),
                                    fontFamily = NunitoFontFamily,
                                    fontSize = 15.sp,
                                    lineHeight = 21.sp,
                                    color = if (isDeleted) TarcinBodyText else EspressoText,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Text(
                                    text = formatTimeHHmm(msg.timestamp),
                                    fontFamily = NunitoFontFamily,
                                    fontSize = 12.sp,
                                    color = if (isDeleted) TarcinDark else MutedText
                                )
                            }
                            val mPath = msg.mediaPath
                            if (!mPath.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                CapturedMediaStrip(
                                    paths = listOf(mPath),
                                    thumbHeight = 110.dp,
                                    onImageClick = onMediaClick
                                )
                            }
                        }
                    }
                }

                val boundMedia = displayedMessages.mapNotNull { it.mediaPath }.toSet()
                val remainingMedia = row.mediaPaths.filter { it !in boundMedia }
                if (remainingMedia.isNotEmpty()) {
                    CapturedMediaStrip(
                        paths = remainingMedia,
                        thumbHeight = 104.dp,
                        onImageClick = onMediaClick
                    )
                }
            }
        }

        // Primary full-width CTA: "Tüm sohbeti aç"
        Surface(
            color = KahvePrimary,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clickable(onClick = onOpenConversation)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tüm sohbeti aç",
                    color = OnPrimaryCream,
                    fontFamily = NunitoFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = OnPrimaryCream,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // 3 square action buttons: Kopyala / Paylaş / Uygulamada aç
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DetailSquareAction(
                icon = Icons.Rounded.ContentCopy,
                label = "Kopyala",
                enabled = true,
                onClick = onCopy,
                modifier = Modifier.weight(1f)
            )
            DetailSquareAction(
                icon = Icons.Rounded.Share,
                label = "Paylaş",
                enabled = true,
                onClick = onShare,
                modifier = Modifier.weight(1f)
            )
            DetailSquareAction(
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                label = "Uygulamada aç",
                enabled = canOpenInApp,
                onClick = onOpenInApp,
                modifier = Modifier.weight(1f)
            )
        }

        // Framed secondary list: "X'i kaydetme" / "Bu kaydı sil"
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, CardOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clickable(onClick = onExcludeApp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        tint = SectionHeaderColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (currentMode == MonitorMode.ALLOWLIST) {
                            "${row.appName}'ı listeden çıkar"
                        } else {
                            "${row.appName}'ı kaydetme"
                        },
                        fontFamily = NunitoFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EspressoText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(start = 48.dp),
                    thickness = 1.dp,
                    color = DividerLine
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clickable(onClick = onDelete)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = ErrorRed,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Bu kaydı sil",
                        fontFamily = NunitoFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = ErrorRed
                    )
                }
            }
        }

        // Footer metadata: package + style
        Text(
            text = "${row.packageName} · ${formatStyleName(row.latestRecord.styleType)}",
            fontFamily = NunitoFontFamily,
            fontSize = 12.sp,
            color = SubtleHintText,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DetailSquareAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SecondaryButtonBg.copy(alpha = if (enabled) 1f else 0.55f),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .height(72.dp)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) KahvePrimary else MutedText,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                fontFamily = NunitoFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) EspressoText else MutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatStyleName(rawStyle: String): String {
    return when (rawStyle) {
        "MESSAGING" -> "MessagingStyle"
        "INBOX" -> "InboxStyle"
        "BIG_TEXT" -> "BigTextStyle"
        else -> "Standard"
    }
}

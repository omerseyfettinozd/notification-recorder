package com.omer.bildirimkaydedici.ui.screens

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omer.bildirimkaydedici.data.db.NotificationRecordEntity
import com.omer.bildirimkaydedici.data.repo.NotificationRepository
import com.omer.bildirimkaydedici.domain.ExportFormatter
import com.omer.bildirimkaydedici.domain.ExtractedMessage
import com.omer.bildirimkaydedici.domain.MonitorMode
import com.omer.bildirimkaydedici.ui.MainViewModel
import com.omer.bildirimkaydedici.ui.TimelineFilterChip
import com.omer.bildirimkaydedici.ui.components.AppPackageIcon
import com.omer.bildirimkaydedici.ui.components.CapturedMediaStrip
import com.omer.bildirimkaydedici.ui.components.EmptyStateView
import com.omer.bildirimkaydedici.ui.components.FullScreenMediaDialog
import com.omer.bildirimkaydedici.ui.components.StatusPill
import com.omer.bildirimkaydedici.ui.components.copyToClipboard
import com.omer.bildirimkaydedici.ui.components.formatTimestamp
import com.omer.bildirimkaydedici.ui.theme.AccentAmber
import com.omer.bildirimkaydedici.ui.theme.AccentBlue
import com.omer.bildirimkaydedici.ui.theme.AccentCyan
import com.omer.bildirimkaydedici.ui.theme.AccentGreen
import com.omer.bildirimkaydedici.ui.theme.AccentPurple
import com.omer.bildirimkaydedici.ui.theme.AccentRed
import com.omer.bildirimkaydedici.ui.theme.BgInput
import com.omer.bildirimkaydedici.ui.theme.BgSurface
import com.omer.bildirimkaydedici.ui.theme.BgSurfaceAlt
import com.omer.bildirimkaydedici.ui.theme.StrokeSubtle
import com.omer.bildirimkaydedici.ui.theme.TextMuted
import com.omer.bildirimkaydedici.ui.theme.TextPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val allRecords by viewModel.allRecords.collectAsStateWithLifecycle()
    val filteredRecords by viewModel.filteredRecords.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val activeChip by viewModel.timelineChip.collectAsStateWithLifecycle()
    val selectedPkg by viewModel.selectedPackageFilter.collectAsStateWithLifecycle()
    val health by viewModel.healthState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var inspectingRecord by remember { mutableStateOf<NotificationRecordEntity?>(null) }
    var fullScreenImagePath by remember { mutableStateOf<String?>(null) }

    val distinctApps = remember(allRecords) {
        allRecords
            .distinctBy { it.packageName }
            .map { it.packageName to it.appName }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        // Header + Live Badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Bildirim Akışı",
                    style = MaterialTheme.typography.titleLarge
                )
                val today = viewModel.countToday(allRecords)
                Text(
                    text = "Toplam ${allRecords.size} · Bugün $today · Mod: ${settings.monitorMode.label}",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            StatusPill(
                text = when {
                    !health.listenerPermissionGranted -> "İzin Yok"
                    health.listenerServiceConnected -> "Dinliyor"
                    health.listenerReconnecting -> "Bağlanıyor..."
                    else -> "Beklemede"
                },
                color = when {
                    !health.listenerPermissionGranted -> AccentRed
                    health.listenerServiceConnected -> AccentGreen
                    health.listenerReconnecting -> AccentCyan
                    else -> AccentAmber
                }
            )
        }

        if (!health.listenerPermissionGranted) {
            Spacer(modifier = Modifier.height(10.dp))
            StatusBanner(
                accentColor = AccentRed,
                title = "Bildirim Okuma İzni Kapalı",
                subtitle = "Gelen bildirimleri yakalamak için sistem iznini aktif et.",
                actionLabel = "İzin Ver",
                onActionClick = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
            )
        } else if (!health.listenerServiceConnected) {
            Spacer(modifier = Modifier.height(10.dp))
            StatusBanner(
                accentColor = if (health.listenerReconnecting) AccentCyan else AccentAmber,
                title = if (health.listenerReconnecting) "Servis Bağlantısı Kuruluyor..." else "Servis Bağlantısı Beklemede",
                subtitle = "Güncelleme veya sistem kısıtlaması sonrası otomatik onarım çalışıyor.",
                actionLabel = "Yeniden Bağla",
                onActionClick = viewModel::rebindListenerService
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search field
        OutlinedTextField(
            value = searchQuery,
            onValueChange = viewModel::updateSearchQuery,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = {
                Text("Mesaj, gönderen, uygulama veya içerik ara...", color = TextMuted, fontSize = 13.sp)
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = TextMuted)
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.updateSearchQuery("") }) {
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

        // Filter Chips Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TimelineFilterChip.entries.forEach { chip ->
                val selected = activeChip == chip
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.updateTimelineChip(chip) },
                    label = { Text(chip.label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = BgSurface,
                        labelColor = TextMuted,
                        selectedContainerColor = AccentBlue.copy(alpha = 0.24f),
                        selectedLabelColor = AccentCyan
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = StrokeSubtle,
                        selectedBorderColor = AccentCyan
                    )
                )
            }

            distinctApps.forEach { (pkg, name) ->
                val selected = selectedPkg == pkg
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.updatePackageFilter(pkg) },
                    label = { Text(name, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = BgSurface,
                        labelColor = TextMuted,
                        selectedContainerColor = AccentCyan.copy(alpha = 0.2f),
                        selectedLabelColor = TextPrimary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = StrokeSubtle,
                        selectedBorderColor = AccentCyan
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (filteredRecords.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.NotificationsNone,
                title = if (allRecords.isEmpty()) "Henüz bildirim kaydedilmedi" else "Eşleşen kayıt bulunamadı",
                subtitle = if (allRecords.isEmpty()) {
                    "Bildirim izni aktifken gelen tüm mesaj ve bildirimler tam içeriğiyle burada toplanır."
                } else {
                    "Arama metnini veya aktif filtreleri değiştirerek tekrar dene."
                }
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredRecords, key = { it.id }) { record ->
                    NotificationCard(
                        record = record,
                        onClick = { inspectingRecord = record },
                        onImageClick = { path -> fullScreenImagePath = path }
                    )
                }
            }
        }
    }

    inspectingRecord?.let { record ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { inspectingRecord = null },
            sheetState = sheetState,
            containerColor = BgSurface
        ) {
            NotificationDetailSheet(
                record = record,
                currentMode = settings.monitorMode,
                onCopyAll = {
                    val parsed = NotificationRepository.deserializeMessages(record.messagesJson)
                    val content = if (parsed.size > 1) {
                        parsed.joinToString("\n") { "${it.sender}: ${it.body}" }
                    } else {
                        "${record.title}\n${record.body}"
                    }
                    copyToClipboard(context, record.title, content)
                },
                onShareJson = {
                    val json = ExportFormatter.toJson(listOf(record))
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "${record.appName} - ${record.title}")
                        putExtra(Intent.EXTRA_TEXT, json)
                    }
                    context.startActivity(Intent.createChooser(intent, "Bildirimi Paylaş"))
                },
                onExcludeApp = {
                    viewModel.excludePackageFromMonitor(record.packageName, record.appName)
                    inspectingRecord = null
                },
                onDelete = {
                    viewModel.deleteRecord(record.id)
                    inspectingRecord = null
                },
                onImageClick = { path -> fullScreenImagePath = path },
                onClose = { inspectingRecord = null }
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
private fun StatusBanner(
    accentColor: Color,
    title: String,
    subtitle: String,
    actionLabel: String,
    onActionClick: () -> Unit
) {
    Surface(
        color = accentColor.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = accentColor)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                Text(
                    text = subtitle,
                    color = TextMuted,
                    fontSize = 11.5.sp
                )
            }
            Button(
                onClick = onActionClick,
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                shape = RoundedCornerShape(9.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(actionLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun NotificationCard(
    record: NotificationRecordEntity,
    onClick: () -> Unit,
    onImageClick: (String) -> Unit
) {
    val mediaPaths = remember(record.mediaPathsJson) {
        NotificationRepository.deserializeMediaPaths(record.mediaPathsJson)
    }
    Surface(
        color = BgSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (record.isAppRecalled || !record.recalledSummary.isNullOrBlank()) {
                AccentRed.copy(alpha = 0.45f)
            } else {
                StrokeSubtle
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                AppPackageIcon(
                    packageName = record.packageName,
                    fallbackLabel = record.appName,
                    size = 34.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = record.appName,
                            color = AccentCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (record.messageCount > 1) {
                            MiniBadge(
                                text = "${record.messageCount} mesaj",
                                color = AccentPurple
                            )
                        }
                        if (mediaPaths.isNotEmpty()) {
                            MiniBadge(
                                text = "${mediaPaths.size} Görsel",
                                color = AccentCyan
                            )
                        }
                        if (record.isViewOnce) {
                            MiniBadge(text = "Tek Gönderimlik", color = AccentAmber)
                        }
                        if (record.isAppRecalled || !record.recalledSummary.isNullOrBlank()) {
                            MiniBadge(text = "Geri Çekildi", color = AccentRed)
                        }
                    }
                    Text(
                        text = formatTimestamp(record.postTime),
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = record.title,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = record.body,
                color = Color(0xFFCBD5E1),
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )

            if (!record.recalledSummary.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = record.recalledSummary,
                    color = AccentRed,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (mediaPaths.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                CapturedMediaStrip(
                    paths = mediaPaths,
                    thumbHeight = 88.dp,
                    onImageClick = onImageClick
                )
            }
        }
    }
}

@Composable
private fun NotificationDetailSheet(
    record: NotificationRecordEntity,
    currentMode: MonitorMode,
    onCopyAll: () -> Unit,
    onShareJson: () -> Unit,
    onExcludeApp: () -> Unit,
    onDelete: () -> Unit,
    onImageClick: (String) -> Unit,
    onClose: () -> Unit
) {
    val messages: List<ExtractedMessage> = remember(record.messagesJson) {
        NotificationRepository.deserializeMessages(record.messagesJson)
    }
    val recordMediaPaths = remember(record.mediaPathsJson) {
        NotificationRepository.deserializeMediaPaths(record.mediaPathsJson)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppPackageIcon(
                packageName = record.packageName,
                fallbackLabel = record.appName,
                size = 42.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 17.sp
                )
                Text(
                    text = "${record.appName} (${record.packageName})",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "Zaman: ${formatTimestamp(record.postTime)} · Stil: ${record.styleType}",
                    style = MaterialTheme.typography.labelSmall
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Detayı Kapat", tint = TextMuted)
            }
        }

        if (record.isAppRecalled || !record.recalledSummary.isNullOrBlank()) {
            Surface(
                color = AccentRed.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, AccentRed.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.NotificationsOff,
                        contentDescription = null,
                        tint = AccentRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = record.recalledSummary ?: record.removedReason ?: "Mesaj silindi veya geri çekildi",
                            color = TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!record.recalledSummary.isNullOrBlank() && !record.removedReason.isNullOrBlank() && record.removedReason != record.recalledSummary) {
                            Text(
                                text = record.removedReason,
                                color = TextMuted,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                }
            }
        }

        if (record.isViewOnce) {
            Surface(
                color = AccentAmber.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (recordMediaPaths.isEmpty()) {
                        "Tek gönderimlik bildirim: Kaynak uygulama medya pikselini bildirime eklemediyse yalnızca metin/etiket kaydedilebilir."
                    } else {
                        "Tek gönderimlik içerik kalıcı olarak yakalandı."
                    },
                    color = TextPrimary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        val orphanRecordMedia = remember(recordMediaPaths, messages) {
            val boundPaths = messages.mapNotNull { it.mediaPath }.toSet()
            recordMediaPaths.filter { it !in boundPaths }
        }
        if (orphanRecordMedia.isNotEmpty()) {
            CapturedMediaStrip(
                paths = orphanRecordMedia,
                thumbHeight = 120.dp,
                onImageClick = onImageClick
            )
        }

        HorizontalDivider(color = StrokeSubtle)

        Text(
            text = "TAM İÇERİK (${messages.size.coerceAtLeast(1)} mesaj / satır)",
            color = AccentCyan,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )

        if (messages.isEmpty()) {
            Surface(
                color = BgInput,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, StrokeSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = record.body,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                messages.forEach { msg ->
                    Surface(
                        color = BgInput,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (msg.isDeleted) AccentRed.copy(alpha = 0.55f) else StrokeSubtle
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(11.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = msg.sender,
                                        color = AccentCyan,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (msg.isDeleted) {
                                        MiniBadge(text = "Silindi", color = AccentRed)
                                    }
                                    if (msg.isViewOnce) {
                                        MiniBadge(text = "Tek Gönderimlik", color = AccentAmber)
                                    }
                                }
                                Text(
                                    text = formatTimestamp(msg.timestamp),
                                    color = TextMuted,
                                    fontSize = 10.5.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = msg.body,
                                color = TextPrimary,
                                fontSize = 14.sp,
                                lineHeight = 19.sp
                            )
                            val mediaPath = msg.mediaPath
                            if (!mediaPath.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                CapturedMediaStrip(
                                    paths = listOf(mediaPath),
                                    thumbHeight = 120.dp,
                                    onImageClick = onImageClick
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!record.subText.isNullOrBlank()) {
            Text(
                text = "Alt Bilgi: ${record.subText}",
                color = TextMuted,
                fontSize = 12.sp
            )
        }

        HorizontalDivider(color = StrokeSubtle)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onCopyAll,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StrokeSubtle)
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Kopyala", fontSize = 12.5.sp)
            }

            OutlinedButton(
                onClick = onShareJson,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StrokeSubtle)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Paylaş", fontSize = 12.5.sp)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onExcludeApp,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.5f))
            ) {
                Icon(Icons.Rounded.Block, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (currentMode == MonitorMode.ALLOWLIST) "Listeden Çıkar" else "Uygulamayı Hariç Tut",
                    color = AccentAmber,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = onDelete,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, AccentRed.copy(alpha = 0.5f))
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = "Sil", tint = AccentRed, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Sil", color = AccentRed, fontSize = 12.5.sp)
            }
        }
    }
}

@Composable
private fun MiniBadge(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}

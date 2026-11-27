package com.omer.bildirimkaydedici.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Merge
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omer.bildirimkaydedici.data.db.ChatMessageEntity
import com.omer.bildirimkaydedici.data.db.ConversationSummary
import com.omer.bildirimkaydedici.data.media.NotificationMediaStore
import com.omer.bildirimkaydedici.domain.ContactRecord
import com.omer.bildirimkaydedici.domain.ContactResolver
import com.omer.bildirimkaydedici.ui.MainViewModel
import com.omer.bildirimkaydedici.ui.components.AppPackageIcon
import com.omer.bildirimkaydedici.ui.components.AudioVoiceBubbleContent
import com.omer.bildirimkaydedici.ui.components.CapturedImagePreview
import com.omer.bildirimkaydedici.ui.components.ConfirmActionDialog
import com.omer.bildirimkaydedici.ui.components.ContactAvatarWithBadge
import com.omer.bildirimkaydedici.ui.components.EmptyStateView
import com.omer.bildirimkaydedici.ui.components.FullScreenMediaDialog
import com.omer.bildirimkaydedici.ui.components.LatteSearchBar
import com.omer.bildirimkaydedici.ui.components.SutluBadge
import com.omer.bildirimkaydedici.ui.components.SutluSectionHeader
import com.omer.bildirimkaydedici.ui.components.cleanDisplayMessageText
import com.omer.bildirimkaydedici.ui.components.copyToClipboard
import com.omer.bildirimkaydedici.ui.components.formatDayChip
import com.omer.bildirimkaydedici.ui.components.formatTimeHHmm
import com.omer.bildirimkaydedici.ui.components.readMediaDurationLabel
import com.omer.bildirimkaydedici.ui.theme.BubbleWhite
import com.omer.bildirimkaydedici.ui.theme.CardOutline
import com.omer.bildirimkaydedici.ui.theme.CayMedia
import com.omer.bildirimkaydedici.ui.theme.ChipBorder
import com.omer.bildirimkaydedici.ui.theme.DividerLine
import com.omer.bildirimkaydedici.ui.theme.ErrorRed
import com.omer.bildirimkaydedici.ui.theme.EspressoText
import com.omer.bildirimkaydedici.ui.theme.FrauncesFontFamily
import com.omer.bildirimkaydedici.ui.theme.KahvePrimary
import com.omer.bildirimkaydedici.ui.theme.KremaSurface
import com.omer.bildirimkaydedici.ui.theme.KurabiyeContainer
import com.omer.bildirimkaydedici.ui.theme.LatteSurfaceVariant
import com.omer.bildirimkaydedici.ui.theme.MutedText
import com.omer.bildirimkaydedici.ui.theme.NunitoFontFamily
import com.omer.bildirimkaydedici.ui.theme.OnPrimaryContainerBrown
import com.omer.bildirimkaydedici.ui.theme.OnPrimaryCream
import com.omer.bildirimkaydedici.ui.theme.SecondaryText
import com.omer.bildirimkaydedici.ui.theme.SectionHeaderColor
import com.omer.bildirimkaydedici.ui.theme.SutBackground
import com.omer.bildirimkaydedici.ui.theme.TarcinBodyText
import com.omer.bildirimkaydedici.ui.theme.TarcinBorder
import com.omer.bildirimkaydedici.ui.theme.TarcinContainer
import com.omer.bildirimkaydedici.ui.theme.TarcinDark
import com.omer.bildirimkaydedici.ui.theme.WarmNoteText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val FILTER_ALL = "__ALL__"
private const val FILTER_OTHER = "__OTHER__"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationsScreen(
    viewModel: MainViewModel,
    onOpenConversation: (String) -> Unit
) {
    val context = LocalContext.current
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()

    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeAppFilter by remember { mutableStateOf(FILTER_ALL) }

    var longPressedItem by remember { mutableStateOf<ConversationSummary?>(null) }
    var mergeSourceItem by remember { mutableStateOf<ConversationSummary?>(null) }
    var deletingItem by remember { mutableStateOf<ConversationSummary?>(null) }

    // App chips with counts: Tümü, top 3 apps, Diğer (if > 3 apps)
    val appCounts = remember(conversations) {
        conversations
            .groupBy { it.packageName }
            .map { (pkg, list) -> Triple(pkg, list.first().appName, list.size) }
            .sortedByDescending { it.third }
    }
    val topPackages = remember(appCounts) { appCounts.take(3) }
    val otherPackages = remember(appCounts) { appCounts.drop(3).map { it.first }.toSet() }
    val otherCount = remember(appCounts) { appCounts.drop(3).sumOf { it.third } }

    val filtered = remember(conversations, searchQuery, activeAppFilter, otherPackages) {
        val q = searchQuery.trim().lowercase(ContactResolver.TR_LOCALE)
        conversations.filter { item ->
            val appMatches = when (activeAppFilter) {
                FILTER_ALL -> true
                FILTER_OTHER -> item.packageName in otherPackages
                else -> item.packageName == activeAppFilter
            }
            if (!appMatches) return@filter false
            if (q.isEmpty()) return@filter true
            item.conversationTitle.lowercase(ContactResolver.TR_LOCALE).contains(q) ||
                item.lastMessage.lowercase(ContactResolver.TR_LOCALE).contains(q) ||
                item.lastSender.lowercase(ContactResolver.TR_LOCALE).contains(q) ||
                item.appName.lowercase(ContactResolver.TR_LOCALE).contains(q)
        }
    }

    val peopleAndGroups = remember(filtered) {
        filtered.filter { MainViewModel.isPersonOrGroupConversation(it) }
    }
    val appNotifications = remember(filtered) {
        filtered.filterNot { MainViewModel.isPersonOrGroupConversation(it) }
    }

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
                    Text(
                        text = "Sohbetler",
                        style = MaterialTheme.typography.displaySmall,
                        color = EspressoText
                    )
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(LatteSurfaceVariant)
                            .clickable {
                                showSearch = !showSearch
                                if (!showSearch) searchQuery = ""
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Sohbetlerde ara",
                            tint = SecondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (showSearch) {
                    LatteSearchBar(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "Kişi, grup veya mesaj ara"
                    )
                }

                // App filter chips with counts
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConvFilterChip(
                        label = "Tümü · ${conversations.size}",
                        selected = activeAppFilter == FILTER_ALL,
                        onClick = { activeAppFilter = FILTER_ALL }
                    )
                    topPackages.forEach { (pkg, appName, count) ->
                        ConvFilterChip(
                            label = "$appName · $count",
                            selected = activeAppFilter == pkg,
                            onClick = { activeAppFilter = pkg }
                        )
                    }
                    if (otherCount > 0) {
                        ConvFilterChip(
                            label = "Diğer · $otherCount",
                            selected = activeAppFilter == FILTER_OTHER,
                            onClick = { activeAppFilter = FILTER_OTHER }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                ) {
                    EmptyStateView(
                        icon = Icons.Rounded.ChatBubbleOutline,
                        title = if (conversations.isEmpty()) "Henüz sohbet kaydı yok" else "Eşleşen sohbet bulunamadı",
                        subtitle = if (conversations.isEmpty()) {
                            "Mesajlaşma bildirimleri geldiğinde her kişi ve grup burada tek satırda toplanır."
                        } else {
                            "Arama metnini veya uygulama filtresini temizleyip tekrar dene."
                        }
                    )
                }
            }
        } else {
            if (peopleAndGroups.isNotEmpty()) {
                item(key = "people_section") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SutluSectionHeader(text = "KİŞİLER VE GRUPLAR")
                        Surface(
                            color = KremaSurface,
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, CardOutline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                peopleAndGroups.forEachIndexed { idx, item ->
                                    PersonConversationRow(
                                        item = item,
                                        onClick = { onOpenConversation(item.conversationKey) },
                                        onLongClick = { longPressedItem = item }
                                    )
                                    if (idx < peopleAndGroups.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 74.dp),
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

            if (appNotifications.isNotEmpty()) {
                item(key = "apps_section") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SutluSectionHeader(text = "UYGULAMA BİLDİRİMLERİ")
                        Surface(
                            color = KremaSurface,
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, CardOutline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                appNotifications.forEachIndexed { idx, item ->
                                    AppNotificationConversationRow(
                                        item = item,
                                        onClick = { onOpenConversation(item.conversationKey) },
                                        onLongClick = { longPressedItem = item }
                                    )
                                    if (idx < appNotifications.lastIndex) {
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

    // Long-press action sheet (manual contact merge + delete)
    longPressedItem?.let { item ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { longPressedItem = null },
            sheetState = sheetState,
            containerColor = KremaSurface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = item.conversationTitle,
                    fontFamily = FrauncesFontFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = EspressoText
                )
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, CardOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        val sourceId = item.contactId ?: ContactRecord.parseContactId(item.conversationKey)
                        if (sourceId != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clickable {
                                        longPressedItem = null
                                        mergeSourceItem = item
                                    }
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Merge,
                                    contentDescription = null,
                                    tint = KahvePrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Başka sohbetle birleştir",
                                    fontFamily = NunitoFontFamily,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EspressoText
                                )
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 48.dp),
                                thickness = 1.dp,
                                color = DividerLine
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .clickable {
                                    longPressedItem = null
                                    deletingItem = item
                                }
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
                                text = "Sohbeti sil",
                                fontFamily = NunitoFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = ErrorRed
                            )
                        }
                    }
                }
            }
        }
    }

    // Target contact chooser dialog for manual merge
    mergeSourceItem?.let { source ->
        val sourceId = source.contactId ?: ContactRecord.parseContactId(source.conversationKey)
        val candidates = remember(conversations, source) {
            conversations.filter { candidate ->
                val cid = candidate.contactId ?: ContactRecord.parseContactId(candidate.conversationKey)
                cid != null && cid != sourceId && candidate.packageName == source.packageName
            }
        }
        MergeContactDialog(
            source = source,
            candidates = candidates,
            onSelectTarget = { target ->
                val targetId = target.contactId ?: ContactRecord.parseContactId(target.conversationKey)
                if (sourceId != null && targetId != null) {
                    viewModel.mergeContacts(sourceId, targetId)
                    Toast.makeText(
                        context,
                        "${source.conversationTitle} → ${target.conversationTitle} ile birleştirildi",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                mergeSourceItem = null
            },
            onDismiss = { mergeSourceItem = null }
        )
    }

    deletingItem?.let { item ->
        ConfirmActionDialog(
            title = "Sohbeti sil",
            message = "${item.conversationTitle} sohbetindeki tüm mesaj kayıtları silinsin mi?",
            confirmText = "Sil",
            confirmColor = ErrorRed,
            onConfirm = { viewModel.deleteConversation(item.conversationKey) },
            onDismiss = { deletingItem = null }
        )
    }
}

@Composable
private fun ConvFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) KahvePrimary else Color.Transparent,
        shape = RoundedCornerShape(18.dp),
        border = if (selected) null else BorderStroke(1.dp, ChipBorder),
        modifier = Modifier
            .height(36.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = if (selected) 16.dp else 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) OnPrimaryCream else SecondaryText,
                fontFamily = NunitoFontFamily,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PersonConversationRow(
    item: ConversationSummary,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ContactAvatarWithBadge(
            displayName = item.conversationTitle,
            packageName = item.packageName,
            appName = item.appName,
            colorSeed = item.contactId ?: item.conversationKey.hashCode().toLong(),
            isGroup = item.isGroup,
            avatarSize = 48.dp,
            badgeSize = 20.dp
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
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
                            append(item.conversationTitle)
                        }
                        if (item.isGroup) {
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
                    text = formatTimeHHmm(item.lastTimestamp),
                    fontFamily = NunitoFontFamily,
                    fontSize = 13.sp,
                    color = MutedText
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val preview = buildAnnotatedString {
                    if (item.isGroup && item.lastSender.isNotBlank()) {
                        withStyle(SpanStyle(color = MutedText)) {
                            append("${item.lastSender}: ")
                        }
                    }
                    withStyle(SpanStyle(color = SecondaryText)) {
                        append(cleanDisplayMessageText(item.lastMessage))
                    }
                }
                Text(
                    text = preview,
                    fontFamily = NunitoFontFamily,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (item.mediaCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            tint = CayMedia,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = item.mediaCount.toString(),
                            fontFamily = NunitoFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = CayMedia
                        )
                    }
                }

                if (item.recalledCount > 0) {
                    SutluBadge(
                        text = "${item.recalledCount} silinen",
                        backgroundColor = TarcinContainer,
                        contentColor = TarcinDark,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (item.messageCount > 1) {
                    Surface(
                        color = KurabiyeContainer,
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier
                            .height(22.dp)
                            .widthIn(min = 24.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = item.messageCount.toString(),
                                fontFamily = NunitoFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = OnPrimaryContainerBrown
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppNotificationConversationRow(
    item: ConversationSummary,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppPackageIcon(
            packageName = item.packageName,
            fallbackLabel = item.appName,
            size = 40.dp,
            cornerRadius = 12.dp
        )

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.conversationTitle,
                    fontFamily = NunitoFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = EspressoText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatTimeHHmm(item.lastTimestamp),
                    fontFamily = NunitoFontFamily,
                    fontSize = 13.sp,
                    color = MutedText
                )
            }
            Text(
                text = cleanDisplayMessageText(item.lastMessage),
                fontFamily = NunitoFontFamily,
                fontSize = 14.sp,
                color = SecondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MergeContactDialog(
    source: ConversationSummary,
    candidates: List<ConversationSummary>,
    onSelectTarget: (ConversationSummary) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KremaSurface,
        title = {
            Text(
                text = "Sohbet birleştir",
                style = MaterialTheme.typography.titleLarge,
                color = EspressoText
            )
        },
        text = {
            if (candidates.isEmpty()) {
                Text(
                    text = "${source.appName} içinde birleştirilebilecek başka bir sohbet bulunamadı.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "“${source.conversationTitle}” kayıtları hangi sohbetle birleştirilsin?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryText
                    )
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(candidates, key = { it.conversationKey }) { candidate ->
                            Surface(
                                color = SutBackground,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, CardOutline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectTarget(candidate) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ContactAvatarWithBadge(
                                        displayName = candidate.conversationTitle,
                                        packageName = candidate.packageName,
                                        appName = candidate.appName,
                                        colorSeed = candidate.contactId ?: candidate.conversationKey.hashCode().toLong(),
                                        isGroup = candidate.isGroup,
                                        avatarSize = 36.dp,
                                        badgeSize = 16.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = candidate.conversationTitle,
                                            fontFamily = NunitoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = EspressoText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${candidate.messageCount} mesaj",
                                            fontFamily = NunitoFontFamily,
                                            fontSize = 12.sp,
                                            color = MutedText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "İptal",
                    color = MutedText,
                    fontFamily = NunitoFontFamily,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

private sealed class ChatRenderItem {
    data class DaySeparator(val key: String, val label: String) : ChatRenderItem()
    data class PhotoBatch(val key: String, val sender: String, val showSender: Boolean, val photos: List<ChatMessageEntity>) : ChatRenderItem()
    data class SingleMessage(
        val key: String,
        val msg: ChatMessageEntity,
        val showSender: Boolean,
        val isContinuationFromPrevious: Boolean
    ) : ChatRenderItem()
}

@Composable
fun ConversationDetailScreen(
    conversationKey: String,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val allConversations by viewModel.conversations.collectAsStateWithLifecycle()
    val summary = remember(allConversations, conversationKey) {
        allConversations.firstOrNull { it.conversationKey == conversationKey }
    }
    val messagesFlow = remember(conversationKey) {
        viewModel.observeConversationMessages(conversationKey)
    }
    val messages by messagesFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showMergeDialog by remember { mutableStateOf(false) }
    var fullScreenImagePath by remember { mutableStateOf<String?>(null) }

    BackHandler(onBack = onBack)

    val title = summary?.conversationTitle
        ?: messages.lastOrNull()?.conversationTitle
        ?: "Sohbet"
    val packageName = summary?.packageName
        ?: messages.lastOrNull()?.packageName
        ?: ""
    val appName = summary?.appName
        ?: messages.lastOrNull()?.appName
        ?: ""
    val isGroup = summary?.isGroup ?: messages.any { it.isGroup }
    val contactId = summary?.contactId ?: ContactRecord.parseContactId(conversationKey)
    val mediaCount = remember(messages) { messages.count { !it.mediaPath.isNullOrBlank() } }

    val filteredMessages = remember(messages, searchQuery) {
        val q = searchQuery.trim().lowercase(ContactResolver.TR_LOCALE)
        if (q.isEmpty()) {
            messages
        } else {
            messages.filter {
                it.body.lowercase(ContactResolver.TR_LOCALE).contains(q) ||
                    it.senderName.lowercase(ContactResolver.TR_LOCALE).contains(q)
            }
        }
    }

    val renderItems = remember(filteredMessages, isGroup) {
        buildChatRenderItems(filteredMessages, isGroup)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SutBackground)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header (68dp, Krema, bottom 1dp #EADCC8)
            Surface(
                color = KremaSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onBack),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Geri",
                                tint = EspressoText,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        ContactAvatarWithBadge(
                            displayName = title,
                            packageName = packageName,
                            appName = appName,
                            colorSeed = contactId ?: conversationKey.hashCode().toLong(),
                            isGroup = isGroup,
                            avatarSize = 40.dp,
                            badgeSize = 18.dp
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 8.dp)
                        ) {
                            Text(
                                text = title,
                                fontFamily = FrauncesFontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = EspressoText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subParts = buildList {
                                if (appName.isNotBlank()) add(appName)
                                add("${messages.size} mesaj")
                                if (mediaCount > 0) add("$mediaCount medya")
                            }
                            Text(
                                text = subParts.joinToString(" · "),
                                fontFamily = NunitoFontFamily,
                                fontSize = 13.sp,
                                color = MutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable {
                                    showSearch = !showSearch
                                    if (!showSearch) searchQuery = ""
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Sohbette ara",
                                tint = SecondaryText,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Box {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable { menuExpanded = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Diğer işlemler",
                                    tint = SecondaryText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                containerColor = KremaSurface
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Tümünü kopyala",
                                            fontFamily = NunitoFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            color = EspressoText
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        val fullText = messages.joinToString("\n") {
                                            "[${formatTimeHHmm(it.messageTimestamp)}] ${it.senderName}: ${cleanDisplayMessageText(it.body)}"
                                        }
                                        copyToClipboard(context, title, fullText)
                                    }
                                )
                                if (summary != null && contactId != null) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Başka sohbetle birleştir",
                                                fontFamily = NunitoFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                color = EspressoText
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            showMergeDialog = true
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Sohbeti sil",
                                            fontFamily = NunitoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = ErrorRed
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        confirmDelete = true
                                    }
                                )
                            }
                        }
                    }

                    if (showSearch) {
                        Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) {
                            LatteSearchBar(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = "Sohbette ara"
                            )
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = CardOutline)
                }
            }

            // Message list
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(renderItems, key = { item ->
                    when (item) {
                        is ChatRenderItem.DaySeparator -> item.key
                        is ChatRenderItem.PhotoBatch -> item.key
                        is ChatRenderItem.SingleMessage -> item.key
                    }
                }) { item ->
                    when (item) {
                        is ChatRenderItem.DaySeparator -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    color = LatteSurfaceVariant,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = item.label,
                                        fontFamily = NunitoFontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MutedText,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        is ChatRenderItem.PhotoBatch -> {
                            PhotoGridChatBubble(
                                photos = item.photos,
                                senderName = if (item.showSender) item.sender else null,
                                onPhotoClick = { path -> fullScreenImagePath = path }
                            )
                        }

                        is ChatRenderItem.SingleMessage -> {
                            ChatMessageBubble(
                                message = item.msg,
                                showSender = item.showSender,
                                isContinuation = item.isContinuationFromPrevious,
                                onCopy = {
                                    copyToClipboard(
                                        context,
                                        item.msg.senderName,
                                        "${item.msg.senderName}: ${cleanDisplayMessageText(item.msg.body)}"
                                    )
                                },
                                onMediaClick = { path -> fullScreenImagePath = path }
                            )
                        }
                    }
                }
            }
        }

        // Bottom read-only privacy pill
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Surface(
                color = LatteSurfaceVariant,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = WarmNoteText,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Yalnız gelen bildirimler · cihazda saklanır",
                        fontFamily = NunitoFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WarmNoteText
                    )
                }
            }
        }
    }

    fullScreenImagePath?.let { path ->
        FullScreenMediaDialog(
            path = path,
            onDismiss = { fullScreenImagePath = null }
        )
    }

    if (showMergeDialog && summary != null && contactId != null) {
        val candidates = allConversations.filter { c ->
            val cid = c.contactId ?: ContactRecord.parseContactId(c.conversationKey)
            cid != null && cid != contactId && c.packageName == summary.packageName
        }
        MergeContactDialog(
            source = summary,
            candidates = candidates,
            onSelectTarget = { target ->
                val targetId = target.contactId ?: ContactRecord.parseContactId(target.conversationKey)
                if (targetId != null) {
                    viewModel.mergeContacts(contactId, targetId)
                    Toast.makeText(
                        context,
                        "${summary.conversationTitle} → ${target.conversationTitle} ile birleştirildi",
                        Toast.LENGTH_SHORT
                    ).show()
                    onBack()
                }
                showMergeDialog = false
            },
            onDismiss = { showMergeDialog = false }
        )
    }

    if (confirmDelete) {
        ConfirmActionDialog(
            title = "Sohbeti sil",
            message = "$title sohbetindeki tüm mesaj kayıtları silinsin mi?",
            confirmText = "Sil",
            confirmColor = ErrorRed,
            onConfirm = {
                viewModel.deleteConversation(conversationKey)
                onBack()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

private fun buildChatRenderItems(messages: List<ChatMessageEntity>, isGroup: Boolean): List<ChatRenderItem> {
    if (messages.isEmpty()) return emptyList()
    val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val result = mutableListOf<ChatRenderItem>()

    var lastDayKey: String? = null
    var lastSender: String? = null
    var idx = 0

    while (idx < messages.size) {
        val msg = messages[idx]
        val dayKey = dayFmt.format(Date(msg.messageTimestamp))
        if (dayKey != lastDayKey) {
            result.add(ChatRenderItem.DaySeparator("day_$dayKey", formatDayChip(msg.messageTimestamp)))
            lastDayKey = dayKey
            lastSender = null
        }

        val isPhoto = !msg.mediaPath.isNullOrBlank() &&
            !NotificationMediaStore.isVideoPath(msg.mediaPath) &&
            !NotificationMediaStore.isAudioPath(msg.mediaPath) &&
            !msg.isRecalled &&
            !msg.isViewOnce

        if (isPhoto) {
            // Collect consecutive photo messages from the same sender on the same day into a 2-col grid
            val batch = mutableListOf(msg)
            var nextIdx = idx + 1
            while (nextIdx < messages.size && batch.size < 4) {
                val cand = messages[nextIdx]
                val candDay = dayFmt.format(Date(cand.messageTimestamp))
                val candIsPhoto = !cand.mediaPath.isNullOrBlank() &&
                    !NotificationMediaStore.isVideoPath(cand.mediaPath) &&
                    !NotificationMediaStore.isAudioPath(cand.mediaPath) &&
                    !cand.isRecalled &&
                    !cand.isViewOnce
                if (candDay == dayKey && candIsPhoto && cand.senderName == msg.senderName) {
                    batch.add(cand)
                    nextIdx++
                } else {
                    break
                }
            }
            if (batch.size >= 2) {
                val showSender = isGroup && msg.senderName != lastSender
                result.add(
                    ChatRenderItem.PhotoBatch(
                        key = "photos_${batch.first().id}",
                        sender = msg.senderName,
                        showSender = showSender,
                        photos = batch
                    )
                )
                lastSender = msg.senderName
                idx = nextIdx
                continue
            }
        }

        val sameSenderAsPrev = lastSender != null && lastSender == msg.senderName
        val showSender = isGroup && !sameSenderAsPrev && msg.senderName.isNotBlank() &&
            !ContactResolver.isSelfName(msg.senderName)
        result.add(
            ChatRenderItem.SingleMessage(
                key = "msg_${msg.id}",
                msg = msg,
                showSender = showSender,
                isContinuationFromPrevious = sameSenderAsPrev
            )
        )
        lastSender = msg.senderName
        idx++
    }
    return result
}

@Composable
private fun PhotoGridChatBubble(
    photos: List<ChatMessageEntity>,
    senderName: String?,
    onPhotoClick: (String) -> Unit
) {
    Column(
        modifier = Modifier.padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (!senderName.isNullOrBlank()) {
            Text(
                text = senderName,
                fontFamily = NunitoFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = SectionHeaderColor,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
        Surface(
            color = BubbleWhite,
            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
            border = BorderStroke(1.dp, CardOutline),
            modifier = Modifier.width(248.dp)
        ) {
            Column(
                modifier = Modifier.padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                photos.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        pair.forEachIndexed { colIdx, item ->
                            val corner = if (pair.size == 2) {
                                if (colIdx == 0) RoundedCornerShape(14.dp, 4.dp, 4.dp, 14.dp)
                                else RoundedCornerShape(4.dp, 14.dp, 14.dp, 4.dp)
                            } else {
                                RoundedCornerShape(14.dp)
                            }
                            val path = item.mediaPath.orEmpty()
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(120.dp)
                                    .clip(corner)
                                    .clickable { onPhotoClick(path) }
                            ) {
                                CapturedImagePreview(
                                    path = path,
                                    isVideo = false,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 2.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${photos.size} fotoğraf · kaydedildi",
                        fontFamily = NunitoFontFamily,
                        fontSize = 12.sp,
                        color = MutedText
                    )
                    Text(
                        text = formatTimeHHmm(photos.last().messageTimestamp),
                        fontFamily = NunitoFontFamily,
                        fontSize = 12.sp,
                        color = MutedText
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessageEntity,
    showSender: Boolean,
    isContinuation: Boolean,
    onCopy: () -> Unit,
    onMediaClick: (String) -> Unit
) {
    val topPadding = if (isContinuation) 0.dp else 6.dp
    val mediaPath = message.mediaPath

    Column(
        modifier = Modifier.padding(top = topPadding),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (showSender) {
            Text(
                text = message.senderName,
                fontFamily = NunitoFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = SectionHeaderColor,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        // 1. View-once without captured media -> Latte info bubble
        if (message.isViewOnce && mediaPath.isNullOrBlank()) {
            Surface(
                color = LatteSurfaceVariant,
                shape = RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp),
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = WarmNoteText,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Tek seferlik fotoğraf · içerik bildirimde yoktu",
                        fontFamily = NunitoFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WarmNoteText
                    )
                }
            }
            return
        }

        // 2. Recalled / deleted recovered bubble (Tarçın + dashed border)
        if (message.isRecalled) {
            val shape = RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp)
            Box(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(shape)
                    .background(TarcinContainer)
                    .drawBehind {
                        drawRoundRect(
                            color = TarcinBorder,
                            cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                            style = Stroke(
                                width = 1.2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                            )
                        )
                    }
                    .clickable(onClick = onCopy)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = TarcinDark,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Gönderen sildi · kurtarıldı",
                            fontFamily = NunitoFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = TarcinDark
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = cleanDisplayMessageText(message.body),
                            fontFamily = NunitoFontFamily,
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            color = TarcinBodyText,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = formatTimeHHmm(message.messageTimestamp),
                            fontFamily = NunitoFontFamily,
                            fontSize = 12.sp,
                            color = TarcinDark
                        )
                    }
                }
            }
            return
        }

        // 3. Audio voice note bubble
        if (!mediaPath.isNullOrBlank() && NotificationMediaStore.isAudioPath(mediaPath)) {
            Surface(
                color = BubbleWhite,
                shape = RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp),
                border = BorderStroke(1.dp, CardOutline),
                modifier = Modifier.width(248.dp)
            ) {
                AudioVoiceBubbleContent(
                    path = mediaPath,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
            return
        }

        // 4. Video bubble with play button & duration
        if (!mediaPath.isNullOrBlank() && NotificationMediaStore.isVideoPath(mediaPath)) {
            val duration by produceState<String?>(initialValue = null, mediaPath) {
                value = withContext(Dispatchers.IO) { readMediaDurationLabel(mediaPath) }
            }
            Surface(
                color = BubbleWhite,
                shape = RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp),
                border = BorderStroke(1.dp, CardOutline),
                modifier = Modifier.width(248.dp)
            ) {
                Column(modifier = Modifier.padding(4.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onMediaClick(mediaPath) },
                        contentAlignment = Alignment.Center
                    ) {
                        CapturedImagePreview(
                            path = mediaPath,
                            isVideo = true,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(KremaSurface.copy(alpha = 0.92f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Videoyu oynat",
                                tint = OnPrimaryContainerBrown,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        if (!duration.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(EspressoText.copy(alpha = 0.7f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = duration!!,
                                    fontFamily = NunitoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = OnPrimaryCream
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = formatTimeHHmm(message.messageTimestamp),
                            fontFamily = NunitoFontFamily,
                            fontSize = 12.sp,
                            color = MutedText
                        )
                    }
                }
            }
            return
        }

        // 5. Single photo bubble
        if (!mediaPath.isNullOrBlank()) {
            Surface(
                color = BubbleWhite,
                shape = RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp),
                border = BorderStroke(1.dp, CardOutline),
                modifier = Modifier.width(248.dp)
            ) {
                Column(modifier = Modifier.padding(4.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(156.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onMediaClick(mediaPath) }
                    ) {
                        CapturedImagePreview(
                            path = mediaPath,
                            isVideo = false,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val caption = cleanDisplayMessageText(message.body)
                        Text(
                            text = if (caption == "Fotoğraf") "1 fotoğraf · kaydedildi" else caption,
                            fontFamily = NunitoFontFamily,
                            fontSize = 12.sp,
                            color = MutedText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatTimeHHmm(message.messageTimestamp),
                            fontFamily = NunitoFontFamily,
                            fontSize = 12.sp,
                            color = MutedText
                        )
                    }
                }
            }
            return
        }

        // 6a. Own reply sent from the notification ("Siz") → outgoing coffee bubble on the right
        if (ContactResolver.isSelfName(message.senderName)) {
            val ownShape = if (isContinuation) {
                RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomEnd = 4.dp, bottomStart = 18.dp)
            } else {
                RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomEnd = 18.dp, bottomStart = 18.dp)
            }
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                Surface(
                    color = KahvePrimary,
                    shape = ownShape,
                    modifier = Modifier
                        .widthIn(max = 290.dp)
                        .clickable(onClick = onCopy)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = cleanDisplayMessageText(message.body),
                            fontFamily = NunitoFontFamily,
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            color = OnPrimaryCream,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = formatTimeHHmm(message.messageTimestamp),
                            fontFamily = NunitoFontFamily,
                            fontSize = 12.sp,
                            color = KurabiyeContainer
                        )
                    }
                }
            }
            return
        }

        // 6. Standard white message bubble (consecutive sender merges bottom-start corner)
        val bubbleShape = if (isContinuation) {
            RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp)
        } else {
            RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp)
        }
        Surface(
            color = BubbleWhite,
            shape = bubbleShape,
            border = BorderStroke(1.dp, CardOutline),
            modifier = Modifier
                .widthIn(max = 290.dp)
                .clickable(onClick = onCopy)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = cleanDisplayMessageText(message.body),
                    fontFamily = NunitoFontFamily,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    color = EspressoText,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = formatTimeHHmm(message.messageTimestamp),
                    fontFamily = NunitoFontFamily,
                    fontSize = 12.sp,
                    color = MutedText
                )
            }
        }
    }
}

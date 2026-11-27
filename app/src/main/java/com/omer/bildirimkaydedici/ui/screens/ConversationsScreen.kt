package com.omer.bildirimkaydedici.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omer.bildirimkaydedici.data.db.ChatMessageEntity
import com.omer.bildirimkaydedici.data.db.ConversationSummary
import com.omer.bildirimkaydedici.ui.MainViewModel
import com.omer.bildirimkaydedici.ui.components.AppPackageIcon
import com.omer.bildirimkaydedici.ui.components.CapturedMediaStrip
import com.omer.bildirimkaydedici.ui.components.ConfirmActionDialog
import com.omer.bildirimkaydedici.ui.components.EmptyStateView
import com.omer.bildirimkaydedici.ui.components.FullScreenMediaDialog
import com.omer.bildirimkaydedici.ui.components.copyToClipboard
import com.omer.bildirimkaydedici.ui.components.formatTimestamp
import com.omer.bildirimkaydedici.ui.theme.AccentAmber
import com.omer.bildirimkaydedici.ui.theme.AccentBlue
import com.omer.bildirimkaydedici.ui.theme.AccentCyan
import com.omer.bildirimkaydedici.ui.theme.AccentPurple
import com.omer.bildirimkaydedici.ui.theme.AccentRed
import com.omer.bildirimkaydedici.ui.theme.BgInput
import com.omer.bildirimkaydedici.ui.theme.BgSurface
import com.omer.bildirimkaydedici.ui.theme.StrokeSubtle
import com.omer.bildirimkaydedici.ui.theme.TextMuted
import com.omer.bildirimkaydedici.ui.theme.TextPrimary

@Composable
fun ConversationsScreen(viewModel: MainViewModel) {
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    var activeConv by remember { mutableStateOf<ConversationSummary?>(null) }

    val selected = activeConv
    if (selected != null) {
        BackHandler { activeConv = null }
        ConversationDetailView(
            summary = selected,
            viewModel = viewModel,
            onBack = { activeConv = null }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Sohbet Geçmişi",
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            text = "Aynı kişi veya gruptan gelen ardışık mesajlar tek sohbet altında birleştirilir",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (conversations.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.ChatBubbleOutline,
                title = "Henüz sohbet kaydı yok",
                subtitle = "WhatsApp, Telegram veya mesajlaşma bildirimleri geldiğinde tüm mesajları tek tek burada göreceksin."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(conversations, key = { it.conversationKey }) { item ->
                    ConversationRowCard(
                        item = item,
                        onClick = { activeConv = item }
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationRowCard(
    item: ConversationSummary,
    onClick: () -> Unit
) {
    Surface(
        color = BgSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, StrokeSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppPackageIcon(
                packageName = item.packageName,
                fallbackLabel = item.appName,
                size = 42.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (item.isGroup) {
                            Icon(
                                Icons.Rounded.Group,
                                contentDescription = null,
                                tint = AccentPurple,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = item.conversationTitle,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = formatTimestamp(item.lastTimestamp),
                        color = TextMuted,
                        fontSize = 10.5.sp
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = "${item.lastSender}: ${item.lastMessage}",
                    color = TextMuted,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(5.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${item.appName} · ${item.messageCount} mesaj",
                        color = AccentCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (item.mediaCount > 0) {
                        Text(
                            text = "${item.mediaCount} görsel",
                            color = AccentPurple,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (item.recalledCount > 0) {
                        Text(
                            text = "${item.recalledCount} geri çekildi",
                            color = AccentRed,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationDetailView(
    summary: ConversationSummary,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val messagesFlow = remember(summary.conversationKey) {
        viewModel.observeConversationMessages(summary.conversationKey)
    }
    val messages by messagesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var confirmDelete by remember { mutableStateOf(false) }
    var fullScreenImagePath by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = BgSurface,
            border = BorderStroke(1.dp, StrokeSubtle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Geri",
                        tint = TextPrimary
                    )
                }
                AppPackageIcon(
                    packageName = summary.packageName,
                    fallbackLabel = summary.appName,
                    size = 34.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.conversationTitle,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${summary.appName} · ${messages.size} kayıtlı mesaj",
                        color = TextMuted,
                        fontSize = 11.5.sp
                    )
                }
                IconButton(
                    onClick = {
                        val fullText = messages.joinToString("\n") {
                            "[${formatTimestamp(it.messageTimestamp)}] ${it.senderName}: ${it.body}"
                        }
                        copyToClipboard(context, summary.conversationTitle, fullText)
                    }
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Tümünü Kopyala", tint = AccentBlue)
                }
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Sohbeti Sil", tint = AccentRed)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                ChatBubbleCard(
                    message = msg,
                    onLongCopy = {
                        copyToClipboard(context, msg.senderName, "${msg.senderName}: ${msg.body}")
                    },
                    onImageClick = { path -> fullScreenImagePath = path }
                )
            }
        }
    }

    fullScreenImagePath?.let { path ->
        FullScreenMediaDialog(
            path = path,
            onDismiss = { fullScreenImagePath = null }
        )
    }

    if (confirmDelete) {
        ConfirmActionDialog(
            title = "Sohbeti Sil",
            message = "${summary.conversationTitle} sohbetindeki tüm mesaj kayıtları silinsin mi?",
            confirmText = "Sil",
            confirmColor = AccentRed,
            onConfirm = {
                viewModel.deleteConversation(summary.conversationKey)
                onBack()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun ChatBubbleCard(
    message: ChatMessageEntity,
    onLongCopy: () -> Unit,
    onImageClick: (String) -> Unit
) {
    Surface(
        color = BgInput,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (message.isRecalled) AccentRed.copy(alpha = 0.55f) else StrokeSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onLongCopy)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = message.senderName,
                    color = AccentCyan,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (message.isViewOnce) {
                        Text(
                            text = "Tek Gönderimlik",
                            color = AccentAmber,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (message.isRecalled) {
                        Text(
                            text = "Silindi",
                            color = AccentRed,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = formatTimestamp(message.messageTimestamp),
                        color = TextMuted,
                        fontSize = 10.5.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = message.body,
                color = TextPrimary,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            val mediaPath = message.mediaPath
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

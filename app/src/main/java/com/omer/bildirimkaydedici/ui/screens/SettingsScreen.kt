package com.omer.bildirimkaydedici.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omer.bildirimkaydedici.R
import com.omer.bildirimkaydedici.data.prefs.RetentionPolicy
import com.omer.bildirimkaydedici.service.NotificationCatchService
import com.omer.bildirimkaydedici.ui.MainViewModel
import com.omer.bildirimkaydedici.ui.components.ConfirmActionDialog
import com.omer.bildirimkaydedici.ui.components.SutluSectionHeader
import com.omer.bildirimkaydedici.ui.components.SutluSegmentedControl
import com.omer.bildirimkaydedici.ui.components.formatTimeHHmm
import com.omer.bildirimkaydedici.ui.theme.CardOutline
import com.omer.bildirimkaydedici.ui.theme.DividerLine
import com.omer.bildirimkaydedici.ui.theme.ErrorBorder
import com.omer.bildirimkaydedici.ui.theme.ErrorRed
import com.omer.bildirimkaydedici.ui.theme.HealthyGreen
import com.omer.bildirimkaydedici.ui.theme.EspressoText
import com.omer.bildirimkaydedici.ui.theme.FrauncesFontFamily
import com.omer.bildirimkaydedici.ui.theme.HealthyCellBg
import com.omer.bildirimkaydedici.ui.theme.HealthyContainer
import com.omer.bildirimkaydedici.ui.theme.HealthyOnContainer
import com.omer.bildirimkaydedici.ui.theme.KahvePrimary
import com.omer.bildirimkaydedici.ui.theme.KremaSurface
import com.omer.bildirimkaydedici.ui.theme.MutedText
import com.omer.bildirimkaydedici.ui.theme.NunitoFontFamily
import com.omer.bildirimkaydedici.ui.theme.SecondaryText
import com.omer.bildirimkaydedici.ui.theme.SutBackground
import com.omer.bildirimkaydedici.ui.theme.TarcinContainer
import com.omer.bildirimkaydedici.ui.theme.TarcinDark

@SuppressLint("BatteryLife")
@Composable
fun SettingsScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val health by viewModel.healthState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val records by viewModel.allRecords.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()

    var confirmClear by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    val autoStartIntent = remember(context) { findOemAutoStartIntent(context) }
    // Android exposes no API to read OEM auto-start state, so the user confirms it once.
    val uiPrefs = remember(context) {
        context.applicationContext.getSharedPreferences("settings_ui", android.content.Context.MODE_PRIVATE)
    }
    var autoStartConfirmed by remember { mutableStateOf(uiPrefs.getBoolean("autostart_confirmed", false)) }
    var askAutoStartConfirm by remember { mutableStateOf(false) }

    val postPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            sendDiagnosticMultiMessageNotification(context)
        } else {
            Toast.makeText(context, "Test bildirimi için bildirim izni gerekli", Toast.LENGTH_SHORT).show()
        }
    }

    val isOverallHealthy = health.listenerPermissionGranted && health.listenerServiceConnected
    val latestPostTime = records.firstOrNull()?.postTime

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SutBackground)
            .verticalScroll(rememberScrollState())
            .padding(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Ayarlar",
            style = MaterialTheme.typography.displaySmall,
            color = EspressoText,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 4.dp)
        )

        // 1. Health status card + 2x2 cells
        Surface(
            color = KremaSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, CardOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (isOverallHealthy) HealthyContainer else TarcinContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isOverallHealthy) Icons.Rounded.VerifiedUser else Icons.Rounded.PriorityHigh,
                            contentDescription = null,
                            tint = if (isOverallHealthy) HealthyOnContainer else TarcinDark,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isOverallHealthy -> "Kayıt sağlıklı"
                                !health.listenerPermissionGranted -> "Bildirim izni kapalı"
                                health.listenerReconnecting -> "Bağlantı yenileniyor"
                                else -> "Servis bağlantısı beklemede"
                            },
                            fontFamily = FrauncesFontFamily,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = EspressoText
                        )
                        val sub = buildList {
                            if (latestPostTime != null) {
                                add("Son bildirim ${formatTimeHHmm(latestPostTime)}")
                            } else {
                                add("Henüz bildirim yok")
                            }
                            if (health.autoHealCount > 0) {
                                add("${health.autoHealCount} otomatik onarım")
                            }
                        }.joinToString(" · ")
                        Text(
                            text = sub,
                            fontFamily = NunitoFontFamily,
                            fontSize = 13.sp,
                            color = MutedText
                        )
                    }
                }

                // 2x2 status cells
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HealthStatusCell(
                            label = if (health.listenerPermissionGranted) "Bildirim izni" else "İzin: Ayarla",
                            ok = health.listenerPermissionGranted,
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            },
                            modifier = Modifier.weight(1f)
                        )
                        HealthStatusCell(
                            label = if (health.listenerServiceConnected) "Servis bağlı" else "Servis: Bağla",
                            ok = health.listenerServiceConnected,
                            onClick = {
                                viewModel.rebindListenerService()
                                Toast.makeText(context, "Servise yeniden bağlanma istendi", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HealthStatusCell(
                            label = if (health.batteryOptimizationIgnored) "Pil muafiyeti" else "Pil: Ayarla",
                            ok = health.batteryOptimizationIgnored,
                            onClick = {
                                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }.onFailure {
                                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        HealthStatusCell(
                            label = if (autoStartIntent != null && !autoStartConfirmed) "Oto. başlatma: Ayarla" else "Oto. başlatma",
                            ok = autoStartIntent == null || autoStartConfirmed,
                            onClick = {
                                if (autoStartIntent != null) {
                                    runCatching { context.startActivity(autoStartIntent) }
                                        .onSuccess { askAutoStartConfirm = true }
                                        .onFailure {
                                            Toast.makeText(context, "Başlatma ayarları açılamadı", Toast.LENGTH_SHORT).show()
                                        }
                                } else {
                                    Toast.makeText(context, "Bu cihazda ek otomatik başlatma kısıtlaması yok", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. SAKLAMA
        SutluSectionHeader(
            text = "SAKLAMA",
            modifier = Modifier.padding(top = 6.dp)
        )
        Surface(
            color = KremaSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, CardOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Kayıtları sakla",
                    fontFamily = NunitoFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = EspressoText
                )
                SutluSegmentedControl(
                    items = listOf(RetentionPolicy.DAYS_7, RetentionPolicy.DAYS_30, RetentionPolicy.UNLIMITED),
                    selectedItem = settings.retention,
                    labelProvider = { it.label },
                    onSelect = viewModel::setRetention,
                    segmentHeight = 36.dp,
                    outerCorner = 20.dp,
                    innerCorner = 16.dp
                )
            }
        }

        // 3. VERİ
        SutluSectionHeader(
            text = "VERİ · ${records.size} KAYIT · ${conversations.size} SOHBET",
            modifier = Modifier.padding(top = 6.dp)
        )
        Surface(
            color = KremaSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, CardOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsActionRow(
                    icon = Icons.Rounded.Download,
                    title = "Dışa aktar",
                    trailing = "JSON · CSV",
                    onClick = {
                        if (records.isEmpty()) {
                            Toast.makeText(context, "Dışa aktarılacak kayıt yok", Toast.LENGTH_SHORT).show()
                        } else {
                            showExportDialog = true
                        }
                    }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 48.dp),
                    thickness = 1.dp,
                    color = DividerLine
                )
                SettingsActionRow(
                    icon = Icons.Rounded.NotificationsNone,
                    title = "Test bildirimi gönder",
                    trailing = "4 mesajlı",
                    onClick = {
                        if (!health.listenerPermissionGranted) {
                            Toast.makeText(context, "Önce Bildirim Okuma İznini açmalısın", Toast.LENGTH_SHORT).show()
                            return@SettingsActionRow
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                            != PackageManager.PERMISSION_GRANTED
                        ) {
                            postPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            sendDiagnosticMultiMessageNotification(context)
                        }
                    }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 48.dp),
                    thickness = 1.dp,
                    color = DividerLine
                )
                SettingsActionRow(
                    icon = Icons.Rounded.Refresh,
                    title = "Servisi yeniden bağla",
                    trailing = null,
                    onClick = {
                        viewModel.rebindListenerService()
                        Toast.makeText(context, "Servise yeniden bağlanma istendi", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // 4. Destructive clear all button
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(1.5.dp, ErrorBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clickable { confirmClear = true }
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = ErrorRed,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Tüm kayıtları sil",
                    fontFamily = NunitoFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ErrorRed
                )
            }
        }
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            containerColor = KremaSurface,
            title = {
                Text(
                    text = "Dışa aktar",
                    style = MaterialTheme.typography.titleLarge,
                    color = EspressoText
                )
            },
            text = {
                Text(
                    text = "Kayıtları hangi biçimde paylaşmak istersin?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        showExportDialog = false
                        shareText(context, "Bildirimler (CSV)", viewModel.exportFilteredCsv())
                    }) {
                        Text(
                            text = "CSV",
                            color = KahvePrimary,
                            fontFamily = NunitoFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    TextButton(onClick = {
                        showExportDialog = false
                        shareText(context, "Bildirimler (JSON)", viewModel.exportFilteredJson())
                    }) {
                        Text(
                            text = "JSON",
                            color = KahvePrimary,
                            fontFamily = NunitoFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) {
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

    if (confirmClear) {
        ConfirmActionDialog(
            title = "Tüm kayıtları sil",
            message = "Kaydedilen tüm bildirimler, sohbetler ve yakalanan medyalar kalıcı olarak silinecek.",
            confirmText = "Sil",
            confirmColor = ErrorRed,
            onConfirm = viewModel::clearAllData,
            onDismiss = { confirmClear = false }
        )
    }

    if (askAutoStartConfirm) {
        ConfirmActionDialog(
            title = "Otomatik başlatma açık mı?",
            message = "Bildirim Kaydedici için \"Otomatik yönet\" kapalı; Otomatik başlat, İkincil başlatma ve Arka planda çalış açıksa onayla. Telefon bunu uygulamaya bildirmediği için bir kez senin onayın gerekiyor.",
            confirmText = "Evet, açık",
            confirmColor = HealthyGreen,
            onConfirm = {
                uiPrefs.edit().putBoolean("autostart_confirmed", true).apply()
                autoStartConfirmed = true
                askAutoStartConfirm = false
            },
            onDismiss = { askAutoStartConfirm = false }
        )
    }
}

@Composable
private fun HealthStatusCell(
    label: String,
    ok: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (ok) HealthyCellBg else TarcinContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .height(40.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (ok) Icons.Rounded.Check else Icons.Rounded.PriorityHigh,
                contentDescription = null,
                tint = if (ok) HealthyOnContainer else TarcinDark,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                fontFamily = NunitoFontFamily,
                fontSize = 13.sp,
                fontWeight = if (ok) FontWeight.Bold else FontWeight.ExtraBold,
                color = if (ok) HealthyOnContainer else TarcinDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    trailing: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = KahvePrimary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            fontFamily = NunitoFontFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = EspressoText,
            modifier = Modifier.weight(1f)
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                fontFamily = NunitoFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MutedText
            )
        }
    }
}

private fun findOemAutoStartIntent(context: Context): Intent? {
    val candidates = listOf(
        Intent("hihonor.intent.action.HSM_STARTUPAPP_MANAGER"),
        Intent("huawei.intent.action.HSM_BOOTAPP_MANAGER"),
        Intent("miui.intent.action.OP_AUTO_START"),
        Intent().setClassName(
            "com.coloros.safecenter",
            "com.coloros.safecenter.permission.startup.StartupAppListActivity"
        ),
        Intent().setClassName(
            "com.iqoo.secure",
            "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"
        )
    )
    val pm = context.packageManager
    return candidates.firstOrNull { candidate ->
        runCatching { pm.resolveActivity(candidate, PackageManager.MATCH_DEFAULT_ONLY) != null }
            .getOrDefault(false)
    }
}

private fun shareText(context: Context, subject: String, content: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, content)
    }
    context.startActivity(Intent.createChooser(intent, subject))
}

private fun sendDiagnosticMultiMessageNotification(context: Context) {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val ch = NotificationChannel(
            NotificationCatchService.DIAGNOSTIC_CHANNEL_ID,
            "Tanılama Bildirimleri",
            NotificationManager.IMPORTANCE_DEFAULT
        )
        nm.createNotificationChannel(ch)
    }

    val me = Person.Builder().setName("Ben").build()
    val ahmet = Person.Builder().setName("Ahmet").build()
    val ayse = Person.Builder().setName("Ayşe").build()
    val now = System.currentTimeMillis()

    val style = NotificationCompat.MessagingStyle(me)
        .setConversationTitle("Proje Grubu (Test)")
        .setGroupConversation(true)
        .addMessage("Selamlar, akşam 8'de buluşuyor muyuz?", now - 30_000L, ahmet)
        .addMessage("Ben hazırım, mekan neresi?", now - 20_000L, ayse)
        .addMessage("Kadıköy sahil tarafı uygun mu?", now - 10_000L, ahmet)
        .addMessage("Süper, 20:00'de oradayım!", now, ayse)

    val notif = NotificationCompat.Builder(context, NotificationCatchService.DIAGNOSTIC_CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_notify)
        .setStyle(style)
        .setAutoCancel(true)
        .build()

    nm.notify(9001, notif)
    Toast.makeText(context, "4 mesajlı test bildirimi gönderildi", Toast.LENGTH_SHORT).show()
}

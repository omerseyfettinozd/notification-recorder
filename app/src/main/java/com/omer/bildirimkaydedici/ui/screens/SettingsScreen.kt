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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.omer.bildirimkaydedici.ui.components.StatusPill
import com.omer.bildirimkaydedici.ui.theme.AccentAmber
import com.omer.bildirimkaydedici.ui.theme.AccentBlue
import com.omer.bildirimkaydedici.ui.theme.AccentCyan
import com.omer.bildirimkaydedici.ui.theme.AccentGreen
import com.omer.bildirimkaydedici.ui.theme.AccentRed
import com.omer.bildirimkaydedici.ui.theme.BgSurface
import com.omer.bildirimkaydedici.ui.theme.StrokeSubtle
import com.omer.bildirimkaydedici.ui.theme.TextMuted
import com.omer.bildirimkaydedici.ui.theme.TextPrimary

@SuppressLint("BatteryLife")
@Composable
fun SettingsScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val health by viewModel.healthState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val records by viewModel.allRecords.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()

    var confirmClear by remember { mutableStateOf(false) }

    val postPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            sendDiagnosticMultiMessageNotification(context)
        } else {
            Toast.makeText(context, "Test bildirimi için bildirim izni gerekli", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Ayarlar & Tanılama",
            style = MaterialTheme.typography.titleLarge
        )

        // 1. Service & Battery Health Card
        SettingsCard(title = "SERVİS & ARKA PLAN DURUMU") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Bildirim Dinleme İzni", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (health.listenerPermissionGranted) "Sistem tarafından izin verildi" else "Ayarlardan aktif etmen gerekiyor",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }
                StatusPill(
                    text = if (health.listenerPermissionGranted) "Aktif" else "Kapalı",
                    color = if (health.listenerPermissionGranted) AccentGreen else AccentRed
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Servis Bağlantısı", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    val healSuffix = if (health.autoHealCount > 0) " · Otomatik onarım: ${health.autoHealCount}" else ""
                    Text(
                        text = when {
                            health.listenerServiceConnected -> "Canlı bildirim dinleniyor (otomatik koruma aktif)$healSuffix"
                            health.listenerReconnecting -> "Bağlantı otomatik yenileniyor..."
                            health.listenerPermissionGranted -> "Bağlantı düştü; arka plan onarımı beklemede"
                            else -> "Önce bildirim iznini aktif et"
                        },
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }
                StatusPill(
                    text = when {
                        health.listenerServiceConnected -> "Bağlı"
                        health.listenerReconnecting -> "Bağlanıyor..."
                        else -> "Beklemede"
                    },
                    color = when {
                        health.listenerServiceConnected -> AccentGreen
                        health.listenerReconnecting -> AccentCyan
                        else -> AccentAmber
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Bildirim İzni Ayarları", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        viewModel.rebindListenerService()
                        Toast.makeText(context, "Servise yeniden bağlanma istendi", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StrokeSubtle)
                ) {
                    Text("Yeniden Bağla", color = AccentCyan, fontSize = 12.sp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pil Optimizasyonu Muafiyeti", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Arka planda sistemin servisi durdurmasını önler",
                        color = TextMuted,
                        fontSize = 11.5.sp
                    )
                }
                if (health.batteryOptimizationIgnored) {
                    StatusPill(text = "Muaf", color = AccentGreen)
                } else {
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            runCatching { context.startActivity(intent) }.onFailure {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            }
                        },
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Kapat", color = AccentAmber, fontSize = 12.sp)
                    }
                }
            }

            val autoStartIntent = remember(context) { findOemAutoStartIntent(context) }
            if (autoStartIntent != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Otomatik Başlatma İzni", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Cihazın arka planda servisi kesmesini engellemek için 'Elle yönet' aç",
                            color = TextMuted,
                            fontSize = 11.5.sp
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(autoStartIntent) }.onFailure {
                                Toast.makeText(context, "Başlatma ayarları açılamadı", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Ayarla", color = AccentCyan, fontSize = 12.sp)
                    }
                }
            }
        }

        // 2. Retention Policy Card
        SettingsCard(title = "SAKLAMA SÜRESİ") {
            Text(
                text = "Seçilen süreden eski kayıtlar otomatik temizlenir",
                color = TextMuted,
                fontSize = 12.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RetentionPolicy.entries.forEach { policy ->
                    val selected = settings.retention == policy
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.setRetention(policy) },
                        label = { Text(policy.label, fontSize = 12.sp) },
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
            }
        }

        // 3. Export & Data Card
        SettingsCard(title = "VERİ & DIŞA AKTARMA") {
            Text(
                text = "Kayıtlı Bildirim: ${records.size} · Sohbet Grubu: ${conversations.size}",
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (records.isEmpty()) {
                            Toast.makeText(context, "Dışa aktarılacak kayıt yok", Toast.LENGTH_SHORT).show()
                        } else {
                            shareText(context, "Bildirimler (JSON)", viewModel.exportFilteredJson())
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StrokeSubtle)
                ) {
                    Text("JSON Dışa Aktar", color = AccentCyan, fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = {
                        if (records.isEmpty()) {
                            Toast.makeText(context, "Dışa aktarılacak kayıt yok", Toast.LENGTH_SHORT).show()
                        } else {
                            shareText(context, "Bildirimler (CSV)", viewModel.exportFilteredCsv())
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StrokeSubtle)
                ) {
                    Text("CSV Dışa Aktar", color = AccentBlue, fontSize = 12.sp)
                }
            }

            OutlinedButton(
                onClick = { confirmClear = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, AccentRed.copy(alpha = 0.5f))
            ) {
                Text("Tüm Veritabanını Temizle", color = AccentRed, fontSize = 12.5.sp)
            }
        }

        // 4. Live Diagnostic Test Card
        SettingsCard(title = "CANLI TEST (TANILAMA)") {
            Text(
                text = "4 mesajlı grup sohbeti tarzında test bildirimi gönderir; yakalama ve ayrıştırmayı telefonunda anında doğrulamanı sağlar.",
                color = TextMuted,
                fontSize = 12.sp
            )
            OutlinedButton(
                onClick = {
                    if (!health.listenerPermissionGranted) {
                        Toast.makeText(context, "Önce Bildirim Okuma İznini açmalısın", Toast.LENGTH_SHORT).show()
                        return@OutlinedButton
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED
                    ) {
                        postPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        sendDiagnosticMultiMessageNotification(context)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.6f))
            ) {
                Text("4 Mesajlı Test Bildirimi Gönder", color = AccentCyan, fontSize = 12.5.sp)
            }
        }
    }

    if (confirmClear) {
        ConfirmActionDialog(
            title = "Tüm Veriyi Temizle",
            message = "Kaydedilen tüm bildirimler ve sohbet geçmişi kalıcı olarak silinecek.",
            confirmText = "Temizle",
            confirmColor = AccentRed,
            onConfirm = viewModel::clearAllData,
            onDismiss = { confirmClear = false }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = BgSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, StrokeSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                color = AccentCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            content()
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

<div align="center">

<img src="assets/logo.svg" alt="Bildirim Kaydedici Logo" width="88" height="88" />

# Bildirim Kaydedici (Notification Recorder)

**Modern Android notification history, multi-message parser & anti-recall tracker built with Kotlin, Jetpack Compose, Material 3, and Room.**  
*Kotlin, Jetpack Compose, Material 3 ve Room ile sıfırdan geliştirilmiş kapsamlı Android bildirim geçmişi, çoklu mesaj ayrıştırıcı ve uygulama izleme yöneticisi.*

[![Release](https://img.shields.io/github/v/release/omerseyfettinozd/notification-recorder?style=for-the-badge&color=2DD4BF&label=Release)](https://github.com/omerseyfettinozd/notification-recorder/releases/latest)
[![CI](https://img.shields.io/github/actions/workflow/status/omerseyfettinozd/notification-recorder/ci.yml?style=for-the-badge&label=CI)](https://github.com/omerseyfettinozd/notification-recorder/actions/workflows/ci.yml)
[![Stack](https://img.shields.io/badge/Stack-Kotlin%20%2B%20Compose%20%2B%20Room-0EA5E9?style=for-the-badge)](#architecture)

</div>

---

## Özellikler / Features

- **Derinlemesine Çoklu Mesaj Yakalama (`NotificationExtractor`):**
  - WhatsApp, Telegram ve diğer sohbet uygulamalarında "4 yeni mesaj" özetinin arkasındaki **`MessagingStyle`** (`historicMessages` + `messages`) ve **`InboxStyle`** (`EXTRA_TEXT_LINES`) verilerini gönderen adı (`Person`), mesaj içeriği ve zaman damgasıyla tek tek ayrıştırır.
  - Aynı sohbet bildirimi güncellendikçe (`notificationKey`) mevcut mesajları birleştirir; önceki mesaj silinse veya geri çekilse bile geçmişi korur.
  - `BIG_TEXT` ve standart bildirim stillerini tam metniyle kaydeder.
- **Geri Çekilen / Silinen Bildirim Takibi (`onNotificationRemoved`):**
  - Gönderen veya uygulama tarafından geri çekilen bildirimleri (`REASON_APP_CANCEL` / `REASON_APP_CANCEL_ALL`) işaretler.
- **Sohbetler Görünümü (`ConversationsScreen`):**
  - Aynı kişi veya grup sohbetinden gelen mesajları kronolojik sohbet baloncukları altında birleştirir (`uniqueFingerprint` indeksli SQLite deduplication ile mükerrer kayıt oluşturmaz).
- **Uygulama Bazlı İzleme Kuralları (`AppSelectorScreen`):**
  - **Tüm Uygulamalar** / **Sadece Seçilenler (Allowlist)** / **Seçilenler Hariç (Blocklist)** modları.
  - Cihazdaki tüm uygulamaları gerçek ikonlarıyla listeleme, arama, sistem uygulamaları filtresi ve tek dokunuşla "Mesajlaşmalar" ön seçimi.
- **Dışa Aktarma & Tanılama (`SettingsScreen`):**
  - **JSON** ve **CSV** dışa aktarma, otomatik saklama süresi (`Sınırsız` / `7 Gün` / `30 Gün`), Pil Optimizasyonu muafiyeti, servis yeniden bağlama (`requestRebind`) ve canlı **4 Mesajlı Test Bildirimi**.

---

## İndir / Download APK

En güncel APK dosyasını **[GitHub Releases](https://github.com/omerseyfettinozd/notification-recorder/releases/latest)** sayfasından indirip doğrudan Android cihazına kurabilirsin.

---

## Architecture / Mimari

```text
app/src/main/java/com/omer/bildirimkaydedici/
├── domain/
│   ├── NotificationExtractor.kt    # MessagingStyle / InboxStyle / BigText parser
│   ├── AppFilterPolicy.kt          # ALL / ALLOWLIST / BLOCKLIST engine
│   ├── RemovalReason.kt            # Android notification removal reason mapper
│   └── ExportFormatter.kt          # JSON & RFC-4180 CSV exporter
├── data/
│   ├── db/                         # Room 2.7.1 Entities, DAOs, AppDatabase
│   ├── prefs/                      # SharedPreferences + StateFlow config
│   └── repo/                       # NotificationRepository & InstalledAppsRepository
├── service/
│   └── NotificationCatchService.kt # NotificationListenerService & live status
└── ui/
    ├── MainActivity.kt             # Edge-to-edge Compose host & NavigationBar
    ├── MainViewModel.kt            # StateFlow & reactive filtering
    ├── theme/                      # Material 3 Dark Studio theme
    ├── components/                 # AppPackageIcon, StatusPill, EmptyState
    └── screens/                    # Timeline, Conversations, AppSelector, Settings
```

---

## Build & Automated Tests

```bash
# Run JVM unit tests & build APK
gradle testDebugUnitTest assembleDebug

# Run Room SQLite & Jetpack Compose UI tests on connected device/emulator
gradle connectedDebugAndroidTest

# Install on connected Android phone via ADB
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

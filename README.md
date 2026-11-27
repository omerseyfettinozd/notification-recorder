# Bildirim Kaydedici (Notification Recorder)

Android cihazlara gelen bildirimleri (WhatsApp, Telegram, Instagram vb.) arka planda yakalayıp Room veritabanına kaydeden, arama/filtreleme ve dışa aktarma özellikli Kotlin Android uygulaması.

## Özellikler

- **Akıllı Bildirim Yakalama (`NotificationCatchService`):**
  - Uzun mesajlar için `EXTRA_BIG_TEXT` önceliği
  - Grup özeti (`FLAG_GROUP_SUMMARY`) ve `"Yeni mesajlar kontrol ediliyor"` gibi gereksiz bildirimleri filtreleme
  - 3 saniyelik pencere içinde çift kayıt (duplicate) önleme
- **Modern Koyu Arayüz (Material 3):**
  - Canlı arama (`TextInputEditText`) ve dinamik uygulama filtre chip'leri (`Tümü`, `WhatsApp`, `Telegram`...)
  - Toplam ve bugünkü bildirim sayacı
  - Kart üzerinden tek dokunuşla **Kopyala** ve **Sil**, üst bardan **JSON Dışa Aktar** ve **Tümünü Temizle**
- **Otomatik Testler:** `NotificationParserTest` & `NotificationFilterTest` (`gradle testDebugUnitTest`)

## Derleme ve Telefona Kurulum

```bash
gradle testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

İlk açılışta üstteki **İzin Ver** butonundan Bildirim Erişimi iznini aktif etmeniz yeterlidir.

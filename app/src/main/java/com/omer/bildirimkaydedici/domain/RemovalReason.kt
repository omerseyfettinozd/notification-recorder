package com.omer.bildirimkaydedici.domain

import android.service.notification.NotificationListenerService

object RemovalReason {
    fun describe(reason: Int): String = when (reason) {
        NotificationListenerService.REASON_CLICK -> "Bildirim açılarak kapatıldı"
        NotificationListenerService.REASON_CANCEL -> "Bildirim çubuğundan kaydırıldı"
        NotificationListenerService.REASON_CANCEL_ALL -> "Bildirim çubuğu temizlendi"
        NotificationListenerService.REASON_ERROR -> "Sistem hatası"
        NotificationListenerService.REASON_PACKAGE_CHANGED -> "Uygulama güncellendi"
        NotificationListenerService.REASON_USER_STOPPED -> "Kullanıcı durduruldu"
        NotificationListenerService.REASON_PACKAGE_BANNED -> "Uygulama engellendi"
        NotificationListenerService.REASON_APP_CANCEL -> "Uygulama tarafından kapatıldı (okundu veya temizlendi)"
        NotificationListenerService.REASON_APP_CANCEL_ALL -> "Uygulama bildirimleri temizledi"
        NotificationListenerService.REASON_LISTENER_CANCEL -> "Dinleyici tarafından kapatıldı"
        NotificationListenerService.REASON_GROUP_SUMMARY_CANCELED -> "Grup özeti kapatıldı"
        NotificationListenerService.REASON_TIMEOUT -> "Zaman aşımı"
        else -> "Bildirim kapandı (kod: $reason)"
    }
}

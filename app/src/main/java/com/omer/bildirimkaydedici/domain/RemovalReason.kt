package com.omer.bildirimkaydedici.domain

import android.service.notification.NotificationListenerService

object RemovalReason {
    fun describe(reason: Int): String = when (reason) {
        NotificationListenerService.REASON_CLICK -> "Bildirime tıklandı"
        NotificationListenerService.REASON_CANCEL -> "Kullanıcı tarafından kapatıldı"
        NotificationListenerService.REASON_CANCEL_ALL -> "Tüm bildirimler temizlendi"
        NotificationListenerService.REASON_ERROR -> "Sistem hatası"
        NotificationListenerService.REASON_PACKAGE_CHANGED -> "Uygulama güncellendi"
        NotificationListenerService.REASON_USER_STOPPED -> "Kullanıcı durduruldu"
        NotificationListenerService.REASON_PACKAGE_BANNED -> "Uygulama engellendi"
        NotificationListenerService.REASON_APP_CANCEL -> "Uygulama tarafından geri çekildi (silinmiş olabilir)"
        NotificationListenerService.REASON_APP_CANCEL_ALL -> "Uygulama tüm bildirimleri temizledi"
        NotificationListenerService.REASON_LISTENER_CANCEL -> "Dinleyici tarafından kapatıldı"
        NotificationListenerService.REASON_GROUP_SUMMARY_CANCELED -> "Grup özeti kapatıldı"
        NotificationListenerService.REASON_TIMEOUT -> "Zaman aşımı"
        else -> "Kaldırıldı (kod: $reason)"
    }

    fun isAppRecalled(reason: Int): Boolean {
        return reason == NotificationListenerService.REASON_APP_CANCEL ||
            reason == NotificationListenerService.REASON_APP_CANCEL_ALL
    }
}

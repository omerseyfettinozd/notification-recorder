package com.omer.bildirimkaydedici.domain

enum class MonitorMode(val label: String, val description: String) {
    ALL(
        label = "Tüm Uygulamalar",
        description = "Cihazdaki tüm uygulamalardan gelen bildirimleri kaydet"
    ),
    ALLOWLIST(
        label = "Sadece Seçilenler",
        description = "Yalnızca aşağıda seçtiğin uygulamalardan gelen bildirimleri kaydet"
    ),
    BLOCKLIST(
        label = "Seçilenler Hariç",
        description = "İşaretlediğin uygulamalar dışındaki tüm bildirimleri kaydet"
    );

    companion object {
        fun fromName(raw: String?): MonitorMode {
            return entries.firstOrNull { it.name == raw } ?: ALL
        }
    }
}

object AppFilterPolicy {
    val POPULAR_MESSAGING_PACKAGES = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "org.telegram.messenger",
        "org.telegram.plus",
        "com.instagram.android",
        "com.facebook.orca",
        "com.discord",
        "org.thoughtcrime.securesms",
        "com.google.android.apps.messaging",
        "com.android.mms",
        "com.viber.voip",
        "jp.naver.line.android"
    )

    fun shouldRecord(
        packageName: String,
        ownPackageName: String,
        mode: MonitorMode,
        selectedPackages: Set<String>,
        ignoreOwnNotifications: Boolean = true
    ): Boolean {
        if (ignoreOwnNotifications && packageName == ownPackageName) {
            return false
        }
        return when (mode) {
            MonitorMode.ALL -> true
            MonitorMode.ALLOWLIST -> packageName in selectedPackages
            MonitorMode.BLOCKLIST -> packageName !in selectedPackages
        }
    }
}

package com.omer.bildirimkaydedici.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Re-establishes NotificationCatchService binding and schedules watchdog automatically
 * after APK updates (MY_PACKAGE_REPLACED) and device reboots (BOOT_COMPLETED).
 */
class BootAndUpdateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        val ctx = context?.applicationContext ?: return
        val action = intent?.action ?: return

        when (action) {
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON" -> {
                ListenerHealthController.onSystemBootOrPackageReplaced(ctx, action)
            }
        }
    }
}

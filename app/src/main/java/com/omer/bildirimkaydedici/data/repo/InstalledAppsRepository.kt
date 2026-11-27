package com.omer.bildirimkaydedici.data.repo

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.omer.bildirimkaydedici.data.db.AppDatabase
import com.omer.bildirimkaydedici.data.db.AppRuleEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class InstalledAppsRepository(private val context: Context) {
    private val ruleDao = AppDatabase.getDatabase(context).appRuleDao()

    suspend fun syncInstalledApps() = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val existingRules = ruleDao.observeAllRules().first().associateBy { it.packageName }

        val installed = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        val merged = installed
            .filter { it.packageName != context.packageName }
            .map { appInfo ->
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                val label = runCatching { pm.getApplicationLabel(appInfo).toString() }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: appInfo.packageName
                val prevSelected = existingRules[appInfo.packageName]?.isSelected ?: false

                AppRuleEntity(
                    packageName = appInfo.packageName,
                    appName = label,
                    isSelected = prevSelected,
                    isSystemApp = isSystem
                )
            }
            .sortedBy { it.appName.lowercase() }

        ruleDao.upsertAll(merged)
    }
}

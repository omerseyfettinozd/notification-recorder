package com.omer.bildirimkaydedici.data.prefs

import android.content.Context
import android.content.SharedPreferences
import com.omer.bildirimkaydedici.domain.MonitorMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class RetentionPolicy(val days: Int, val label: String) {
    UNLIMITED(0, "Sınırsız"),
    DAYS_7(7, "7 Gün"),
    DAYS_30(30, "30 Gün");

    companion object {
        fun fromDays(days: Int): RetentionPolicy {
            return entries.firstOrNull { it.days == days } ?: UNLIMITED
        }
    }
}

data class MonitorSettings(
    val monitorMode: MonitorMode = MonitorMode.ALL,
    val retention: RetentionPolicy = RetentionPolicy.UNLIMITED,
    val showSystemApps: Boolean = false,
    val ignoreOwnNotifications: Boolean = true
)

class MonitorPreferences private constructor(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<MonitorSettings> = _settings.asStateFlow()

    private fun readSettings(): MonitorSettings {
        val mode = MonitorMode.fromName(prefs.getString(KEY_MODE, MonitorMode.ALL.name))
        val retention = RetentionPolicy.fromDays(prefs.getInt(KEY_RETENTION_DAYS, 0))
        val showSys = prefs.getBoolean(KEY_SHOW_SYSTEM, false)
        val ignoreOwn = prefs.getBoolean(KEY_IGNORE_OWN, true)
        return MonitorSettings(
            monitorMode = mode,
            retention = retention,
            showSystemApps = showSys,
            ignoreOwnNotifications = ignoreOwn
        )
    }

    fun setMonitorMode(mode: MonitorMode) {
        prefs.edit().putString(KEY_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(monitorMode = mode)
    }

    fun setRetention(policy: RetentionPolicy) {
        prefs.edit().putInt(KEY_RETENTION_DAYS, policy.days).apply()
        _settings.value = _settings.value.copy(retention = policy)
    }

    fun setShowSystemApps(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_SYSTEM, show).apply()
        _settings.value = _settings.value.copy(showSystemApps = show)
    }

    fun currentMonitorMode(): MonitorMode {
        return MonitorMode.fromName(prefs.getString(KEY_MODE, MonitorMode.ALL.name))
    }

    fun currentIgnoreOwn(): Boolean {
        return prefs.getBoolean(KEY_IGNORE_OWN, true)
    }

    companion object {
        private const val PREFS_NAME = "notification_recorder_prefs"
        private const val KEY_MODE = "monitor_mode"
        private const val KEY_RETENTION_DAYS = "retention_days"
        private const val KEY_SHOW_SYSTEM = "show_system_apps"
        private const val KEY_IGNORE_OWN = "ignore_own"

        @Volatile
        private var INSTANCE: MonitorPreferences? = null

        fun getInstance(context: Context): MonitorPreferences {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: MonitorPreferences(context).also { INSTANCE = it }
            }
        }
    }
}

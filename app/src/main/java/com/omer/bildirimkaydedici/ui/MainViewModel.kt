package com.omer.bildirimkaydedici.ui

import android.app.Application
import android.content.Context
import android.os.PowerManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.omer.bildirimkaydedici.data.db.AppRuleEntity
import com.omer.bildirimkaydedici.data.db.ConversationSummary
import com.omer.bildirimkaydedici.data.db.NotificationRecordEntity
import com.omer.bildirimkaydedici.data.prefs.MonitorPreferences
import com.omer.bildirimkaydedici.data.prefs.MonitorSettings
import com.omer.bildirimkaydedici.data.prefs.RetentionPolicy
import com.omer.bildirimkaydedici.data.repo.InstalledAppsRepository
import com.omer.bildirimkaydedici.data.repo.NotificationRepository
import com.omer.bildirimkaydedici.domain.ExportFormatter
import com.omer.bildirimkaydedici.domain.MonitorMode
import com.omer.bildirimkaydedici.service.ListenerHealthController
import com.omer.bildirimkaydedici.service.NotificationCatchService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

enum class TimelineFilterChip(val label: String) {
    ALL("Tümü"),
    MULTI_MESSAGE("Çoklu Mesaj"),
    RECALLED("Silinen Mesajlar"),
    WITH_MEDIA("Resimler")
}

enum class AppListTab {
    SELECTED_ONLY,
    ALL_APPS
}

data class SystemHealthState(
    val listenerPermissionGranted: Boolean = false,
    val listenerServiceConnected: Boolean = false,
    val listenerReconnecting: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
    val autoHealCount: Int = 0
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = NotificationRepository(application)
    private val appsRepository = InstalledAppsRepository(application)
    private val prefs = MonitorPreferences.getInstance(application)

    val settings: StateFlow<MonitorSettings> = prefs.settings
    val allRecords: StateFlow<List<NotificationRecordEntity>> = repository.observeAllRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val conversations: StateFlow<List<ConversationSummary>> = repository.observeConversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val appRules: StateFlow<List<AppRuleEntity>> = repository.observeAppRules()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _timelineChip = MutableStateFlow(TimelineFilterChip.ALL)
    val timelineChip: StateFlow<TimelineFilterChip> = _timelineChip.asStateFlow()

    private val _selectedPackageFilter = MutableStateFlow<String?>(null)
    val selectedPackageFilter: StateFlow<String?> = _selectedPackageFilter.asStateFlow()

    private val _appSearchQuery = MutableStateFlow("")
    val appSearchQuery: StateFlow<String> = _appSearchQuery.asStateFlow()

    private val _appListTab = MutableStateFlow(AppListTab.SELECTED_ONLY)
    val appListTab: StateFlow<AppListTab> = _appListTab.asStateFlow()

    private val _healthState = MutableStateFlow(SystemHealthState())
    val healthState: StateFlow<SystemHealthState> = _healthState.asStateFlow()

    private val _isSyncingApps = MutableStateFlow(false)
    val isSyncingApps: StateFlow<Boolean> = _isSyncingApps.asStateFlow()

    val filteredRecords: StateFlow<List<NotificationRecordEntity>> = combine(
        allRecords,
        _searchQuery,
        _timelineChip,
        _selectedPackageFilter
    ) { records, query, chip, pkgFilter ->
        val q = query.trim().lowercase()
        records.filter { rec ->
            if (pkgFilter != null && rec.packageName != pkgFilter) return@filter false
            when (chip) {
                TimelineFilterChip.ALL -> Unit
                TimelineFilterChip.MULTI_MESSAGE -> if (rec.messageCount <= 1) return@filter false
                TimelineFilterChip.RECALLED -> if (!rec.isAppRecalled && rec.recalledSummary.isNullOrBlank()) return@filter false
                TimelineFilterChip.WITH_MEDIA -> if (NotificationRepository.deserializeMediaPaths(rec.mediaPathsJson).isEmpty()) return@filter false
            }
            if (q.isEmpty()) return@filter true
            rec.appName.lowercase().contains(q) ||
                rec.title.lowercase().contains(q) ||
                rec.body.lowercase().contains(q) ||
                rec.conversationTitle.lowercase().contains(q) ||
                rec.packageName.lowercase().contains(q) ||
                rec.messagesJson.lowercase().contains(q) ||
                (rec.recalledSummary?.lowercase()?.contains(q) == true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredAppRules: StateFlow<List<AppRuleEntity>> = combine(
        appRules,
        _appSearchQuery,
        _appListTab,
        settings
    ) { rules, query, tab, currentSettings ->
        val q = query.trim().lowercase()
        rules.filter { rule ->
            if (tab == AppListTab.SELECTED_ONLY) {
                if (!rule.isSelected) return@filter false
            } else {
                if (!currentSettings.showSystemApps && rule.isSystemApp) return@filter false
            }
            if (q.isEmpty()) return@filter true
            rule.appName.lowercase().contains(q) || rule.packageName.lowercase().contains(q)
        }.sortedWith(
            compareByDescending<AppRuleEntity> { it.isSelected }
                .thenBy { it.appName.lowercase() }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        refreshSystemHealth(autoHeal = true)
        syncInstalledApps()
        viewModelScope.launch {
            combine(
                NotificationCatchService.isConnected,
                ListenerHealthController.isReconnecting,
                ListenerHealthController.autoHealCount
            ) { connected, reconnecting, heals ->
                Triple(connected, reconnecting, heals)
            }.collect { (connected, reconnecting, heals) ->
                val ctx = getApplication<Application>()
                _healthState.value = _healthState.value.copy(
                    listenerPermissionGranted = ListenerHealthController.isListenerPermissionGranted(ctx),
                    listenerServiceConnected = connected,
                    listenerReconnecting = reconnecting,
                    autoHealCount = heals
                )
            }
        }
    }

    fun refreshSystemHealth(autoHeal: Boolean = true) {
        val ctx = getApplication<Application>()
        val granted = ListenerHealthController.isListenerPermissionGranted(ctx)
        val connected = NotificationCatchService.isConnected.value
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryIgnored = pm?.isIgnoringBatteryOptimizations(ctx.packageName) ?: false

        _healthState.value = SystemHealthState(
            listenerPermissionGranted = granted,
            listenerServiceConnected = connected,
            listenerReconnecting = ListenerHealthController.isReconnecting.value,
            batteryOptimizationIgnored = batteryIgnored,
            autoHealCount = ListenerHealthController.autoHealCount.value
        )

        if (granted) {
            ListenerHealthController.ensureWatchdogScheduled(ctx)
            if (autoHeal && !connected) {
                ListenerHealthController.triggerHealAsync(
                    context = ctx,
                    reason = "app_resume",
                    manual = false
                )
            }
        }
    }

    fun syncInstalledApps() {
        if (_isSyncingApps.value) return
        viewModelScope.launch {
            _isSyncingApps.value = true
            try {
                appsRepository.syncInstalledApps()
            } finally {
                _isSyncingApps.value = false
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateTimelineChip(chip: TimelineFilterChip) {
        _timelineChip.value = chip
    }

    fun updatePackageFilter(pkg: String?) {
        _selectedPackageFilter.value = if (_selectedPackageFilter.value == pkg) null else pkg
    }

    fun updateAppSearchQuery(query: String) {
        _appSearchQuery.value = query
    }

    fun setAppListTab(tab: AppListTab) {
        _appListTab.value = tab
    }

    fun setMonitorMode(mode: MonitorMode) {
        prefs.setMonitorMode(mode)
        if (mode != MonitorMode.ALL) {
            val hasSelected = appRules.value.any { it.isSelected }
            _appListTab.value = if (hasSelected) AppListTab.SELECTED_ONLY else AppListTab.ALL_APPS
        }
    }

    fun setShowSystemApps(show: Boolean) {
        prefs.setShowSystemApps(show)
    }

    fun setRetention(policy: RetentionPolicy) {
        prefs.setRetention(policy)
        viewModelScope.launch {
            repository.applyRetentionCleanup()
        }
    }

    fun toggleAppSelected(rule: AppRuleEntity) {
        viewModelScope.launch {
            repository.setAppSelected(
                packageName = rule.packageName,
                appName = rule.appName,
                isSystemApp = rule.isSystemApp,
                selected = !rule.isSelected
            )
        }
    }

    fun setAllAppsSelected(selected: Boolean) {
        viewModelScope.launch {
            repository.setAllAppsSelected(selected)
        }
    }

    fun selectPopularMessagingApps() {
        viewModelScope.launch {
            repository.selectPopularMessagingApps()
            _appListTab.value = AppListTab.SELECTED_ONLY
        }
    }

    fun excludePackageFromMonitor(packageName: String, appName: String) {
        viewModelScope.launch {
            repository.excludePackageCleanly(packageName, appName)
        }
    }

    fun deleteRecord(id: Long) {
        viewModelScope.launch {
            repository.deleteRecord(id)
        }
    }

    fun deleteConversation(conversationKey: String) {
        viewModelScope.launch {
            repository.deleteConversation(conversationKey)
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAll()
        }
    }

    fun observeConversationMessages(conversationKey: String) =
        repository.observeConversationMessages(conversationKey)

    fun exportFilteredJson(): String = ExportFormatter.toJson(filteredRecords.value)

    fun exportFilteredCsv(): String = ExportFormatter.toCsv(filteredRecords.value)

    fun countToday(records: List<NotificationRecordEntity>): Int {
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return records.count { it.postTime >= startOfDay }
    }

    fun rebindListenerService() {
        NotificationCatchService.requestRebind(getApplication(), manual = true)
        refreshSystemHealth(autoHeal = false)
    }
}

package com.omer.bildirimkaydedici.ui

import android.app.Application
import android.content.Context
import android.os.PowerManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.omer.bildirimkaydedici.data.db.AppRuleEntity
import com.omer.bildirimkaydedici.data.db.ContactEntity
import com.omer.bildirimkaydedici.data.db.ConversationSummary
import com.omer.bildirimkaydedici.data.db.NotificationRecordEntity
import com.omer.bildirimkaydedici.data.prefs.MonitorPreferences
import com.omer.bildirimkaydedici.data.prefs.MonitorSettings
import com.omer.bildirimkaydedici.data.prefs.RetentionPolicy
import com.omer.bildirimkaydedici.data.repo.InstalledAppsRepository
import com.omer.bildirimkaydedici.data.repo.NotificationRepository
import com.omer.bildirimkaydedici.domain.AppFilterPolicy
import com.omer.bildirimkaydedici.domain.ContactRecord
import com.omer.bildirimkaydedici.domain.ContactResolver
import com.omer.bildirimkaydedici.domain.ExportFormatter
import com.omer.bildirimkaydedici.domain.ExtractedMessage
import com.omer.bildirimkaydedici.domain.MonitorMode
import com.omer.bildirimkaydedici.domain.NotificationExtractor
import com.omer.bildirimkaydedici.service.ListenerHealthController
import com.omer.bildirimkaydedici.service.NotificationCatchService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class TimelineFilterChip(val label: String) {
    ALL("Tümü"),
    RECALLED("Silinenler"),
    WITH_MEDIA("Medya"),
    MULTI_MESSAGE("Çoklu mesaj")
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

data class TimelineStats(
    val todayCount: Int = 0,
    val recalledCount: Int = 0,
    val mediaCount: Int = 0
)

data class TimelineContactRow(
    val rowKey: String,
    val dayKey: String,
    val dayLabel: String,
    val contactId: Long?,
    val conversationKey: String,
    val displayName: String,
    val packageName: String,
    val appName: String,
    val isGroup: Boolean,
    val latestTimestamp: Long,
    val messagesToday: List<ExtractedMessage>,
    val totalMessageCount: Int,
    val uniqueSenderCount: Int,
    val mediaPaths: List<String>,
    val recoveredDeletedText: String?,
    val hasDeleted: Boolean,
    val hasViewOnce: Boolean,
    val latestRecord: NotificationRecordEntity,
    val recordIds: List<Long>
)

data class TimelineDayGroup(
    val dayKey: String,
    val dayHeader: String,
    val rows: List<TimelineContactRow>
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = NotificationRepository(application)
    private val appsRepository = InstalledAppsRepository(application)
    private val prefs = MonitorPreferences.getInstance(application)

    val settings: StateFlow<MonitorSettings> = prefs.settings
    val allRecords: StateFlow<List<NotificationRecordEntity>> = repository.observeAllRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val contacts: StateFlow<List<ContactEntity>> = repository.observeAllContacts()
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

    val timelineStats: StateFlow<TimelineStats> = allRecords.map { records ->
        val startOfDay = startOfTodayMillis()
        var todayTotal = 0
        var recalledTotal = 0
        val allMedia = linkedSetOf<String>()
        for (rec in records) {
            if (rec.postTime >= startOfDay) {
                todayTotal += rec.messageCount.coerceAtLeast(1)
            }
            if (rec.isAppRecalled || !rec.recalledSummary.isNullOrBlank()) {
                recalledTotal += 1
            }
            allMedia.addAll(NotificationRepository.deserializeMediaPaths(rec.mediaPathsJson))
        }
        TimelineStats(
            todayCount = todayTotal,
            recalledCount = recalledTotal,
            mediaCount = allMedia.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TimelineStats())

    val todayCountByPackage: StateFlow<Map<String, Int>> = allRecords.map { records ->
        val startOfDay = startOfTodayMillis()
        val counts = hashMapOf<String, Int>()
        for (rec in records) {
            if (rec.postTime >= startOfDay) {
                counts[rec.packageName] = (counts[rec.packageName] ?: 0) + 1
            }
        }
        counts
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val filteredRecords: StateFlow<List<NotificationRecordEntity>> = combine(
        allRecords,
        _searchQuery,
        _timelineChip,
        _selectedPackageFilter
    ) { records, query, chip, pkgFilter ->
        val q = query.trim().lowercase(ContactResolver.TR_LOCALE)
        records.filter { rec ->
            if (pkgFilter != null && rec.packageName != pkgFilter) return@filter false
            when (chip) {
                TimelineFilterChip.ALL -> Unit
                TimelineFilterChip.MULTI_MESSAGE -> if (rec.messageCount <= 1) return@filter false
                TimelineFilterChip.RECALLED -> if (!rec.isAppRecalled && rec.recalledSummary.isNullOrBlank()) return@filter false
                TimelineFilterChip.WITH_MEDIA -> if (NotificationRepository.deserializeMediaPaths(rec.mediaPathsJson).isEmpty()) return@filter false
            }
            if (q.isEmpty()) return@filter true
            rec.appName.lowercase(ContactResolver.TR_LOCALE).contains(q) ||
                rec.title.lowercase(ContactResolver.TR_LOCALE).contains(q) ||
                rec.body.lowercase(ContactResolver.TR_LOCALE).contains(q) ||
                rec.conversationTitle.lowercase(ContactResolver.TR_LOCALE).contains(q) ||
                rec.packageName.lowercase(ContactResolver.TR_LOCALE).contains(q) ||
                rec.messagesJson.lowercase(ContactResolver.TR_LOCALE).contains(q) ||
                (rec.recalledSummary?.lowercase(ContactResolver.TR_LOCALE)?.contains(q) == true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val timelineDayGroups: StateFlow<List<TimelineDayGroup>> = combine(
        allRecords,
        contacts,
        _searchQuery,
        _timelineChip,
        _selectedPackageFilter
    ) { records, contactList, query, chip, pkgFilter ->
        buildTimelineDayGroups(
            records = records,
            contactsById = contactList.associateBy { it.id },
            query = query,
            chip = chip,
            pkgFilter = pkgFilter
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredAppRules: StateFlow<List<AppRuleEntity>> = combine(
        appRules,
        _appSearchQuery,
        settings
    ) { rules, query, currentSettings ->
        val q = query.trim().lowercase(ContactResolver.TR_LOCALE)
        rules.filter { rule ->
            if (!currentSettings.showSystemApps && rule.isSystemApp && !rule.isSelected) return@filter false
            if (q.isEmpty()) return@filter true
            rule.appName.lowercase(ContactResolver.TR_LOCALE).contains(q) ||
                rule.packageName.lowercase(ContactResolver.TR_LOCALE).contains(q)
        }.sortedWith(
            compareByDescending<AppRuleEntity> { it.isSelected }
                .thenBy { it.appName.lowercase(ContactResolver.TR_LOCALE) }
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
            if (settings.value.monitorMode == MonitorMode.ALL) {
                prefs.setMonitorMode(MonitorMode.ALLOWLIST)
            }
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

    fun deleteRecordsByIds(ids: List<Long>) {
        viewModelScope.launch {
            repository.deleteRecordsByIds(ids)
        }
    }

    fun deleteConversation(conversationKey: String) {
        viewModelScope.launch {
            repository.deleteConversation(conversationKey)
        }
    }

    fun mergeContacts(sourceContactId: Long, targetContactId: Long) {
        viewModelScope.launch {
            repository.mergeContacts(sourceContactId, targetContactId)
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
        val startOfDay = startOfTodayMillis()
        return records.count { it.postTime >= startOfDay }
    }

    fun rebindListenerService() {
        NotificationCatchService.requestRebind(getApplication(), manual = true)
        refreshSystemHealth(autoHeal = false)
    }

    companion object {
        private fun startOfTodayMillis(): Long {
            return Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        fun isPersonOrGroupConversation(summary: ConversationSummary): Boolean {
            if (summary.isGroup) return true
            val isMessagingApp = summary.packageName in AppFilterPolicy.POPULAR_MESSAGING_PACKAGES
            if (isMessagingApp) {
                val lowerTitle = summary.conversationTitle.trim().lowercase(ContactResolver.TR_LOCALE)
                val isSystemNoise = lowerTitle == summary.appName.trim().lowercase(ContactResolver.TR_LOCALE) ||
                    lowerTitle.endsWith("sistem") ||
                    lowerTitle.contains("backup") ||
                    lowerTitle.contains("yedek")
                if (!isSystemNoise) return true
            }
            if (!summary.stableKey.isNullOrBlank()) return true
            return false
        }

        private fun buildTimelineDayGroups(
            records: List<NotificationRecordEntity>,
            contactsById: Map<Long, ContactEntity>,
            query: String,
            chip: TimelineFilterChip,
            pkgFilter: String?
        ): List<TimelineDayGroup> {
            if (records.isEmpty()) return emptyList()

            val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val todayCal = Calendar.getInstance()
            val todayKey = dayFmt.format(todayCal.time)
            val yesterdayCal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
            val yesterdayKey = dayFmt.format(yesterdayCal.time)
            val shortDateFmt = SimpleDateFormat("d MMM", ContactResolver.TR_LOCALE)

            val q = query.trim().lowercase(ContactResolver.TR_LOCALE)

            // Group records by (dayKey, contactKey) so each contact/group appears as a single row per day
            val grouped = linkedMapOf<String, MutableList<NotificationRecordEntity>>()
            for (rec in records) {
                if (pkgFilter != null && rec.packageName != pkgFilter) continue
                val dayKey = dayFmt.format(Date(rec.postTime))
                val entityKey = rec.contactId?.let { ContactRecord.conversationKeyFor(it) }
                    ?: "${rec.packageName}::${ContactResolver.normalizeName(rec.conversationTitle.ifBlank { rec.title })}"
                val bucketKey = "$dayKey|$entityKey"
                grouped.getOrPut(bucketKey) { mutableListOf() }.add(rec)
            }

            val rowsByDay = linkedMapOf<String, MutableList<TimelineContactRow>>()

            for ((bucketKey, bucketRecords) in grouped) {
                val sortedDesc = bucketRecords.sortedWith(
                    compareByDescending<NotificationRecordEntity> { it.postTime }.thenByDescending { it.id }
                )
                val latest = sortedDesc.first()
                val contact = latest.contactId?.let { contactsById[it] }
                val displayName = contact?.displayName
                    ?: latest.conversationTitle.ifBlank { latest.title }
                val isGroup = contact?.isGroup ?: latest.isGroup
                val convKey = latest.contactId?.let { ContactRecord.conversationKeyFor(it) }
                    ?: "${latest.packageName}::${displayName.trim().lowercase(ContactResolver.TR_LOCALE)}"
                val dayKey = bucketKey.substringBefore('|')
                val dayLabel = when (dayKey) {
                    todayKey -> "Bugün"
                    yesterdayKey -> "Dün"
                    else -> shortDateFmt.format(Date(latest.postTime))
                }

                // Merge messages across all records of this contact on this day (chronological, deduplicated)
                val mergedMsgMap = LinkedHashMap<String, ExtractedMessage>()
                val mediaSet = LinkedHashSet<String>()
                var recoveredText: String? = null
                var hasDeleted = false
                var hasViewOnce = false

                for (rec in sortedDesc.asReversed()) {
                    if (rec.isAppRecalled || !rec.recalledSummary.isNullOrBlank()) {
                        hasDeleted = true
                    }
                    if (rec.isViewOnce) {
                        hasViewOnce = true
                    }
                    if (!rec.recalledSummary.isNullOrBlank()) {
                        recoveredText = extractCleanRecoveredText(rec.recalledSummary)
                    }
                    mediaSet.addAll(NotificationRepository.deserializeMediaPaths(rec.mediaPathsJson))
                    val parsed = NotificationRepository.deserializeMessages(rec.messagesJson)
                    val effectiveMsgs = if (parsed.isNotEmpty()) {
                        parsed
                    } else {
                        listOf(
                            ExtractedMessage(
                                sender = rec.senderName.ifBlank { displayName },
                                body = rec.body,
                                timestamp = rec.postTime,
                                isViewOnce = rec.isViewOnce,
                                isDeleted = rec.isAppRecalled
                            )
                        )
                    }
                    for (m in effectiveMsgs) {
                        val fp = if (latest.contactId != null) {
                            m.fingerprintForContact(latest.contactId)
                        } else {
                            m.fingerprint(rec.packageName, displayName)
                        }
                        val prev = mergedMsgMap[fp]
                        if (prev == null) {
                            mergedMsgMap[fp] = m
                        } else {
                            mergedMsgMap[fp] = prev.copy(
                                mediaPath = prev.mediaPath ?: m.mediaPath,
                                mediaMimeType = prev.mediaMimeType ?: m.mediaMimeType,
                                isViewOnce = prev.isViewOnce || m.isViewOnce,
                                isDeleted = prev.isDeleted || m.isDeleted
                            )
                        }
                        if (!m.mediaPath.isNullOrBlank()) {
                            mediaSet.add(m.mediaPath)
                        }
                        if (m.isDeleted && !NotificationExtractor.isDeletedText(m.body)) {
                            hasDeleted = true
                            if (recoveredText == null) {
                                recoveredText = m.body
                            }
                        }
                    }
                }

                val mergedMessages = mergedMsgMap.values.sortedBy { it.timestamp }
                val totalMsgCount = mergedMessages.size.coerceAtLeast(
                    sortedDesc.sumOf { it.messageCount.coerceAtLeast(1) }
                )
                val uniqueSenders = mergedMessages
                    .map { it.sender.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .size

                val row = TimelineContactRow(
                    rowKey = bucketKey,
                    dayKey = dayKey,
                    dayLabel = dayLabel,
                    contactId = latest.contactId,
                    conversationKey = convKey,
                    displayName = displayName,
                    packageName = latest.packageName,
                    appName = latest.appName,
                    isGroup = isGroup,
                    latestTimestamp = latest.postTime,
                    messagesToday = mergedMessages,
                    totalMessageCount = totalMsgCount,
                    uniqueSenderCount = uniqueSenders,
                    mediaPaths = mediaSet.toList(),
                    recoveredDeletedText = recoveredText,
                    hasDeleted = hasDeleted,
                    hasViewOnce = hasViewOnce,
                    latestRecord = latest,
                    recordIds = sortedDesc.map { it.id }
                )

                // Apply chip filter
                val chipPasses = when (chip) {
                    TimelineFilterChip.ALL -> true
                    TimelineFilterChip.RECALLED -> row.hasDeleted
                    TimelineFilterChip.WITH_MEDIA -> row.mediaPaths.isNotEmpty()
                    TimelineFilterChip.MULTI_MESSAGE -> row.totalMessageCount > 1
                }
                if (!chipPasses) continue

                // Apply search query
                if (q.isNotEmpty()) {
                    val matches = row.displayName.lowercase(ContactResolver.TR_LOCALE).contains(q) ||
                        row.appName.lowercase(ContactResolver.TR_LOCALE).contains(q) ||
                        row.packageName.lowercase(ContactResolver.TR_LOCALE).contains(q) ||
                        (row.recoveredDeletedText?.lowercase(ContactResolver.TR_LOCALE)?.contains(q) == true) ||
                        row.messagesToday.any {
                            it.body.lowercase(ContactResolver.TR_LOCALE).contains(q) ||
                                it.sender.lowercase(ContactResolver.TR_LOCALE).contains(q)
                        }
                    if (!matches) continue
                }

                rowsByDay.getOrPut(dayKey) { mutableListOf() }.add(row)
            }

            return rowsByDay.entries
                .sortedByDescending { it.key }
                .map { (dayKey, rows) ->
                    val sortedRows = rows.sortedByDescending { it.latestTimestamp }
                    val header = when (dayKey) {
                        todayKey -> "BUGÜN"
                        yesterdayKey -> "DÜN"
                        else -> sortedRows.first().dayLabel.uppercase(ContactResolver.TR_LOCALE)
                    }
                    TimelineDayGroup(
                        dayKey = dayKey,
                        dayHeader = header,
                        rows = sortedRows
                    )
                }
        }

        internal fun extractCleanRecoveredText(rawSummary: String): String {
            var s = rawSummary.trim()
            if (s.startsWith("Silinen içerik:")) {
                s = s.removePrefix("Silinen içerik:").trim()
                val colon = s.indexOf(':')
                if (colon in 1..30) {
                    s = s.substring(colon + 1).trim()
                }
            } else if (s.startsWith("Silinmeden önce")) {
                val colon = s.indexOf(':')
                if (colon > 0) {
                    s = s.substring(colon + 1).trim()
                }
            }
            return s.trim('"', '“', '”', ' ')
        }
    }
}

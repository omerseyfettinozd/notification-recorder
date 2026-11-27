package com.omer.bildirimkaydedici.service

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.text.TextUtils
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Monitors NotificationCatchService binding health and automatically recovers
 * dropped bindings after app updates, reboots, process kills, or OEM unbinds.
 */
object ListenerHealthController {

    private const val TAG = "ListenerHealthCtrl"

    const val JOB_ID_WATCHDOG = 2001
    const val JOB_ID_IMMEDIATE_RECOVER = 2002

    private const val WATCHDOG_INTERVAL_MS = 15 * 60_000L
    private const val REQUEST_REBIND_WAIT_MS = 900L
    private const val POLL_INTERVAL_MS = 150L
    private const val TOGGLE_COOLDOWN_MS = 20_000L
    private const val AUTO_HEAL_MIN_INTERVAL_MS = 4_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val healMutex = Mutex()

    private val _isReconnecting = MutableStateFlow(false)
    val isReconnecting: StateFlow<Boolean> = _isReconnecting.asStateFlow()

    private val _autoHealCount = MutableStateFlow(0)
    val autoHealCount: StateFlow<Int> = _autoHealCount.asStateFlow()

    @Volatile
    private var lastAutoHealAttemptAt = 0L

    @Volatile
    private var lastComponentToggleAt = 0L

    @Volatile
    private var consecutiveFailures = 0

    fun serviceComponent(context: Context): ComponentName =
        ComponentName(context.applicationContext, NotificationCatchService::class.java)

    fun isListenerPermissionGranted(context: Context): Boolean {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        if (TextUtils.isEmpty(flat)) return false

        val expectedClass = NotificationCatchService::class.java.name
        return flat.split(":").any { raw ->
            val cn = ComponentName.unflattenFromString(raw) ?: return@any false
            TextUtils.equals(context.packageName, cn.packageName) &&
                TextUtils.equals(expectedClass, cn.className)
        }
    }

    fun onConnected(context: Context) {
        consecutiveFailures = 0
        _isReconnecting.value = false
        cancelRecoveryJob(context.applicationContext)
        ensureWatchdogScheduled(context.applicationContext)
    }

    fun onUnexpectedDisconnect(context: Context, reason: String) {
        val appCtx = context.applicationContext
        if (!isListenerPermissionGranted(appCtx)) {
            _isReconnecting.value = false
            return
        }
        Log.w(TAG, "Unexpected listener disconnect ($reason); scheduling auto-recovery")
        ensureWatchdogScheduled(appCtx)
        val backoffMs = computeBackoffDelayMs(consecutiveFailures)
        scheduleRecoveryJob(appCtx, delayMs = backoffMs)
        triggerHealAsync(appCtx, reason = reason, manual = false)
    }

    fun onSystemBootOrPackageReplaced(context: Context, action: String?) {
        val appCtx = context.applicationContext
        if (!isListenerPermissionGranted(appCtx)) return
        Log.i(TAG, "System event received ($action); requesting immediate rebind and watchdog")
        ensureWatchdogScheduled(appCtx)
        runCatching {
            NotificationListenerService.requestRebind(serviceComponent(appCtx))
        }
        scheduleRecoveryJob(appCtx, delayMs = 2_000L)
        triggerHealAsync(appCtx, reason = action ?: "system_event", manual = false)
    }

    fun triggerHealAsync(context: Context, reason: String, manual: Boolean = false) {
        val appCtx = context.applicationContext
        scope.launch {
            healBlocking(appCtx, reason = reason, manual = manual)
        }
    }

    suspend fun healBlocking(context: Context, reason: String, manual: Boolean = false): Boolean {
        val appCtx = context.applicationContext
        if (!isListenerPermissionGranted(appCtx)) {
            _isReconnecting.value = false
            return false
        }
        if (NotificationCatchService.isConnected.value) {
            onConnected(appCtx)
            return true
        }

        val now = System.currentTimeMillis()
        if (!manual && now - lastAutoHealAttemptAt < AUTO_HEAL_MIN_INTERVAL_MS && _isReconnecting.value) {
            return NotificationCatchService.isConnected.value
        }

        return healMutex.withLock {
            if (!isListenerPermissionGranted(appCtx)) {
                _isReconnecting.value = false
                return@withLock false
            }
            if (NotificationCatchService.isConnected.value) {
                onConnected(appCtx)
                return@withLock true
            }

            val lockedNow = System.currentTimeMillis()
            if (!manual && lockedNow - lastAutoHealAttemptAt < AUTO_HEAL_MIN_INTERVAL_MS) {
                return@withLock false
            }

            lastAutoHealAttemptAt = lockedNow
            _isReconnecting.value = true
            ensureWatchdogScheduled(appCtx)

            try {
                // Stage 1: Official Android API 24+ NotificationListenerService.requestRebind
                Log.i(TAG, "Self-heal stage 1 (requestRebind) reason=$reason manual=$manual")
                runCatching {
                    NotificationListenerService.requestRebind(serviceComponent(appCtx))
                }.onFailure {
                    Log.w(TAG, "requestRebind failed", it)
                }

                if (waitUntilConnected(REQUEST_REBIND_WAIT_MS)) {
                    recordRecoverySuccess(appCtx, stage = "requestRebind", reason = reason)
                    return@withLock true
                }

                // Stage 2: Toggle service component state (DISABLED -> ENABLED) only if permission stays enabled
                // and cooldown elapsed so system_server re-evaluates component binding cleanly.
                val afterStage1Now = System.currentTimeMillis()
                val cooldownPassed = afterStage1Now - lastComponentToggleAt >= TOGGLE_COOLDOWN_MS
                if ((manual || cooldownPassed) && isListenerPermissionGranted(appCtx)) {
                    lastComponentToggleAt = afterStage1Now
                    Log.i(TAG, "Self-heal stage 2 (component toggle + requestRebind) reason=$reason")
                    toggleComponentStateAndRebind(appCtx)

                    if (waitUntilConnected(2_000L)) {
                        recordRecoverySuccess(appCtx, stage = "componentToggle", reason = reason)
                        return@withLock true
                    }
                }

                consecutiveFailures = (consecutiveFailures + 1).coerceAtMost(6)
                val retryDelay = computeBackoffDelayMs(consecutiveFailures)
                Log.w(TAG, "Self-heal attempt unfinished (failures=$consecutiveFailures); retry in ${retryDelay}ms")
                scheduleRecoveryJob(appCtx, delayMs = retryDelay)
                false
            } finally {
                _isReconnecting.value = false
            }
        }
    }

    private fun recordRecoverySuccess(context: Context, stage: String, reason: String) {
        consecutiveFailures = 0
        _autoHealCount.value += 1
        _isReconnecting.value = false
        cancelRecoveryJob(context)
        Log.i(TAG, "Self-heal succeeded via $stage (reason=$reason, total=${_autoHealCount.value})")
    }

    private suspend fun waitUntilConnected(timeoutMs: Long): Boolean {
        var elapsed = 0L
        while (elapsed < timeoutMs) {
            if (NotificationCatchService.isConnected.value) return true
            delay(POLL_INTERVAL_MS)
            elapsed += POLL_INTERVAL_MS
        }
        return NotificationCatchService.isConnected.value
    }

    private suspend fun toggleComponentStateAndRebind(context: Context) {
        val pm = context.packageManager
        val cn = serviceComponent(context)
        runCatching {
            pm.setComponentEnabledSetting(
                cn,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
            delay(250L)
            pm.setComponentEnabledSetting(
                cn,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            delay(150L)
            NotificationListenerService.requestRebind(cn)
        }.onFailure {
            Log.e(TAG, "Failed component state toggle; ensuring component stays enabled", it)
            runCatching {
                pm.setComponentEnabledSetting(
                    cn,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }

    fun ensureWatchdogScheduled(context: Context) {
        val appCtx = context.applicationContext
        val js = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        if (js.getPendingJob(JOB_ID_WATCHDOG) != null) return

        val job = JobInfo.Builder(
            JOB_ID_WATCHDOG,
            ComponentName(appCtx, ServiceWatchdogJobService::class.java)
        )
            .setPeriodic(WATCHDOG_INTERVAL_MS)
            .setPersisted(true)
            .build()

        val result = js.schedule(job)
        Log.d(TAG, "Scheduled periodic listener watchdog (result=$result)")
    }

    fun scheduleRecoveryJob(context: Context, delayMs: Long = 2_000L) {
        val appCtx = context.applicationContext
        val js = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return

        val clampedDelay = delayMs.coerceAtLeast(1_000L)
        val job = JobInfo.Builder(
            JOB_ID_IMMEDIATE_RECOVER,
            ComponentName(appCtx, ServiceWatchdogJobService::class.java)
        )
            .setMinimumLatency(clampedDelay)
            .setOverrideDeadline(clampedDelay + 4_000L)
            .setPersisted(true)
            .build()

        val result = js.schedule(job)
        Log.d(TAG, "Scheduled recovery job in ${clampedDelay}ms (result=$result)")
    }

    fun cancelRecoveryJob(context: Context) {
        val js = context.applicationContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        js.cancel(JOB_ID_IMMEDIATE_RECOVER)
    }

    internal fun computeBackoffDelayMs(failures: Int): Long {
        val step = failures.coerceIn(0, 5)
        return when (step) {
            0 -> 2_000L
            1 -> 5_000L
            2 -> 15_000L
            3 -> 30_000L
            else -> 60_000L
        }
    }
}

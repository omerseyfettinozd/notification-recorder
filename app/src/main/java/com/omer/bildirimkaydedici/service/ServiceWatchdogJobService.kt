package com.omer.bildirimkaydedici.service

import android.app.job.JobParameters
import android.app.job.JobService
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Periodic & recovery JobService that checks NotificationCatchService health
 * and triggers self-healing without displaying any annoying foreground notification.
 */
class ServiceWatchdogJobService : JobService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        val ctx = applicationContext
        if (!ListenerHealthController.isListenerPermissionGranted(ctx)) {
            return false
        }
        if (NotificationCatchService.isConnected.value) {
            ListenerHealthController.ensureWatchdogScheduled(ctx)
            return false
        }

        val jobId = params?.jobId ?: -1
        Log.i("ServiceWatchdogJob", "Watchdog job=$jobId triggered while disconnected; healing...")

        activeJob = scope.launch {
            try {
                ListenerHealthController.healBlocking(ctx, reason = "job_$jobId", manual = false)
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        activeJob?.cancel()
        return !NotificationCatchService.isConnected.value &&
            ListenerHealthController.isListenerPermissionGranted(applicationContext)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

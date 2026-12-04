package com.xyntra.wifiscanner.monitor

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.xyntra.wifiscanner.data.MonitorSettings
import com.xyntra.wifiscanner.data.ScanSource
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Programa los escaneos en segundo plano con WorkManager (RF-24, RF-26).
 * Android no permite repetir una tarea más seguido que cada 15 minutos.
 */
object MonitorScheduler {

    private const val WORK_AUTO = "xyntra_vigilancia"
    private const val WORK_DAILY = "xyntra_programado"

    /**
     * Activa o cancela las tareas según los ajustes. [reschedule] = true cuando el
     * usuario acaba de cambiar los ajustes (recalcula la hora del escaneo diario).
     */
    fun apply(context: Context, s: MonitorSettings, reschedule: Boolean) {
        val wm = WorkManager.getInstance(context)
        val constraints = Constraints.Builder()
            // Sin exigir Internet: la red local se escanea igual, y así se detectan las caídas.
            // (Sin WiFi, el trabajo termina solo al no encontrar la red vigilada.)
            .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
            .setRequiresBatteryNotLow(true)
            .build()

        if (s.autoEnabled && s.networkKey != null) {
            val minutes = s.intervalMinutes.coerceAtLeast(15).toLong()
            val req = PeriodicWorkRequestBuilder<BackgroundScanWorker>(minutes, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setInputData(workDataOf(BackgroundScanWorker.KEY_SOURCE to ScanSource.AUTO.name))
                .build()
            wm.enqueueUniquePeriodicWork(WORK_AUTO, ExistingPeriodicWorkPolicy.UPDATE, req)
        } else {
            wm.cancelUniqueWork(WORK_AUTO)
        }

        if (s.dailyEnabled && s.networkKey != null) {
            val req = PeriodicWorkRequestBuilder<BackgroundScanWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setInitialDelay(millisUntil(s.dailyHour, s.dailyMinute), TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(BackgroundScanWorker.KEY_SOURCE to ScanSource.SCHEDULED.name))
                .build()
            val policy = if (reschedule) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE
            else ExistingPeriodicWorkPolicy.KEEP
            wm.enqueueUniquePeriodicWork(WORK_DAILY, policy, req)
        } else {
            wm.cancelUniqueWork(WORK_DAILY)
        }
    }

    /** Milisegundos desde ahora hasta la próxima vez que el reloj marque [hour]:[minute]. */
    fun millisUntil(hour: Int, minute: Int, now: Long = System.currentTimeMillis()): Long {
        val c = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (c.timeInMillis <= now) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis - now
    }
}

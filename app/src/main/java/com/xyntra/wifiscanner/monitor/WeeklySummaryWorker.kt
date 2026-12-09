package com.xyntra.wifiscanner.monitor

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.xyntra.wifiscanner.XyntraApp
import com.xyntra.wifiscanner.data.EventType
import com.xyntra.wifiscanner.i18n.tr
import com.xyntra.wifiscanner.ui.SpeedTestViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Resumen semanal de la red (gratis): una notificación tranquila con lo que pasó en la
 * semana. Le da al usuario una razón para volver aunque su red casi no cambie.
 */
class WeeklySummaryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as XyntraApp
        if (!app.settings.weeklySummary) return Result.success()
        val now = System.currentTimeMillis()
        val since = now - WEEK_MS
        val text = withContext(Dispatchers.IO) {
            val repo = app.repository
            val key = app.settings.monitor.value.networkKey
                ?: repo.networks().maxByOrNull { it.lastSeen }?.key
                ?: return@withContext null
            val scans = repo.scans(key, 2000, since)
            if (scans.isEmpty()) return@withContext null
            val seen = repo.devices(key).count { it.lastSeen >= since && !it.isSelf }
            val newOnes = repo.events(key, 1000, since).count { it.type == EventType.NEW }
            val drops = app.settings.internetDropsSince(since)
            val speeds = repo.speedTests(200).filter { it.at >= since && it.networkKey == key }.map { it.downloadMbps }

            buildList {
                add(tr("%1\$s equipos se conectaron", seen))
                add(
                    when (newOnes) {
                        0 -> tr("ninguno nuevo")
                        1 -> tr("1 nuevo")
                        else -> tr("%1\$s nuevos", newOnes)
                    }
                )
                if (app.premium.isPremium && app.settings.monitor.value.notifyInternetDown) {
                    add(
                        when (drops) {
                            0 -> tr("Internet no se cayó")
                            1 -> tr("Internet se cayó 1 vez")
                            else -> tr("Internet se cayó %1\$s veces", drops)
                        }
                    )
                }
                if (speeds.isNotEmpty()) {
                    add(tr("velocidad media %1\$s Mbps", SpeedTestViewModel.formatMbps(speeds.average())))
                }
            }.joinToString(" · ")
        } ?: return Result.success()
        Notifier.notifyWeeklySummary(app, text)
        return Result.success()
    }

    companion object {
        private const val WORK = "xyntra_resumen_semanal"
        private const val WEEK_MS = 7L * 24 * 60 * 60 * 1000

        /** Se programa una vez; si ya está programado, no lo mueve. */
        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<WeeklySummaryWorker>(7, TimeUnit.DAYS)
                .setInitialDelay(7, TimeUnit.DAYS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}

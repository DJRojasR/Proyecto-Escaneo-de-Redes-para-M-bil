package com.xyntra.wifiscanner.monitor

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.xyntra.wifiscanner.XyntraApp
import com.xyntra.wifiscanner.data.EventType
import com.xyntra.wifiscanner.data.ScanSource
import com.xyntra.wifiscanner.net.HostSnapshot
import com.xyntra.wifiscanner.net.NetworkInfoProvider
import com.xyntra.wifiscanner.net.ScanListener
import com.xyntra.wifiscanner.net.ScanPhase
import com.xyntra.wifiscanner.ui.MainViewModel
import com.xyntra.wifiscanner.widget.DevicesWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Escanea la red vigilada sin abrir la app (RF-24 / RF-26) y avisa si aparece
 * un equipo desconocido (RF-25). Solo trabaja si el usuario es Premium y el
 * teléfono está conectado a la red que eligió vigilar.
 */
class BackgroundScanWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as XyntraApp

        val settings = app.settings.monitor.value
        val source = inputData.getString(KEY_SOURCE)
            ?.let { n -> ScanSource.entries.firstOrNull { it.name == n } } ?: ScanSource.AUTO
        // Android sí dejó correr la revisión: la batería no la está frenando (aunque luego
        // no escaneemos porque estás en otra red o sin WiFi)
        if (source == ScanSource.AUTO) app.settings.lastAutoRunAt = System.currentTimeMillis()
        val net = withContext(Dispatchers.IO) { NetworkInfoProvider.current(app) } ?: return Result.success()
        // Si estás en otra red (la del trabajo, un café…) no escaneamos nada.
        if (settings.networkKey != null && net.key != settings.networkKey) return Result.success()

        // Premium: ¿hay salida a Internet? Avisa cuando se cae y cuando vuelve.
        if (settings.notifyInternetDown && app.premium.isPremium) checkInternet(app)

        // Si el usuario está escaneando a mano en este momento, esta vuelta se salta.
        if (!app.scanMutex.tryLock()) return Result.success()
        val lock = NetworkInfoProvider.acquireMulticastLock(app)
        try {
            val started = System.currentTimeMillis()
            val hosts = app.scanner.scan(net.toScanTarget(), object : ScanListener {
                override fun onPhase(phase: ScanPhase, progress: Float) = Unit
                override fun onHost(host: HostSnapshot) = Unit
            })
            // Casa y oficina con el mismo rango y router (192.168.1.x): sin el nombre del WiFi
            // no sabemos en cuál estás. Comparamos lo encontrado con los equipos de cada una; si
            // no es claramente la vigilada, no guardamos nada (y lo avisamos en Vigilancia).
            if (net.keyCandidates.size > 1) {
                val foundIps = hosts.filter { it.alive && !it.isSelf && !it.isGateway }.map { it.ip }.toSet()
                val score = withContext(Dispatchers.IO) {
                    net.keyCandidates.associateWith { k -> app.repository.devices(k).count { it.ip in foundIps } }
                }
                val best = score.values.maxOrNull() ?: 0
                val mine = score[net.key] ?: 0
                if (best == 0 || mine < best || score.values.count { it == best } > 1) {
                    app.settings.ambiguousNetworkAt = System.currentTimeMillis()
                    return Result.success()
                }
            }
            app.settings.ambiguousNetworkAt = 0L
            val summary = withContext(Dispatchers.IO) {
                app.repository.applyScan(
                    networkKey = net.key,
                    subnet = net.scanSubnet.cidr,
                    hosts = hosts,
                    startedAt = started,
                    durationMs = System.currentTimeMillis() - started,
                    selfModel = MainViewModel.phoneModel(),
                    source = source,
                    gateway = net.gateway,
                    ssid = net.ssid,
                )
            }
            val netName = withContext(Dispatchers.IO) { app.repository.network(net.key)?.displayName }
            if (settings.notifyIntruders && summary.newDevices.isNotEmpty()) {
                Notifier.notifyNewDevices(app, summary.newDevices, netName)
            }
            withContext(Dispatchers.IO) {
                val now = System.currentTimeMillis()
                val devices = app.repository.devices(net.key)
                val eventsThisScan = app.repository.eventsBetween(net.key, started, now)
                // Un equipo desconocido que ya se había visto antes y volvió a conectarse
                if (settings.notifyIntruders && settings.notifyUnknownBack) {
                    val newIds = summary.newDevices.map { it.id }.toSet()
                    val backIds = eventsThisScan.filter { it.type == EventType.BACK }.map { it.deviceId }.toSet()
                    // Los del primer escaneo de la red aún no se revisaron (salen como "sin revisar" en
                    // Inicio): no avisamos cada vez que vuelven, para no llenar de notificaciones
                    val netFirstSeen = app.repository.network(net.key)?.firstSeen ?: 0L
                    val back = devices.filter {
                        it.id in backIds && it.id !in newIds && !it.trusted && !it.isSelf && !it.isGateway &&
                            it.firstSeen > netFirstSeen + FIRST_SCAN_WINDOW_MS
                    }
                    if (back.isNotEmpty()) Notifier.notifyNewDevices(app, back, netName, returning = true)
                }
                // Mis equipos de red (Premium): avisar si un AP o repetidor se cayó o volvió
                if (app.premium.isPremium) {
                    InfraWatch.evaluate(app, net.key, summary.scanId, devices, eventsThisScan)
                }
                // Resumen silencioso de cada revisión (también confirma que la vigilancia está corriendo)
                if (settings.notifyEachScan) {
                    Notifier.notifyScanSummary(app, summary.found, summary.newDevices.size, netName)
                }
                val alerts = AlertEngine.evaluate(app.repository, net.key, devices, eventsThisScan, now)
                for (a in alerts) {
                    Notifier.notifyDeviceAlert(app, a.device.id, a.device.displayName, a.message)
                }
            }
            // Marca que la vigilancia automática sí pudo correr (para el aviso de batería)
            if (source == ScanSource.AUTO) app.settings.lastAutoScanAt = System.currentTimeMillis()
            DevicesWidget.updateAll(app)
            return Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Un fallo de red puntual no debe insistir: la próxima vuelta lo intentará de nuevo.
            return Result.success()
        } finally {
            lock?.release()
            app.scanMutex.unlock()
        }
    }

    /** Prueba si hay salida a Internet y avisa solo cuando cambia (se cae o vuelve). */
    private suspend fun checkInternet(app: XyntraApp) {
        val online = withContext(Dispatchers.IO) { hasInternet(app) }
        val downSince = app.settings.internetDownSince
        val now = System.currentTimeMillis()
        if (!online && downSince == 0L) {
            app.settings.internetDownSince = now
            app.settings.addInternetDrop(now)
            Notifier.notifyInternet(app, down = true)
        } else if (online && downSince > 0L) {
            app.settings.internetDownSince = 0L
            Notifier.notifyInternet(app, down = false, minutesDown = (now - downSince) / 60_000L)
        }
    }

    companion object {
        const val KEY_SOURCE = "source"
        /** Equipos vistos en los primeros 10 minutos de una red = los de su primer escaneo. */
        private const val FIRST_SCAN_WINDOW_MS = 10 * 60_000L

        /**
         * ¿Hay salida a Internet? Probamos varios servidores públicos de distintos países
         * (Cloudflare, Google, Quad9, AliDNS de China, OpenDNS). Si ninguno responde, solo damos
         * el Internet por caído si Android tampoco lo valida: en China o en redes de empresa
         * esos servidores pueden estar bloqueados aunque el Internet funcione.
         */
        fun hasInternet(context: Context): Boolean {
            val targets = listOf(
                "1.1.1.1" to 443, "8.8.8.8" to 53, "9.9.9.9" to 53, "223.5.5.5" to 53, "208.67.222.222" to 53,
            )
            val reached = targets.any { (host, port) ->
                runCatching {
                    java.net.Socket().use { it.connect(java.net.InetSocketAddress(host, port), 3000) }
                    true
                }.getOrDefault(false)
            }
            if (reached) return true
            return runCatching {
                val cm = context.getSystemService(android.net.ConnectivityManager::class.java)
                val caps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
                caps?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
            }.getOrDefault(false)
        }
    }
}

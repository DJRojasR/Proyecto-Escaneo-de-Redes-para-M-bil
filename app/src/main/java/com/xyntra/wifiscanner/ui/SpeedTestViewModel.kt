package com.xyntra.wifiscanner.ui

import com.xyntra.wifiscanner.i18n.tr
import android.app.Application
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xyntra.wifiscanner.BuildConfig
import com.xyntra.wifiscanner.XyntraApp
import com.xyntra.wifiscanner.data.AppSettings
import com.xyntra.wifiscanner.data.SpeedTestRecord
import com.xyntra.wifiscanner.net.NetworkInfoProvider
import com.xyntra.wifiscanner.net.SpeedTest
import com.xyntra.wifiscanner.ui.components.CheckItem
import com.xyntra.wifiscanner.ui.components.CheckStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

enum class SpeedPhase { IDLE, LOCATING, DOWNLOAD, UPLOAD, DONE, ERROR }

data class SpeedTestState(
    val phase: SpeedPhase = SpeedPhase.IDLE,
    /** Velocidad que marca la aguja en este momento (Mbps). */
    val liveMbps: Double = 0.0,
    val progress: Float = 0f,
    val downloadMbps: Double? = null,
    val uploadMbps: Double? = null,
    val pingMs: Double? = null,
    val server: String? = null,
    val checks: List<CheckItem> = emptyList(),
    val error: String? = null,
    val history: List<SpeedTestRecord> = emptyList(),
    /** Hay que pedir permiso antes de la primera prueba (M-Lab publica la IP pública). */
    val askConsent: Boolean = false,
    /** El teléfono está usando datos móviles: la prueba puede gastar bastantes MB. */
    val askCellular: Boolean = false,
    val testsToday: Int = 0,
    val planMbps: Int = 0,
    /** Medir por los datos móviles en vez del WiFi. */
    val mobile: Boolean = false,
    /** La última prueba terminada se hizo con los datos móviles. */
    val measuredOnMobile: Boolean = false,
    /** Hay un WiFi conectado, pero sin salida a Internet. */
    val wifiNoInternet: Boolean = false,
    /** Última velocidad de bajada medida por WiFi, para comparar. */
    val lastWifiDown: Double? = null,
) {
    val running: Boolean get() = phase == SpeedPhase.LOCATING || phase == SpeedPhase.DOWNLOAD || phase == SpeedPhase.UPLOAD
}

/** Prueba de velocidad (bajada, subida y latencia) con historial. */
class SpeedTestViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as XyntraApp
    private val repo = app.repository
    private val tester = SpeedTest(BuildConfig.VERSION_NAME)
    private var job: Job? = null

    private val _state = MutableStateFlow(SpeedTestState(planMbps = app.settings.planMbps))
    val state: StateFlow<SpeedTestState> = _state.asStateFlow()

    init {
        loadHistory()
        refreshWifiInternet()
    }

    /** Mira si el WiFi conectado tiene Internet (Android lo marca como "validado"). */
    fun refreshWifiInternet() {
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return
        @Suppress("DEPRECATION")
        val wifiCaps = cm.allNetworks.mapNotNull { cm.getNetworkCapabilities(it) }
            .filter { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) }
        val noInternet = wifiCaps.isNotEmpty() &&
            wifiCaps.none { it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) }
        _state.update { it.copy(wifiNoInternet = noInternet) }
    }

    fun setMobile(on: Boolean) {
        if (_state.value.running) return
        _state.update { it.copy(mobile = on) }
    }

    private fun loadHistory() {
        viewModelScope.launch {
            val (list, today) = withContext(Dispatchers.IO) {
                repo.speedTests(100) to repo.countSpeedTestsSince(startOfToday())
            }
            _state.update {
                it.copy(
                    history = list, testsToday = today,
                    lastWifiDown = list.firstOrNull { r -> r.networkKey != MOBILE_KEY }?.downloadMbps,
                )
            }
        }
    }

    /**
     * Sin límite diario: en la versión gratis la herramienta ya se "paga" con el anuncio
     * que se ve al abrirla (ver AdPolicy.TOOL_UNLOCK_MS). Premium: sin anuncios.
     */
    fun canTestNow(): Boolean = true

    /** Toca "Iniciar": primero pide permiso y avisa si usa datos móviles. */
    fun requestStart() {
        if (_state.value.running || !canTestNow()) return
        when {
            !app.settings.speedTestConsent -> _state.update { it.copy(askConsent = true) }
            else -> start()
        }
    }

    fun acceptConsent() {
        app.settings.speedTestConsent = true
        _state.update { it.copy(askConsent = false) }
        requestStart()
    }

    fun dismissDialogs() = _state.update { it.copy(askConsent = false, askCellular = false) }

    fun confirmCellular() {
        _state.update { it.copy(askCellular = false) }
        start()
    }

    fun setPlan(mbps: Int) {
        app.settings.planMbps = mbps.coerceIn(0, 10_000)
        _state.update { it.copy(planMbps = app.settings.planMbps) }
    }

    private fun setCheck(item: CheckItem) = _state.update { s ->
        val i = s.checks.indexOfFirst { it.id == item.id }
        s.copy(checks = if (i < 0) s.checks + item else s.checks.toMutableList().also { it[i] = item })
    }

    private fun start() {
        if (job?.isActive == true) return
        val mobile = _state.value.mobile
        job = viewModelScope.launch {
            _state.update {
                it.copy(
                    phase = SpeedPhase.LOCATING, liveMbps = 0.0, progress = 0f, checks = emptyList(),
                    downloadMbps = null, uploadMbps = null, pingMs = null, server = null, error = null,
                    measuredOnMobile = mobile,
                )
            }
            var current: CheckItem? = null
            var cellular: Pair<android.net.Network, ConnectivityManager.NetworkCallback>? = null
            try {
                // 0) Datos móviles: pedimos a Android esa red aunque el teléfono siga en el WiFi
                var tester = this@SpeedTestViewModel.tester
                if (mobile) {
                    val netItem = CheckItem("cell", tr("Conectando con tus datos móviles"), CheckStatus.RUNNING)
                    current = netItem
                    setCheck(netItem)
                    cellular = acquireCellular()
                    if (cellular == null) {
                        setCheck(netItem.copy(status = CheckStatus.BAD, result = tr("No disponibles")))
                        current = null
                        _state.update {
                            it.copy(
                                phase = SpeedPhase.ERROR,
                                error = tr("No pudimos usar tus datos móviles. Revisa que estén encendidos y que tengas señal."),
                            )
                        }
                        return@launch
                    }
                    setCheck(netItem.copy(status = CheckStatus.OK, result = tr("Listo")))
                    tester = SpeedTest(BuildConfig.VERSION_NAME, cellular.first)
                }

                // 1) Servidor
                val locItem = CheckItem("locate", tr("Buscando el servidor de pruebas más cercano"), CheckStatus.RUNNING)
                current = locItem
                setCheck(locItem)
                val server = tester.locate()
                val shownPlace = server.place
                setCheck(locItem.copy(status = CheckStatus.OK, result = shownPlace))
                _state.update { it.copy(server = shownPlace) }

                // 2) Bajada
                val downItem = CheckItem("down", tr("Midiendo la velocidad de bajada (10 s)"), CheckStatus.RUNNING, progress = 0f)
                current = downItem
                setCheck(downItem)
                _state.update { it.copy(phase = SpeedPhase.DOWNLOAD) }
                val down = tester.download(server) { mbps, p ->
                    _state.update { it.copy(liveMbps = mbps, progress = p) }
                    setCheck(downItem.copy(progress = p, result = tr("%1\$s Mbps", formatMbps(mbps))))
                }
                setCheck(downItem.copy(status = CheckStatus.OK, progress = null, result = tr("%1\$s Mbps", formatMbps(down.mbps))))
                _state.update { it.copy(downloadMbps = down.mbps, pingMs = down.minRttMs, liveMbps = down.mbps) }

                // 3) Subida
                val upItem = CheckItem("up", tr("Midiendo la velocidad de subida (10 s)"), CheckStatus.RUNNING, progress = 0f)
                current = upItem
                setCheck(upItem)
                _state.update { it.copy(phase = SpeedPhase.UPLOAD, liveMbps = 0.0, progress = 0f) }
                val up = tester.upload(server) { mbps, p ->
                    _state.update { it.copy(liveMbps = mbps, progress = p) }
                    setCheck(upItem.copy(progress = p, result = tr("%1\$s Mbps", formatMbps(mbps))))
                }
                setCheck(upItem.copy(status = CheckStatus.OK, progress = null, result = tr("%1\$s Mbps", formatMbps(up.mbps))))
                current = null

                val ping = down.minRttMs ?: up.minRttMs
                setCheck(
                    CheckItem(
                        "ping", tr("Latencia hasta el servidor"),
                        if (ping == null) CheckStatus.INFO else CheckStatus.OK,
                        ping?.let { "${it.toInt()} ms" } ?: tr("No disponible"),
                    )
                )

                // 4) Guardar
                val netKey = if (mobile) MOBILE_KEY
                else withContext(Dispatchers.IO) { NetworkInfoProvider.current(app)?.key }
                withContext(Dispatchers.IO) {
                    repo.insertSpeedTest(
                        SpeedTestRecord(
                            networkKey = netKey, at = System.currentTimeMillis(),
                            downloadMbps = down.mbps, uploadMbps = up.mbps, pingMs = ping, server = server.place,
                        )
                    )
                }
                _state.update {
                    it.copy(phase = SpeedPhase.DONE, uploadMbps = up.mbps, pingMs = ping, liveMbps = down.mbps, progress = 1f)
                }
                loadHistory()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        phase = SpeedPhase.ERROR,
                        error = if (mobile) tr("No se pudo completar la prueba con tus datos móviles. Revisa tu señal e inténtalo de nuevo.")
                        else tr("No se pudo completar la prueba. Revisa tu conexión a Internet e inténtalo de nuevo."),
                    )
                }
                if (!mobile) refreshWifiInternet()
                current?.let { setCheck(it.copy(status = CheckStatus.BAD, progress = null, result = tr("Falló"))) }
                current = null
            } finally {
                cellular?.let { (_, cb) ->
                    runCatching { app.getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(cb) }
                }
                current?.let { setCheck(it.copy(status = CheckStatus.PENDING, progress = null, result = tr("Detenido"))) }
                if (_state.value.running) _state.update { it.copy(phase = SpeedPhase.IDLE, liveMbps = 0.0) }
            }
        }
    }

    fun cancel() {
        job?.cancel()
    }

    /**
     * Pide a Android la red de datos móviles (la enciende aunque estemos en un WiFi).
     * null si no hay SIM, los datos están apagados o no hay señal.
     */
    private suspend fun acquireCellular(): Pair<android.net.Network, ConnectivityManager.NetworkCallback>? {
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return null
        val request = android.net.NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        return kotlinx.coroutines.withTimeoutOrNull(10_000) {
            kotlinx.coroutines.suspendCancellableCoroutine<Pair<android.net.Network, ConnectivityManager.NetworkCallback>?> { cont ->
                val cb = object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: android.net.Network) {
                        if (cont.isActive) cont.resumeWith(Result.success(network to this))
                    }
                }
                try {
                    cm.requestNetwork(request, cb)
                } catch (e: Exception) {
                    if (cont.isActive) cont.resumeWith(Result.success(null))
                    return@suspendCancellableCoroutine
                }
                cont.invokeOnCancellation { runCatching { cm.unregisterNetworkCallback(cb) } }
            }
        }
    }

    private fun isOnCellular(): Boolean {
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
            !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    private fun startOfToday(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    companion object {
        /** Las pruebas con datos móviles se guardan con esta clave en vez de la de un WiFi. */
        const val MOBILE_KEY = "datos_moviles"

        fun formatMbps(v: Double): String = when {
            v >= 100 -> v.toInt().toString()
            v >= 10 -> "%.1f".format(v)
            else -> "%.2f".format(v)
        }
    }
}

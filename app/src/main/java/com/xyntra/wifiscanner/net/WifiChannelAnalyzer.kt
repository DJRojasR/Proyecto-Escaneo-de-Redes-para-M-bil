package com.xyntra.wifiscanner.net

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import android.os.SystemClock
import com.xyntra.wifiscanner.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

/**
 * Analizador de canales WiFi (gratis).
 *
 * Cada router transmite en un "canal" (una franja de frecuencias). Si muchas redes vecinas usan
 * el mismo canal, se estorban entre sí y el WiFi va más lento. Aquí:
 *  1. Leemos las redes cercanas que ve el teléfono (Android pide permiso de ubicación para eso;
 *     no usamos ni guardamos la ubicación).
 *  2. Calculamos cuánto "ocupa" cada canal: cuántas redes lo pisan y qué tan fuerte llegan.
 *  3. Comparamos el canal de tu router con los mejores y te decimos si conviene cambiarlo.
 *
 * Solo se recomiendan los canales que no se estorban entre sí: 1, 6 y 11 en 2,4 GHz, y en 5 GHz
 * los que no usan DFS (36-48 y 149-161), porque los DFS pueden cortar el WiFi si hay un radar cerca.
 */
object WifiChannelAnalyzer {

    enum class Band(val label: String) { GHZ_2_4("2,4 GHz"), GHZ_5("5 GHz"), GHZ_6("6 GHz") }

    data class Network(
        val ssid: String?,
        val bssid: String,
        val level: Int,
        val frequency: Int,
        val band: Band,
        val channel: Int,
        /** Ancho del canal en MHz (20, 40, 80, 160…). */
        val widthMhz: Int,
        /** Frecuencia central real (con 40/80 MHz no coincide con la del canal principal). */
        val centerMhz: Int,
        val security: String,
        /** Es tu router (el mismo equipo o la misma red en otra banda). */
        val isMine: Boolean,
        /** Qué es esta antena dentro de su red: router, otra banda, repetidor… */
        val role: ApRole = ApRole.NONE,
    )

    /**
     * Cada antena WiFi tiene su propio identificador (BSSID). Si una red sale con varios,
     * comparando esos identificadores se sabe si es el mismo router en otra banda o
     * un equipo distinto (repetidor, nodo mesh o punto de acceso).
     */
    enum class ApRole {
        NONE,
        /** La antena a la que está conectado este teléfono. */
        CONNECTED,
        /** El mismo router, en otra banda (2,4 / 5 GHz). */
        SAME_ROUTER,
        /** Otro equipo con el nombre de tu red: repetidor, nodo mesh o punto de acceso. */
        MY_REPEATER,
        /** Red vecina que sale desde varios equipos (mesh o repetidores). */
        MULTI_AP,
        /** El nombre indica que es un repetidor (…_EXT, …_RPT). */
        EXTENDER_NAME,
    }

    /** Ocupación de un canal: 0 = libre; cada red fuerte que lo pisa suma hasta 1. */
    data class ChannelLoad(val channel: Int, val score: Float, val networks: Int)

    enum class AdviceKind { GOOD, CHANGE, NOT_CONNECTED, NO_CANDIDATES }

    data class Advice(
        val kind: AdviceKind,
        val currentChannel: Int? = null,
        val bestChannel: Int? = null,
        /** Redes vecinas que comparten tu canal. */
        val neighborsOnCurrent: Int = 0,
    )

    data class BandResult(
        val band: Band,
        val networks: List<Network>,
        /** Canales que recomendamos, de más libre a más ocupado. */
        val candidates: List<ChannelLoad>,
        val advice: Advice,
    )

    data class Result(
        val bands: List<BandResult>,
        val my: Network?,
        val mySsid: String?,
        /** Tu router también emite en 5 GHz (y ahora estás en 2,4 GHz). */
        val my5GhzAvailable: Boolean,
        /** Android no dejó hacer una búsqueda nueva (límite de búsquedas por minuto). */
        val throttled: Boolean,
        val scannedAt: Long,
    )

    private val CANDIDATES_24 = listOf(1, 6, 11)
    private val CANDIDATES_5 = listOf(36, 40, 44, 48, 149, 153, 157, 161)

    fun bandOf(freq: Int): Band? = when (freq) {
        in 2400..2500 -> Band.GHZ_2_4
        in 4900..5900 -> Band.GHZ_5
        in 5925..7125 -> Band.GHZ_6
        else -> null
    }

    fun channelOf(freq: Int): Int = when {
        freq == 2484 -> 14
        freq in 2400..2500 -> (freq - 2407) / 5
        freq in 4900..5900 -> (freq - 5000) / 5
        freq in 5925..7125 -> (freq - 5950) / 5
        else -> 0
    }

    fun freqOf(band: Band, channel: Int): Int = when (band) {
        Band.GHZ_2_4 -> if (channel == 14) 2484 else 2407 + channel * 5
        Band.GHZ_5 -> 5000 + channel * 5
        Band.GHZ_6 -> 5950 + channel * 5
    }

    private fun widthOf(r: ScanResult): Int = when (r.channelWidth) {
        ScanResult.CHANNEL_WIDTH_40MHZ -> 40
        ScanResult.CHANNEL_WIDTH_80MHZ -> 80
        ScanResult.CHANNEL_WIDTH_160MHZ, ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> 160
        5 -> 320 // CHANNEL_WIDTH_320MHZ (Android 13+)
        else -> 20
    }

    /** Qué tan fuerte llega una red, de 0 (casi nada) a 1 (muy fuerte). */
    private fun strength(level: Int): Float = ((level + 95) / 50f).coerceIn(0.05f, 1f)

    /** Cuánto pisa la red [n] un canal de 20 MHz centrado en [fc] (0 a 1). */
    private fun overlap(n: Network, fc: Int): Float {
        // En 2,4 GHz cada canal de 20 MHz en realidad se esparce ~22 MHz
        val half = if (n.band == Band.GHZ_2_4 && n.widthMhz == 20) 11 else n.widthMhz / 2
        val lo = max(n.centerMhz - half, fc - 10)
        val hi = min(n.centerMhz + half, fc + 10)
        return ((hi - lo).toFloat() / 20f).coerceIn(0f, 1f)
    }

    fun load(networks: List<Network>, band: Band, channel: Int): ChannelLoad {
        val fc = freqOf(band, channel)
        var score = 0f
        var count = 0
        networks.filter { it.band == band && !it.isMine }.forEach { n ->
            val o = overlap(n, fc)
            if (o > 0f) {
                score += o * strength(n.level)
                count++
            }
        }
        return ChannelLoad(channel, score, count)
    }

    private val EXTENDER_NAME = Regex("(?i)([_\\- ](ext|rpt|repeater|extender)\\d*g?)$")

    private fun macBytes(bssid: String): List<Int>? =
        bssid.split(":").takeIf { it.size == 6 }?.map { it.toIntOrNull(16) ?: return null }

    /**
     * ¿Dos antenas son del mismo equipo? Los routers de doble banda usan identificadores
     * casi iguales: cambian solo los últimos dígitos, o el primer byte (bit "local").
     */
    private fun sameDevice(a: String, b: String): Boolean {
        val x = macBytes(a) ?: return false
        val y = macBytes(b) ?: return false
        val tailX = (x[3] shl 16) or (x[4] shl 8) or x[5]
        val tailY = (y[3] shl 16) or (y[4] shl 8) or y[5]
        val sameMiddle = x[1] == y[1] && x[2] == y[2]
        val firstOk = x[0] == y[0] || (x[0] or 0x02) == (y[0] or 0x02)
        if (sameMiddle && firstOk && kotlin.math.abs(tailX - tailY) <= 16) return true
        // Mismo final y prefijo distinto (algunos routers cambian el prefijo en 5 GHz)
        return x[4] == y[4] && kotlin.math.abs(x[5] - y[5]) <= 2 && x[3] == y[3]
    }

    /** Agrupa las antenas de cada red en equipos y pone la etiqueta que corresponde. */
    private fun assignRoles(list: List<Network>, myBssid: String?, mySsid: String?): List<Network> {
        val roles = HashMap<String, ApRole>()
        list.filter { it.ssid != null }.groupBy { it.ssid }.forEach { (ssid, aps) ->
            // Equipos físicos: antenas que se parecen entre sí
            val devices = mutableListOf<MutableList<Network>>()
            aps.forEach { ap ->
                val d = devices.firstOrNull { g -> g.any { sameDevice(it.bssid, ap.bssid) } }
                if (d != null) d.add(ap) else devices.add(mutableListOf(ap))
            }
            val isMy = ssid == mySsid
            if (isMy) {
                val main = devices.firstOrNull { g -> g.any { it.bssid == myBssid } } ?: devices.first()
                devices.forEach { g ->
                    g.forEach { ap ->
                        roles[ap.bssid] = when {
                            ap.bssid == myBssid -> ApRole.CONNECTED
                            g === main -> ApRole.SAME_ROUTER
                            else -> ApRole.MY_REPEATER
                        }
                    }
                }
            } else if (devices.size >= 2) {
                aps.forEach { roles[it.bssid] = ApRole.MULTI_AP }
            }
            if (EXTENDER_NAME.containsMatchIn(ssid.orEmpty())) {
                aps.forEach { if (roles[it.bssid] != ApRole.CONNECTED) roles[it.bssid] = ApRole.EXTENDER_NAME }
            }
        }
        return list.map { n -> roles[n.bssid]?.let { n.copy(role = it) } ?: n }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    suspend fun scan(context: Context): Result = withContext(Dispatchers.IO) {
        val wm = context.applicationContext.getSystemService(WifiManager::class.java)
            ?: return@withContext Result(emptyList(), null, null, false, false, System.currentTimeMillis())
        val conn = runCatching { wm.connectionInfo }.getOrNull()
        val myBssid = conn?.bssid?.lowercase()?.takeIf { it != "02:00:00:00:00:00" }
        var mySsid = conn?.ssid?.trim('"')?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }

        // Pedimos una búsqueda nueva y esperamos a que lleguen resultados frescos (hasta ~6 s).
        // Android limita las búsquedas (unas 4 cada 2 minutos); si no deja, usamos la última.
        fun newest() = runCatching { wm.scanResults }.getOrNull().orEmpty().maxOfOrNull { it.timestamp } ?: 0L
        val before = newest()
        val started = runCatching { wm.startScan() }.getOrDefault(false)
        if (started) {
            for (i in 0 until 12) {
                delay(500)
                if (newest() > before) break
            }
            delay(300)
        }
        val raw = runCatching { wm.scanResults }.getOrNull().orEmpty()
        val nowUs = SystemClock.elapsedRealtime() * 1000

        // Si no sabemos el nombre, lo sacamos de la red que coincide con el router conectado
        if (mySsid == null && myBssid != null) {
            mySsid = raw.firstOrNull { it.BSSID?.lowercase() == myBssid }?.SSID?.takeIf { it.isNotBlank() }
        }

        val networks = raw
            // Con búsqueda nueva, solo lo de los últimos 2 minutos. Si Android no dejó buscar
            // (límite de búsquedas), usamos la última búsqueda aunque sea de hace un rato.
            .filter { nowUs - it.timestamp < (if (started) 120_000_000L else 1_800_000_000L) }
            .mapNotNull { r ->
                val band = bandOf(r.frequency) ?: return@mapNotNull null
                val width = widthOf(r)
                val center = if (width > 20 && r.centerFreq0 > 0) r.centerFreq0 else r.frequency
                val ssid = r.SSID?.takeIf { it.isNotBlank() }
                val bssid = r.BSSID?.lowercase() ?: return@mapNotNull null
                Network(
                    ssid = ssid,
                    bssid = bssid,
                    level = r.level,
                    frequency = r.frequency,
                    band = band,
                    channel = channelOf(r.frequency),
                    widthMhz = width,
                    centerMhz = center,
                    security = securityLabel(r.capabilities.orEmpty()),
                    isMine = bssid == myBssid || (mySsid != null && ssid == mySsid),
                )
            }
            .sortedByDescending { it.level }
            .let { assignRoles(it, myBssid, mySsid) }

        // Si esta vez Android no devolvió nada (pasa cuando limita las búsquedas), mostramos
        // el último resultado bueno en vez de una pantalla vacía.
        if (networks.isEmpty()) lastGood?.let { return@withContext it.copy(throttled = true) }

        val my = networks.firstOrNull { it.bssid == myBssid }
            ?: conn?.frequency?.takeIf { it > 0 && myBssid != null }?.let { f ->
                bandOf(f)?.let { b ->
                    Network(mySsid, myBssid!!, conn.rssi, f, b, channelOf(f), 20, f, "", true)
                }
            }

        val bands = Band.entries.mapNotNull { band ->
            val inBand = networks.filter { it.band == band }
            if (inBand.isEmpty() && my?.band != band) return@mapNotNull null
            val candidateChannels = when (band) {
                Band.GHZ_2_4 -> CANDIDATES_24
                Band.GHZ_5 -> CANDIDATES_5
                Band.GHZ_6 -> emptyList()
            }
            val candidates = candidateChannels.map { load(networks, band, it) }.sortedBy { it.score }
            BandResult(band, inBand, candidates, advise(networks, band, my, candidates))
        }

        Result(
            bands = bands,
            my = my,
            mySsid = mySsid,
            my5GhzAvailable = my?.band == Band.GHZ_2_4 && mySsid != null &&
                networks.any { it.band == Band.GHZ_5 && it.ssid == mySsid },
            throttled = !started,
            scannedAt = System.currentTimeMillis(),
        ).also { if (networks.isNotEmpty()) lastGood = it }
    }

    /** Último resultado con redes, para no mostrar la pantalla vacía cuando Android limita las búsquedas. */
    @Volatile
    private var lastGood: Result? = null

    private fun advise(networks: List<Network>, band: Band, my: Network?, candidates: List<ChannelLoad>): Advice {
        if (my == null || my.band != band) return Advice(AdviceKind.NOT_CONNECTED)
        val best = candidates.firstOrNull() ?: return Advice(AdviceKind.NO_CANDIDATES, my.channel)
        val current = load(networks, band, my.channel)
        // Solo recomendamos cambiar si el otro canal está claramente más libre
        val worthIt = best.channel != my.channel && current.score - best.score >= 0.5f && best.score <= current.score * 0.6f
        return Advice(
            kind = if (worthIt) AdviceKind.CHANGE else AdviceKind.GOOD,
            currentChannel = my.channel,
            bestChannel = if (worthIt) best.channel else my.channel,
            neighborsOnCurrent = current.networks,
        )
    }

    private fun securityLabel(caps: String): String = when {
        caps.contains("SAE") -> "WPA3"
        caps.contains("WPA2") || caps.contains("RSN") -> "WPA2"
        caps.contains("WPA") -> "WPA"
        caps.contains("WEP") -> "WEP"
        else -> tr("Abierta")
    }
}

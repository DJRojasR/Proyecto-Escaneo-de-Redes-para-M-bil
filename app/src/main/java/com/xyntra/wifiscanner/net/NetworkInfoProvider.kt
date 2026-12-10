package com.xyntra.wifiscanner.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Looper
import java.net.Inet4Address
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Información de la red local actual, obtenida SIN pedir permiso de ubicación. */
data class LocalNetwork(
    val selfIp: String,
    val prefix: Int,
    val scanSubnet: Subnet,
    /** true si la red es muy grande y solo escaneamos el /24 de tu teléfono. */
    val reducedRange: Boolean,
    val gateway: String?,
    val dnsServers: List<String>,
    val interfaceName: String?,
    val isWifi: Boolean,
    val wifiRssi: Int?,
    /** Velocidad de enlace WiFi (Mbps) entre el teléfono y el router; null si no se sabe. */
    val linkSpeedMbps: Int? = null,
    /** Nombre de la red WiFi (SSID); null si no hay permiso de ubicación o está apagada. */
    val ssid: String? = null,
    /** Identificador del punto de acceso concreto (BSSID): para detectar cambios de repetidor/mesh. */
    val bssid: String? = null,
    /** Clave ya comparada con las redes guardadas (ver [NetworkKeyResolver]); null = sin resolver. */
    val resolvedKey: String? = null,
    /**
     * Sin nombre del WiFi, todas las redes guardadas que coinciden en rango y router. Si hay más
     * de una (p. ej. casa y oficina con 192.168.1.x), no sabemos en cuál estás sin mirar los equipos.
     */
    val keyCandidates: List<String> = emptyList(),
) {
    /** Identifica la red para guardar sus dispositivos por separado (casa, oficina…). */
    /**
     * Identifica la red para guardar sus datos por separado. Si conocemos el nombre del
     * WiFi (SSID) lo usamos, así dos routers distintos con el mismo rango IP (192.168.1.x)
     * no se confunden. Sin permiso de ubicación caemos a la subred + gateway, como antes.
     */
    val key: String get() = resolvedKey ?: rawKey

    /** Clave "cruda": por nombre del WiFi si lo conocemos; si no, por subred + gateway. */
    val rawKey: String get() = ssid?.takeIf { it.isNotBlank() }?.let { "wifi:$it" } ?: fallbackKey

    /** Clave por subred + gateway: la única posible cuando Android oculta el nombre del WiFi. */
    val fallbackKey: String get() = "${scanSubnet.cidr}|${gateway ?: "-"}"

    fun toScanTarget() = ScanTarget(scanSubnet, selfIp, gateway, dnsServers, interfaceName)
}

object NetworkInfoProvider {

    /** Devuelve la red WiFi/Ethernet actual, o null si solo hay datos móviles o nada. */
    @Suppress("DEPRECATION")
    fun current(context: Context): LocalNetwork? {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null

        // Preferimos WiFi o cable aunque haya una VPN activa.
        val candidates: List<Network> = buildList {
            cm.activeNetwork?.let { add(it) }
            addAll(cm.allNetworks)
        }.distinct()

        var chosen: Pair<Network, NetworkCapabilities>? = null
        for (n in candidates) {
            val caps = cm.getNetworkCapabilities(n) ?: continue
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            ) {
                chosen = n to caps
                break
            }
        }
        val (network, caps) = chosen ?: return null
        val lp: LinkProperties = cm.getLinkProperties(network) ?: return null

        val link = lp.linkAddresses.firstOrNull {
            it.address is Inet4Address && !it.address.isLoopbackAddress && !it.address.isLinkLocalAddress
        } ?: return null
        val selfIp = link.address.hostAddress ?: return null
        val prefix = link.prefixLength

        val gateway = lp.routes.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway?.hostAddress
        val dns = lp.dnsServers.filterIsInstance<Inet4Address>().mapNotNull { it.hostAddress }
        val (subnet, reduced) = Subnet.scanRangeFor(selfIp, prefix)
        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)

        val local = LocalNetwork(
            selfIp = selfIp,
            prefix = prefix,
            scanSubnet = subnet,
            reducedRange = reduced,
            gateway = gateway,
            dnsServers = dns,
            interfaceName = lp.interfaceName,
            isWifi = isWifi,
            wifiRssi = if (isWifi) readRssi(context, caps) else null,
            linkSpeedMbps = if (isWifi) readLinkSpeed(context, caps) else null,
            ssid = if (isWifi) readSsid(context, network, caps) else null,
            bssid = if (isWifi) readBssid(context, network, caps) else null,
        )
        return local.copy(
            resolvedKey = NetworkKeyResolver.resolve(context, local),
            keyCandidates = NetworkKeyResolver.candidates(context, local),
        )
    }

    /**
     * Por qué Android no nos da el nombre del WiFi, para explicárselo al usuario.
     * null = no hay un motivo que el usuario pueda resolver (o ya lo tenemos).
     */
    enum class SsidBlock { NO_PERMISSION, APPROXIMATE_ONLY, LOCATION_OFF }

    fun ssidBlock(context: Context): SsidBlock? {
        val fine = androidx.core.content.ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_FINE_LOCATION,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val coarse = androidx.core.content.ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        return when {
            !fine && coarse -> SsidBlock.APPROXIMATE_ONLY
            !fine -> SsidBlock.NO_PERMISSION
            !WifiSecurityCheck.isLocationOn(context) -> SsidBlock.LOCATION_OFF
            else -> null
        }
    }

    /**
     * Android 12+ entrega los datos del WiFi "tapados" (sin nombre) a quien los pide de la forma
     * normal, aunque la app tenga permiso de ubicación. Solo los da completos a un "callback"
     * registrado con FLAG_INCLUDE_LOCATION_INFO. Lo registramos una vez y guardamos lo último.
     */
    object SsidWatcher {
        @Volatile private var registered = false
        private val latest = ConcurrentHashMap<Network, WifiInfo>()
        private val firstUpdate = CountDownLatch(1)

        fun ensure(context: Context) {
            if (registered || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
            synchronized(this) {
                if (registered) return
                val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java) ?: return
                val request = NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .build()
                val callback = object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                    override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                        (caps.transportInfo as? WifiInfo)?.let { latest[network] = it }
                        firstUpdate.countDown()
                    }

                    override fun onLost(network: Network) {
                        latest.remove(network)
                    }
                }
                try {
                    cm.registerNetworkCallback(request, callback)
                    registered = true
                } catch (_: Exception) {
                    // Sin el callback seguimos con los otros métodos de lectura.
                }
            }
        }

        /** Lo último que recibimos de esa red. Fuera del hilo principal espera un momento la 1.ª vez. */
        fun info(network: Network): WifiInfo? {
            latest[network]?.let { return it }
            if (registered && Looper.myLooper() != Looper.getMainLooper()) {
                try {
                    firstUpdate.await(800, TimeUnit.MILLISECONDS)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
            return latest[network]
        }
    }

    /**
     * Velocidad de enlace WiFi en Mbps (WifiInfo.getLinkSpeed). Es la velocidad entre
     * el teléfono y el router, NO la del plan de Internet. Sirve para comparar zonas.
     */
    /**
     * Todas las fuentes posibles de datos del WiFi, de la más completa a la más antigua.
     * Antes solo usábamos la primera que existiera; en Android 12+ esa viene sin nombre
     * ("<unknown ssid>") y nunca probábamos las demás.
     */
    @Suppress("DEPRECATION")
    private fun wifiInfoSources(context: Context, network: Network, caps: NetworkCapabilities): Sequence<WifiInfo?> =
        sequence {
            SsidWatcher.ensure(context)
            yield(SsidWatcher.info(network))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) yield(caps.transportInfo as? WifiInfo)
            yield(context.applicationContext.getSystemService(WifiManager::class.java)?.connectionInfo)
        }

    /**
     * Nombre de la red (SSID). Android solo lo entrega si la app tiene permiso de
     * ubicación y la ubicación está encendida; si no, devuelve "<unknown ssid>".
     */
    @Suppress("DEPRECATION")
    private fun readSsid(context: Context, network: Network, caps: NetworkCapabilities): String? =
        wifiInfoSources(context, network, caps)
            .mapNotNull { info ->
                info?.ssid?.trim('"')?.takeIf { it.isNotBlank() && it != "<unknown ssid>" && it != "0x" }
            }
            .firstOrNull()

    /** Identificador del punto de acceso (BSSID); 02:00:00:00:00:00 = oculto por Android. */
    @Suppress("DEPRECATION")
    private fun readBssid(context: Context, network: Network, caps: NetworkCapabilities): String? =
        wifiInfoSources(context, network, caps)
            .mapNotNull { info ->
                info?.bssid?.lowercase()
                    ?.takeIf { it.isNotBlank() && it != "02:00:00:00:00:00" && it != "00:00:00:00:00:00" }
            }
            .firstOrNull()

    @Suppress("DEPRECATION")
    private fun readLinkSpeed(context: Context, caps: NetworkCapabilities): Int? {
        val info = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) caps.transportInfo as? android.net.wifi.WifiInfo else null)
            ?: context.applicationContext.getSystemService(WifiManager::class.java)?.connectionInfo
        return info?.linkSpeed?.takeIf { it > 0 }
    }

    @Suppress("DEPRECATION")
    private fun readRssi(context: Context, caps: NetworkCapabilities): Int? {
        val value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            caps.signalStrength
        } else {
            context.applicationContext.getSystemService(WifiManager::class.java)?.connectionInfo?.rssi
                ?: Int.MIN_VALUE
        }
        return value.takeIf { it in -126..-1 }
    }

    /**
     * Android filtra los paquetes multicast para ahorrar batería. Mientras
     * escaneamos pedimos recibirlos para escuchar los anuncios mDNS/SSDP.
     */
    fun acquireMulticastLock(context: Context): WifiManager.MulticastLock? = try {
        val wm = context.applicationContext.getSystemService(WifiManager::class.java)
        wm?.createMulticastLock("xyntra-scan")?.apply {
            setReferenceCounted(false)
            acquire()
        }
    } catch (_: Exception) {
        null
    }
}

/**
 * Hace que una misma red conserve SIEMPRE la misma clave, se lea o no su nombre:
 *  - Si antes se guardó sin nombre (subred + gateway) y ahora sí lo conocemos, sus datos pasan
 *    a la clave con nombre: no aparece como "Red nueva" ni se pierde su historial.
 *  - Si ahora Android oculta el nombre (segundo plano, sin permiso, ubicación apagada), se usa
 *    la red con nombre que tenga la misma subred y gateway. Así la Vigilancia de la red, que
 *    corre en segundo plano y nunca recibe el nombre, sigue reconociendo tu casa.
 */
object NetworkKeyResolver {
    /** Redes guardadas con el mismo rango y router cuando Android no da el nombre del WiFi. */
    fun candidates(context: Context, net: LocalNetwork): List<String> {
        if (net.ssid != null) return emptyList()
        return try {
            val app = context.applicationContext as? com.xyntra.wifiscanner.XyntraApp ?: return emptyList()
            app.repository.networks().filter {
                it.key == net.fallbackKey ||
                    (it.key.startsWith("wifi:") && it.subnet == net.scanSubnet.cidr && it.gateway == net.gateway)
            }.map { it.key }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun resolve(context: Context, net: LocalNetwork): String {
        val raw = net.rawKey
        return try {
            val app = context.applicationContext as? com.xyntra.wifiscanner.XyntraApp ?: return raw
            val repo = app.repository
            val saved = repo.networks()
            if (net.ssid != null) {
                if (saved.none { it.key == raw } && saved.any { it.key == net.fallbackKey }) {
                    repo.moveNetworkKey(net.fallbackKey, raw)
                    val monitor = app.settings.monitor.value
                    if (monitor.networkKey == net.fallbackKey) {
                        app.settings.setMonitor(monitor.copy(networkKey = raw))
                    }
                }
                raw
            } else {
                if (saved.any { it.key == net.fallbackKey }) return net.fallbackKey
                val matches = saved.filter {
                    it.key.startsWith("wifi:") && it.subnet == net.scanSubnet.cidr && it.gateway == net.gateway
                }
                // Con varias redes iguales, preferimos la vigilada: la Vigilancia luego comprueba
                // con los equipos encontrados que de verdad sea esa (ver BackgroundScanWorker)
                val monitored = app.settings.monitor.value.networkKey
                matches.firstOrNull { it.key == monitored }?.key
                    ?: matches.firstOrNull()?.key
                    ?: net.fallbackKey
            }
        } catch (_: Exception) {
            raw
        }
    }
}

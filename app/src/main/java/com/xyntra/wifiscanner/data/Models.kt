package com.xyntra.wifiscanner.data

import com.xyntra.wifiscanner.i18n.tr
import com.xyntra.wifiscanner.knowledge.DeviceType
import com.xyntra.wifiscanner.net.DiscoveryMethod

/** Un dispositivo guardado en el inventario de una red. */
data class Device(
    val id: Long,
    val networkKey: String,
    val ip: String,
    val nameKey: String?,
    val alias: String?,
    val userType: DeviceType?,
    val autoType: DeviceType,
    val name: String?,
    val vendor: String?,
    val model: String?,
    val server: String?,
    val services: Set<String>,
    val openPorts: Set<Int>,
    val methods: Set<DiscoveryMethod>,
    val portsScannedAt: Long?,
    val firstSeen: Long,
    val lastSeen: Long,
    val lastScanId: Long,
    val latencyMs: Long?,
    val trusted: Boolean,
    val isGateway: Boolean,
    val isSelf: Boolean,
    /** Grupo elegido por el usuario, p. ej. "Cámaras" (gratis, RF-32). */
    val groupName: String? = null,
    /** Ícono elegido por el usuario (clave de DeviceIcons); null = el del tipo (RF-32). */
    val customIcon: String? = null,
    /** Fabricante/modelo que escribió el usuario (manda sobre lo que anunció el equipo). */
    val userVendor: String? = null,
    /** MAC que escribió el usuario (Android no deja verla desde la app), "AA:BB:CC:11:22:33". */
    val userMac: String? = null,
) {
    val type: DeviceType get() = userType ?: autoType

    /** Fabricante para mostrar: el que escribió el usuario o el que anunció el equipo. */
    val shownVendor: String? get() = userVendor?.takeIf { it.isNotBlank() } ?: vendor
    /** Modelo para mostrar: si el usuario escribió el fabricante, ese texto ya lo incluye. */
    val shownModel: String? get() = if (userVendor.isNullOrBlank()) model else null

    /** Lo que mostramos como título: tu nombre > nombre en la red > tipo. */
    val displayName: String
        get() = alias?.takeIf { it.isNotBlank() }
            ?: when {
                isSelf -> tr("Este teléfono") + (name?.let { " ($it)" } ?: "")
                isGateway && name == null -> tr("Router")
                else -> name?.let(::friendlyNetworkName) ?: type.label
            }
}

/**
 * Android le pone a los celulares nombres de red al azar ("Android_QSMBSBZC") que no dicen
 * nada. Mostramos "Celular Android" para que se entienda; el usuario puede ponerle su nombre.
 */
private val RANDOM_ANDROID_NAME = Regex("^android[_-][a-z0-9]{6,}$", RegexOption.IGNORE_CASE)

fun friendlyNetworkName(name: String): String =
    if (RANDOM_ANDROID_NAME.matches(name.trim())) tr("Celular Android") else name

enum class EventType(val label: String) {
    NEW(tr("Nuevo dispositivo")),
    BACK(tr("Volvió a conectarse")),
    LEFT(tr("Se desconectó")),
    IP_CHANGED(tr("Cambió de IP")),
}

data class DeviceEvent(
    val id: Long,
    val networkKey: String,
    val deviceId: Long,
    val type: EventType,
    val ip: String,
    val detail: String?,
    val at: Long,
)

/** Quién inició un escaneo. */
enum class ScanSource(val label: String) {
    MANUAL(tr("Manual")),
    AUTO(tr("Vigilancia automática")),
    SCHEDULED(tr("Programado")),
}

data class ScanRecord(
    val id: Long,
    val networkKey: String,
    val subnet: String,
    val startedAt: Long,
    val durationMs: Long,
    val found: Int,
    val newCount: Int,
    val source: ScanSource = ScanSource.MANUAL,
)

/** Una red guardada (casa, trabajo…) con su propio inventario (RF-33). */
data class NetworkProfile(
    val key: String,
    val name: String?,
    val subnet: String,
    val gateway: String?,
    val firstSeen: Long,
    val lastSeen: Long,
    val deviceCount: Int,
    val lastFound: Int?,
) {
    val displayName: String
        get() = name?.takeIf { it.isNotBlank() } ?: tr("Red %1\$s", subnet)
}

data class ScanSummary(
    val scanId: Long,
    val found: Int,
    val newDevices: List<Device>,
    val firstScan: Boolean,
)

/** Tipo de alerta personalizada por dispositivo (Premium, RF-49). */
enum class AlertType(val label: String) {
    OFFLINE_FOR(tr("Se desconecta por más de N minutos")),
    NEW_PORT(tr("Aparece un puerto nuevo abierto")),
    BACK_ONLINE(tr("Vuelve a conectarse")),
    IP_CHANGED(tr("Cambia de IP")),
}

/** Una regla de alerta que el usuario configuró para un equipo (RF-49). */
data class AlertRule(
    val id: Long = 0,
    val deviceId: Long,
    val type: AlertType,
    /** Minutos de umbral; solo se usa en OFFLINE_FOR. */
    val thresholdMin: Int = 15,
    val enabled: Boolean = true,
    val createdAt: Long = 0,
)

/** Una prueba de velocidad guardada en el historial. */
data class SpeedTestRecord(
    val id: Long = 0,
    val networkKey: String?,
    val at: Long,
    val downloadMbps: Double,
    val uploadMbps: Double,
    val pingMs: Double?,
    val server: String?,
)

/** Un piso (o zona) del mapa de calor WiFi. Las coordenadas van de 0 a 1 dentro del plano. */
data class HeatFloor(
    val id: Long,
    val name: String,
    val position: Int,
    val routerX: Float? = null,
    val routerY: Float? = null,
    /** Ancho aproximado del piso en metros (de izquierda a derecha del plano). */
    val widthM: Float = 12f,
)

/** Qué es cada elemento del plano de la casa. */
enum class PlanKind { WALL, DOOR, WINDOW, LABEL, DEVICE }

/**
 * Un elemento del plano de la casa (Premium). Usa las mismas coordenadas que el mapa de calor
 * (0..1 dentro del recuadro del piso), así las paredes se dibujan también sobre el mapa de calor.
 * Las paredes, puertas y ventanas van de (x1, y1) a (x2, y2); los textos y equipos usan solo (x1, y1).
 */
data class PlanItem(
    val id: Long,
    val floorId: Long,
    val kind: PlanKind,
    val x1: Float,
    val y1: Float,
    val x2: Float = x1,
    val y2: Float = y1,
    val label: String? = null,
    val deviceId: Long? = null,
)

/** Una medición del mapa de calor: dónde estaba el usuario y qué señal había. */
data class HeatPoint(
    val id: Long,
    val x: Float,
    val y: Float,
    val rssi: Int,
    val pingMs: Int?,
    /** Velocidad del WiFi en ese punto (Mbps), si se pudo leer. */
    val mbps: Int? = null,
    val at: Long,
)

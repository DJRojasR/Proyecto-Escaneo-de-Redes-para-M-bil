package com.xyntra.wifiscanner.monitor

import android.content.Context
import com.xyntra.wifiscanner.XyntraApp
import com.xyntra.wifiscanner.data.Device
import com.xyntra.wifiscanner.data.DeviceEvent
import com.xyntra.wifiscanner.data.EventType
import com.xyntra.wifiscanner.knowledge.DeviceType

/**
 * "Mis equipos de red" (Premium): el router, los APs y los repetidores que el usuario quiere
 * vigilar. Después de cada escaneo revisa si alguno dejó de responder (y cuántos equipos se
 * cayeron con él, señal de que se desenchufó o se cortó su cable) o si volvió, y avisa.
 */
object InfraWatch {

    private fun prefs(c: Context) =
        c.applicationContext.getSharedPreferences("infra_watch", Context.MODE_PRIVATE)

    private fun ids(c: Context, key: String): Set<Long> =
        prefs(c).getStringSet(key, emptySet())!!.mapNotNull { it.toLongOrNull() }.toSet()

    private fun putIds(c: Context, key: String, ids: Set<Long>) {
        prefs(c).edit().putStringSet(key, ids.map { it.toString() }.toSet()).apply()
    }

    /** Equipos que se vigilan. */
    fun watched(c: Context): Set<Long> = ids(c, "watched")

    /** Sugerencias que el usuario descartó ("No es un equipo de red"). */
    fun dismissed(c: Context): Set<Long> = ids(c, "dismissed")

    /** Desde cuándo no responde (0 = funciona). */
    fun downSince(c: Context, id: Long): Long = prefs(c).getLong("down_$id", 0L)

    /**
     * Empieza o deja de vigilar un equipo. Si ya estaba caído al empezar, se anota sin avisar
     * (el aviso es para lo que pase desde ahora).
     */
    fun setWatched(c: Context, id: Long, on: Boolean, currentlyDown: Boolean = false, lastSeen: Long = 0L) {
        val set = watched(c).toMutableSet()
        val edit = prefs(c).edit()
        if (on) {
            set += id
            if (currentlyDown) edit.putLong("down_$id", lastSeen.takeIf { it > 0L } ?: System.currentTimeMillis())
            else edit.remove("down_$id")
        } else {
            set -= id
            edit.remove("down_$id")
        }
        edit.apply()
        putIds(c, "watched", set)
    }

    fun dismiss(c: Context, id: Long) = putIds(c, "dismissed", dismissed(c) + id)

    /** Marcas que suelen fabricar routers, APs, repetidores y sistemas mesh. */
    private val NETWORK_BRANDS = listOf(
        "tp-link", "tplink", "mercusys", "ubiquiti", "unifi", "tenda", "netgear", "linksys",
        "huawei", "zte", "mikrotik", "ruckus", "aruba", "cisco", "d-link", "dlink", "eero",
        "deco", "orbi", "totolink", "cudy", "engenius", "grandstream", "omada", "nest wifi",
        "google wifi", "asus", "fiberhome", "nokia", "sagemcom", "technicolor",
    )

    /** ¿Parece un equipo de red (router, AP, repetidor)? Para sugerirlo al usuario. */
    fun looksLikeInfra(d: Device): Boolean {
        if (d.isSelf) return false
        if (d.isGateway || d.type == DeviceType.NETWORK || d.type == DeviceType.ROUTER) return true
        if (d.type != DeviceType.UNKNOWN) return false
        val text = listOfNotNull(d.shownVendor, d.name, d.model).joinToString(" ").lowercase()
        return NETWORK_BRANDS.any { text.contains(it) }
    }

    /**
     * Revisa los equipos vigilados tras el escaneo [scanId] de la red [networkKey].
     * [devices] son los equipos de esa red ya actualizados y [events], los de ese escaneo.
     */
    fun evaluate(app: XyntraApp, networkKey: String, scanId: Long, devices: List<Device>, events: List<DeviceEvent>) {
        val watched = watched(app)
        if (watched.isEmpty()) return
        val p = prefs(app)
        // Quiénes se desconectaron en este mismo escaneo
        val left = events.filter { it.type == EventType.LEFT }.map { it.deviceId }.toSet()
        for (d in devices) {
            if (d.id !in watched || d.networkKey != networkKey) continue
            val up = d.lastScanId == scanId
            val since = p.getLong("down_${d.id}", 0L)
            if (!up && since == 0L) {
                p.edit().putLong("down_${d.id}", d.lastSeen.takeIf { it > 0L } ?: System.currentTimeMillis()).apply()
                val fellWithIt = (left - watched).size
                Notifier.notifyInfraDown(app, d.id, d.displayName, fellWithIt)
            } else if (up && since > 0L) {
                p.edit().remove("down_${d.id}").apply()
                Notifier.notifyInfraBack(app, d.id, d.displayName, (System.currentTimeMillis() - since) / 60_000L)
            }
        }
    }
}

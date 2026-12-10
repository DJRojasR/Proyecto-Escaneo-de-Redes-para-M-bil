package com.xyntra.wifiscanner.data

import com.xyntra.wifiscanner.i18n.tr
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Colores de la app (RF-35). El primero es el gratuito; los demás son Premium. */
enum class ThemeColor(val label: String) {
    /** El azul del logo: color predeterminado de la app. */
    BRAND(tr("Azul XYNTRA")),
    TEAL(tr("Verde azulado")),
    PURPLE(tr("Violeta")),
    ORANGE(tr("Atardecer")),
    PINK(tr("Rosado")),
    SKY(tr("Celeste")),
    GREEN(tr("Verde")),
    RED(tr("Rojo")),
}

enum class DarkMode(val label: String) {
    SYSTEM(tr("Como el teléfono")),
    LIGHT(tr("Claro")),
    DARK(tr("Oscuro")),
}

/** Por defecto la app se ve en modo oscuro; se puede cambiar en Ajustes › Apariencia. */
data class Appearance(val color: ThemeColor = ThemeColor.BRAND, val dark: DarkMode = DarkMode.DARK)

/** Configuración de la vigilancia de la red (RF-24, RF-25, RF-26). */
data class MonitorSettings(
    /** Escaneo automático cada [intervalMinutes] minutos. */
    val autoEnabled: Boolean = false,
    val intervalMinutes: Int = 30,
    /** Escaneo programado una vez al día a esta hora. */
    val dailyEnabled: Boolean = false,
    val dailyHour: Int = 23,
    val dailyMinute: Int = 0,
    /** Red vigilada: solo se escanea cuando el teléfono está conectado a ella. */
    val networkKey: String? = null,
    /** Avisar con una notificación cuando aparece un equipo desconocido. */
    val notifyIntruders: Boolean = true,
    /** Avisar también cuando vuelve a conectarse un equipo que no marcaste como conocido. */
    val notifyUnknownBack: Boolean = true,
    /** Un aviso silencioso con el resumen de cada revisión automática. */
    val notifyEachScan: Boolean = false,
    /** Premium: avisar cuando se cae el Internet y cuando vuelve. */
    val notifyInternetDown: Boolean = false,
)

/** Preferencias del usuario guardadas en el teléfono. */
class AppSettings(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _appearance = MutableStateFlow(readAppearance())
    val appearance: StateFlow<Appearance> = _appearance.asStateFlow()

    private val _monitor = MutableStateFlow(readMonitor())
    val monitor: StateFlow<MonitorSettings> = _monitor.asStateFlow()

    fun setAppearance(a: Appearance) {
        prefs.edit().putString("theme_color", a.color.name).putString("dark_mode", a.dark.name).apply()
        _appearance.value = a
    }

    fun setMonitor(m: MonitorSettings) {
        prefs.edit()
            .putBoolean("auto_enabled", m.autoEnabled)
            .putInt("interval_min", m.intervalMinutes)
            .putBoolean("daily_enabled", m.dailyEnabled)
            .putInt("daily_hour", m.dailyHour)
            .putInt("daily_minute", m.dailyMinute)
            .putString("monitor_network", m.networkKey)
            .putBoolean("notify_intruders", m.notifyIntruders)
            .putBoolean("notify_unknown_back", m.notifyUnknownBack)
            .putBoolean("notify_each_scan", m.notifyEachScan)
            .putBoolean("notify_internet_down", m.notifyInternetDown)
            .apply()
        _monitor.value = m
    }

    /** El usuario aceptó que M-Lab publique su IP pública al hacer pruebas de velocidad. */
    var speedTestConsent: Boolean
        get() = prefs.getBoolean("speed_consent", false)
        set(v) = prefs.edit().putBoolean("speed_consent", v).apply()

    /** Velocidad de bajada contratada (Mbps) para comparar; 0 = no indicada. */
    var planMbps: Int
        get() = prefs.getInt("plan_mbps", 0)
        set(v) = prefs.edit().putInt("plan_mbps", v).apply()

    /** Desde cuándo el Internet no responde (0 = funciona). Para el aviso de caídas (Premium). */
    var internetDownSince: Long
        get() = prefs.getLong("internet_down_since", 0L)
        set(v) = prefs.edit().putLong("internet_down_since", v).apply()

    /** Cuándo corrió por última vez un escaneo automático (para avisar si la batería los frena). */
    var lastAutoScanAt: Long
        get() = prefs.getLong("last_auto_scan", 0L)
        set(v) = prefs.edit().putLong("last_auto_scan", v).apply()

    /**
     * Cuándo Android dejó correr por última vez la revisión automática, aunque no escaneara
     * (por ejemplo, porque estabas fuera de casa). Sirve para no culpar a la batería por eso.
     */
    /** Ya vio la bienvenida del primer uso. */
    var welcomeDone: Boolean
        get() = prefs.getBoolean("welcome_done", false)
        set(v) = prefs.edit().putBoolean("welcome_done", v).apply()

    /** Resumen semanal de la red (notificación). Encendido por defecto. */
    var weeklySummary: Boolean
        get() = prefs.getBoolean("weekly_summary", true)
        set(v) = prefs.edit().putBoolean("weekly_summary", v).apply()

    /** Registra una caída de Internet (para el resumen semanal). Guarda las últimas 50. */
    fun addInternetDrop(at: Long) {
        val list = (prefs.getString("internet_drops", "") ?: "").split(',').filter { it.isNotBlank() }
        prefs.edit().putString("internet_drops", (list + at.toString()).takeLast(50).joinToString(",")).apply()
    }

    fun internetDropsSince(since: Long): Int =
        (prefs.getString("internet_drops", "") ?: "").split(',').mapNotNull { it.toLongOrNull() }.count { it >= since }

    var lastAutoRunAt: Long
        get() = prefs.getLong("last_auto_run", 0L)
        set(v) = prefs.edit().putLong("last_auto_run", v).apply()

    /** Última vez que la vigilancia no supo si estabas en la red vigilada (otra red igual); 0 = no. */
    var ambiguousNetworkAt: Long
        get() = prefs.getLong("ambiguous_network_at", 0L)
        set(v) = prefs.edit().putLong("ambiguous_network_at", v).apply()

    private fun readAppearance() = Appearance(
        color = prefs.getString("theme_color", null)
            ?.let { n -> ThemeColor.entries.firstOrNull { it.name == n } } ?: ThemeColor.BRAND,
        dark = prefs.getString("dark_mode", null)
            ?.let { n -> DarkMode.entries.firstOrNull { it.name == n } } ?: DarkMode.DARK,
    )

    private fun readMonitor() = MonitorSettings(
        autoEnabled = prefs.getBoolean("auto_enabled", false),
        intervalMinutes = prefs.getInt("interval_min", 30),
        dailyEnabled = prefs.getBoolean("daily_enabled", false),
        dailyHour = prefs.getInt("daily_hour", 23),
        dailyMinute = prefs.getInt("daily_minute", 0),
        networkKey = prefs.getString("monitor_network", null),
        notifyIntruders = prefs.getBoolean("notify_intruders", true),
        notifyUnknownBack = prefs.getBoolean("notify_unknown_back", true),
        notifyEachScan = prefs.getBoolean("notify_each_scan", false),
        notifyInternetDown = prefs.getBoolean("notify_internet_down", false),
    )

    companion object {
        /** Días de historial que ve la versión gratis (RF-27). */
        const val FREE_HISTORY_DAYS = 7
        val INTERVALS = listOf(15, 30, 60)

    }
}

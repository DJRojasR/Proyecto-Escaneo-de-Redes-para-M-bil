package com.xyntra.wifiscanner.monitor

import com.xyntra.wifiscanner.i18n.tr
import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.xyntra.wifiscanner.MainActivity
import com.xyntra.wifiscanner.R
import com.xyntra.wifiscanner.data.Device

/** Notificaciones de la vigilancia de la red (RF-25, RF-49). */
object Notifier {

    const val CHANNEL_INTRUDERS = "intrusos"
    const val CHANNEL_DEVICE_ALERTS = "alertas_dispositivo"
    const val CHANNEL_SUMMARY = "resumen_revision"
    const val CHANNEL_INTERNET = "internet_caido"
    const val CHANNEL_INFRA = "equipos_red"
    const val CHANNEL_WEEKLY = "resumen_semanal"
    const val CHANNEL_BATTERY = "estado_vigilancia"
    // Fuera del rango de las alertas por equipo (2000-2999), para que no se pisen
    const val ID_BATTERY = 1007
    private const val ID_WEEKLY = 1006
    private const val ID_INFRA_BASE = 3000
    private const val ID_INTRUDERS = 1001
    private const val ID_SUMMARY = 1002
    private const val ID_INTERNET = 1003
    private const val ID_TEST = 1004
    private const val ID_UNKNOWN_BACK = 1005
    private const val ID_DEVICE_ALERT_BASE = 2000
    private const val DEVICE_ALERT_REQUEST_BASE = 10_000

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_INTRUDERS,
            tr("Equipos nuevos en tu red"),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = tr("Te avisa cuando un dispositivo desconocido se conecta a la red que vigilas.")
        }
        nm.createNotificationChannel(channel)
        val deviceChannel = NotificationChannel(
            CHANNEL_DEVICE_ALERTS,
            tr("Alertas de tus equipos"),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = tr("Avisos de las reglas que configuraste en cada equipo: desconexión, puertos nuevos, reconexión o cambio de IP.")
        }
        nm.createNotificationChannel(deviceChannel)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_SUMMARY, tr("Resumen de cada revisión"), NotificationManager.IMPORTANCE_LOW).apply {
                description = tr("Un aviso silencioso cada vez que la vigilancia revisa tu red.")
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_BATTERY, tr("Estado de la vigilancia"), NotificationManager.IMPORTANCE_LOW).apply {
                description = tr("Te avisa si el ahorro de batería del teléfono no deja trabajar a la vigilancia.")
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_WEEKLY, tr("Resumen semanal"), NotificationManager.IMPORTANCE_LOW).apply {
                description = tr("Una vez por semana: cuántos equipos se conectaron, si hubo nuevos y cómo anduvo tu Internet.")
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_INFRA, tr("Equipos de red caídos"), NotificationManager.IMPORTANCE_HIGH).apply {
                description = tr("Te avisa cuando tu router, un AP o un repetidor deja de responder y cuando vuelve.")
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_INTERNET, tr("Caídas de Internet"), NotificationManager.IMPORTANCE_HIGH).apply {
                description = tr("Te avisa cuando tu Internet deja de responder y cuando vuelve.")
            },
        )
    }

    private fun openApp(context: Context, route: String, requestCode: Int): PendingIntent {
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_ROUTE, route)
        }
        return PendingIntent.getActivity(context, requestCode, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    @SuppressLint("MissingPermission")
    private fun post(context: Context, id: Int, n: android.app.Notification) {
        try {
            NotificationManagerCompat.from(context).notify(id, n)
        } catch (_: SecurityException) {
            // El usuario quitó el permiso justo ahora: no hacemos nada.
        }
    }

    private fun hhmm(t: Long = System.currentTimeMillis()): String =
        java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(t))

    /** Resumen silencioso de una revisión automática. */
    fun notifyScanSummary(context: Context, online: Int, newCount: Int, networkName: String?) {
        if (!canNotify(context)) return
        val title = tr("Revisión de tu red · %1\$s", hhmm())
        val text = if (newCount == 0) tr("%1\$s equipos en línea. Todo en orden.", online)
        else tr("%1\$s equipos en línea · %2\$s nuevos.", online, newCount)
        val n = NotificationCompat.Builder(context, CHANNEL_SUMMARY)
            .setSmallIcon(R.drawable.ic_stat_xyntra)
            .setContentTitle(title)
            .setContentText(text)
            .setSubText(networkName)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp(context, "red", 1))
            .setAutoCancel(true)
            .build()
        post(context, ID_SUMMARY, n)
    }

    /** Internet caído ([down] = true) o de vuelta, con cuántos minutos estuvo caído. */
    fun notifyInternet(context: Context, down: Boolean, minutesDown: Long = 0) {
        if (!canNotify(context)) return
        val title = if (down) tr("Tu Internet no responde") else tr("Tu Internet volvió")
        val text = if (down) tr("Tu WiFi funciona, pero no hay salida a Internet. Puede ser el proveedor o el router; prueba reiniciar el router. Mientras tanto, mira cómo van tus datos móviles.")
        else tr("Estuvo caído unos %1\$s minutos.", minutesDown.coerceAtLeast(1))
        val n = NotificationCompat.Builder(context, CHANNEL_INTERNET)
            .setSmallIcon(R.drawable.ic_stat_xyntra)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openApp(context, "red", 3))
            .apply {
                if (down) addAction(0, tr("Medir mis datos"), openApp(context, "velocidad_datos", 8))
            }
            .setAutoCancel(true)
            .build()
        post(context, ID_INTERNET, n)
    }

    /**
     * Un equipo de red vigilado (router, AP, repetidor) dejó de responder. [fellWithIt] son los
     * equipos que se desconectaron a la vez: si son varios, casi seguro se desenchufó o se cortó el cable.
     */
    fun notifyInfraDown(context: Context, deviceId: Long, name: String, fellWithIt: Int) {
        if (!canNotify(context)) return
        val title = tr("⚠️ \"%1\$s\" dejó de responder", name)
        val text = if (fellWithIt > 0)
            tr("Se desconectó junto con %1\$s equipos más: probablemente se desenchufó, se apagó o se cortó su cable.", fellWithIt)
        else tr("Revisa si está enchufado y encendido, y si su cable sigue bien conectado.")
        val n = NotificationCompat.Builder(context, CHANNEL_INFRA)
            .setSmallIcon(R.drawable.ic_stat_xyntra)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openApp(context, "equipos_red", 6))
            .setAutoCancel(true)
            .build()
        post(context, ID_INFRA_BASE + (deviceId % 1000).toInt(), n)
    }

    /** El equipo de red vigilado volvió a responder. */
    fun notifyInfraBack(context: Context, deviceId: Long, name: String, minutesDown: Long) {
        if (!canNotify(context)) return
        val text = tr("Estuvo caído unos %1\$s minutos.", minutesDown.coerceAtLeast(1))
        val n = NotificationCompat.Builder(context, CHANNEL_INFRA)
            .setSmallIcon(R.drawable.ic_stat_xyntra)
            .setContentTitle(tr("\"%1\$s\" volvió a funcionar", name))
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openApp(context, "equipos_red", 7))
            .setAutoCancel(true)
            .build()
        post(context, ID_INFRA_BASE + (deviceId % 1000).toInt(), n)
    }

    /** El ahorro de batería frena la vigilancia: aviso silencioso con "Arreglarlo" e "Ignorar". */
    fun notifyBatteryBlocking(context: Context, restricted: Boolean) {
        if (!canNotify(context)) return
        val text = if (restricted) tr("Tu teléfono no deja que XYNTRA trabaje en segundo plano. Por eso no podemos avisarte cuando se conecte un equipo nuevo.")
        else tr("Hace varias horas que tu teléfono no deja correr la revisión automática para ahorrar batería. Por eso quizá no te avisemos cuando se conecte un equipo nuevo.")
        val fix = PendingIntent.getActivity(
            context, 10,
            BatteryGuard.batterySettingsIntent(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val ignore = PendingIntent.getBroadcast(
            context, 11,
            Intent(context, BatteryIgnoreReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_BATTERY)
            .setSmallIcon(R.drawable.ic_stat_xyntra)
            .setContentTitle(tr("La batería está frenando la vigilancia"))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(fix)
            .addAction(0, tr("Arreglarlo"), fix)
            .addAction(0, tr("Ignorar"), ignore)
            .setAutoCancel(true)
            .build()
        post(context, ID_BATTERY, n)
    }

    /** Resumen semanal de la red: aviso silencioso, sin sonido. */
    fun notifyWeeklySummary(context: Context, text: String) {
        if (!canNotify(context)) return
        val n = NotificationCompat.Builder(context, CHANNEL_WEEKLY)
            .setSmallIcon(R.drawable.ic_stat_xyntra)
            .setContentTitle(tr("Tu semana en el WiFi"))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openApp(context, "red", 9))
            .setAutoCancel(true)
            .build()
        post(context, ID_WEEKLY, n)
    }

    /** Notificación de prueba, para comprobar que los avisos llegan. */
    fun notifyTest(context: Context) {
        if (!canNotify(context)) return
        val text = tr("Así te avisaremos si se conecta un equipo que no conoces.")
        val n = NotificationCompat.Builder(context, CHANNEL_INTRUDERS)
            .setSmallIcon(R.drawable.ic_stat_xyntra)
            .setContentTitle(tr("Las notificaciones funcionan"))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openApp(context, "red", 4))
            .setAutoCancel(true)
            .build()
        post(context, ID_TEST, n)
    }

    /** ¿Puede la app mostrar notificaciones? (Android 13+ pide permiso). */
    fun canNotify(context: Context): Boolean {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * Equipos desconocidos: nuevos ([returning] = false) o que volvieron a conectarse.
     * Cerrada muestra el equipo; abierta, uno por línea con su IP y el consejo aparte.
     */
    fun notifyNewDevices(context: Context, devices: List<Device>, networkName: String?, returning: Boolean = false) {
        if (devices.isEmpty() || !canNotify(context)) return
        val title = when {
            returning && devices.size == 1 -> tr("Volvió a conectarse un equipo desconocido")
            returning -> tr("Volvieron a conectarse %1\$s equipos desconocidos", devices.size)
            devices.size == 1 -> tr("Se conectó un equipo desconocido")
            else -> tr("Se conectaron %1\$s equipos desconocidos", devices.size)
        }
        val short = if (devices.size == 1) "${devices[0].displayName} · ${devices[0].ip}"
        else devices.take(3).joinToString(", ") { it.displayName }
        val lines = devices.take(6).map { "• ${it.displayName} · ${it.ip}" } +
            (if (devices.size > 6) listOf(tr("y %1\$s más", devices.size - 6)) else emptyList())
        val big = lines.joinToString("\n") + "\n\n" + tr("¿No lo reconoces? Revisa quién tiene tu clave WiFi o cámbiala.")
        val n = NotificationCompat.Builder(context, CHANNEL_INTRUDERS)
            .setSmallIcon(R.drawable.ic_stat_xyntra)
            .setContentTitle(title)
            .setContentText(short)
            .setSubText(networkName)
            .setStyle(NotificationCompat.BigTextStyle().setBigContentTitle(title).bigText(big))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openApp(context, "dispositivos", if (returning) 5 else 0))
            .setAutoCancel(true)
            .build()
        post(context, if (returning) ID_UNKNOWN_BACK else ID_INTRUDERS, n)
    }

    @SuppressLint("MissingPermission")
    fun notifyDeviceAlert(context: Context, deviceId: Long, title: String, text: String) {
        if (!canNotify(context)) return
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_ROUTE, "dispositivo/$deviceId")
        }
        val pi = PendingIntent.getActivity(
            // Código propio (10.000 + equipo): los equipos 1 a 9 chocaban con otras notificaciones
            context, DEVICE_ALERT_REQUEST_BASE + (deviceId % 1_000_000).toInt(), open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_DEVICE_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_xyntra)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(ID_DEVICE_ALERT_BASE + (deviceId % 1000).toInt(), n)
        } catch (_: SecurityException) {
            // El usuario quitó el permiso justo ahora: no hacemos nada.
        }
    }
}

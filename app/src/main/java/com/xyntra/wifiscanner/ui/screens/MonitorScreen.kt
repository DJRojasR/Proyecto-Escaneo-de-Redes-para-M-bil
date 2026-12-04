package com.xyntra.wifiscanner.ui.screens

import com.xyntra.wifiscanner.i18n.tr
import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xyntra.wifiscanner.XyntraApp
import com.xyntra.wifiscanner.data.AppSettings
import com.xyntra.wifiscanner.data.MonitorSettings
import com.xyntra.wifiscanner.monitor.MonitorScheduler
import com.xyntra.wifiscanner.monitor.Notifier
import com.xyntra.wifiscanner.net.NetworkInfoProvider
import com.xyntra.wifiscanner.ui.ScreenScaffold
import com.xyntra.wifiscanner.ui.components.LockedCard
import com.xyntra.wifiscanner.ui.components.SectionTitle
import com.xyntra.wifiscanner.ui.components.rememberIsPremium
import com.xyntra.wifiscanner.ui.components.rememberIsRealPremium
import com.xyntra.wifiscanner.ui.components.ProTag
import com.xyntra.wifiscanner.ui.components.ProFeatureDialog
import com.xyntra.wifiscanner.ui.theme.StatusColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Vigilancia de la red: escaneo automático, alerta de intrusos y escaneo diario (RF-24 a RF-26). */
@Composable
fun MonitorScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as XyntraApp
    val isPremium = rememberIsPremium()
    // Las funciones Pro solo se activan con Premium pagado (no con el video)
    val realPremium = rememberIsRealPremium()
    val m by app.settings.monitor.collectAsStateWithLifecycle()

    var currentKey by remember { mutableStateOf<String?>(null) }
    var currentName by remember { mutableStateOf<String?>(null) }
    var watchedName by remember { mutableStateOf<String?>(null) }
    var canNotify by remember { mutableStateOf(Notifier.canNotify(context)) }

    LaunchedEffect(m.networkKey) {
        withContext(Dispatchers.IO) {
            val net = NetworkInfoProvider.current(app)
            currentKey = net?.key
            currentName = net?.let { app.repository.network(it.key)?.displayName ?: tr("Red %1\$s", it.scanSubnet.cidr) }
            watchedName = m.networkKey?.let { k -> app.repository.network(k)?.displayName }
        }
    }

    fun save(new: MonitorSettings) {
        app.settings.setMonitor(new)
        MonitorScheduler.apply(app, new, reschedule = true)
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        canNotify = granted && Notifier.canNotify(context)
    }

    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifier.canNotify(context)) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /** Activa algo de la vigilancia: si aún no hay red elegida, se vigila la actual. */
    fun enable(transform: (MonitorSettings) -> MonitorSettings) {
        val base = if (m.networkKey == null) m.copy(networkKey = currentKey) else m
        save(transform(base))
        if (base.notifyIntruders) ensureNotificationPermission()
    }

    ScreenScaffold(title = tr("Vigilancia de la red"), onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                tr("XYNTRA puede revisar tu red sola, aunque no abras la app, y avisarte si se conecta alguien que no conoces."),
                style = MaterialTheme.typography.bodyMedium,
            )

            BatteryWarningCard()

            // ---------- Red vigilada
            Card(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Wifi, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Red vigilada"), style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        when {
                            m.networkKey == null -> tr("Aún ninguna. Al activar la vigilancia usaremos la red a la que estás conectado.")
                            m.networkKey == currentKey -> tr("%1\$s (estás conectado a ella)", watchedName ?: currentName ?: tr("Tu red"))
                            else -> tr("%1\$s. Ahora estás en otra red: los escaneos automáticos esperarán a que vuelvas a ella.", watchedName ?: tr("Otra red"))
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (currentKey != null && m.networkKey != null && m.networkKey != currentKey) {
                        Button(onClick = { save(m.copy(networkKey = currentKey)) }) {
                            Text(tr("Vigilar la red actual") + (currentName?.let { " ($it)" } ?: ""))
                        }
                    }
                    if (currentKey == null && m.networkKey == null) {
                        Text(
                            tr("Conéctate a tu WiFi para elegir la red que quieres vigilar."),
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusColors.warn,
                        )
                    }
                }
            }

            // ---------- Escaneo automático
            SectionTitle(tr("Escaneo automático"))
            ListItem(
                headlineContent = { Text(tr("Revisar mi red automáticamente")) },
                supportingContent = { Text(tr("Cada %1\$s minutos, solo cuando estás conectado a la red vigilada.", m.intervalMinutes)) },
                trailingContent = {
                    Switch(
                        checked = m.autoEnabled,
                        enabled = m.networkKey != null || currentKey != null,
                        onCheckedChange = { on -> if (on) enable { it.copy(autoEnabled = true) } else save(m.copy(autoEnabled = false)) },
                    )
                },
            )
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppSettings.INTERVALS.forEach { min ->
                    FilterChip(
                        selected = m.intervalMinutes == min,
                        onClick = { save(m.copy(intervalMinutes = min)) },
                        label = { Text(if (min == 60) tr("1 hora") else "$min min") },
                    )
                }
            }

            // ---------- Escaneo programado
            SectionTitle(tr("Escaneo diario"))
            ListItem(
                modifier = Modifier.clickable {
                    TimePickerDialog(context, { _, h, min ->
                        save(m.copy(dailyHour = h, dailyMinute = min))
                    }, m.dailyHour, m.dailyMinute, true).show()
                },
                headlineContent = { Text(tr("Escanear todos los días a las %02d:%02d").format(m.dailyHour, m.dailyMinute)) },
                supportingContent = { Text(tr("Toca para cambiar la hora. Útil para revisar la red de noche, cuando todos duermen.")) },
                trailingContent = {
                    Switch(
                        checked = m.dailyEnabled,
                        enabled = m.networkKey != null || currentKey != null,
                        onCheckedChange = { on -> if (on) enable { it.copy(dailyEnabled = true) } else save(m.copy(dailyEnabled = false)) },
                    )
                },
            )

            // ---------- Alertas
            SectionTitle(tr("Alerta de intrusos"))
            ListItem(
                headlineContent = { Text(tr("Avisarme si se conecta un equipo desconocido")) },
                supportingContent = {
                    Text(
                        if (m.notifyIntruders && !canNotify)
                            tr("Las notificaciones están desactivadas. Toca el interruptor de nuevo o actívalas en los ajustes del teléfono.")
                        else tr("Recibirás una notificación con el nombre y la IP del equipo nuevo."),
                    )
                },
                trailingContent = {
                    Switch(
                        checked = m.notifyIntruders,
                        onCheckedChange = { on ->
                            save(m.copy(notifyIntruders = on))
                            if (on) ensureNotificationPermission()
                        },
                    )
                },
            )
            ListItem(
                headlineContent = { Text(tr("Avisarme también cuando vuelve un desconocido")) },
                supportingContent = {
                    Text(tr("Si un equipo que no marcaste como conocido se desconecta y después vuelve, también te avisamos."))
                },
                trailingContent = {
                    Switch(
                        checked = m.notifyIntruders && m.notifyUnknownBack,
                        enabled = m.notifyIntruders,
                        onCheckedChange = { on -> save(m.copy(notifyUnknownBack = on)) },
                    )
                },
            )
            ListItem(
                headlineContent = { Text(tr("Avisarme en cada revisión")) },
                supportingContent = {
                    Text(tr("Un aviso silencioso con el resumen: cuántos equipos hay y si apareció alguno nuevo. Sirve para saber que la vigilancia está funcionando."))
                },
                trailingContent = {
                    Switch(
                        checked = m.notifyEachScan,
                        onCheckedChange = { on ->
                            save(m.copy(notifyEachScan = on))
                            if (on) ensureNotificationPermission()
                        },
                    )
                },
            )

            // ---------- Pro: caídas de Internet
            var proInfo by remember { mutableStateOf(false) }
            ListItem(
                modifier = if (realPremium) Modifier else Modifier.clickable { proInfo = true },
                headlineContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("Avisarme si se cae el Internet"))
                        if (!realPremium) {
                            Spacer(Modifier.width(8.dp))
                            ProTag()
                        }
                    }
                },
                supportingContent = {
                    Text(tr("En cada revisión comprobamos si hay salida a Internet. Te avisamos cuando se cae y cuando vuelve, con cuánto tiempo estuvo caído."))
                },
                trailingContent = {
                    Switch(
                        checked = realPremium && m.notifyInternetDown,
                        onCheckedChange = { on ->
                            if (!realPremium) proInfo = true
                            else {
                                save(m.copy(notifyInternetDown = on))
                                if (on) ensureNotificationPermission()
                            }
                        },
                    )
                },
            )
            if (proInfo) {
                ProFeatureDialog(
                    title = tr("Aviso de caídas de Internet"),
                    text = tr("XYNTRA revisa tu Internet en segundo plano y te avisa al instante cuando se cae y cuando vuelve."),
                    onDismiss = { proInfo = false },
                )
            }

            // ---------- Comprobar que todo funciona
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    lastAutoText(app.settings.lastAutoScanAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                androidx.compose.material3.OutlinedButton(onClick = {
                    if (Notifier.canNotify(context)) Notifier.notifyTest(context) else ensureNotificationPermission()
                }) { Text(tr("Probar aviso")) }
            }

            Text(
                tr("Para ahorrar batería, Android puede retrasar un poco los escaneos automáticos y no los hace con la batería baja. Cada escaneo dura unos segundos y usa muy pocos datos (todo queda dentro de tu red)."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

/** "Última revisión automática: hoy 18:30" (o que todavía no corrió ninguna). */
private fun lastAutoText(at: Long): String {
    if (at <= 0L) return tr("Todavía no hubo una revisión automática.")
    val fmt = java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault())
    return tr("Última revisión automática: %1\$s", fmt.format(java.util.Date(at)))
}

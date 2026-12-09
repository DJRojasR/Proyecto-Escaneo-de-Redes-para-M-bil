package com.xyntra.wifiscanner.ui.screens

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.xyntra.wifiscanner.XyntraApp
import com.xyntra.wifiscanner.data.Device
import com.xyntra.wifiscanner.i18n.tr
import com.xyntra.wifiscanner.monitor.InfraWatch
import com.xyntra.wifiscanner.net.NetworkInfoProvider
import com.xyntra.wifiscanner.ui.MainViewModel
import com.xyntra.wifiscanner.ui.Presence
import com.xyntra.wifiscanner.ui.ScreenScaffold
import com.xyntra.wifiscanner.ui.components.DeviceAvatar
import com.xyntra.wifiscanner.ui.components.ProTag
import com.xyntra.wifiscanner.ui.components.SectionTitle
import com.xyntra.wifiscanner.ui.components.rememberIsRealPremium
import com.xyntra.wifiscanner.ui.theme.StatusColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ============================================================ Mis equipos de red (Premium)

/** Un equipo vigilado y cómo está ahora. */
data class InfraRow(val device: Device, val online: Boolean, val downSince: Long)

data class InfraState(
    val loading: Boolean = true,
    val noWifi: Boolean = false,
    val watched: List<InfraRow> = emptyList(),
    /** Equipos que parecen router, AP o repetidor y todavía no se vigilan. */
    val suggested: List<Device> = emptyList(),
    /** El resto de la red, por si el AP no se detectó solo. */
    val others: List<Device> = emptyList(),
    val latestScanId: Long? = null,
)

class InfraViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as XyntraApp
    private val _state = MutableStateFlow(InfraState())
    val state: StateFlow<InfraState> = _state.asStateFlow()

    fun load() {
        viewModelScope.launch {
            val net = withContext(Dispatchers.IO) { NetworkInfoProvider.current(app) }
            if (net == null || !net.isWifi) {
                _state.update { it.copy(loading = false, noWifi = true) }
                return@launch
            }
            val (devices, scanId) = withContext(Dispatchers.IO) {
                app.repository.devices(net.key) to app.repository.latestScan(net.key)?.id
            }
            val ids = InfraWatch.watched(app)
            val dismissed = InfraWatch.dismissed(app)
            val watched = devices.filter { it.id in ids }
                .map { InfraRow(it, it.lastScanId == scanId, InfraWatch.downSince(app, it.id)) }
                // Los caídos primero: es lo que hay que ver
                .sortedWith(compareBy<InfraRow> { it.online }.thenBy { it.device.displayName.lowercase() })
            val suggested = devices.filter { it.id !in ids && it.id !in dismissed && InfraWatch.looksLikeInfra(it) }
            val others = devices
                .filter { it.id !in ids && it !in suggested && !it.isSelf }
                .sortedBy { it.displayName.lowercase() }
            _state.value = InfraState(
                loading = false, watched = watched, suggested = suggested, others = others, latestScanId = scanId,
            )
        }
    }

    fun watch(d: Device, on: Boolean) {
        val down = d.lastScanId != _state.value.latestScanId
        InfraWatch.setWatched(app, d.id, on, currentlyDown = down, lastSeen = d.lastSeen)
        load()
    }

    fun dismiss(d: Device) {
        InfraWatch.dismiss(app, d.id)
        load()
    }

    fun rename(d: Device, name: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { app.repository.updateAlias(d.id, name) }
            load()
        }
    }
}

@Composable
fun InfraScreen(
    vm: InfraViewModel,
    mainVm: MainViewModel,
    onOpenDevice: (Long) -> Unit,
    onOpenMonitor: () -> Unit,
    onBack: () -> Unit,
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val home by mainVm.home.collectAsStateWithLifecycle()
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as XyntraApp
    val monitor by app.settings.monitor.collectAsStateWithLifecycle()
    val realPremium = rememberIsRealPremium()
    var renaming by remember { mutableStateOf<Device?>(null) }
    var showOthers by remember { mutableStateOf(false) }
    // Se recarga al entrar y cada vez que termina un escaneo
    LaunchedEffect(home.scanning) { if (!home.scanning) vm.load() }

    ScreenScaffold(
        title = tr("Mis equipos de red"),
        onBack = onBack,
        actions = {
            IconButton(onClick = mainVm::startScan, enabled = !home.scanning) {
                Icon(Icons.Outlined.Refresh, contentDescription = tr("Revisar ahora"))
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                tr("Vigila tu router, tus APs y repetidores. Si uno se apaga, se desenchufa o se corta su cable, te avisamos aunque no abras la app."),
                style = MaterialTheme.typography.bodyMedium,
            )
            when {
                s.loading -> {
                    Text(tr("Cargando…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    return@Column
                }
                s.noWifi -> {
                    Text(tr("Conéctate a tu WiFi para ver los equipos de tu red."))
                    return@Column
                }
            }

            // Avisos automáticos: necesitan Premium y la vigilancia encendida
            if (!realPremium) {
                InfoNote(
                    tr("Los avisos automáticos vienen con Premium. Ahora puedes ver el estado de tus equipos y elegir cuáles vigilar."),
                    pro = true,
                )
            } else if (!monitor.autoEnabled) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            tr("Para avisarte aunque no abras la app, enciende la revisión automática en Vigilancia."),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(onClick = onOpenMonitor) { Text(tr("Activar la vigilancia")) }
                    }
                }
            }

            OutlinedButton(onClick = mainVm::startScan, enabled = !home.scanning, modifier = Modifier.fillMaxWidth()) {
                Text(if (home.scanning) tr("Revisando…") else tr("Revisar ahora"))
            }

            // ---------- Vigilados
            SectionTitle(tr("Vigilados (%1\$s)", s.watched.size))
            if (s.watched.isEmpty()) {
                Text(
                    tr("Todavía no vigilas ningún equipo. Elige abajo tu router y tus APs."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            s.watched.forEach { row ->
                InfraCard(
                    device = row.device,
                    online = row.online,
                    status = if (row.online) tr("Funcionando")
                    else tr("Caído desde %1\$s", whenText(row.downSince.takeIf { it > 0L } ?: row.device.lastSeen)),
                    onClick = { onOpenDevice(row.device.id) },
                    trailing = {
                        IconButton(onClick = { renaming = row.device }) {
                            Icon(Icons.Outlined.Edit, contentDescription = tr("Cambiar nombre"))
                        }
                        IconButton(onClick = { vm.watch(row.device, false) }) {
                            Icon(Icons.Outlined.Close, contentDescription = tr("Dejar de vigilar"))
                        }
                    },
                )
            }

            // ---------- Sugeridos
            if (s.suggested.isNotEmpty()) {
                SectionTitle(tr("¿Son equipos de red de tu casa?"))
                s.suggested.forEach { d ->
                    InfraCard(
                        device = d,
                        online = d.lastScanId == s.latestScanId,
                        status = listOfNotNull(d.ip, d.shownVendor).joinToString(" · "),
                        onClick = { onOpenDevice(d.id) },
                        trailing = {
                            TextButton(onClick = { vm.watch(d, true) }) { Text(tr("Vigilar")) }
                            TextButton(onClick = { vm.dismiss(d) }) { Text(tr("No es")) }
                        },
                    )
                }
            }

            // ---------- Cualquier otro equipo (por si el AP no se reconoció solo)
            if (s.others.isNotEmpty()) {
                TextButton(onClick = { showOthers = !showOthers }) {
                    Text(if (showOthers) tr("Ocultar la lista") else tr("Elegir otro equipo de la red"))
                }
                if (showOthers) {
                    s.others.forEach { d ->
                        InfraCard(
                            device = d,
                            online = d.lastScanId == s.latestScanId,
                            status = d.ip,
                            onClick = { onOpenDevice(d.id) },
                            trailing = { TextButton(onClick = { vm.watch(d, true) }) { Text(tr("Vigilar")) } },
                        )
                    }
                }
            }
        }
    }

    renaming?.let { d ->
        var name by remember(d.id) { mutableStateOf(d.alias ?: "") }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(tr("Nombre del equipo")) },
            text = {
                Column {
                    Text(
                        tr("Por ejemplo: \"AP primer piso\" o \"Repetidor cocina\"."),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.rename(d, name); renaming = null }) { Text(tr("Guardar")) }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(tr("Cancelar")) } },
        )
    }
}

@Composable
private fun InfraCard(
    device: Device,
    online: Boolean,
    status: String,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (online) MaterialTheme.colorScheme.surfaceContainerLow
            else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
        ),
    ) {
        Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            DeviceAvatar(
                device.type,
                if (online) Presence.ONLINE else Presence.OFFLINE,
                iconKey = device.customIcon,
                size = 40.dp,
                showPresence = true,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(device.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    status,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (online) MaterialTheme.colorScheme.onSurfaceVariant else StatusColors.bad,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            trailing()
        }
    }
}

@Composable
private fun InfoNote(text: String, pro: Boolean) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (pro) {
                ProTag()
                Spacer(Modifier.size(10.dp))
            }
            Text(text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** "18:40" si fue hoy; si no, "04/12 18:40". */
private fun whenText(at: Long): String {
    val now = java.util.Calendar.getInstance()
    val then = java.util.Calendar.getInstance().apply { timeInMillis = at }
    val sameDay = now.get(java.util.Calendar.YEAR) == then.get(java.util.Calendar.YEAR) &&
        now.get(java.util.Calendar.DAY_OF_YEAR) == then.get(java.util.Calendar.DAY_OF_YEAR)
    val fmt = if (sameDay) "HH:mm" else "dd/MM HH:mm"
    return java.text.SimpleDateFormat(fmt, java.util.Locale.getDefault()).format(java.util.Date(at))
}

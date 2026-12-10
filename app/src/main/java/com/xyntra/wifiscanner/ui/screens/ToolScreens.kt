package com.xyntra.wifiscanner.ui.screens

import com.xyntra.wifiscanner.i18n.tr
import androidx.compose.material.icons.outlined.SettingsInputAntenna
import androidx.compose.material.icons.outlined.QrCode2
import com.xyntra.wifiscanner.net.WifiSecurityCheck
import androidx.compose.material.icons.outlined.GppMaybe
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.provider.Settings
import android.content.Intent
import android.Manifest
import com.xyntra.wifiscanner.net.DiagItem
import androidx.compose.material.icons.outlined.WifiLock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.automirrored.outlined.ManageSearch
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Architecture
import com.xyntra.wifiscanner.ui.components.PremiumGold
import com.xyntra.wifiscanner.ui.components.PremiumTag
import com.xyntra.wifiscanner.ui.components.rememberIsPremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xyntra.wifiscanner.knowledge.Glossary
import com.xyntra.wifiscanner.net.DiagStatus
import com.xyntra.wifiscanner.net.InspectionResult
import com.xyntra.wifiscanner.ui.ScreenScaffold
import com.xyntra.wifiscanner.ui.ToolsViewModel
import com.xyntra.wifiscanner.ui.components.RadarStatus
import com.xyntra.wifiscanner.ui.components.CheckList
import com.xyntra.wifiscanner.ui.components.ExplainRow
import com.xyntra.wifiscanner.ui.components.SectionTitle
import com.xyntra.wifiscanner.ui.components.StatusDot
import com.xyntra.wifiscanner.ui.components.diagColor
import com.xyntra.wifiscanner.ui.components.latencyExplanation
import com.xyntra.wifiscanner.ui.theme.StatusColors

// ============================================================== Herramientas

/** Acciones de la pantalla Herramientas. */
/** Arriba de Herramientas: un punto verde y el nombre de la red a la que estás conectado. */
@Composable
private fun ConnectedTo(network: com.xyntra.wifiscanner.net.LocalNetwork?, checked: Boolean) {
    if (network == null && !checked) return
    val (color, text) = when {
        network == null -> com.xyntra.wifiscanner.ui.theme.StatusColors.bad to tr("Sin conexión a una red")
        network.isWifi && !network.ssid.isNullOrBlank() ->
            com.xyntra.wifiscanner.ui.theme.StatusColors.good to tr("Conectado a %1\$s", com.xyntra.wifiscanner.data.friendlyNetworkName(network.ssid))
        network.isWifi -> com.xyntra.wifiscanner.ui.theme.StatusColors.good to tr("Conectado por WiFi")
        else -> com.xyntra.wifiscanner.ui.theme.StatusColors.good to tr("Conectado por cable")
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Box(
            Modifier
                .size(10.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

class ToolsActions(
    val onManual: () -> Unit,
    val onLearn: () -> Unit,
    val onSettings: () -> Unit,
    val onPremium: () -> Unit,
    val onMonitor: () -> Unit,
    val onSecurity: () -> Unit,
    val onLatency: () -> Unit,
    val onNetworks: () -> Unit,
    val onExport: () -> Unit,
    val onSpeed: () -> Unit,
    val onHeatMap: () -> Unit,
    val onWifiSecurity: () -> Unit,
    val onWifiQr: () -> Unit,
    val onIpManager: () -> Unit = {},
    val onNetworkMap: () -> Unit = {},
    val onPlan: () -> Unit = {},
    val onChannels: () -> Unit = {},
)

@Composable
fun ToolsScreen(
    a: ToolsActions,
    network: com.xyntra.wifiscanner.net.LocalNetwork? = null,
    networkChecked: Boolean = false,
) {
    val isPremium = rememberIsPremium()
    ScreenScaffold(title = tr("Herramientas")) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ConnectedTo(network, networkChecked)
            if (!isPremium) {
                Card(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = a.onPremium),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, tint = PremiumGold)
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(tr("XYNTRA Premium"), style = MaterialTheme.typography.titleMedium)
                            Text(
                                tr("Sin anuncios, mapa de red en vivo, foto en el plano de tu casa, aviso de caídas de Internet y más."),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
            // "Analizar una IP" y "Seguridad de tu WiFi" ahora están en Inicio
            ToolSection(
                title = tr("Herramientas gratis"),
                subtitle = null,
                icon = Icons.Outlined.LockOpen,
                color = MaterialTheme.colorScheme.primary,
            )
            ToolCard(
                Icons.Outlined.NetworkCheck, tr("Prueba de velocidad"),
                tr("¿Cuánto Internet te llega de verdad? Mide la bajada, la subida y la latencia en 20 segundos."),
                a.onSpeed,
            )
            ToolCard(
                Icons.Outlined.Security, tr("Revisión de tu red"),
                tr("Un solo análisis: puntaje de seguridad, equipos riesgosos y por qué tu Internet va lento (WiFi, router, proveedor o DNS)."),
                a.onSecurity,
            )
            ToolCard(
                Icons.Outlined.QrCode2, tr("Compartir tu WiFi"),
                tr("Crea un código QR para que tus visitas se conecten con la cámara, sin escribir la contraseña."),
                a.onWifiQr,
            )
            // "IP Manager" se quitó: lo mismo ya está en la pestaña Dispositivos
            ToolCard(
                Icons.Outlined.Wifi, tr("Mis redes"),
                tr("Casa, trabajo… cada red con su propio inventario y nombre."),
                a.onNetworks,
            )
            ToolCard(
                Icons.Outlined.Description, tr("Exportar reporte"),
                tr("Inventario, seguridad e historial en PDF o CSV."),
                a.onExport,
            )

            ToolSection(
                title = tr("Herramientas Premium"),
                subtitle = if (isPremium) tr("Incluidas en tu Premium. ¡Gracias por apoyar la app!") else null,
                icon = Icons.Outlined.WorkspacePremium,
                color = PremiumGold,
            )
            ToolCard(
                Icons.Outlined.AccountTree, tr("Mapa de red"),
                tr("Un diagrama de tu red: el router al centro y cada equipo conectado, en línea o no."),
                a.onNetworkMap, premium = !isPremium,
            )
            ToolCard(
                Icons.Outlined.Architecture, tr("Plano de tu casa"),
                tr("Dibuja paredes y ambientes, coloca el router y tus equipos, y mira la señal sobre tu plano."),
                a.onPlan, premium = !isPremium,
            )
            ToolCard(
                Icons.Outlined.SettingsInputAntenna, tr("Analizador de canales WiFi"),
                tr("Mira las redes de tus vecinos, en qué canal está cada una y cuál le conviene a tu router."),
                a.onChannels, premium = !isPremium,
            )
            ToolCard(
                Icons.AutoMirrored.Outlined.ShowChart, tr("Monitor de latencia"),
                tr("Gráfico en vivo del ping a tu router y a Internet."),
                a.onLatency, premium = !isPremium,
            )
            ToolCard(
                Icons.Outlined.Map, tr("Mapa de calor WiFi"),
                tr("Camina por tu casa midiendo la señal y descubre en colores las zonas muertas, piso por piso."),
                a.onHeatMap, premium = !isPremium,
            )

            ToolSection(
                title = tr("Ajustes"),
                subtitle = null,
                icon = Icons.Outlined.Settings,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // "¿Qué estoy viendo?" ahora está dentro de Ajustes › Ayuda
            ToolCard(
                Icons.Outlined.Settings, tr("Ajustes"),
                tr("Idioma, apariencia, ayuda, privacidad y datos."),
                a.onSettings,
            )
        }
    }
}

/** Subtítulo de sección en Herramientas: separa lo gratis de lo Premium. */
@Composable
private fun ToolSection(title: String, subtitle: String?, icon: ImageVector, color: Color) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = color)
        }
        subtitle?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 28.dp),
            )
        }

    }
}

@Composable
private fun ToolCard(icon: ImageVector, title: String, text: String, onClick: () -> Unit, premium: Boolean = false) {
    com.xyntra.wifiscanner.ui.components.AppCard(onClick = onClick, contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.xyntra.wifiscanner.ui.components.IconBadge(icon, size = 42.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
                    if (premium) {
                        Spacer(Modifier.width(8.dp))
                        PremiumTag()
                    }
                }
                Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
            )
        }
    }
}


/** Tarjeta de un resultado: primero lo que significa, luego qué hacer y el dato técnico. */
@Composable
internal fun DiagItemCard(item: DiagItem) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(diagColor(item.status))
                Spacer(Modifier.width(8.dp))
                Text(item.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(item.value, style = MaterialTheme.typography.labelLarge, color = diagColor(item.status))
            }
            // Primero lo que significa para ti; después qué es y el dato técnico
            item.meaning?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            item.advice?.let {
                Text(tr("Qué hacer: %1\$s", it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            Text(item.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            item.technical?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ============================================================== Escaneo manual

@Composable
fun ManualScanScreen(vm: ToolsViewModel, initialIp: String, onBeforeScan: () -> Unit, onBack: () -> Unit) {
    val s by vm.manual.collectAsStateWithLifecycle()
    var ip by rememberSaveable { mutableStateOf(initialIp.ifBlank { vm.ipPrefix() }) }
    val focus = LocalFocusManager.current

    val start = {
        focus.clearFocus()
        if (vm.validate(ip) == null) onBeforeScan()
        vm.inspect(ip)
    }

    ScreenScaffold(title = tr("Analizar una IP"), onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
        ) {
            Text(
                tr("Escribe una dirección de tu red. La revisaremos a fondo: si responde, cuánto tarda, cómo se llama y qué puertos tiene abiertos."),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = ip,
                onValueChange = {
                    ip = it.filter { c -> c.isDigit() || c == '.' }.take(15)
                    vm.clearError()
                },
                label = { Text(tr("Dirección IP")) },
                placeholder = { Text("192.168.1.10") },
                singleLine = true,
                isError = s.error != null,
                supportingText = { s.error?.let { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { start() }),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            if (s.running) {
                LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = vm::cancelInspect) { Text(tr("Detener")) }
            } else {
                Button(onClick = start, modifier = Modifier.fillMaxWidth()) { Text(tr("Analizar")) }
            }
            if (s.checks.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Text(
                            if (s.running) tr("Analizando %1\$s…", s.result?.ip ?: ip.trim()) else tr("Lo que revisamos"),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                        CheckList(s.checks)
                    }
                }
            }
            s.result?.let { InspectionView(it) }
        }
    }
}

@Composable
private fun InspectionView(r: InspectionResult) {
    Spacer(Modifier.height(16.dp))
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (r.alive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(if (r.alive) StatusColors.good else StatusColors.idle)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (r.alive) tr("%1\$s está en uso", r.ip) else tr("%1\$s no respondió", r.ip),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Text(
                if (r.alive) {
                    tr("Hay un equipo encendido en esta dirección.") + (r.bestName?.let { tr(" Se llama \"%1\$s\".", it) } ?: "")
                } else {
                    tr("No respondió a ping, a conexiones ni a consultas de nombre. Puede estar libre, pero también puede haber un equipo apagado, dormido o con firewall. No la uses como IP fija sin revisar tu router.")
                },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
    if (!r.alive) return

    SectionTitle(tr("Respuesta"))
    if (r.pingOk.isNotEmpty()) {
        ExplainRow(
            tr("Tiempo de respuesta (ping)"),
            tr("promedio %1\$s ms · mín %2\$s · máx %3\$s", r.pingAvg, r.pingMin, r.pingMax),
            latencyExplanation(r.pingAvg),
        )
        ExplainRow(
            tr("Pérdida de paquetes"),
            "${r.pingLossPercent}%",
            tr("De 4 mensajes de prueba, cuántos no tuvieron respuesta. 0% es lo ideal. Una pérdida alta indica señal débil o un equipo saturado."),
        )
    } else {
        ExplainRow(
            tr("Ping"),
            tr("Bloqueado"),
            tr("El equipo no responde al ping (muchas PCs con Windows y algunos celulares lo bloquean por seguridad), pero sí lo detectamos por otros métodos."),
        )
    }
    r.mdnsHostname?.let { ExplainRow(tr("Nombre Bonjour"), it, tr("Nombre que el equipo anuncia por mDNS (típico de Apple, Android, Chromecast e impresoras).")) }
    r.netbiosName?.let { ExplainRow(tr("Nombre de Windows"), it, tr("Nombre de equipo que responde por NetBIOS (PCs con Windows o discos NAS).")) }
    r.dnsName?.let { ExplainRow(tr("Nombre según el router"), it, tr("El nombre que el equipo le dio al router al conectarse.")) }

    SectionTitle(tr("Puertos abiertos (%1\$s)", r.openPorts.size))
    if (r.openPorts.isEmpty()) {
        Text(
            tr("No encontramos puertos abiertos de nuestra lista. Significa que este equipo ofrece pocos servicios a la red, lo cual es bueno para la seguridad."),
            style = MaterialTheme.typography.bodyMedium,
        )
    } else {
        r.openPorts.forEach { PortCard(it) }
    }
    Text(
        tr("Análisis completado en %1\$s s.", (r.durationMs + 500) / 1000),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 12.dp),
    )
}

// ============================================================== Diagnóstico (pestaña "Conexión")

/**
 * Diagnóstico de la conexión (señal, router, Internet y DNS). Ya no es una herramienta aparte:
 * es la pestaña "Conexión" de la Revisión de tu red (Premium). [onRun] lanza la revisión completa.
 */
@Composable
fun DiagnosticsContent(vm: ToolsViewModel, onRun: () -> Unit, modifier: Modifier = Modifier) {
    val s by vm.diag.collectAsStateWithLifecycle()
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        Text(
            tr("Revisamos tu conexión paso a paso: la señal WiFi, el router, la salida a Internet y el DNS. Así sabrás dónde está el problema."),
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(12.dp))
        if (s.running) {
            RadarStatus(s.step ?: tr("Probando tu conexión…"), size = 36.dp)
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth())
        } else {
            Button(onClick = onRun, modifier = Modifier.fillMaxWidth()) {
                Text(if (s.items.isEmpty()) tr("Iniciar revisión completa") else tr("Volver a revisar"))
            }
        }
        s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 12.dp)) }

        if (s.items.isNotEmpty()) {
            val problems = s.items.filter { it.status == DiagStatus.BAD || it.status == DiagStatus.WARN }
            Card(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Text(
                    if (problems.isEmpty()) tr("Todo se ve bien. Tu conexión funciona correctamente.")
                    else tr("Revisa: ") + problems.joinToString(", ") { it.title.substringBefore(" (") } +
                        tr(". Abajo te explicamos qué significa y qué puedes hacer."),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(16.dp),
                )
            }
            s.items.forEach { item -> DiagItemCard(item) }
        }
    }
}

// ============================================================== Aprende

@Composable
fun LearnScreen(onBack: () -> Unit) {
    ScreenScaffold(title = tr("¿Qué estoy viendo?"), onBack = onBack) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Toca un tema para ver la explicación completa."), style = MaterialTheme.typography.bodyMedium)
                }
            }
            items(Glossary.entries, key = { it.term }) { e ->
                var open by remember { mutableStateOf(false) }
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { open = !open },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(e.term, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
                        }
                        Text(e.short, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                        if (open) {
                            Text(
                                e.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================== Seguridad de tu WiFi (gratis)

@Composable
fun WifiSecurityScreen(vm: ToolsViewModel, onBack: () -> Unit) {
    val s by vm.wifiSec.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.checkWifiSecurity()
    }
    LaunchedEffect(Unit) { if (s.result == null) vm.checkWifiSecurity() }

    ScreenScaffold(title = tr("Seguridad de tu WiFi"), onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                tr("Revisamos el “candado” de tu WiFi: qué protección usa y si el router tiene atajos peligrosos. Así sabes si alguien podría entrar a tu red sin permiso."),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (s.running) {
                RadarStatus(tr("Revisando tu WiFi…"), size = 36.dp)
            } else {
                Button(onClick = vm::checkWifiSecurity, modifier = Modifier.fillMaxWidth()) {
                    Text(if (s.result == null) tr("Revisar mi WiFi") else tr("Revisar de nuevo"))
                }
            }
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            val r = s.result
            if (r != null && s.items.isNotEmpty()) {
                val (status, text) = WifiSecurityCheck.verdict(s.items)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = diagColor(status).copy(alpha = 0.15f)),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (status == DiagStatus.GOOD) Icons.Outlined.VerifiedUser else Icons.Outlined.GppMaybe,
                                contentDescription = null, tint = diagColor(status),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        }
                        r.ssid?.let {
                            Text(
                                tr("Red: %1\$s", it),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp, start = 34.dp),
                            )
                        }
                    }
                }
                s.items.forEach { DiagItemCard(it) }

                // Explicación del permiso: Android lo pide para ver detalles de redes WiFi
                if (!r.hasLocationPermission) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tr("¿Por qué pide ubicación?"), style = MaterialTheme.typography.titleSmall)
                            Text(
                                tr("Para ver los detalles de las redes WiFi (como el WPS del router), Android exige el permiso de ubicación. XYNTRA no usa, no guarda y no envía tu ubicación."),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Button(onClick = {
                                permLauncher.launch(
                                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                                )
                            }) { Text(tr("Permitir y revisar")) }
                        }
                    }
                } else if (!r.locationOn) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                tr("Activa la ubicación del teléfono para revisar el WPS. Después vuelve y toca «Revisar de nuevo»."),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            OutlinedButton(onClick = {
                                runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
                            }) { Text(tr("Abrir ajustes de ubicación")) }
                        }
                    }
                }
                Text(
                    tr("Consejo: usa una contraseña de al menos 12 caracteres, que no sea tu nombre ni tu teléfono, y cambia también la contraseña para entrar al router."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

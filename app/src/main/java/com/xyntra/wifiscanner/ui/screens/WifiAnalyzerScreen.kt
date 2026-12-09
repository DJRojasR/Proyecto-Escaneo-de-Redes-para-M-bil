package com.xyntra.wifiscanner.ui.screens

import android.Manifest
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.xyntra.wifiscanner.i18n.tr
import com.xyntra.wifiscanner.net.NetworkInfoProvider
import com.xyntra.wifiscanner.net.WifiChannelAnalyzer
import com.xyntra.wifiscanner.net.WifiChannelAnalyzer.AdviceKind
import com.xyntra.wifiscanner.net.WifiChannelAnalyzer.Band
import com.xyntra.wifiscanner.net.WifiSecurityCheck
import com.xyntra.wifiscanner.ui.ScreenScaffold
import com.xyntra.wifiscanner.ui.components.RadarStatus
import com.xyntra.wifiscanner.ui.components.Tag
import com.xyntra.wifiscanner.ui.theme.StatusColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs
import com.xyntra.wifiscanner.ui.components.rememberIsPremium
import com.xyntra.wifiscanner.ui.components.LockedCard

// ============================================================== estado

data class WifiAnalyzerState(
    val running: Boolean = false,
    val result: WifiChannelAnalyzer.Result? = null,
    val hasPermission: Boolean = true,
    val locationOn: Boolean = true,
    val gateway: String? = null,
)

class WifiAnalyzerViewModel(application: Application) : AndroidViewModel(application) {
    private val _state = MutableStateFlow(WifiAnalyzerState())
    val state: StateFlow<WifiAnalyzerState> = _state.asStateFlow()

    fun scan() {
        if (_state.value.running) return
        val app = getApplication<Application>()
        val perm = WifiSecurityCheck.hasLocationPermission(app)
        val loc = WifiSecurityCheck.isLocationOn(app)
        _state.update { it.copy(hasPermission = perm, locationOn = loc) }
        if (!perm || !loc) return
        _state.update { it.copy(running = true) }
        viewModelScope.launch {
            val gw = withContext(Dispatchers.IO) { runCatching { NetworkInfoProvider.current(app)?.gateway }.getOrNull() }
            val r = runCatching { WifiChannelAnalyzer.scan(app) }.getOrNull()
            _state.update { it.copy(running = false, result = r ?: it.result, gateway = gw) }
        }
    }
}

// ============================================================== pantalla

/**
 * Analizador de canales WiFi (gratis): las redes vecinas, en qué canal está cada una y cuál
 * canal le conviene a tu router.
 */
@Composable
fun WifiAnalyzerScreen(vm: WifiAnalyzerViewModel, onBack: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Herramienta Premium (se abre también con el video y sus minutos libres)
    val isPremium = rememberIsPremium()
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.scan() }
    LaunchedEffect(isPremium) { if (isPremium && s.result == null) vm.scan() }
    val r = s.result
    // Banda que se muestra: la de tu WiFi al abrir; luego la que elijas
    var bandName by rememberSaveable { mutableStateOf<String?>(null) }
    val band = r?.bands?.firstOrNull { it.band.name == bandName }
        ?: r?.bands?.firstOrNull { it.band == r.my?.band }
        ?: r?.bands?.firstOrNull()

    ScreenScaffold(
        title = tr("Analizador de canales WiFi"),
        onBack = onBack,
        actions = {
            if (isPremium) IconButton(onClick = vm::scan, enabled = !s.running) {
                Icon(Icons.Outlined.Refresh, contentDescription = tr("Actualizar"))
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                tr("Tu router transmite en un \"canal\". Si muchos vecinos usan el mismo, se estorban y tu WiFi va más lento. Aquí ves qué canal está más libre."),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!isPremium) {
                LockedCard(
                    tr("Analizador de canales WiFi"),
                    tr("Mira las redes de tus vecinos, en qué canal está cada una y cuál le conviene a tu router para que tu WiFi vaya más rápido."),
                )
                return@Column
            }

            // Permisos: Android pide ubicación para ver las redes cercanas
            if (!s.hasPermission) {
                InfoCard(
                    tr("Para ver las redes cercanas, Android exige el permiso de ubicación. XYNTRA no usa, no guarda y no envía tu ubicación."),
                    tr("Permitir y buscar redes"),
                ) {
                    permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
                return@Column
            }
            if (!s.locationOn) {
                InfoCard(
                    tr("Activa la ubicación del teléfono para ver las redes cercanas. Después vuelve y toca actualizar."),
                    tr("Abrir ajustes de ubicación"),
                ) {
                    runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
                }
                return@Column
            }
            if (s.running) RadarStatus(tr("Buscando redes cercanas…"), size = 36.dp)
            if (r == null || band == null) {
                if (!s.running) Text(tr("No encontramos redes. Toca actualizar para buscar de nuevo."), style = MaterialTheme.typography.bodyMedium)
                return@Column
            }

            // ---------- Tu WiFi y la recomendación
            AdviceCard(r, band, s.gateway) { url ->
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            }

            // ---------- Bandas
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                r.bands.forEach { b ->
                    FilterChip(
                        selected = b.band == band.band,
                        onClick = { bandName = b.band.name },
                        label = { Text("${b.band.label} · ${b.networks.size}") },
                    )
                }
            }

            // ---------- Gráfico de canales
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(12.dp)) {
                    Text(tr("Redes por canal"), style = MaterialTheme.typography.titleSmall)
                    Text(
                        tr("Cada montaña es una red: más alta, más fuerte llega. Si se enciman, se estorban."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    ChannelChart(band, Modifier.fillMaxWidth().height(230.dp))
                }
            }

            // ---------- Canales recomendables, de más libre a más ocupado
            if (band.candidates.isNotEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Canales más libres"), style = MaterialTheme.typography.titleSmall)
                        val maxScore = band.candidates.maxOf { it.score }.coerceAtLeast(1f)
                        band.candidates.forEachIndexed { i, c ->
                            CandidateRow(
                                c, maxScore,
                                isBest = i == 0,
                                isMine = r.my?.band == band.band && r.my?.channel == c.channel,
                            )
                        }
                        Text(
                            if (band.band == Band.GHZ_2_4) tr("En 2,4 GHz solo los canales 1, 6 y 11 no se pisan entre sí. Por eso recomendamos solo esos.")
                            else tr("En 5 GHz recomendamos los canales 36 a 48 y 149 a 161: los demás (DFS) pueden cortar el WiFi si hay un radar cerca."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // ---------- Lista de redes
            Text(tr("Redes cercanas (%1\$s)", band.networks.size), style = MaterialTheme.typography.titleSmall)
            band.networks.forEach { n -> NetworkRow(n) }

            Text(
                if (r.throttled) tr("Android permite buscar redes solo unas pocas veces por minuto, así que te mostramos la última búsqueda. Espera un momento y vuelve a actualizar.")
                else tr("Android permite buscar redes solo unas pocas veces por minuto. Si actualizas muy seguido, puede mostrarte la última búsqueda."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InfoCard(text: String, button: String, onClick: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onClick) { Text(button) }
        }
    }
}

/** Tu red, su canal y lo que conviene hacer. */
@Composable
private fun AdviceCard(
    r: WifiChannelAnalyzer.Result,
    band: WifiChannelAnalyzer.BandResult,
    gateway: String?,
    onOpen: (String) -> Unit,
) {
    val my = r.my
    val a = band.advice
    val (color, icon) = when (a.kind) {
        AdviceKind.CHANGE -> StatusColors.warn to Icons.Outlined.SwapHoriz
        AdviceKind.GOOD -> StatusColors.good to Icons.Outlined.CheckCircle
        else -> MaterialTheme.colorScheme.primary to Icons.Outlined.Wifi
    }
    Card(colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.14f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (my != null) {
                Text(
                    tr("Tu WiFi: %1\$s", r.mySsid ?: tr("Red conectada")),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    tr("Canal %1\$s · %2\$s · %3\$s dBm", my.channel, my.band.label, my.level),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = color)
                Spacer(Modifier.width(10.dp))
                Text(
                    when (a.kind) {
                        AdviceKind.CHANGE -> tr("Cambia tu router al canal %1\$s: hay menos interferencia.", a.bestChannel ?: 0)
                        AdviceKind.GOOD -> tr("Tu canal está bien: el canal %1\$s es de los más libres.", a.currentChannel ?: 0)
                        AdviceKind.NOT_CONNECTED -> if (my == null) tr("No estás conectado a un WiFi. Igual puedes ver qué canales están más libres.")
                        else tr("Tu WiFi está en %1\$s. Elige esa banda arriba para ver la recomendación.", my.band.label)
                        AdviceKind.NO_CANDIDATES -> tr("En esta banda los routers eligen el canal solos; no hace falta cambiarlo.")
                    },
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
            }
            if (a.kind == AdviceKind.CHANGE) {
                Text(
                    tr("Ahora compartes el canal %1\$s con %2\$s redes vecinas.", a.currentChannel ?: 0, a.neighborsOnCurrent),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    (gateway?.let { tr("Cómo cambiarlo: entra a tu router escribiendo %1\$s en el navegador", it) }
                        ?: tr("Cómo cambiarlo: entra a la configuración de tu router")) + " " +
                        tr("(el usuario y la contraseña suelen estar en su etiqueta). Busca «Canal» o «Channel» en la sección WiFi o Inalámbrico, elige el canal %1\$s y guarda. El WiFi se cortará unos segundos.", a.bestChannel ?: 0),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (gateway != null) {
                    OutlinedButton(onClick = { onOpen("http://$gateway") }) {
                        Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Abrir configuración del router"))
                    }
                }
            }
            if (r.my5GhzAvailable && band.band == Band.GHZ_2_4) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        tr("Tu router también tiene WiFi de 5 GHz. Cuando estés cerca del router, conéctate a esa red: es más rápida y tiene muchos menos vecinos."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun CandidateRow(c: WifiChannelAnalyzer.ChannelLoad, maxScore: Float, isBest: Boolean, isMine: Boolean) {
    val fraction = (c.score / maxScore).coerceIn(0.03f, 1f)
    val color = when {
        c.score < 0.6f -> StatusColors.good
        c.score < 1.6f -> StatusColors.warn
        else -> StatusColors.bad
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(tr("Canal %1\$s", c.channel), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(84.dp))
        Box(
            Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(Modifier.fillMaxWidth(fraction).height(10.dp).clip(RoundedCornerShape(5.dp)).background(color))
        }
        Spacer(Modifier.width(8.dp))
        when {
            isBest -> Tag(tr("Mejor"), StatusColors.good)
            isMine -> Tag(tr("Tu canal"), MaterialTheme.colorScheme.primary)
            else -> Text(tr("%1\$s redes", c.networks), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun NetworkRow(n: WifiChannelAnalyzer.Network) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (n.isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(networkColor(n)))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    n.ssid ?: tr("Red oculta"),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (n.isMine) FontWeight.Bold else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOf(tr("Canal %1\$s", n.channel), "${n.widthMhz} MHz", n.security).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                if (n.isMine) Tag(tr("Tu red"), MaterialTheme.colorScheme.primary)
                roleLabel(n.role)?.let { (text, color) ->
                    if (n.isMine) Spacer(Modifier.height(4.dp))
                    Tag(text, color)
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text("${n.level} dBm", style = MaterialTheme.typography.labelLarge, color = signalColor(n.level))
                Text(signalLabel(n.level), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Etiqueta de la antena: conectado, mismo router en otra banda, repetidor… */
@Composable
private fun roleLabel(role: WifiChannelAnalyzer.ApRole): Pair<String, Color>? = when (role) {
    WifiChannelAnalyzer.ApRole.CONNECTED -> tr("Conectado aquí") to MaterialTheme.colorScheme.primary
    WifiChannelAnalyzer.ApRole.SAME_ROUTER -> tr("Tu router (otra banda)") to MaterialTheme.colorScheme.secondary
    WifiChannelAnalyzer.ApRole.MY_REPEATER -> tr("Repetidor / mesh") to Color(0xFF00897B)
    WifiChannelAnalyzer.ApRole.MULTI_AP -> tr("Varias antenas") to MaterialTheme.colorScheme.onSurfaceVariant
    WifiChannelAnalyzer.ApRole.EXTENDER_NAME -> tr("Repetidor") to Color(0xFF00897B)
    WifiChannelAnalyzer.ApRole.NONE -> null
}

/** Un color estable por red (el de tu red, siempre el principal). */
@Composable
private fun networkColor(n: WifiChannelAnalyzer.Network): Color =
    if (n.isMine) MaterialTheme.colorScheme.primary else PALETTE[abs(n.bssid.hashCode()) % PALETTE.size]

private val PALETTE = listOf(
    Color(0xFFEF6C00), Color(0xFF8E24AA), Color(0xFF00897B), Color(0xFFD81B60),
    Color(0xFF7CB342), Color(0xFF5E35B1), Color(0xFFF4511E), Color(0xFF039BE5),
    Color(0xFFC0CA33), Color(0xFF6D4C41),
)

/**
 * El gráfico clásico de los analizadores WiFi: el eje horizontal son los canales y cada red es
 * una "montaña" que cubre su ancho; la altura es la fuerza con que llega (dBm).
 */
@Composable
private fun ChannelChart(band: WifiChannelAnalyzer.BandResult, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    val onVar = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val primary = MaterialTheme.colorScheme.primary
    val colors = band.networks.associate { it.bssid to (if (it.isMine) primary else PALETTE[abs(it.bssid.hashCode()) % PALETTE.size]) }
    // Rango de canales que se dibuja
    val (minCh, maxCh, labels) = when (band.band) {
        Band.GHZ_2_4 -> Triple(-1, 15, (1..13).toList())
        Band.GHZ_5 -> {
            val used = band.networks.map { it.channel }
            val lo = minOf(36, used.minOrNull() ?: 36) - 6
            val hi = maxOf(165, used.maxOrNull() ?: 165) + 6
            Triple(lo, hi, listOf(36, 52, 100, 116, 132, 149, 165).filter { it in lo..hi })
        }
        Band.GHZ_6 -> {
            val used = band.networks.map { it.channel }
            val lo = (used.minOrNull() ?: 1) - 8
            val hi = (used.maxOrNull() ?: 93) + 8
            Triple(lo, hi, used.distinct().sorted())
        }
    }
    val labelStyle = TextStyle(color = onVar, fontSize = 10.sp)
    Canvas(modifier) {
        val left = 30.dp.toPx()
        val bottom = size.height - 18.dp.toPx()
        val top = 6.dp.toPx()
        val w = size.width - left
        fun x(ch: Float) = left + (ch - minCh) / (maxCh - minCh) * w
        fun y(dbm: Int) = bottom - ((dbm + 100).coerceIn(0, 70) / 70f) * (bottom - top)

        // Líneas de fuerza (-90, -70, -50, -30 dBm)
        listOf(-90, -70, -50, -30).forEach { d ->
            val yy = y(d)
            drawLine(grid, Offset(left, yy), Offset(size.width, yy), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            val t = measurer.measure("$d", labelStyle)
            drawText(t, topLeft = Offset(0f, yy - t.size.height / 2f))
        }
        // Canales abajo
        labels.forEach { ch ->
            val t = measurer.measure("$ch", labelStyle)
            drawText(t, topLeft = Offset(x(ch.toFloat()) - t.size.width / 2f, bottom + 3.dp.toPx()))
        }
        drawLine(onVar.copy(alpha = 0.6f), Offset(left, bottom), Offset(size.width, bottom), 1.5f)

        // Montañas: de la más débil a la más fuerte (las fuertes quedan encima); la tuya, al final
        val ordered = band.networks.sortedWith(compareBy({ it.isMine }, { it.level }))
        ordered.forEach { n ->
            val center = WifiChannelAnalyzer.channelOf(n.centerMhz).toFloat()
                .takeIf { it > 0 } ?: n.channel.toFloat()
            // El ancho en canales (cada canal son 5 MHz); 2,4 GHz se esparce ~22 MHz
            val halfCh = (if (n.band == Band.GHZ_2_4 && n.widthMhz == 20) 22 else n.widthMhz) / 10f
            val x0 = x(center - halfCh)
            val x1 = x(center + halfCh)
            val peak = y(n.level)
            val c = colors[n.bssid] ?: primary
            val path = Path().apply {
                moveTo(x0, bottom)
                cubicTo(x0 + (x1 - x0) * 0.15f, peak, x0 + (x1 - x0) * 0.25f, peak, (x0 + x1) / 2f, peak)
                cubicTo(x1 - (x1 - x0) * 0.25f, peak, x1 - (x1 - x0) * 0.15f, peak, x1, bottom)
            }
            drawPath(path, c.copy(alpha = if (n.isMine) 0.28f else 0.12f))
            drawPath(path, c, style = Stroke(width = if (n.isMine) 3.dp.toPx() else 1.5.dp.toPx()))
        }
        // Nombres: el tuyo y las 5 redes más fuertes, para que no se amontonen
        val named = (band.networks.filter { it.isMine } + band.networks.filterNot { it.isMine }.take(5)).distinctBy { it.bssid }
        named.forEach { n ->
            val center = WifiChannelAnalyzer.channelOf(n.centerMhz).toFloat().takeIf { it > 0 } ?: n.channel.toFloat()
            val name = (n.ssid ?: tr("Red oculta")).let { if (it.length > 14) it.take(13) + "…" else it }
            val t = measurer.measure(
                name,
                TextStyle(color = colors[n.bssid] ?: primary, fontSize = 10.sp, fontWeight = if (n.isMine) FontWeight.Bold else FontWeight.Normal),
            )
            val px = (x(center) - t.size.width / 2f).coerceIn(left, size.width - t.size.width)
            drawText(t, topLeft = Offset(px, (y(n.level) - t.size.height - 2.dp.toPx()).coerceAtLeast(0f)))
        }
    }
}

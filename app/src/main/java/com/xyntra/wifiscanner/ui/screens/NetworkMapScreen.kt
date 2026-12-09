package com.xyntra.wifiscanner.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import android.content.Context
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xyntra.wifiscanner.i18n.tr
import com.xyntra.wifiscanner.knowledge.DeviceType
import com.xyntra.wifiscanner.ui.DeviceItem
import com.xyntra.wifiscanner.ui.MainViewModel
import com.xyntra.wifiscanner.ui.Presence
import com.xyntra.wifiscanner.ui.ScreenScaffold
import com.xyntra.wifiscanner.ui.components.DeviceAvatar
import com.xyntra.wifiscanner.ui.components.FullscreenButton
import com.xyntra.wifiscanner.ui.components.FullscreenMap
import com.xyntra.wifiscanner.ui.components.LockedCard
import com.xyntra.wifiscanner.ui.components.rememberIsPremium
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material.icons.outlined.Share
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import com.xyntra.wifiscanner.ui.components.rememberIsRealPremium
import com.xyntra.wifiscanner.ui.components.ProTag
import com.xyntra.wifiscanner.ui.components.ProFeatureDialog
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.animateFloat

/** Una posición del diagrama, en fracciones del ancho del lienzo (el alto se calcula). */
private data class MapNode(val item: DeviceItem, val x: Float, val y: Float)

/**
 * Mapa de red (Premium): un diagrama con Internet arriba, el router al centro y cada equipo
 * conectado alrededor. Las líneas continuas son equipos en línea; las punteadas, desconectados.
 * Tocar un equipo abre su detalle; arrastrarlo lo cambia de lugar (se recuerda por red).
 * La posición no indica distancia: es un diagrama de conexiones, no un plano.
 * Se amplía con dos dedos; con un doble toque vuelve a centrarse.
 */
@Composable
fun NetworkMapScreen(vm: MainViewModel, onOpenDevice: (Long) -> Unit, onBack: () -> Unit) {
    val s by vm.home.collectAsStateWithLifecycle()
    val isPremium = rememberIsPremium()
    // Mientras se escanea, cada equipo guardado queda "revisando" y contaría como en línea.
    // El mapa muestra la última revisión terminada y se actualiza recién al terminar, así los
    // equipos no aparecen y desaparecen en cada vuelta (sobre todo en el modo en vivo).
    var stable by remember { mutableStateOf(s.devices) }
    LaunchedEffect(s.devices, s.scanning) {
        // Al terminar, la lista pasa un instante con todos "revisando" antes de recargarse:
        // solo se toma una lista ya resuelta (sin ningún equipo "revisando").
        val settled = !s.scanning && s.devices.none { it.presence == Presence.CHECKING }
        if (settled || stable.isEmpty()) stable = s.devices
    }
    val mapDevices = stable
    // Por defecto, solo los equipos en línea (los desconectados se ven con "Todos")
    var onlyOnline by remember { mutableStateOf(true) }
    val context = LocalContext.current
    // Líneas rectas en ángulo (como un esquema) o diagonales directas; se recuerda
    var straight by remember { mutableStateOf(MapLayoutStore.straightLines(context)) }
    var full by remember { mutableStateOf(false) }

    // ---------- Modo en vivo (Pro): reescanea solo y marca en rojo a los desconocidos que llegan
    val realPremium = rememberIsRealPremium()
    var live by rememberSaveable { mutableStateOf(false) }
    var liveInfo by remember { mutableStateOf(false) }
    var baseline by remember { mutableStateOf<Set<Long>?>(null) }
    var alerts by remember { mutableStateOf<List<DeviceItem>>(emptyList()) }
    LaunchedEffect(live) {
        if (!live) {
            baseline = null
            alerts = emptyList()
            return@LaunchedEffect
        }
        // Todo lo que ya estaba en la lista (conectado o no) no cuenta como "recién llegado":
        // solo avisamos de equipos que aparecen por primera vez.
        baseline = vm.home.value.devices.mapNotNull { it.id }.toSet()
        while (true) {
            if (!vm.home.value.scanning) vm.startScan()
            kotlinx.coroutines.delay(1500)
            while (vm.home.value.scanning) kotlinx.coroutines.delay(1000)
            kotlinx.coroutines.delay(LIVE_PAUSE_MS)
        }
    }
    LaunchedEffect(mapDevices, baseline) {
        val base = baseline ?: return@LaunchedEffect
        val arrived = mapDevices.filter { d ->
            d.id != null && d.id !in base && d.presence != Presence.OFFLINE && !d.trusted && d.type != DeviceType.THIS_PHONE
        }
        if (arrived.isNotEmpty()) alerts = (alerts + arrived).distinctBy { it.id }
    }
    val alertIds = alerts.mapNotNull { it.id }.toSet()
    if (liveInfo) {
        ProFeatureDialog(
            title = tr("Mapa de red en vivo"),
            text = tr("Mientras miras el mapa, se revisa solo cada 30 segundos. Si se conecta un equipo que no conoces, aparece latiendo en rojo y te avisamos."),
            onDismiss = { liveInfo = false },
        )
    }

    ScreenScaffold(title = tr("Mapa de red"), onBack = onBack) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                tr("Así se conectan tus equipos: el router reparte la red a cada uno. Línea verde: equipo que conoces; azul: desconocido. Toca un equipo para ver su detalle o arrástralo para acomodarlo."),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!isPremium) {
                LockedCard(
                    tr("Mapa de red"),
                    tr("Mira en un diagrama cómo se conecta cada equipo a tu router, cuáles están en línea y cuáles no reconoces."),
                )
                return@Column
            }

            val router = mapDevices.firstOrNull { it.type == DeviceType.ROUTER }
            val others = mapDevices
                .filter { it !== router }
                .filter { !onlyOnline || it.presence != Presence.OFFLINE }
            if (mapDevices.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(tr("Todavía no hay equipos en el mapa."), style = MaterialTheme.typography.titleMedium)
                    Text(
                        tr("Escanea tu red y aquí verás el diagrama."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Button(onClick = vm::startScan, enabled = !s.scanning) {
                        Icon(Icons.Outlined.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (s.scanning) tr("Escaneando…") else tr("Escanear red"))
                    }
                }
                return@Column
            }

            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !onlyOnline, onClick = { onlyOnline = false }, label = { Text(tr("Todos · %1\$s", mapDevices.size)) })
                val online = mapDevices.count { it.presence != Presence.OFFLINE }
                FilterChip(selected = onlyOnline, onClick = { onlyOnline = true }, label = { Text(tr("En línea · %1\$s", online)) })
                LinesChip(straight) {
                    straight = !straight
                    MapLayoutStore.setStraightLines(context, straight)
                }
            }

            if (full) {
                // El mapa está en pantalla completa; aquí solo queda el espacio
                Box(Modifier.weight(1f))
                FullscreenMap(
                    onClose = { full = false },
                    bottom = {
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LinesChip(straight) {
                                straight = !straight
                                MapLayoutStore.setStraightLines(context, straight)
                            }
                            Legend()
                        }
                    },
                ) {
                    NetworkDiagram(
                        router = router,
                        devices = others,
                        gateway = s.network?.gateway,
                        netKey = s.network?.key,
                        straight = straight,
                        alertIds = alertIds,
                        fullscreen = true,
                        onToggleFullscreen = { full = false },
                        onOpenDevice = { id -> full = false; onOpenDevice(id) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                NetworkDiagram(
                    router = router,
                    devices = others,
                    gateway = s.network?.gateway,
                    netKey = s.network?.key,
                    straight = straight,
                    alertIds = alertIds,
                    fullscreen = false,
                    onToggleFullscreen = { full = true },
                    onOpenDevice = onOpenDevice,
                    modifier = Modifier.weight(1f),
                )
            }

            // ---------- Modo en vivo (abajo, bien visible) y aviso compacto de recién llegados
            LiveBar(
                live = live,
                checking = live && s.scanning,
                pro = realPremium,
                onToggle = { if (realPremium) live = !live else liveInfo = true },
            )
            if (alerts.isNotEmpty()) {
                LiveAlerts(alerts = alerts, onOpenDevice = onOpenDevice, onDismiss = { alerts = emptyList() })
            }
            Legend()
        }
    }
}

/** Botón grande del modo en vivo, con un punto rojo que late mientras está encendido. */
@Composable
private fun LiveBar(live: Boolean, checking: Boolean, pro: Boolean, onToggle: () -> Unit) {
    val dot = if (live) {
        val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "live")
        t.animateFloat(
            initialValue = 1f, targetValue = 0.25f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                androidx.compose.animation.core.tween(700),
                androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "dot",
        ).value
    } else 1f
    val colors = if (live) androidx.compose.material3.ButtonDefaults.buttonColors(
        containerColor = Color(0xFFE53935), contentColor = Color.White,
    ) else androidx.compose.material3.ButtonDefaults.filledTonalButtonColors()
    androidx.compose.material3.Button(onClick = onToggle, colors = colors, modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier.size(10.dp).clip(CircleShape)
                .background((if (live) Color.White else Color(0xFFE53935)).copy(alpha = dot)),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            when {
                checking -> tr("En vivo · revisando…")
                live -> tr("En vivo · toca para detener")
                else -> tr("Activar modo en vivo")
            },
        )
        if (!pro) {
            Spacer(Modifier.width(8.dp))
            ProTag()
        }
    }
}

/**
 * Aviso de los equipos desconocidos que llegaron en vivo. Compacto aunque sean muchos:
 * una línea con el total y los primeros nombres; "Ver" despliega la lista (con scroll).
 */
@Composable
private fun LiveAlerts(alerts: List<DeviceItem>, onOpenDevice: (Long) -> Unit, onDismiss: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    androidx.compose.material3.Card(
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (alerts.size == 1) tr("Se conectó un equipo desconocido")
                        else tr("Se conectaron %1\$s equipos desconocidos", alerts.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    if (!open) {
                        Text(
                            alerts.take(2).joinToString(", ") { it.title } +
                                if (alerts.size > 2) tr(" y %1\$s más", alerts.size - 2) else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                }
                androidx.compose.material3.TextButton(onClick = { open = !open }) { Text(if (open) tr("Ocultar") else tr("Ver")) }
                androidx.compose.material3.TextButton(onClick = onDismiss) { Text(tr("Listo")) }
            }
            if (open) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 180.dp).verticalScroll(rememberScrollState()),
                ) {
                    alerts.forEach { d ->
                        Text(
                            "• ${d.title} · ${d.ip}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = d.id != null) { d.id?.let(onOpenDevice) }
                                .padding(vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NetworkDiagram(
    router: DeviceItem?,
    devices: List<DeviceItem>,
    gateway: String?,
    netKey: String?,
    straight: Boolean,
    fullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onOpenDevice: (Long) -> Unit,
    modifier: Modifier = Modifier,
    alertIds: Set<Long> = emptySet(),
) {
    // Lugares que el usuario eligió arrastrando, en fracciones del lienzo (0..1), por red
    val context = LocalContext.current
    val layout = remember(netKey) { MapLayoutStore(context, netKey) }
    val custom = remember(netKey) { mutableStateMapOf<Long, Offset>().apply { putAll(layout.load()) } }
    // Cómo estaban antes de cada arrastre: para retroceder y volver a avanzar
    val history = remember(netKey) { mutableStateListOf<Map<Long, Offset>>() }
    val future = remember(netKey) { mutableStateListOf<Map<Long, Offset>>() }
    fun snapshot() {
        history += custom.toMap()
        if (history.size > 40) history.removeAt(0)
        future.clear()
    }
    fun restore(to: Map<Long, Offset>) {
        custom.clear()
        custom.putAll(to)
        layout.replaceAll(to)
    }
    fun undoMove() {
        val prev = history.removeLastOrNull() ?: return
        future += custom.toMap()
        restore(prev)
    }
    fun redoMove() {
        val next = future.removeLastOrNull() ?: return
        history += custom.toMap()
        restore(next)
    }

    // Zoom: negativo = "que entre todo" (se calcula según cuántos equipos haya)
    var userScale by remember(netKey) { mutableFloatStateOf(-1f) }
    var fitScale by remember { mutableFloatStateOf(1f) }
    val scale = if (userScale > 0f) userScale else fitScale
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transform = rememberTransformableState { zoomChange, panChange, _ ->
        userScale = (scale * zoomChange).coerceIn(MIN_SCALE, MAX_SCALE)
        offset += panChange
    }
    val cs = MaterialTheme.colorScheme

    // Reloj para el pulso que viaja por las líneas (solo redibuja las líneas, no toda la pantalla)
    val frameMs by produceState(0L) { while (true) withFrameMillis { value = it } }

    // ---------- Compartir imagen del mapa
    val scope = rememberCoroutineScope()
    val mapLayer = rememberGraphicsLayer()
    val bgArgb = cs.surface.toArgb()
    val inkArgb = cs.onSurfaceVariant.toArgb()
    var sharing by remember { mutableStateOf(false) }
    fun shareMap() {
        if (sharing) return
        sharing = true
        scope.launch {
            try {
                // Primero se centra todo el diagrama para que salga completo
                userScale = -1f
                offset = Offset.Zero
                kotlinx.coroutines.delay(300)
                val img = runCatching { mapLayer.toImageBitmap() }.getOrNull() ?: return@launch
                val uri = withContext(Dispatchers.IO) {
                    val src = img.asAndroidBitmap().copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                    val out = android.graphics.Bitmap.createBitmap(src.width, src.height, android.graphics.Bitmap.Config.ARGB_8888)
                    val c = android.graphics.Canvas(out)
                    c.drawColor(bgArgb)
                    c.drawBitmap(src, 0f, 0f, null)
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = inkArgb
                        textSize = (src.width * 0.032f).coerceAtLeast(24f)
                    }
                    c.drawText("XYNTRA · " + tr("Mapa de red"), paint.textSize, out.height - paint.textSize, paint)
                    val dir = java.io.File(context.cacheDir, "shared").apply { mkdirs() }
                    val file = java.io.File(dir, "mapa_de_red.png")
                    file.outputStream().use { out.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                    androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(android.content.Intent.createChooser(send, tr("Compartir mapa")))
            } finally {
                sharing = false
            }
        }
    }

    // Más cerca del router = responde más rápido. Este teléfono primero; los desconectados, al final
    val ordered = remember(devices) {
        val (online, offline) = devices.partition { it.presence != Presence.OFFLINE }
        online.sortedWith(
            compareBy<DeviceItem> { if (it.type == DeviceType.THIS_PHONE) 0 else 1 }
                .thenBy { it.latencyMs ?: Long.MAX_VALUE }
                .thenBy { it.title.lowercase() },
        ) + offline.sortedWith(compareByDescending<DeviceItem> { it.lastSeen ?: 0L }.thenBy { it.title.lowercase() })
    }
    val onlineCount = ordered.count { it.presence != Presence.OFFLINE }

    // Sin marco: el mapa usa todo el espacio (solo se recorta para no tapar lo de abajo)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .clipToBounds()
            .transformable(transform)
            // Doble toque: vuelve a centrar el mapa con todo a la vista (acercar y alejar: con dos dedos)
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { userScale = -1f; offset = Offset.Zero })
            },
    ) {
        val w = maxWidth
        val h = maxHeight
        val density = LocalDensity.current
        val wPx = with(density) { w.toPx() }
        val hPx = with(density) { h.toPx() }
        val node: Dp = 46.dp
        val nodePx = with(density) { node.toPx() }

        // Anillos alrededor del router: los que responden más rápido, en los anillos de adentro;
        // los desconectados, en anillos aparte más afuera
        val center = Offset(wPx / 2f, hPx / 2f)
        val ring = remember(ordered, wPx, hPx) { ringLayout(onlineCount, ordered.size - onlineCount, center, nodePx) }
        val auto = ring.positions
        // Zoom inicial para que entre todo el diagrama
        val fit = ((minOf(wPx, hPx) / 2f - nodePx) / (ring.outerR + nodePx * 0.6f)).coerceIn(MIN_SCALE, 1f)
        SideEffect { fitScale = fit }
        fun placed(id: Long?, fallback: Offset): Offset =
            id?.let { custom[it] }?.let { Offset(it.x * wPx, it.y * hPx) } ?: fallback
        val routerAt = placed(router?.id, center)
        val positions = ordered.mapIndexed { i, d -> placed(d.id, auto[i]) }
        /** Mueve un equipo [delta] píxeles. Puede ir bastante más allá de lo que se ve; alejas y lo encuentras. */
        fun move(id: Long, from: Offset, delta: Offset) {
            val nx = ((from.x + delta.x) / wPx).coerceIn(-DRAG_LIMIT, 1f + DRAG_LIMIT)
            val ny = ((from.y + delta.y) / hPx).coerceIn(-DRAG_LIMIT, 1f + DRAG_LIMIT)
            custom[id] = Offset(nx, ny)
        }

        // Todo lo que sale en la imagen compartida: cuadrícula + diagrama (sin los botones)
        Box(
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    mapLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(mapLayer)
                },
        ) {
        // Cuadrícula de fondo: se mueve y se agranda junto con el diagrama
        val gridColor = cs.outlineVariant.copy(alpha = 0.28f)
        Canvas(Modifier.fillMaxSize()) {
            val g = 40.dp.toPx() * scale
            if (g < 6f) return@Canvas
            val cx = size.width / 2f
            val cy = size.height / 2f
            // Una línea de la cuadrícula pasa por el centro del diagrama (ya movido)
            val ox = cx + offset.x
            val oy = cy + offset.y
            var x = ox - kotlin.math.ceil(ox / g) * g
            while (x <= size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1f); x += g
            }
            var y = oy - kotlin.math.ceil(oy / g) * g
            while (y <= size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f); y += g
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        ) {
            // Líneas: router → cada equipo. Verde = equipo conocido; azul = desconocido.
            // Un pulso viaja por la línea de cada equipo en línea.
            Canvas(Modifier.fillMaxSize()) {
                val t = frameMs
                ordered.zip(positions).forEachIndexed { i, (d, p) ->
                    val online = d.presence != Presence.OFFLINE
                    val kind = if (d.trusted) LINE_KNOWN else LINE_UNKNOWN
                    link(
                        color = if (online) kind.copy(alpha = 0.7f) else cs.outline.copy(alpha = 0.6f),
                        from = routerAt,
                        to = p,
                        width = 2.dp.toPx(),
                        effect = if (online) null else PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                        straight = straight,
                    )
                    // Modo en vivo: un desconocido recién llegado late en rojo
                    if (online && d.id != null && d.id in alertIds) {
                        val beat = (t % 1200L).toFloat() / 1200f
                        drawCircle(
                            Color(0xFFE53935).copy(alpha = 0.45f * (1f - beat)),
                            radius = nodePx * (0.7f + 0.5f * beat),
                            center = p,
                        )
                    }
                    if (online) {
                        val f = ((t + i * 397L) % PULSE_MS).toFloat() / PULSE_MS
                        val at = pointOnLink(routerAt, p, straight, f)
                        drawCircle(kind.copy(alpha = 0.25f), radius = 7.dp.toPx(), center = at)
                        drawCircle(kind, radius = 3.5.dp.toPx(), center = at)
                    }
                }
            }

            // Router
            NodeAt(
                routerAt, nodePx * 1.25f,
                dragId = router?.id,
                onDrag = { id, delta -> move(id, placed(id, center), delta) },
                onDragStart = ::snapshot,
                onDragEnd = { id -> custom[id]?.let { layout.save(id, it) } },
            ) {
                val r = router
                Box(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = r?.id != null) { r?.id?.let(onOpenDevice) },
                ) {
                    DeviceAvatar(DeviceType.ROUTER, r?.presence ?: Presence.ONLINE, iconKey = r?.customIcon, size = node * 1.25f)
                }
                NodeLabel(r?.title ?: tr("Router"), r?.ip ?: gateway)
            }

            // Equipos
            ordered.zip(positions).forEachIndexed { i, (d, p) ->
                NodeAt(
                    p, nodePx,
                    dim = d.presence == Presence.OFFLINE,
                    dragId = d.id,
                    onDrag = { id, delta -> move(id, placed(id, auto[i]), delta) },
                    onDragStart = ::snapshot,
                onDragEnd = { id -> custom[id]?.let { layout.save(id, it) } },
                ) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = d.id != null) { d.id?.let(onOpenDevice) },
                    ) {
                        DeviceAvatar(d.type, d.presence, iconKey = d.customIcon, size = node, showPresence = true)
                        if (!d.trusted && d.presence != Presence.OFFLINE) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE0A100))
                                    .border(2.dp, cs.surfaceContainerLowest, CircleShape),
                            )
                        }
                    }
                    NodeLabel(d.title, null)
                }
            }
        }
        } // fin de la capa de la imagen

        // Pantalla completa, compartir, deshacer y rehacer
        Column(
            Modifier.align(Alignment.TopEnd).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FullscreenButton(fullscreen, onToggleFullscreen)
            FilledTonalIconButton(onClick = ::shareMap, enabled = !sharing, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Outlined.Share, contentDescription = tr("Compartir mapa"))
            }
            FilledTonalIconButton(onClick = ::undoMove, enabled = history.isNotEmpty(), modifier = Modifier.size(36.dp)) {
                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = tr("Deshacer"))
            }
            FilledTonalIconButton(onClick = ::redoMove, enabled = future.isNotEmpty(), modifier = Modifier.size(36.dp)) {
                Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = tr("Rehacer"))
            }
        }
    }
}

/**
 * Coloca un nodo (ícono + nombre) centrado en [p]. Si tiene [dragId], se puede arrastrar:
 * [onDrag] recibe cuánto se movió el dedo y [onDragEnd] avisa al soltar para guardar el lugar.
 */
@Composable
private fun NodeAt(
    p: Offset,
    nodePx: Float,
    dragId: Long? = null,
    dim: Boolean = false,
    onDragStart: () -> Unit = {},
    onDrag: (Long, Offset) -> Unit = { _, _ -> },
    onDragEnd: (Long) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val labelW = 92.dp
    val labelWPx = with(density) { labelW.toPx() }
    val start by rememberUpdatedState(onDragStart)
    val drag by rememberUpdatedState(onDrag)
    val end by rememberUpdatedState(onDragEnd)
    var dragging by remember { mutableStateOf(false) }
    val dragMod = if (dragId == null) Modifier else Modifier.pointerInput(dragId) {
        detectDragGestures(
            onDragStart = { dragging = true; start() },
            onDrag = { change, amount ->
                change.consume()
                drag(dragId, amount)
            },
            onDragEnd = { dragging = false; end(dragId) },
            onDragCancel = { dragging = false; end(dragId) },
        )
    }
    Column(
        Modifier
            .offset { IntOffset((p.x - labelWPx / 2f).roundToInt(), (p.y - nodePx / 2f).roundToInt()) }
            .width(labelW)
            .graphicsLayer {
                // Un poco más grande mientras lo arrastras, para que se note
                val k = if (dragging) 1.12f else 1f
                scaleX = k
                scaleY = k
                // Los desconectados, más tenues: no compiten con los que están en línea
                alpha = if (dim && !dragging) 0.5f else 1f
            }
            .then(dragMod),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        content()
    }
}

@Composable
private fun NodeLabel(title: String, sub: String?) {
    Text(
        title,
        style = MaterialTheme.typography.labelSmall,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 3.dp),
    )
    if (sub != null) {
        Text(
            sub,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

/** Dice el estilo de líneas que se ve ahora; al tocarlo cambia al otro. */
@Composable
private fun LinesChip(straight: Boolean, onToggle: () -> Unit) {
    AssistChip(
        onClick = onToggle,
        label = { Text(if (straight) tr("Líneas rectas") else tr("Líneas diagonales")) },
        leadingIcon = {
            Icon(
                if (straight) Icons.Outlined.AccountTree else Icons.Outlined.Timeline,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        },
    )
}

@Composable
private fun Legend() {
    val cs = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegendItem(LINE_KNOWN, tr("Conocido"), dashed = false)
        LegendItem(LINE_UNKNOWN, tr("Desconocido"), dashed = false)
        LegendItem(cs.outline, tr("Desconectado"), dashed = true)
    }
}

@Composable
private fun LegendItem(color: Color, label: String, dashed: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.width(22.dp).height(10.dp)) {
            drawLine(
                color, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 2.dp.toPx(),
                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(6f, 5f)) else null,
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Color de las líneas: equipos que ya conoces (verde) y los que no (azul). */
private val LINE_KNOWN = Color(0xFF43A047)
private val LINE_UNKNOWN = Color(0xFF1E88E5)

/** Modo en vivo: pausa entre una revisión y la siguiente. */
private const val LIVE_PAUSE_MS = 30_000L

/** Cuánto tarda el pulso en ir del router a cada equipo. */
private const val PULSE_MS = 1800L

/** Punto a la fracción [f] (0..1) del camino de la línea, recta o en ángulo, igual que [link]. */
private fun pointOnLink(from: Offset, to: Offset, straight: Boolean, f: Float): Offset {
    if (!straight) return Offset(from.x + (to.x - from.x) * f, from.y + (to.y - from.y) * f)
    val horizontal = kotlin.math.abs(to.x - from.x) >= kotlin.math.abs(to.y - from.y)
    val corner = if (horizontal) Offset(to.x, from.y) else Offset(from.x, to.y)
    val l1 = (corner - from).getDistance()
    val l2 = (to - corner).getDistance()
    val total = (l1 + l2).coerceAtLeast(0.001f)
    val d = f * total
    return if (d <= l1) {
        val k = if (l1 > 0f) d / l1 else 0f
        Offset(from.x + (corner.x - from.x) * k, from.y + (corner.y - from.y) * k)
    } else {
        val k = if (l2 > 0f) (d - l1) / l2 else 0f
        Offset(corner.x + (to.x - corner.x) * k, corner.y + (to.y - corner.y) * k)
    }
}

/** Cuánto se puede alejar y acercar el mapa de red. */
private const val MIN_SCALE = 0.15f
private const val MAX_SCALE = 4f
/** Hasta dónde se puede arrastrar un equipo fuera de lo visible (en "pantallas"). */
private const val DRAG_LIMIT = 1.5f

private class RingLayout(val positions: List<Offset>, val outerR: Float)

/**
 * Reparte los equipos en anillos completos alrededor de [center]: primero los [online]
 * (en el orden recibido: los más rápidos, adentro) y luego, en anillos aparte, los [offline].
 * Cada anillo deja lugar para el nombre de cada equipo, así no se amontonan.
 */
private fun ringLayout(online: Int, offline: Int, center: Offset, nodePx: Float): RingLayout {
    val result = ArrayList<Offset>(online + offline)
    val minGap = nodePx * 2.3f
    val step = nodePx * 2.5f
    var r = nodePx * 2.6f
    fun place(count: Int) {
        var remaining = count
        while (remaining > 0) {
            val capacity = max(1, (2 * PI * r / minGap).toInt())
            val n = minOf(capacity, remaining)
            // Cada anillo arranca un poco girado para que los nombres no queden en fila
            val start = -PI / 2 + (r / step) * 0.35
            for (i in 0 until n) {
                val a = start + 2 * PI * i / n
                result += Offset(center.x + (r * cos(a)).toFloat(), center.y + (r * sin(a)).toFloat())
            }
            remaining -= n
            if (remaining > 0) r += step
        }
    }
    place(online)
    if (offline > 0) {
        if (online > 0) r += step * 1.3f
        place(offline)
    }
    return RingLayout(result, if (online + offline == 0) 0f else r)
}

/** Guarda dónde dejó el usuario cada equipo del mapa, por red. */
private class MapLayoutStore(context: Context, private val netKey: String?) {
    companion object {
        private const val FILE = "network_map_layout"
        private const val KEY_STRAIGHT = "style:straight_lines"
        private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        fun straightLines(c: Context) = prefs(c).getBoolean(KEY_STRAIGHT, true)
        fun setStraightLines(c: Context, on: Boolean) = prefs(c).edit().putBoolean(KEY_STRAIGHT, on).apply()
    }

    private val prefs = prefs(context)
    private val prefix = "${netKey ?: "none"}|"

    fun load(): Map<Long, Offset> = prefs.all.mapNotNull { (k, v) ->
        if (!k.startsWith(prefix) || v !is String) return@mapNotNull null
        val id = k.removePrefix(prefix).toLongOrNull() ?: return@mapNotNull null
        val parts = v.split(';')
        val x = parts.getOrNull(0)?.toFloatOrNull() ?: return@mapNotNull null
        val y = parts.getOrNull(1)?.toFloatOrNull() ?: return@mapNotNull null
        id to Offset(x, y)
    }.toMap()

    fun save(id: Long, pos: Offset) {
        if (netKey == null) return
        prefs.edit().putString(prefix + id, "${pos.x};${pos.y}").apply()
    }

    /** Reemplaza todos los lugares guardados de esta red (al deshacer). */
    fun replaceAll(positions: Map<Long, Offset>) {
        if (netKey == null) return
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith(prefix) }.forEach { editor.remove(it) }
        positions.forEach { (id, pos) -> editor.putString(prefix + id, "${pos.x};${pos.y}") }
        editor.apply()
    }

}

/**
 * Línea de conexión. Con [straight], va en ángulo recto (primero en el sentido más largo),
 * como un esquema; si no, en diagonal directa.
 */
private fun DrawScope.link(
    color: Color,
    from: Offset,
    to: Offset,
    width: Float,
    effect: PathEffect?,
    straight: Boolean,
    verticalFirst: Boolean = false,
) {
    if (!straight) {
        drawLine(color, from, to, strokeWidth = width, pathEffect = effect)
        return
    }
    val path = Path().apply {
        moveTo(from.x, from.y)
        val horizontal = !verticalFirst && kotlin.math.abs(to.x - from.x) >= kotlin.math.abs(to.y - from.y)
        if (horizontal) lineTo(to.x, from.y) else lineTo(from.x, to.y)
        lineTo(to.x, to.y)
    }
    drawPath(path, color, style = Stroke(width = width, pathEffect = effect, join = StrokeJoin.Round))
}

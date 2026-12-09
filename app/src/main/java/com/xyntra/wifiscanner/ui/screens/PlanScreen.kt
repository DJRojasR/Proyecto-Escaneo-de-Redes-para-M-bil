package com.xyntra.wifiscanner.ui.screens

import android.app.Application
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.DoorFront
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.path
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.xyntra.wifiscanner.XyntraApp
import com.xyntra.wifiscanner.data.Device
import com.xyntra.wifiscanner.data.HeatFloor
import com.xyntra.wifiscanner.data.PlanItem
import com.xyntra.wifiscanner.data.PlanKind
import com.xyntra.wifiscanner.i18n.tr
import com.xyntra.wifiscanner.knowledge.DeviceType
import com.xyntra.wifiscanner.net.NetworkInfoProvider
import com.xyntra.wifiscanner.ui.ScreenScaffold
import com.xyntra.wifiscanner.ui.components.DeviceIcons
import com.xyntra.wifiscanner.ui.components.FullscreenButton
import com.xyntra.wifiscanner.ui.components.FullscreenMap
import com.xyntra.wifiscanner.ui.components.LockedCard
import com.xyntra.wifiscanner.ui.components.rememberIsPremium
import com.xyntra.wifiscanner.ui.heat.HeatGeometry
import com.xyntra.wifiscanner.ui.heat.PlanDrawing
import com.xyntra.wifiscanner.ui.heat.PlanDrawing.drawPlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import com.xyntra.wifiscanner.ui.components.rememberIsRealPremium
import com.xyntra.wifiscanner.ui.components.ProTag
import com.xyntra.wifiscanner.ui.components.ProFeatureDialog
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.automirrored.outlined.HelpOutline

// ======================================================================== estado y lógica

/** Un paso que se puede deshacer. */
sealed interface PlanUndo {
    /** Se agregó un elemento. */
    data class Added(val id: Long) : PlanUndo
    /** Se movieron o recortaron elementos: [before] es como estaban, [added] lo que se creó al recortar. */
    data class Changed(val before: List<PlanItem>, val added: List<Long> = emptyList()) : PlanUndo
    /** Se borró un elemento completo. */
    data class Removed(val item: PlanItem) : PlanUndo
}

data class PlanState(
    val loading: Boolean = true,
    val noWifi: Boolean = false,
    val networkKey: String? = null,
    val floors: List<HeatFloor> = emptyList(),
    val selectedFloorId: Long? = null,
    val items: List<PlanItem> = emptyList(),
    val devices: List<Device> = emptyList(),
    /** Lo que se hizo en esta visita, para poder deshacer. */
    val undo: List<PlanUndo> = emptyList(),
    /** El piso tiene el departamento de ejemplo (todavía no es el plano del usuario). */
    val isExample: Boolean = false,
    /** Mostrar la guía de 3 pasos (solo la primera vez). */
    val showGuide: Boolean = false,
    /** Foto del plano de este piso (Pro), para calcar encima. */
    val photoPath: String? = null,
    val photoAlpha: Float = 0.5f,
    /** Ajuste manual de la foto: corrimiento en metros y tamaño (1 = ajustada al piso). */
    val photoDx: Float = 0f,
    val photoDy: Float = 0f,
    val photoScale: Float = 1f,
    /** Cambia cada vez que se reemplaza la foto, para volver a cargarla. */
    val photoStamp: Long = 0L,
) {
    val floor: HeatFloor? get() = floors.firstOrNull { it.id == selectedFloorId }
}

/**
 * Plano de la casa (Premium). Cada piso es el mismo "piso" del mapa de calor, así las paredes
 * que dibujas aquí aparecen también allá, y el router que colocas aquí es el del mapa de calor.
 */
class PlanViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as XyntraApp
    private val repo = app.repository
    private val _state = MutableStateFlow(PlanState())
    val state: StateFlow<PlanState> = _state.asStateFlow()
    /** Preferencias del plano: si ya vio la guía y qué pisos tienen el ejemplo. */
    private val prefs = app.getSharedPreferences("plan_prefs", android.content.Context.MODE_PRIVATE)

    /** Al deshacer un borrado el elemento vuelve con otro id; aquí se anota el cambio. */
    private val idMap = HashMap<Long, Long>()
    private fun resolve(id: Long): Long {
        var cur = id
        repeat(20) { cur = idMap[cur] ?: return cur }
        return cur
    }

    init {
        viewModelScope.launch {
            val net = withContext(Dispatchers.IO) { NetworkInfoProvider.current(app) }
            if (net == null || !net.isWifi) {
                _state.update { it.copy(loading = false, noWifi = true) }
                return@launch
            }
            _state.update { it.copy(networkKey = net.key) }
            withContext(Dispatchers.IO) {
                if (repo.heatFloors(net.key).isEmpty()) repo.addHeatFloor(net.key, tr("Piso 1"))
            }
            reload(selectFirst = true)
        }
    }

    private suspend fun reload(selectFirst: Boolean = false) {
        val key = _state.value.networkKey ?: return
        val (floors, devices) = withContext(Dispatchers.IO) { repo.heatFloors(key) to repo.devices(key) }
        val current = _state.value.selectedFloorId
        val selected = if (selectFirst || floors.none { it.id == current }) floors.firstOrNull()?.id else current
        val items = selected?.let { id -> withContext(Dispatchers.IO) { repo.planItems(id) } }.orEmpty()
        _state.update {
            it.copy(
                loading = false, floors = floors, devices = devices, selectedFloorId = selected, items = items,
                isExample = isExampleFloor(selected) && items.isNotEmpty(),
                showGuide = !prefs.getBoolean(KEY_GUIDE_SEEN, false),
                photoPath = selected?.let { photoFile(it) }?.takeIf { it.exists() }?.absolutePath,
                photoAlpha = selected?.let { prefs.getFloat("photo_alpha_$it", 0.5f) } ?: 0.5f,
                photoStamp = selected?.let { photoFile(it) }?.takeIf { it.exists() }?.lastModified() ?: 0L,
                photoDx = selected?.let { prefs.getFloat("photo_dx_$it", 0f) } ?: 0f,
                photoDy = selected?.let { prefs.getFloat("photo_dy_$it", 0f) } ?: 0f,
                photoScale = selected?.let { prefs.getFloat("photo_scale_$it", 1f) } ?: 1f,
            )
        }
    }

    // ---------- Ejemplo y guía

    private fun isExampleFloor(id: Long?): Boolean =
        id != null && prefs.getStringSet(KEY_EXAMPLE_FLOORS, emptySet())!!.contains(id.toString())

    private fun setExampleFloor(id: Long, on: Boolean) {
        val set = prefs.getStringSet(KEY_EXAMPLE_FLOORS, emptySet())!!.toMutableSet()
        if (on) set += id.toString() else set -= id.toString()
        prefs.edit().putStringSet(KEY_EXAMPLE_FLOORS, set).apply()
    }

    fun dismissGuide() {
        prefs.edit().putBoolean(KEY_GUIDE_SEEN, true).apply()
        _state.update { it.copy(showGuide = false) }
    }

    fun openGuide() = _state.update { it.copy(showGuide = true) }

    /**
     * Dibuja un departamento de ejemplo en el piso vacío: sala-comedor, cocina, 2 dormitorios,
     * puertas, ventanas y el router. Así el usuario ve cómo se ve un plano terminado.
     */
    /** El ejemplo gratis (departamento de 2 dormitorios). */
    fun loadExample() = loadTemplate(com.xyntra.wifiscanner.ui.heat.PlanTemplates.basic())

    /**
     * Dibuja un diseño de casa listo para usar, centrado en el piso. Si el piso es más chico
     * que el diseño, se agranda para que entre con un margen.
     */
    fun loadTemplate(t: com.xyntra.wifiscanner.ui.heat.PlanTemplate) {
        val floor = _state.value.selectedFloorId ?: return
        if (_state.value.items.isNotEmpty()) return
        val router = _state.value.devices.firstOrNull { it.isGateway }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val needed = maxOf(t.widthM + 2f, (t.heightM + 2f) * PLAN_ASPECT)
                var w = _state.value.floor?.widthM ?: com.xyntra.wifiscanner.data.DEFAULT_FLOOR_WIDTH_M
                if (w < needed) {
                    w = kotlin.math.ceil(needed.toDouble()).toFloat()
                    repo.setHeatFloorWidth(floor, w)
                }
                val h = w / PLAN_ASPECT
                val ox = (w - t.widthM) / 2f
                val oy = (h - t.heightM) / 2f
                fun fx(m: Float) = (m + ox) / w
                fun fy(m: Float) = (m + oy) / h
                t.segments.forEach { g -> repo.addPlanItem(floor, g.kind, fx(g.x1), fy(g.y1), fx(g.x2), fy(g.y2)) }
                t.labels.forEach { b -> repo.addPlanItem(floor, PlanKind.LABEL, fx(b.x), fy(b.y), label = b.text) }
                if (router != null) {
                    repo.addPlanItem(floor, PlanKind.DEVICE, fx(t.routerX), fy(t.routerY), deviceId = router.id)
                    repo.setHeatRouter(floor, fx(t.routerX), fy(t.routerY))
                }
            }
            setExampleFloor(floor, true)
            resetUndo()
            reload()
        }
    }

    // ---------- Foto del plano (Pro)
    private fun photoFile(floorId: Long) = java.io.File(java.io.File(app.filesDir, "plan_photos"), "floor_$floorId.jpg")

    /** Guarda una copia reducida de la imagen elegida como fondo del piso actual. */
    fun setPhoto(uri: android.net.Uri) {
        val floor = _state.value.selectedFloorId ?: return
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val bmp = decodeScaled(uri, 2048) ?: return@runCatching false
                    val f = photoFile(floor).apply { parentFile?.mkdirs() }
                    f.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, it) }
                    true
                }.getOrDefault(false)
            }
            if (ok) reload()
        }
    }

    fun removePhoto() {
        val floor = _state.value.selectedFloorId ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { photoFile(floor).delete() }
            reload()
        }
    }

    /** Mueve ([dxM], [dyM] en metros) y agranda ([zoom]) la foto para que calce con el dibujo. */
    fun transformPhoto(dxM: Float, dyM: Float, zoom: Float) {
        val floor = _state.value.selectedFloorId ?: return
        val st = _state.value
        val scale = (st.photoScale * zoom).coerceIn(0.2f, 6f)
        val dx = st.photoDx + dxM
        val dy = st.photoDy + dyM
        prefs.edit().putFloat("photo_dx_$floor", dx).putFloat("photo_dy_$floor", dy).putFloat("photo_scale_$floor", scale).apply()
        _state.update { it.copy(photoDx = dx, photoDy = dy, photoScale = scale) }
    }

    /** Vuelve la foto a su lugar: centrada y ajustada al piso. */
    fun resetPhoto() {
        val floor = _state.value.selectedFloorId ?: return
        prefs.edit().remove("photo_dx_$floor").remove("photo_dy_$floor").remove("photo_scale_$floor").apply()
        _state.update { it.copy(photoDx = 0f, photoDy = 0f, photoScale = 1f) }
    }

    fun setPhotoAlpha(alpha: Float) {
        val floor = _state.value.selectedFloorId ?: return
        prefs.edit().putFloat("photo_alpha_$floor", alpha).apply()
        _state.update { it.copy(photoAlpha = alpha) }
    }

    /** Abre la imagen reduciéndola (y girándola según la cámara, en Android 9+). */
    private fun decodeScaled(uri: android.net.Uri, maxSide: Int): android.graphics.Bitmap? {
        val cr = app.contentResolver
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            val src = android.graphics.ImageDecoder.createSource(cr, uri)
            return android.graphics.ImageDecoder.decodeBitmap(src) { dec, info, _ ->
                val w = info.size.width; val h = info.size.height
                val k = maxSide.toFloat() / maxOf(w, h)
                if (k < 1f) dec.setTargetSize((w * k).toInt().coerceAtLeast(1), (h * k).toInt().coerceAtLeast(1))
                dec.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
        val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1
        while (maxOf(opts.outWidth, opts.outHeight) / sample > maxSide) sample *= 2
        val real = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        return cr.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, real) }
    }

    /** Borra el ejemplo para que el usuario empiece su propio plano. */
    fun clearExample() {
        val floor = _state.value.selectedFloorId ?: return
        val hadRouter = _state.value.items.any(::isRouter)
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repo.clearPlan(floor)
                if (hadRouter) repo.setHeatRouter(floor, null, null)
            }
            setExampleFloor(floor, false)
            resetUndo()
            reload()
        }
    }

    /** Se queda con el ejemplo como punto de partida y lo edita. */
    fun keepExample() {
        val floor = _state.value.selectedFloorId ?: return
        setExampleFloor(floor, false)
        _state.update { it.copy(isExample = false) }
    }

    private fun resetUndo() {
        idMap.clear()
        _state.update { it.copy(undo = emptyList()) }
    }

    private fun push(step: PlanUndo) = _state.update { it.copy(undo = (it.undo + step).takeLast(60)) }

    private fun isRouter(item: PlanItem) =
        item.kind == PlanKind.DEVICE && _state.value.devices.any { it.id == item.deviceId && it.isGateway }

    fun selectFloor(id: Long) {
        _state.update { it.copy(selectedFloorId = id) }
        resetUndo()
        viewModelScope.launch { reload() }
    }

    fun addFloor() {
        val key = _state.value.networkKey ?: return
        viewModelScope.launch {
            val id = withContext(Dispatchers.IO) { repo.addHeatFloor(key, tr("Piso %1\$s", _state.value.floors.size + 1)) }
            _state.update { it.copy(selectedFloorId = id) }
            resetUndo()
            reload()
        }
    }

    fun renameFloor(name: String) {
        val id = _state.value.selectedFloorId ?: return
        if (name.isBlank()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.renameHeatFloor(id, name.trim()) }
            reload()
        }
    }

    /** Cambia el ancho del piso. Con [keepDrawing], lo dibujado conserva su tamaño real. */
    fun setWidth(widthM: Float, keepDrawing: Boolean = true) {
        val id = _state.value.selectedFloorId ?: return
        val old = _state.value.floor?.widthM ?: return
        // Con "mantener el tamaño", el piso no puede quedar más chico que lo dibujado
        // (si no, las paredes se salen y el mapa de calor no las muestra enteras).
        val needed = _state.value.items.flatMap { listOf(it.x1 to it.y1, it.x2 to it.y2) }
            .maxOfOrNull { (x, y) ->
                maxOf(kotlin.math.abs(x - 0.5f) * 2f * old, kotlin.math.abs(y - 0.5f) * 2f * old)
            }?.let { it + 1f } ?: 0f
        val target = if (keepDrawing) maxOf(widthM, kotlin.math.ceil(needed)) else widthM
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                if (keepDrawing) repo.resizeFloorKeepingDrawing(id, old, target)
                else repo.setHeatFloorWidth(id, widthM)
            }
            resetUndo()
            reload()
        }
    }

    /** Pared, puerta o ventana entre dos puntos (0..1 del plano). */
    fun addSegment(kind: PlanKind, x1: Float, y1: Float, x2: Float, y2: Float) =
        add { floor -> repo.addPlanItem(floor, kind, x1, y1, x2, y2) }

    fun addLabel(x: Float, y: Float, text: String) {
        if (text.isBlank()) return
        add { floor -> repo.addPlanItem(floor, PlanKind.LABEL, x, y, label = text.trim()) }
    }

    /** Coloca un equipo. Si ya estaba en este piso, lo mueve. El router también se usa en el mapa de calor. */
    fun placeDevice(x: Float, y: Float, device: Device) {
        val floor = _state.value.selectedFloorId ?: return
        val existing = _state.value.items.firstOrNull { it.kind == PlanKind.DEVICE && it.deviceId == device.id }
        viewModelScope.launch {
            val newId = withContext(Dispatchers.IO) {
                if (device.isGateway) repo.setHeatRouter(floor, x, y)
                if (existing != null) {
                    repo.movePlanItem(existing.id, x, y, x, y)
                    null
                } else {
                    repo.addPlanItem(floor, PlanKind.DEVICE, x, y, deviceId = device.id)
                }
            }
            push(if (newId != null) PlanUndo.Added(newId) else PlanUndo.Changed(listOf(existing!!)))
            growFloorIfNeeded()
            reload()
        }
    }

    /** Guarda paredes, puertas, nombres o equipos que se movieron o estiraron. */
    fun updateItems(updated: List<PlanItem>) {
        if (updated.isEmpty()) return
        val before = updated.mapNotNull { u -> _state.value.items.firstOrNull { it.id == u.id } }
        val routers = updated.filter(::isRouter)
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                updated.forEach { repo.movePlanItem(it.id, it.x1, it.y1, it.x2, it.y2) }
                routers.forEach { repo.setHeatRouter(it.floorId, it.x1, it.y1) }
            }
            push(PlanUndo.Changed(before))
            growFloorIfNeeded()
            reload()
        }
    }

    /**
     * Borra solo un tramo de una pared, puerta o ventana. [keep] son los pedazos que quedan
     * (0, 1 o 2), en coordenadas 0..1 del plano.
     */
    fun eraseRange(item: PlanItem, keep: List<Pair<Offset, Offset>>) {
        if (keep.isEmpty()) {
            delete(item)
            return
        }
        viewModelScope.launch {
            val added = withContext(Dispatchers.IO) {
                val (a, b) = keep.first()
                repo.movePlanItem(item.id, a.x, a.y, b.x, b.y)
                keep.drop(1).map { (c, d) -> repo.addPlanItem(item.floorId, item.kind, c.x, c.y, d.x, d.y, label = item.label) }
            }
            push(PlanUndo.Changed(listOf(item), added))
            reload()
        }
    }

    fun delete(item: PlanItem) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { removeRaw(item) }
            push(PlanUndo.Removed(item))
            reload()
        }
    }

    private fun removeRaw(item: PlanItem) {
        repo.deletePlanItem(resolve(item.id))
        // Si quitas el router del plano, también deja de estar marcado en el mapa de calor
        if (isRouter(item)) repo.setHeatRouter(item.floorId, null, null)
    }

    fun undo() {
        val step = _state.value.undo.lastOrNull() ?: return
        _state.update { it.copy(undo = it.undo.dropLast(1)) }
        val items = _state.value.items
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                when (step) {
                    is PlanUndo.Added -> {
                        val id = resolve(step.id)
                        val item = items.firstOrNull { it.id == id }
                        if (item != null) removeRaw(item) else repo.deletePlanItem(id)
                    }
                    is PlanUndo.Changed -> {
                        step.added.forEach { repo.deletePlanItem(resolve(it)) }
                        step.before.forEach { b ->
                            repo.movePlanItem(resolve(b.id), b.x1, b.y1, b.x2, b.y2)
                            if (isRouter(b)) repo.setHeatRouter(b.floorId, b.x1, b.y1)
                        }
                    }
                    is PlanUndo.Removed -> {
                        val r = step.item
                        val newId = repo.addPlanItem(r.floorId, r.kind, r.x1, r.y1, r.x2, r.y2, r.label, r.deviceId)
                        idMap[r.id] = newId
                        if (isRouter(r)) repo.setHeatRouter(r.floorId, r.x1, r.y1)
                    }
                }
            }
            reload()
        }
    }

    fun clear() {
        val floor = _state.value.selectedFloorId ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.clearPlan(floor) }
            setExampleFloor(floor, false)
            resetUndo()
            reload()
        }
    }

    private fun add(block: (Long) -> Long) {
        val floor = _state.value.selectedFloorId ?: return
        viewModelScope.launch {
            val id = withContext(Dispatchers.IO) { block(floor) }
            push(PlanUndo.Added(id))
            growFloorIfNeeded()
            reload()
        }
    }

    /**
     * Si lo dibujado se sale del piso, el piso se agranda solo (con margen), sin cambiar el
     * tamaño real de nada. Así la casa puede crecer hacia cualquier lado sin límites invisibles.
     */
    private suspend fun growFloorIfNeeded() {
        val floor = _state.value.selectedFloorId ?: return
        val old = _state.value.floor?.widthM ?: return
        val grew = withContext(Dispatchers.IO) {
            val items = repo.planItems(floor)
            val outside = items.any { i ->
                listOf(i.x1, i.y1, i.x2, i.y2).any { it < 0f || it > 1f }
            }
            if (!outside) return@withContext false
            val needed = items.flatMap { listOf(it.x1 to it.y1, it.x2 to it.y2) }.maxOf { (x, y) ->
                maxOf(kotlin.math.abs(x - 0.5f) * 2f * old, kotlin.math.abs(y - 0.5f) * 2f * old)
            }
            // Un margen generoso para no tener que agrandarlo a cada rato
            val target = kotlin.math.ceil(maxOf(needed + 4f, old * 1.25f)).coerceAtMost(200f)
            repo.resizeFloorKeepingDrawing(floor, old, target)
            true
        }
        // Las posiciones guardadas para deshacer quedaron en la escala anterior
        if (grew) resetUndo()
    }
}

private const val KEY_GUIDE_SEEN = "guide_seen"
private const val KEY_EXAMPLE_FLOORS = "example_floors"
/** Ancho / alto del lienzo del plano (el mismo que usa PlanCanvas). */
private const val PLAN_ASPECT = 0.68f

// ======================================================================== pantalla

/** Ícono de pared de ladrillos (Material no trae uno). */
private val WallIcon: ImageVector by lazy {
    ImageVector.Builder(name = "Wall", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineJoin = StrokeJoin.Round,
                strokeLineCap = StrokeCap.Round,
            ) {
                // Contorno
                moveTo(3f, 5f); lineTo(21f, 5f); lineTo(21f, 19f); lineTo(3f, 19f); close()
                // Hileras
                moveTo(3f, 9.67f); lineTo(21f, 9.67f)
                moveTo(3f, 14.33f); lineTo(21f, 14.33f)
                // Juntas, alternadas como ladrillos
                moveTo(12f, 5f); lineTo(12f, 9.67f)
                moveTo(7.5f, 9.67f); lineTo(7.5f, 14.33f)
                moveTo(16.5f, 9.67f); lineTo(16.5f, 14.33f)
                moveTo(12f, 14.33f); lineTo(12f, 19f)
            }
        }
        .build()
}

private enum class PlanTool(val label: String, val icon: ImageVector) {
    WALL(tr("Pared"), WallIcon),
    DOOR(tr("Puerta"), Icons.Outlined.DoorFront),
    WINDOW(tr("Ventana"), Icons.Outlined.Window),
    EDIT(tr("Mover pared"), Icons.Outlined.OpenWith),
    LABEL(tr("Ambiente"), Icons.Outlined.TextFields),
    DEVICE(tr("Equipo"), Icons.Outlined.Router),
    ERASE(tr("Borrar"), Icons.Outlined.DeleteOutline),
    MOVE(tr("Mover vista"), Icons.Outlined.PanTool),
}

/** Cuadrícula a la que se "pegan" los trazos, en metros. */
private const val SNAP_M = 0.25f

/** Cuánto se puede alejar y acercar el plano. */
private const val MIN_ZOOM = 0.4f
private const val MAX_ZOOM = 8f

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanScreen(vm: PlanViewModel, onOpenHeatMap: () -> Unit, onBack: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val isPremium = rememberIsPremium()
    // Al entrar no hay herramienta elegida: un dedo mueve el plano. Al tocar una, se dibuja;
    // al tocarla otra vez, se suelta.
    var tool by remember { mutableStateOf(PlanTool.MOVE) }
    var adjustPhoto by remember { mutableStateOf(false) }
    var photoPanel by remember { mutableStateOf(true) }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var sizing by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var labelAt by remember { mutableStateOf<Offset?>(null) }
    var deviceAt by remember { mutableStateOf<Offset?>(null) }
    var full by remember { mutableStateOf(false) }
    // Diseños de casas: el básico es gratis; los demás, con Premium pagado
    val realPremium = rememberIsRealPremium()
    var templatePicker by remember { mutableStateOf(false) }
    var templatePro by remember { mutableStateOf(false) }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(vm::setPhoto)
    }
    fun choosePhoto() {
        // La foto del plano es gratis
        pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    val photo by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, s.photoPath, s.photoStamp) {
        value = s.photoPath?.let { path ->
            withContext(Dispatchers.IO) { android.graphics.BitmapFactory.decodeFile(path)?.asImageBitmap() }
        }
    }

    ScreenScaffold(
        title = tr("Plano de tu casa"),
        onBack = onBack,
        actions = {
            if (isPremium && s.floor != null) {
                IconButton(onClick = vm::undo, enabled = s.undo.isNotEmpty()) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = tr("Deshacer"))
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = tr("Más opciones"))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(tr("Cambiar nombre del piso")) }, onClick = { menu = false; renaming = true })
                        DropdownMenuItem(text = { Text(tr("Tamaño del piso")) }, onClick = { menu = false; sizing = true })
                        DropdownMenuItem(
                            text = { Text(if (s.photoPath != null) tr("Cambiar la foto del plano") else tr("Poner una foto del plano")) },
                            onClick = { menu = false; choosePhoto() },
                        )
                        DropdownMenuItem(text = { Text(tr("Borrar todo el plano")) }, onClick = { menu = false; confirmClear = true })
                    }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                tr("Dibuja las paredes de tu casa, ponle nombre a cada ambiente y coloca tus equipos. El plano aparece también en el mapa de calor."),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!isPremium) {
                LockedCard(
                    tr("Plano de tu casa"),
                    tr("Dibuja tu casa, coloca el router y tus equipos, y mira la señal WiFi de cada habitación sobre tu propio plano."),
                )
                return@Column
            }
            when {
                s.loading -> {
                    Text(tr("Cargando…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    return@Column
                }
                s.noWifi -> {
                    Text(tr("Conéctate a tu WiFi para dibujar el plano de esa red."))
                    return@Column
                }
            }
            val floor = s.floor ?: return@Column

            // ---------- Pisos
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                s.floors.forEach { f ->
                    FilterChip(selected = f.id == floor.id, onClick = { vm.selectFloor(f.id) }, label = { Text(f.name) })
                }
                FilterChip(
                    selected = false,
                    onClick = vm::addFloor,
                    label = { Text(tr("Piso")) },
                    leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }

            if (full) {
                FullscreenMap(
                    onClose = { full = false },
                    bottom = {
                        Text(
                            planHint(tool),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                ) {
                    PlanCanvas(
                        s = s,
                        floor = floor,
                        tool = tool,
                        onTool = { t -> tool = if (t == tool) PlanTool.MOVE else t; adjustPhoto = false },
                        onSegment = { kind, a, b -> vm.addSegment(kind, a.x, a.y, b.x, b.y) },
                        onLabel = { labelAt = it },
                        onDevice = { deviceAt = it },
                        onErase = vm::delete,
                        onUpdate = vm::updateItems,
                        onEraseRange = vm::eraseRange,
                        canUndo = s.undo.isNotEmpty(),
                        onUndo = vm::undo,
                        fullscreen = true,
                        onToggleFullscreen = { full = false },
                        photo = photo,
                        photoAlpha = s.photoAlpha,
                        photoDx = s.photoDx,
                        photoDy = s.photoDy,
                        photoScale = s.photoScale,
                        adjustPhoto = adjustPhoto,
                        onPhotoTransform = vm::transformPhoto,
                    )
                }
            } else {
                PlanCanvas(
                    s = s,
                    floor = floor,
                    tool = tool,
                    onTool = { t -> tool = if (t == tool) PlanTool.MOVE else t; adjustPhoto = false },
                    onSegment = { kind, a, b -> vm.addSegment(kind, a.x, a.y, b.x, b.y) },
                    onLabel = { labelAt = it },
                    onDevice = { deviceAt = it },
                    onErase = vm::delete,
                    onUpdate = vm::updateItems,
                    onEraseRange = vm::eraseRange,
                    canUndo = s.undo.isNotEmpty(),
                    onUndo = vm::undo,
                    fullscreen = false,
                    onToggleFullscreen = { full = true },
                    photo = photo,
                    photoAlpha = s.photoAlpha,
                    photoDx = s.photoDx,
                    photoDy = s.photoDy,
                    photoScale = s.photoScale,
                    adjustPhoto = adjustPhoto,
                    onPhotoTransform = vm::transformPhoto,
                )
            }

            // ---------- Debajo del plano, ordenado: leyenda, accesos rápidos y paneles
            PlanLegend()
            Text(
                planHint(tool),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (s.items.isEmpty()) {
                    androidx.compose.material3.AssistChip(
                        onClick = { templatePicker = true },
                        label = { Text(tr("Diseños de casas")) },
                        leadingIcon = { Icon(Icons.Outlined.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    )
                }
                androidx.compose.material3.AssistChip(
                    onClick = { if (s.photoPath == null) choosePhoto() else photoPanel = !photoPanel },
                    label = { Text(if (s.photoPath == null) tr("Foto del plano") else tr("Foto de fondo")) },
                    leadingIcon = { Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                androidx.compose.material3.AssistChip(
                    onClick = { sizing = true },
                    label = { Text(tr("Tamaño: %1\$s m", formatMeters(floor.widthM))) },
                    leadingIcon = { Icon(Icons.Outlined.Straighten, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                androidx.compose.material3.AssistChip(
                    onClick = vm::openGuide,
                    label = { Text(tr("Cómo se usa")) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }

            // Ejemplo cargado: qué hacer con él
            if (s.isExample) {
                androidx.compose.material3.Card(
                    colors = androidx.compose.material3.CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    ),
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(tr("Esto es un ejemplo"), style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = vm::clearExample) { Text(tr("Empezar el mío")) }
                            TextButton(onClick = vm::keepExample) { Text(tr("Usarlo como base")) }
                        }
                        // Debajo y a lo ancho, para que el texto no se parta
                        OutlinedButton(
                            onClick = { vm.clearExample(); templatePicker = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(tr("Ver otro diseño"))
                        }
                    }
                }
            }

            // Foto de fondo: se abre y cierra desde su botón
            if (s.photoPath != null && photoPanel) {
                androidx.compose.material3.Card(
                    colors = androidx.compose.material3.CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Transparencia"), style = MaterialTheme.typography.labelMedium)
                            androidx.compose.material3.Slider(
                                value = s.photoAlpha,
                                onValueChange = vm::setPhotoAlpha,
                                valueRange = 0.1f..1f,
                                modifier = Modifier.weight(1f).padding(start = 12.dp),
                            )
                        }
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilterChip(
                                selected = adjustPhoto,
                                onClick = { adjustPhoto = !adjustPhoto; if (adjustPhoto) tool = PlanTool.MOVE },
                                label = { Text(if (adjustPhoto) tr("Listo") else tr("Ajustar foto")) },
                                leadingIcon = { Icon(Icons.Outlined.OpenWith, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            )
                            TextButton(onClick = vm::resetPhoto) { Text(tr("Centrar")) }
                            TextButton(onClick = ::choosePhoto) { Text(tr("Cambiar")) }
                            TextButton(onClick = { adjustPhoto = false; vm.removePhoto() }) { Text(tr("Quitar")) }
                        }
                        if (adjustPhoto) {
                            Text(
                                tr("Arrastra la foto con un dedo para moverla y pellizca con dos para agrandarla o achicarla, hasta que calce con la cuadrícula."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            OutlinedButton(onClick = onOpenHeatMap, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr("Medir la señal sobre este plano"))
            }
        }
    }

    // ---------- Diálogos
    if (templatePicker) {
        TemplatePickerDialog(
            realPremium = realPremium,
            onPick = { t ->
                templatePicker = false
                if (t.free || realPremium) vm.loadTemplate(t) else templatePro = true
            },
            onDismiss = { templatePicker = false },
        )
    }
    if (templatePro) {
        ProFeatureDialog(
            title = tr("Más diseños de casas"),
            text = tr("Monoambiente, departamentos de 1 y 3 dormitorios, casa con patio y oficina: listos para usar y editar a tu medida."),
            onDismiss = { templatePro = false },
        )
    }
    if (isPremium && s.showGuide && !s.loading && !s.noWifi) {
        PlanGuideDialog(
            onDismiss = vm::dismissGuide,
            onExample = if (s.items.isEmpty()) ({ vm.dismissGuide(); vm.loadExample() }) else null,
        )
    }
    labelAt?.let { at ->
        LabelDialog(onDismiss = { labelAt = null }, onSave = { text ->
            vm.addLabel(at.x, at.y, text)
            labelAt = null
        })
    }
    deviceAt?.let { at ->
        DevicePickerDialog(
            devices = s.devices,
            placed = s.items.mapNotNull { it.deviceId }.toSet(),
            onDismiss = { deviceAt = null },
            onPick = { d ->
                vm.placeDevice(at.x, at.y, d)
                deviceAt = null
            },
        )
    }
    if (renaming) {
        var name by remember { mutableStateOf(s.floor?.name.orEmpty()) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text(tr("Nombre del piso")) },
            text = { OutlinedTextField(value = name, onValueChange = { name = it.take(30) }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = { vm.renameFloor(name); renaming = false }, enabled = name.isNotBlank()) { Text(tr("Guardar")) }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text(tr("Cancelar")) } },
        )
    }
    if (sizing) {
        var width by remember { mutableFloatStateOf(s.floor?.widthM ?: 12f) }
        var keep by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { sizing = false },
            title = { Text(tr("Tamaño del piso")) },
            text = {
                Column {
                    Text(tr("Ancho del área de dibujo, de izquierda a derecha: %1\$s m", formatMeters(width)))
                    Slider(value = width, onValueChange = { width = it.roundToInt().toFloat() }, valueRange = 6f..100f)
                    Row(
                        Modifier.fillMaxWidth().clickable { keep = !keep },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.Checkbox(checked = keep, onCheckedChange = { keep = it })
                        Text(tr("Mantener el tamaño de lo que ya dibujaste"), style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        if (keep) tr("Solo se agranda (o achica) el espacio alrededor. Ideal para casas grandes.")
                        else tr("Lo que ya dibujaste se estira o encoge con el nuevo tamaño."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { vm.setWidth(width, keep); sizing = false }) { Text(tr("Guardar")) } },
            dismissButton = { TextButton(onClick = { sizing = false }) { Text(tr("Cancelar")) } },
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(tr("¿Borrar todo el plano?")) },
            text = { Text(tr("Se borran las paredes, puertas, ventanas, nombres y equipos de este piso. Las mediciones del mapa de calor no se tocan.")) },
            confirmButton = { TextButton(onClick = { vm.clear(); confirmClear = false }) { Text(tr("Borrar")) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(tr("Cancelar")) } },
        )
    }
}

/** Lo que se está arrastrando con la herramienta "Mover pared". */
private class EditDrag(
    /** Dónde tocó el dedo, en metros. */
    val startM: Offset,
    /** Cada elemento afectado y qué parte se mueve: 0 = todo, 1 = punta 1, 2 = punta 2. */
    val targets: List<Pair<PlanItem, Int>>,
    /** Si se arrastra una punta: la otra punta de esa pared, para enderezar. */
    val anchorM: Offset?,
    val mode: Mode,
) {
    enum class Mode { ENDPOINT, TRANSLATE, POINT }
}

/** Tramo que se va a borrar: la pared y los dos puntos (0..1 a lo largo de ella). */
private data class EraseSel(val item: PlanItem, val t1: Float, val t2: Float)

private fun isSegment(k: PlanKind) = k == PlanKind.WALL || k == PlanKind.DOOR || k == PlanKind.WINDOW

/** 0..1 a lo largo del segmento a→b del punto más cercano a p. */
private fun projT(p: Offset, a: Offset, b: Offset): Float {
    val d = b - a
    val len2 = d.x * d.x + d.y * d.y
    if (len2 < 1e-6f) return 0f
    return (((p.x - a.x) * d.x + (p.y - a.y) * d.y) / len2).coerceIn(0f, 1f)
}

private fun lerp(a: Offset, b: Offset, t: Float) = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

private fun distSeg(p: Offset, a: Offset, b: Offset): Float = (p - lerp(a, b, projT(p, a, b))).getDistance()

/** Cruce de la recta p→q con el segmento a→b (si se cruzan dentro del segmento). */
private fun intersect(p: Offset, q: Offset, a: Offset, b: Offset): Offset? {
    val r = q - p
    val s = b - a
    val den = r.x * s.y - r.y * s.x
    if (abs(den) < 1e-6f) return null
    val u = ((a.x - p.x) * r.y - (a.y - p.y) * r.x) / den
    if (u < -0.02f || u > 1.02f) return null
    return lerp(a, b, u.coerceIn(0f, 1f))
}

@Composable
private fun PlanCanvas(
    s: PlanState,
    floor: HeatFloor,
    tool: PlanTool,
    onTool: (PlanTool) -> Unit,
    onSegment: (PlanKind, Offset, Offset) -> Unit,
    onLabel: (Offset) -> Unit,
    onDevice: (Offset) -> Unit,
    onErase: (PlanItem) -> Unit,
    onUpdate: (List<PlanItem>) -> Unit,
    onEraseRange: (PlanItem, List<Pair<Offset, Offset>>) -> Unit,
    canUndo: Boolean,
    onUndo: () -> Unit,
    fullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    photo: androidx.compose.ui.graphics.ImageBitmap? = null,
    photoAlpha: Float = 0.5f,
    photoDx: Float = 0f,
    photoDy: Float = 0f,
    photoScale: Float = 1f,
    adjustPhoto: Boolean = false,
    onPhotoTransform: (Float, Float, Float) -> Unit = { _, _, _ -> },
) {
    val photoTransform by rememberUpdatedState(onPhotoTransform)
    val widthM = floor.widthM
    val heightM = HeatGeometry.heightOf(widthM)
    // Todo lo dibujado entra en la vista, aunque se salga del piso
    val bounds = s.items.fold(HeatGeometry.Bounds(0f, 0f, widthM, heightM)) { b, it ->
        b.include(it.x1 * widthM, it.y1 * heightM).include(it.x2 * widthM, it.y2 * heightM)
    }.grow(0.6f)
    var zoom by remember(floor.id) { mutableFloatStateOf(1f) }
    var pan by remember(floor.id) { mutableStateOf(Offset.Zero) }
    // Trazo nuevo (en 0..1 del plano)
    var dragFrom by remember { mutableStateOf<Offset?>(null) }
    var dragTo by remember { mutableStateOf<Offset?>(null) }
    var dragWall by remember { mutableStateOf<PlanItem?>(null) }
    // Puntos donde el trazo se "pegó" a otra pared (en 0..1), para marcarlos
    var snapMarks by remember { mutableStateOf<List<Offset>>(emptyList()) }
    // Mover pared: cómo quedan mientras arrastras
    var editDrag by remember { mutableStateOf<EditDrag?>(null) }
    var preview by remember { mutableStateOf<Map<Long, PlanItem>>(emptyMap()) }
    // Borrar un tramo
    var eraseSel by remember { mutableStateOf<EraseSel?>(null) }

    val measurer = rememberTextMeasurer()
    val colors = PlanDrawing.Colors(
        wall = MaterialTheme.colorScheme.onSurface,
        door = Color(0xFFB7791F),
        window = Color(0xFF3B9EDB),
        background = MaterialTheme.colorScheme.surfaceContainerLowest,
        label = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val outline = MaterialTheme.colorScheme.outlineVariant
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val danger = MaterialTheme.colorScheme.error
    val painters: Map<DeviceType, VectorPainter> = DeviceType.entries.associateWith { rememberVectorPainter(DeviceIcons.iconFor(it, null)) }
    val customPainters: Map<String, VectorPainter> = DeviceIcons.options.associate { it.key to rememberVectorPainter(it.icon) }
    val devicesById = remember(s.devices) { s.devices.associateBy { it.id } }
    val shape = RoundedCornerShape(12.dp)
    val walls = remember(s.items) { s.items.filter { it.kind == PlanKind.WALL } }
    val screenDensity = LocalDensity.current.density

    fun view(w: Float, h: Float) = HeatGeometry.View(bounds, w, h, zoom, pan.x, pan.y)

    // ---- Conversión entre píxeles, metros y 0..1 del plano
    fun meters(v: HeatGeometry.View, px: Offset) = Offset(v.mx(px.x), v.my(px.y))
    fun frac(m: Offset) = Offset(
        m.x.coerceIn(-widthM, widthM * 2f) / widthM,
        m.y.coerceIn(-heightM, heightM * 2f) / heightM,
    )
    fun aM(i: PlanItem) = Offset(i.x1 * widthM, i.y1 * heightM)
    fun bM(i: PlanItem) = Offset(i.x2 * widthM, i.y2 * heightM)
    fun grid(m: Offset) = Offset((m.x / SNAP_M).roundToInt() * SNAP_M, (m.y / SNAP_M).roundToInt() * SNAP_M)
    /** Qué tan cerca (en metros) cuenta como "tocar" algo: unos 22 dp en pantalla. */
    fun reach(v: HeatGeometry.View) = max(0.3f, 22.dp.value * screenDensity / v.scale)

    /** Píxel → coordenadas 0..1 del plano, sin pegar a la cuadrícula (nombres y equipos). */
    fun toPlan(v: HeatGeometry.View, px: Offset) = frac(meters(v, px))

    /** La punta de pared más cercana a [m], si está a menos de [th] metros. */
    fun nearEndpoint(m: Offset, th: Float, exclude: Set<Long> = emptySet()): Offset? =
        walls.asSequence()
            .filter { it.id !in exclude }
            .flatMap { sequenceOf(aM(it), bM(it)) }
            .map { it to (it - m).getDistance() }
            .filter { it.second <= th }
            .minByOrNull { it.second }
            ?.first

    /** La pared más cercana a [m], si está a menos de [th] metros. */
    fun nearWall(m: Offset, th: Float, exclude: Set<Long> = emptySet()): PlanItem? =
        walls.asSequence()
            .filter { it.id !in exclude }
            .map { it to distSeg(m, aM(it), bM(it)) }
            .filter { it.second <= th }
            .minByOrNull { it.second }
            ?.first

    /** Endereza un trazo casi horizontal o vertical (a menos de ~12°). Todo en metros. */
    fun straighten(a: Offset, b: Offset): Offset {
        val dx = b.x - a.x
        val dy = b.y - a.y
        return when {
            abs(dy) < abs(dx) * 0.21f -> Offset(b.x, a.y)
            abs(dx) < abs(dy) * 0.21f -> Offset(a.x, b.y)
            else -> b
        }
    }

    /**
     * Dónde termina un trazo que empezó en [from] si el dedo está en [raw] (metros).
     * Prioridad: la punta de otra pared → el cruce con una pared cercana → la cuadrícula.
     * Devuelve el punto y si quedó "pegado" a algo.
     */
    fun snapEnd(from: Offset, raw: Offset, th: Float, exclude: Set<Long> = emptySet()): Pair<Offset, Boolean> {
        nearEndpoint(raw, th, exclude)?.takeIf { (it - from).getDistance() > 0.1f }?.let { return it to true }
        val c = straighten(from, grid(raw))
        val w = nearWall(c, th, exclude)?.takeIf { distSeg(from, aM(it), bM(it)) > 0.05f }
        if (w != null) {
            val hit = intersect(from, c, aM(w), bM(w)) ?: lerp(aM(w), bM(w), projT(c, aM(w), bM(w)))
            if ((hit - c).getDistance() <= th) return hit to true
        }
        return c to false
    }

    /** Empieza a mover: decide qué se arrastra según dónde tocó el dedo. */
    fun beginEdit(m: Offset, th: Float): EditDrag? {
        // 1) Nombres y equipos: se mueven enteros
        s.items.filter { !isSegment(it.kind) }
            .map { it to (aM(it) - m).getDistance() }
            .filter { it.second <= th }
            .minByOrNull { it.second }
            ?.let { (item, _) -> return EditDrag(m, listOf(item to 0), null, EditDrag.Mode.POINT) }

        // 2) La punta de una pared, puerta o ventana: se estira. Las paredes que comparten esa esquina la siguen.
        val ends = s.items.filter { isSegment(it.kind) }.flatMap { listOf(Triple(it, 1, aM(it)), Triple(it, 2, bM(it))) }
        val end = ends.map { it to (it.third - m).getDistance() }.filter { it.second <= th }.minByOrNull { it.second }?.first
        if (end != null) {
            val corner = end.third
            val joined = ends.filter { it.first.kind == PlanKind.WALL && it.first.id != end.first.id && (it.third - corner).getDistance() < 0.06f }
            val targets = listOf(end.first to end.second) + joined.map { it.first to it.second }
            val other = if (end.second == 1) bM(end.first) else aM(end.first)
            return EditDrag(corner, targets, other, EditDrag.Mode.ENDPOINT)
        }

        // 3) El medio de una pared: se mueve entera. Las paredes unidas se estiran y sus puertas/ventanas la acompañan.
        val seg = s.items.filter { isSegment(it.kind) }
            .map { it to distSeg(m, aM(it), bM(it)) }
            .filter { it.second <= th }
            .minByOrNull { it.second + if (it.first.kind == PlanKind.WALL) 0.1f else 0f }
            ?.first ?: return null
        val targets = mutableListOf(seg to 0)
        if (seg.kind == PlanKind.WALL) {
            val a = aM(seg)
            val b = bM(seg)
            s.items.filter { it.id != seg.id && isSegment(it.kind) }.forEach { o ->
                val oa = aM(o)
                val ob = bM(o)
                when {
                    // Puerta o ventana sobre esta pared
                    o.kind != PlanKind.WALL && distSeg(oa, a, b) < 0.12f && distSeg(ob, a, b) < 0.12f -> targets += o to 0
                    // Pared unida por una punta
                    o.kind == PlanKind.WALL && ((oa - a).getDistance() < 0.06f || (oa - b).getDistance() < 0.06f) -> targets += o to 1
                    o.kind == PlanKind.WALL && ((ob - a).getDistance() < 0.06f || (ob - b).getDistance() < 0.06f) -> targets += o to 2
                }
            }
        }
        return EditDrag(m, targets, null, EditDrag.Mode.TRANSLATE)
    }

    /** Cómo quedan los elementos si el dedo está en [m]. */
    fun dragEdit(d: EditDrag, m: Offset, th: Float): Map<Long, PlanItem> {
        val moving = d.targets.map { it.first.id }.toSet()
        fun withEnd(i: PlanItem, part: Int, p: Offset): PlanItem {
            val f = frac(p)
            return if (part == 1) i.copy(x1 = f.x, y1 = f.y) else i.copy(x2 = f.x, y2 = f.y)
        }
        return when (d.mode) {
            EditDrag.Mode.POINT -> {
                val (i, _) = d.targets.first()
                val f = frac(aM(i) + (m - d.startM))
                mapOf(i.id to i.copy(x1 = f.x, y1 = f.y, x2 = f.x, y2 = f.y))
            }
            EditDrag.Mode.ENDPOINT -> {
                val p = nearEndpoint(m, th, moving)
                    ?: d.anchorM?.let { straighten(it, grid(m)) }
                    ?: grid(m)
                d.targets.associate { (i, part) -> i.id to withEnd(i, part, p) }
            }
            EditDrag.Mode.TRANSLATE -> {
                val delta = grid(m - d.startM)
                d.targets.associate { (i, part) ->
                    i.id to when (part) {
                        0 -> {
                            val a = frac(aM(i) + delta)
                            val b = frac(bM(i) + delta)
                            i.copy(x1 = a.x, y1 = a.y, x2 = b.x, y2 = b.y)
                        }
                        1 -> withEnd(i, 1, aM(i) + delta)
                        else -> withEnd(i, 2, bM(i) + delta)
                    }
                }
            }
        }
    }

    /** Tramo a borrar entre dos puntos del dedo, pegado cada 25 cm a lo largo de la pared. */
    fun eraseRange(item: PlanItem, from: Offset, to: Offset): EraseSel {
        val a = aM(item)
        val b = bM(item)
        val len = (b - a).getDistance().coerceAtLeast(0.01f)
        fun snapT(t: Float): Float {
            val d = (t * len / SNAP_M).roundToInt() * SNAP_M
            return when {
                d < 0.15f -> 0f
                len - d < 0.15f -> 1f
                else -> d / len
            }
        }
        val t1 = snapT(projT(from, a, b))
        val t2 = snapT(projT(to, a, b))
        return EraseSel(item, minOf(t1, t2), maxOf(t1, t2))
    }

    fun finishErase(sel: EraseSel) {
        val a = aM(sel.item)
        val b = bM(sel.item)
        val len = (b - a).getDistance()
        if ((sel.t2 - sel.t1) * len < 0.1f) return
        val keep = buildList {
            if (sel.t1 * len >= 0.15f) add(frac(a) to frac(lerp(a, b, sel.t1)))
            if ((1f - sel.t2) * len >= 0.15f) add(frac(lerp(a, b, sel.t2)) to frac(b))
        }
        onEraseRange(sel.item, keep)
    }

    Box(
        Modifier
            .then(
                if (fullscreen) Modifier.fillMaxSize().clipToBounds()
                else Modifier.fillMaxWidth().aspectRatio(0.68f).clip(shape).border(1.dp, outline, shape),
            )
            .background(colors.background)
            // Dos dedos: acercar, alejar y mover la vista con cualquier herramienta.
            // "Ajustar foto": uno o dos dedos mueven y agrandan la foto en vez de la vista.
            .pointerInput(floor.id, adjustPhoto) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (adjustPhoto) {
                            val sc = view(size.width.toFloat(), size.height.toFloat()).scale
                            val p = event.calculatePan()
                            photoTransform(p.x / sc, p.y / sc, event.calculateZoom())
                            event.changes.forEach { it.consume() }
                        } else if (event.changes.count { it.pressed } >= 2) {
                            zoom = (zoom * event.calculateZoom()).coerceIn(MIN_ZOOM, MAX_ZOOM)
                            pan += event.calculatePan()
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                // Arrastrar: dibujar, mover, borrar un tramo o mover la vista
                .pointerInput(tool, floor.id, widthM, s.items) {
                    fun curView() = view(size.width.toFloat(), size.height.toFloat())
                    when (tool) {
                        PlanTool.WALL, PlanTool.DOOR, PlanTool.WINDOW -> detectDragGestures(
                            onDragStart = { pos ->
                                val v = curView()
                                val th = reach(v)
                                val raw = meters(v, pos)
                                val start: Offset
                                var snapped = false
                                if (tool == PlanTool.WALL) {
                                    // Empezar en la punta de otra pared las une; cerca de una pared, se apoya en ella (T)
                                    val e = nearEndpoint(raw, th)
                                    val w = if (e == null) nearWall(grid(raw), th * 0.7f) else null
                                    start = when {
                                        e != null -> e.also { snapped = true }
                                        w != null -> lerp(aM(w), bM(w), projT(grid(raw), aM(w), bM(w))).also { snapped = true }
                                        else -> grid(raw)
                                    }
                                    dragWall = null
                                } else {
                                    // Puertas y ventanas se apoyan sobre la pared más cercana
                                    val w = nearWall(raw, th * 1.5f)
                                    dragWall = w
                                    start = if (w != null) lerp(aM(w), bM(w), projT(grid(raw), aM(w), bM(w))) else grid(raw)
                                }
                                dragFrom = frac(start)
                                dragTo = dragFrom
                                snapMarks = if (snapped) listOf(frac(start)) else emptyList()
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val v = curView()
                                val th = reach(v)
                                val from = dragFrom ?: return@detectDragGestures
                                val fromM = Offset(from.x * widthM, from.y * heightM)
                                val raw = meters(v, change.position)
                                val w = dragWall
                                if (w != null) {
                                    dragTo = frac(lerp(aM(w), bM(w), projT(grid(raw), aM(w), bM(w))))
                                } else {
                                    val (end, snapped) = snapEnd(fromM, raw, th)
                                    dragTo = frac(end)
                                    snapMarks = snapMarks.take(1).filter { (it - from).getDistance() < 1e-4f } +
                                        if (snapped) listOf(frac(end)) else emptyList()
                                }
                            },
                            onDragEnd = {
                                val a = dragFrom
                                val b = dragTo
                                if (a != null && b != null) {
                                    val lenM = hypot((b.x - a.x) * widthM, (b.y - a.y) * heightM)
                                    if (lenM >= 0.3f) {
                                        val kind = when (tool) {
                                            PlanTool.DOOR -> PlanKind.DOOR
                                            PlanTool.WINDOW -> PlanKind.WINDOW
                                            else -> PlanKind.WALL
                                        }
                                        onSegment(kind, a, b)
                                    }
                                }
                                dragFrom = null; dragTo = null; dragWall = null; snapMarks = emptyList()
                            },
                            onDragCancel = { dragFrom = null; dragTo = null; dragWall = null; snapMarks = emptyList() },
                        )
                        PlanTool.EDIT -> detectDragGestures(
                            onDragStart = { pos ->
                                val v = curView()
                                editDrag = beginEdit(meters(v, pos), reach(v))
                                preview = emptyMap()
                            },
                            onDrag = { change, _ ->
                                val d = editDrag ?: return@detectDragGestures
                                change.consume()
                                val v = curView()
                                preview = dragEdit(d, meters(v, change.position), reach(v))
                            },
                            onDragEnd = {
                                val changed = preview.values.filter { p ->
                                    val o = s.items.firstOrNull { it.id == p.id }
                                    o == null || o.x1 != p.x1 || o.y1 != p.y1 || o.x2 != p.x2 || o.y2 != p.y2
                                }
                                if (changed.isNotEmpty()) onUpdate(changed)
                                editDrag = null
                                preview = emptyMap()
                            },
                            onDragCancel = { editDrag = null; preview = emptyMap() },
                        )
                        PlanTool.ERASE -> {
                            var startM = Offset.Zero
                            detectDragGestures(
                                onDragStart = { pos ->
                                    val v = curView()
                                    startM = meters(v, pos)
                                    val target = s.items.filter { isSegment(it.kind) }
                                        .map { it to distSeg(startM, aM(it), bM(it)) }
                                        .filter { it.second <= reach(v) }
                                        .minByOrNull { it.second }?.first
                                    eraseSel = target?.let { eraseRange(it, startM, startM) }
                                },
                                onDrag = { change, _ ->
                                    val sel = eraseSel ?: return@detectDragGestures
                                    change.consume()
                                    eraseSel = eraseRange(sel.item, startM, meters(curView(), change.position))
                                },
                                onDragEnd = {
                                    eraseSel?.let(::finishErase)
                                    eraseSel = null
                                },
                                onDragCancel = { eraseSel = null },
                            )
                        }
                        PlanTool.MOVE -> detectDragGestures { change, amount ->
                            change.consume()
                            pan += amount
                        }
                        else -> Unit
                    }
                }
                // Tocar: nombres, equipos y borrar algo completo
                .pointerInput(tool, floor.id, widthM, s.items) {
                    if (tool != PlanTool.LABEL && tool != PlanTool.DEVICE && tool != PlanTool.ERASE) return@pointerInput
                    detectTapGestures { pos ->
                        val v = view(size.width.toFloat(), size.height.toFloat())
                        when (tool) {
                            PlanTool.LABEL -> onLabel(toPlan(v, pos))
                            PlanTool.DEVICE -> onDevice(toPlan(v, pos))
                            PlanTool.ERASE -> {
                                val p = toPlan(v, pos)
                                nearest(s.items, p, widthM, heightM, maxM = max(0.6f, 24f / v.scale))?.let(onErase)
                            }
                            else -> Unit
                        }
                    }
                }
        ) {
            val v = view(size.width, size.height)
            fun px(f: Offset) = Offset(v.sx(f.x * widthM), v.sy(f.y * heightM))
            // Cuadrícula: líneas finas cada 1 m
            val grid = outline.copy(alpha = 0.35f)
            var gx = kotlin.math.floor(bounds.minX)
            while (gx <= bounds.maxX) {
                drawLine(grid, Offset(v.sx(gx), 0f), Offset(v.sx(gx), size.height), 1f); gx += 1f
            }
            var gy = kotlin.math.floor(bounds.minY)
            while (gy <= bounds.maxY) {
                drawLine(grid, Offset(0f, v.sy(gy)), Offset(size.width, v.sy(gy)), 1f); gy += 1f
            }
            // Foto del plano (Pro): de fondo, ajustada al piso sin deformarse, para calcar encima
            photo?.let { img ->
                val fw = widthM * v.scale
                val fh = heightM * v.scale
                val k = minOf(fw / img.width, fh / img.height) * photoScale
                val dw = (img.width * k).toInt().coerceAtLeast(1)
                val dh = (img.height * k).toInt().coerceAtLeast(1)
                val dx = (v.sx(0f) + (fw - dw) / 2f + photoDx * v.scale).toInt()
                val dy = (v.sy(0f) + (fh - dh) / 2f + photoDy * v.scale).toInt()
                drawImage(
                    img,
                    dstOffset = androidx.compose.ui.unit.IntOffset(dx, dy),
                    dstSize = androidx.compose.ui.unit.IntSize(dw, dh),
                    alpha = photoAlpha,
                )
                // Mientras se ajusta, un marco muestra el borde de la foto
                if (adjustPhoto) {
                    drawRect(
                        primary,
                        topLeft = Offset(dx.toFloat(), dy.toFloat()),
                        size = Size(dw.toFloat(), dh.toFloat()),
                        style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))),
                    )
                }
            }
            // (Sin contorno punteado: el piso se ve solo con la cuadrícula)

            // Lo que se está moviendo se dibuja ya en su nuevo lugar
            val shown = if (preview.isEmpty()) s.items else s.items.map { preview[it.id] ?: it }
            drawPlan(shown, v, widthM, heightM, colors, measurer)

            // Puntas de las paredes: ahí se puede empezar otra pared o estirar
            if (tool == PlanTool.WALL || tool == PlanTool.EDIT || tool == PlanTool.ERASE) {
                val dot = 3.5.dp.toPx()
                shown.filter { it.kind == PlanKind.WALL }.forEach { w ->
                    drawCircle(primary, radius = dot, center = px(Offset(w.x1, w.y1)))
                    drawCircle(primary, radius = dot, center = px(Offset(w.x2, w.y2)))
                }
            }
            // Lo que se está moviendo, resaltado
            if (preview.isNotEmpty()) {
                preview.values.filter { isSegment(it.kind) }.forEach { p ->
                    drawLine(primary.copy(alpha = 0.35f), px(Offset(p.x1, p.y1)), px(Offset(p.x2, p.y2)), max(8f, 0.3f * v.scale), StrokeCap.Round)
                }
                // Largo de la pared que se estira
                val d = editDrag
                if (d != null && d.mode == EditDrag.Mode.ENDPOINT) {
                    preview[d.targets.first().first.id]?.let { p ->
                        val pa = px(Offset(p.x1, p.y1))
                        val pb = px(Offset(p.x2, p.y2))
                        val lenM = hypot((p.x2 - p.x1) * widthM, (p.y2 - p.y1) * heightM)
                        val t = measurer.measure("${formatMeters(lenM)} m", TextStyle(color = onSurface, fontSize = 11.sp))
                        drawText(t, topLeft = Offset((pa.x + pb.x) / 2f - t.size.width / 2f, (pa.y + pb.y) / 2f - t.size.height - 6.dp.toPx()))
                    }
                }
            }

            // Equipos colocados
            val r = 13.dp.toPx()
            shown.filter { it.kind == PlanKind.DEVICE }.forEach { item ->
                val d = devicesById[item.deviceId] ?: return@forEach
                val c = Offset(v.sx(item.x1 * widthM), v.sy(item.y1 * heightM))
                drawCircle(Color.White, radius = r + 2.dp.toPx(), center = c)
                drawCircle(primary, radius = r, center = c)
                val painter = d.customIcon?.let { customPainters[it] } ?: painters[d.type]
                if (painter != null) {
                    val iconPx = r * 1.25f
                    translate(c.x - iconPx / 2f, c.y - iconPx / 2f) {
                        with(painter) { draw(Size(iconPx, iconPx), colorFilter = ColorFilter.tint(Color.White)) }
                    }
                }
                val name = d.displayName.let { if (it.length > 16) it.take(15) + "…" else it }
                val t = measurer.measure(name, TextStyle(color = onSurface, fontSize = 10.sp))
                drawText(t, topLeft = Offset(c.x - t.size.width / 2f, c.y + r + 3.dp.toPx()))
            }

            // Tramo que se va a borrar, en rojo
            eraseSel?.let { sel ->
                val a = px(Offset(sel.item.x1, sel.item.y1))
                val b = px(Offset(sel.item.x2, sel.item.y2))
                val pa = lerp(a, b, sel.t1)
                val pb = lerp(a, b, sel.t2)
                drawLine(danger.copy(alpha = 0.25f), a, b, max(8f, 0.3f * v.scale), StrokeCap.Round)
                drawLine(danger, pa, pb, max(5f, 0.2f * v.scale), StrokeCap.Butt)
                val lenM = (sel.t2 - sel.t1) * hypot((sel.item.x2 - sel.item.x1) * widthM, (sel.item.y2 - sel.item.y1) * heightM)
                if (lenM > 0.05f) {
                    val t = measurer.measure("−${formatMeters(lenM)} m", TextStyle(color = danger, fontSize = 11.sp))
                    drawText(t, topLeft = Offset((pa.x + pb.x) / 2f - t.size.width / 2f, (pa.y + pb.y) / 2f - t.size.height - 6.dp.toPx()))
                }
            }

            // Trazo que se está dibujando
            val a = dragFrom
            val b = dragTo
            if (a != null && b != null) {
                val color = when (tool) {
                    PlanTool.DOOR -> colors.door
                    PlanTool.WINDOW -> colors.window
                    else -> colors.wall
                }
                val pa = px(a)
                val pb = px(b)
                drawLine(color.copy(alpha = 0.6f), pa, pb, max(3f, 0.14f * v.scale), StrokeCap.Square)
                val lenM = hypot((b.x - a.x) * widthM, (b.y - a.y) * heightM)
                val t = measurer.measure("${formatMeters(lenM)} m", TextStyle(color = onSurface, fontSize = 11.sp))
                drawText(t, topLeft = Offset((pa.x + pb.x) / 2f - t.size.width / 2f, (pa.y + pb.y) / 2f - t.size.height - 6.dp.toPx()))
            }
            // Dónde se unió con otra pared
            snapMarks.forEach { m ->
                drawCircle(primary, radius = 9.dp.toPx(), center = px(m), style = Stroke(2.dp.toPx()))
            }
        }

        // Herramientas de dibujo: íconos a la derecha (la elegida, resaltada)
        Column(
            Modifier.align(Alignment.TopEnd).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            horizontalAlignment = Alignment.End,
        ) {
            PlanTool.entries.filter { it != PlanTool.MOVE }.forEach { t ->
                val selected = t == tool
                Row(verticalAlignment = Alignment.CenterVertically) {
                // El nombre de la herramienta elegida aparece al lado de su botón
                if (selected) {
                    Text(
                        t.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                FilledTonalIconButton(
                    onClick = { onTool(t) },
                    modifier = Modifier.size(40.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                ) {
                    Icon(t.icon, contentDescription = t.label, modifier = Modifier.size(22.dp))
                }
                }
            }
        }

        // Abajo: deshacer a la izquierda; pantalla completa, acercar y alejar al medio.
        // Todos del mismo tamaño y a la misma altura para que se vean parejos.
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp)) {
            PlanBarButton(Icons.AutoMirrored.Outlined.Undo, tr("Deshacer"), enabled = canUndo, modifier = Modifier.align(Alignment.CenterStart), onClick = onUndo)
            Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PlanBarButton(
                    if (fullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                    if (fullscreen) tr("Salir de pantalla completa") else tr("Pantalla completa"),
                    onClick = onToggleFullscreen,
                )
                PlanBarButton(Icons.Outlined.Add, tr("Acercar")) { zoom = (zoom * 1.4f).coerceAtMost(MAX_ZOOM) }
                PlanBarButton(Icons.Outlined.Remove, tr("Alejar")) { zoom = (zoom / 1.4f).coerceAtLeast(MIN_ZOOM) }
            }
        }
    }
}

/** Botón redondo de la barra de abajo del plano (todos iguales). */
@Composable
private fun PlanBarButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    FilledTonalIconButton(onClick = onClick, enabled = enabled, modifier = modifier.size(40.dp)) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp))
    }
}

/** Guía de 3 pasos que aparece la primera vez que se abre el plano. */
@Composable
private fun PlanGuideDialog(onDismiss: () -> Unit, onExample: (() -> Unit)?) {
    val steps = listOf(
        Triple(WallIcon, tr("Dibuja las paredes"), tr("Elige la pared y arrastra el dedo de una esquina a otra. Las paredes se unen solas en las esquinas.")),
        Triple(Icons.Outlined.DoorFront, tr("Pon puertas, ventanas y nombres"), tr("Dibuja las puertas y ventanas donde van y escribe el nombre de cada ambiente: sala, cocina, dormitorio…")),
        Triple(Icons.Outlined.Router, tr("Coloca tu router y tus equipos"), tr("Toca donde está cada uno. Luego mide la señal con el mapa de calor sobre tu propio plano.")),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Tu plano en 3 pasos")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                steps.forEachIndexed { i, (icon, title, text) ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("${i + 1}. $title", style = MaterialTheme.typography.titleSmall)
                            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Entendido")) } },
        dismissButton = if (onExample != null) {
            { TextButton(onClick = onExample) { Text(tr("Ver un ejemplo")) } }
        } else null,
    )
}

/** Leyenda: cómo se ve una pared, una puerta y una ventana en el plano. */
@Composable
private fun PlanLegend() {
    val wall = MaterialTheme.colorScheme.onSurface
    val bg = MaterialTheme.colorScheme.surfaceContainerLowest
    val colors = PlanDrawing.Colors(wall, Color(0xFFB7791F), Color(0xFF3B9EDB), bg, wall)
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(PlanKind.WALL to tr("Pared"), PlanKind.DOOR to tr("Puerta"), PlanKind.WINDOW to tr("Ventana")).forEach { (kind, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.Canvas(
                    Modifier.size(width = 34.dp, height = 22.dp).clip(RoundedCornerShape(4.dp)).background(bg),
                ) {
                    with(PlanDrawing) { drawLegendSymbol(kind, colors) }
                }
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private fun planHint(tool: PlanTool): String = when (tool) {
    PlanTool.WALL -> tr("Arrastra el dedo para dibujar una pared. Si empiezas o terminas en la punta de otra pared, se unen solas (ideal para las esquinas en L). Las líneas casi rectas se enderezan.")
    PlanTool.EDIT -> tr("Arrastra la punta de una pared para estirarla o girarla, o arrastra la pared desde el medio para moverla. Las paredes unidas se mueven juntas. También mueve nombres y equipos.")
    PlanTool.DOOR -> tr("Arrastra sobre una pared para marcar una puerta.")
    PlanTool.WINDOW -> tr("Arrastra sobre una pared para marcar una ventana.")
    PlanTool.LABEL -> tr("Toca dentro de un ambiente para ponerle nombre: sala, cocina, dormitorio…")
    PlanTool.DEVICE -> tr("Toca donde está un equipo y elige cuál es. Si colocas el router, también se usa en el mapa de calor.")
    PlanTool.ERASE -> tr("Toca algo para borrarlo completo, o arrastra el dedo sobre una pared para borrar solo ese tramo.")
    PlanTool.MOVE -> tr("Mueve el plano con un dedo y acerca o aleja con dos. Toca una herramienta de la derecha para dibujar; tócala otra vez para soltarla.")
}

/** El elemento del plano más cercano a un punto (0..1), si está a menos de [maxM] metros. */
private fun nearest(items: List<PlanItem>, p: Offset, widthM: Float, heightM: Float, maxM: Float): PlanItem? {
    fun distM(item: PlanItem): Float {
        val px = p.x * widthM
        val py = p.y * heightM
        val ax = item.x1 * widthM
        val ay = item.y1 * heightM
        val bx = item.x2 * widthM
        val by = item.y2 * heightM
        val dx = bx - ax
        val dy = by - ay
        val len2 = dx * dx + dy * dy
        if (len2 < 1e-6f) return hypot(px - ax, py - ay)
        val t = (((px - ax) * dx + (py - ay) * dy) / len2).coerceIn(0f, 1f)
        return hypot(px - (ax + t * dx), py - (ay + t * dy))
    }
    // Equipos y nombres primero: son más chicos y suelen estar encima de las paredes
    val ranked = items.sortedBy { if (it.kind == PlanKind.DEVICE || it.kind == PlanKind.LABEL) 0 else 1 }
    return ranked
        .map { it to distM(it) }
        .filter { it.second <= maxM }
        .minByOrNull { it.second + if (it.first.kind == PlanKind.DEVICE || it.first.kind == PlanKind.LABEL) 0f else 0.15f }
        ?.first
}

private fun formatMeters(m: Float): String =
    if (abs(m - m.roundToInt()) < 0.05f) m.roundToInt().toString() else String.format(java.util.Locale.US, "%.1f", m)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LabelDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val suggestions = listOf(
        tr("Sala"), tr("Cocina"), tr("Comedor"), tr("Dormitorio"), tr("Baño"),
        tr("Oficina"), tr("Pasillo"), tr("Lavandería"), tr("Garaje"), tr("Terraza"),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Nombre del ambiente")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = text, onValueChange = { text = it.take(24) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    suggestions.forEach { sug -> SuggestionChip(onClick = { text = sug }, label = { Text(sug) }) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text) }, enabled = text.isNotBlank()) { Text(tr("Guardar")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar")) } },
    )
}

@Composable
private fun DevicePickerDialog(devices: List<Device>, placed: Set<Long>, onDismiss: () -> Unit, onPick: (Device) -> Unit) {
    // El router primero, luego por nombre
    val sorted = remember(devices) {
        devices.sortedWith(compareByDescending<Device> { it.isGateway }.thenBy { it.displayName.lowercase() })
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("¿Qué equipo está aquí?")) },
        text = {
            if (sorted.isEmpty()) {
                Text(tr("Todavía no hay equipos. Escanea tu red primero."))
            } else {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(sorted, key = { it.id }) { d ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onPick(d) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    DeviceIcons.iconFor(d.type, d.customIcon),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(d.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (d.id in placed) tr("%1\$s · ya está en el plano (se moverá)", d.ip) else d.ip,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar")) } },
    )
}

/** Lista de diseños de casas: el primero gratis, los demás con Premium. */
@Composable
private fun TemplatePickerDialog(
    realPremium: Boolean,
    onPick: (com.xyntra.wifiscanner.ui.heat.PlanTemplate) -> Unit,
    onDismiss: () -> Unit,
) {
    val all = remember { listOf(com.xyntra.wifiscanner.ui.heat.PlanTemplates.basic()) + com.xyntra.wifiscanner.ui.heat.PlanTemplates.premium() }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Diseños de casas")) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    tr("Elige el que más se parezca a tu casa y después ajústalo: mueve paredes, puertas y ventanas."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                all.forEach { t ->
                    androidx.compose.material3.Card(
                        onClick = { onPick(t) },
                        colors = androidx.compose.material3.CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    ) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(t.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    t.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            when {
                                t.free -> com.xyntra.wifiscanner.ui.components.Tag(tr("Gratis"), com.xyntra.wifiscanner.ui.theme.StatusColors.good)
                                !realPremium -> ProTag()
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Cerrar")) } },
    )
}

package com.xyntra.wifiscanner.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import com.xyntra.wifiscanner.ui.heat.HeatExport
import com.xyntra.wifiscanner.ui.heat.HeatTexts
import java.io.File
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xyntra.wifiscanner.XyntraApp
import com.xyntra.wifiscanner.data.HeatFloor
import com.xyntra.wifiscanner.data.HeatPoint
import com.xyntra.wifiscanner.i18n.tr
import com.xyntra.wifiscanner.net.LatencyProbe
import com.xyntra.wifiscanner.net.NetworkInfoProvider
import com.google.ar.core.ArCoreApk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Resumen de un piso para comparar pisos entre sí. */
data class FloorSummary(val floorId: Long, val count: Int, val avg: Int?, val worst: Int?)

data class HeatMapState(
    val loading: Boolean = true,
    val noWifi: Boolean = false,
    val networkKey: String? = null,
    val gateway: String? = null,
    val floors: List<HeatFloor> = emptyList(),
    val selectedFloorId: Long? = null,
    val points: List<HeatPoint> = emptyList(),
    val summaries: List<FloorSummary> = emptyList(),
    /** Señal WiFi ahora mismo (dBm), actualizada cada segundo. */
    val liveRssi: Int? = null,
    /** Velocidad del WiFi ahora mismo (Mbps), si el teléfono la informa. */
    val liveMbps: Int? = null,
    /** El teléfono cambió de punto de acceso (repetidor/mesh) durante el recorrido. */
    val roaming: Boolean = false,
    /** Te conectaste a OTRA red WiFi durante el recorrido (nombre de la nueva); null si no. */
    val changedNetworkName: String? = null,
    /** Lugar del plano donde el usuario dice que está (0..1). */
    val cursorX: Float? = null,
    val cursorY: Float? = null,
    val selectedPointId: Long? = null,
    /** Paredes, puertas, ventanas y ambientes del plano de la casa de este piso (Premium). */
    val planItems: List<com.xyntra.wifiscanner.data.PlanItem> = emptyList(),
    val placingRouter: Boolean = false,
    val measuring: Boolean = false,
    val measureProgress: Float = 0f,
    val message: String? = null,
    /** El teléfono puede usar realidad aumentada (ARCore). */
    val arSupported: Boolean = false,
    /** Modo caminata: seguimos tus pasos y la brújula. */
    val walking: Boolean = false,
    /** Recorrido en pausa: no cuenta pasos ni mide hasta que toques "Continuar". */
    val walkPaused: Boolean = false,
    /** Borrador activo: pasar el dedo sobre el mapa borra los puntos que toca. */
    val erasing: Boolean = false,
    /** Cuántas pasadas del borrador se pueden deshacer. */
    val eraseUndoCount: Int = 0,
    val walkX: Float? = null,
    val walkY: Float? = null,
    /** Hacia dónde caminas, en radianes respecto a la parte de arriba del plano. */
    val walkHeading: Float = 0f,
    val steps: Int = 0,
    /** Largo de tu paso que la app fue aprendiendo (metros). */
    val stepM: Float = 0.65f,
    /** Aviso corto después de corregir el recorrido. */
    val walkInfo: String? = null,
    /** Cuánto giró el usuario el recorrido con la brújula (grados). */
    val walkRotationDeg: Float = 0f,
) {
    val selectedFloor: HeatFloor? get() = floors.firstOrNull { it.id == selectedFloorId }
    val selectedPoint: HeatPoint? get() = points.firstOrNull { it.id == selectedPointId }
}

class HeatMapViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as XyntraApp
    private val repo get() = app.repository
    private var liveJob: Job? = null
    /** Primer punto de acceso visto en este recorrido; si cambia, avisamos (roaming). */
    private var sessionBssid: String? = null
    /** Nombre de la red al empezar; si cambia, avisamos que cambiaste de red. */
    private var sessionSsid: String? = null
    private var measureJob: Job? = null

    private val _state = MutableStateFlow(HeatMapState())
    val state: StateFlow<HeatMapState> = _state.asStateFlow()

    /** Se llama al abrir la pantalla: carga los pisos de la red actual y empieza a leer la señal. */
    fun start() {
        if (liveJob?.isActive == true) return
        liveJob = viewModelScope.launch {
            val net = withContext(Dispatchers.IO) { NetworkInfoProvider.current(app) }
            if (net == null || !net.isWifi) {
                _state.update { it.copy(loading = false, noWifi = true) }
                return@launch
            }
            val key = net.key
            withContext(Dispatchers.IO) {
                if (repo.heatFloors(key).isEmpty()) repo.addHeatFloor(key, tr("Piso 1"))
            }
            _state.update { it.copy(networkKey = key, gateway = net.gateway, noWifi = false) }
            reload(selectFirst = _state.value.selectedFloorId == null)
            launch { checkAr() }
            sessionBssid = net.bssid
            sessionSsid = net.ssid
            while (isActive) {
                val n = withContext(Dispatchers.IO) { NetworkInfoProvider.current(app) }
                val b = n?.bssid
                val roamed = b != null && sessionBssid != null && b != sessionBssid
                if (b != null && sessionBssid == null) sessionBssid = b
                val newNet = if (n?.ssid != null && sessionSsid != null && n.ssid != sessionSsid) n.ssid else null
                _state.update {
                    it.copy(
                        liveRssi = n?.wifiRssi, liveMbps = n?.linkSpeedMbps,
                        roaming = it.roaming || roamed,
                        changedNetworkName = it.changedNetworkName ?: newNet,
                    )
                }
                delay(1000)
            }
        }
    }

    fun stop() {
        finishErase()
        liveJob?.cancel()
        measureJob?.cancel()
        stopWalk()
        _state.update { it.copy(measuring = false) }
    }

    /** ARCore a veces tarda en responder si el teléfono es compatible: preguntamos unas veces. */
    private suspend fun checkAr() {
        repeat(10) {
            val a = try { ArCoreApk.getInstance().checkAvailability(app) } catch (_: Throwable) { return }
            if (!a.isTransient) {
                _state.update { it.copy(arSupported = a.isSupported) }
                return
            }
            delay(300)
        }
    }

    private suspend fun reload(selectFirst: Boolean = false) {
        val key = _state.value.networkKey ?: return
        val (floors, summaries) = withContext(Dispatchers.IO) {
            val f = repo.heatFloors(key)
            f to f.map { floor ->
                val pts = repo.heatPoints(floor.id)
                FloorSummary(
                    floor.id, pts.size,
                    pts.takeIf { it.isNotEmpty() }?.map { it.rssi }?.average()?.roundToInt(),
                    pts.minOfOrNull { it.rssi },
                )
            }
        }
        val current = _state.value.selectedFloorId
        val selected = if (selectFirst || floors.none { it.id == current }) floors.firstOrNull()?.id else current
        // Si justo estás moviendo el mapa, se quedan las posiciones de la pantalla (aún sin guardar)
        val onScreen = _state.value.points.associateBy { it.id }
        val points = selected?.let { id -> withContext(Dispatchers.IO) { repo.heatPoints(id) } }.orEmpty()
            .filter { it.id !in pendingErase }
            .map { p -> if (p.id in movedIds) onScreen[p.id] ?: p else p }
        val plan = selected?.let { id -> withContext(Dispatchers.IO) { repo.planItems(id) } }.orEmpty()
        _state.update {
            it.copy(
                loading = false, floors = floors, summaries = summaries, selectedFloorId = selected, points = points,
                planItems = plan,
                selectedPointId = it.selectedPointId?.takeIf { id -> points.any { p -> p.id == id } },
            )
        }
    }

    fun selectFloor(id: Long) {
        if (_state.value.measuring) return
        stopWalk()
        finishErase()
        _state.update { it.copy(selectedFloorId = id, cursorX = null, cursorY = null, selectedPointId = null, placingRouter = false, message = null) }
        viewModelScope.launch { reload() }
    }

    fun addFloor(name: String) {
        val key = _state.value.networkKey ?: return
        viewModelScope.launch {
            val id = withContext(Dispatchers.IO) { repo.addHeatFloor(key, name.trim().ifEmpty { tr("Piso %1\$s", _state.value.floors.size + 1) }) }
            _state.update { it.copy(selectedFloorId = id, cursorX = null, cursorY = null, selectedPointId = null) }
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

    fun deleteFloor() {
        val id = _state.value.selectedFloorId ?: return
        val key = _state.value.networkKey ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repo.deleteHeatFloor(id)
                if (repo.heatFloors(key).isEmpty()) repo.addHeatFloor(key, tr("Piso 1"))
            }
            reload(selectFirst = true)
        }
    }

    fun resetRoamingWarning() {
        sessionBssid = null
        sessionSsid = null
        _state.update { it.copy(roaming = false, changedNetworkName = null) }
    }

    /** El usuario eligió hacer el mapa con la red NUEVA: recargamos sus pisos. */
    fun useCurrentNetwork() {
        viewModelScope.launch {
            val net = withContext(Dispatchers.IO) { NetworkInfoProvider.current(app) } ?: return@launch
            val key = net.key
            withContext(Dispatchers.IO) {
                if (repo.heatFloors(key).isEmpty()) repo.addHeatFloor(key, tr("Piso 1"))
            }
            sessionBssid = net.bssid
            sessionSsid = net.ssid
            _state.update {
                it.copy(
                    networkKey = key, gateway = net.gateway,
                    roaming = false, changedNetworkName = null,
                    selectedFloorId = null, selectedPointId = null,
                    cursorX = null, cursorY = null,
                )
            }
            reload(selectFirst = true)
        }
    }

    /** El usuario eligió SEGUIR con la red anterior: dejamos de preguntar por la nueva. */
    fun keepCurrentNetwork() {
        viewModelScope.launch {
            val net = withContext(Dispatchers.IO) { NetworkInfoProvider.current(app) }
            sessionSsid = net?.ssid // ya no vuelve a avisar por esta red
            _state.update { it.copy(changedNetworkName = null) }
        }
    }

    fun clearFloor() {
        val id = _state.value.selectedFloorId ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.clearHeatPoints(id) }
            _state.update { it.copy(selectedPointId = null) }
            reload()
        }
    }

    fun startPlacingRouter() = _state.update { it.copy(placingRouter = true, selectedPointId = null, message = null) }

    fun cancelPlacingRouter() = _state.update { it.copy(placingRouter = false) }

    fun removeRouter() {
        val id = _state.value.selectedFloorId ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.setHeatRouter(id, null, null) }
            reload()
        }
    }

    /**
     * Toque en el plano. Si cae sobre un punto ya medido, lo selecciona; si estamos
     * marcando el router, lo ubica ahí; si no, mueve la cruz a ese lugar.
     */
    fun tap(x: Float, y: Float, hitPointId: Long?) {
        val s = _state.value
        if (s.measuring) return
        if (s.walking) {
            // En pausa: tocar el plano solo te lleva ahí (lo caminado antes no se toca)
            if (s.walkPaused) {
                val wx = s.walkX ?: return
                val wy = s.walkY ?: return
                moveMe(x - wx, y - wy)
                return
            }
            // Durante el recorrido, tocar el plano corrige dónde estás (y el camino ya pintado)
            correctWalk(x, y)
            return
        }
        if (s.placingRouter) {
            val id = s.selectedFloorId ?: return
            viewModelScope.launch {
                withContext(Dispatchers.IO) { repo.setHeatRouter(id, x, y) }
                _state.update { it.copy(placingRouter = false) }
                reload()
            }
            return
        }
        if (hitPointId != null) {
            _state.update { it.copy(selectedPointId = if (it.selectedPointId == hitPointId) null else hitPointId, message = null) }
        } else {
            _state.update { it.copy(cursorX = x, cursorY = y, selectedPointId = null, message = null) }
        }
    }

    fun setFloorWidth(widthM: Float) {
        val id = _state.value.selectedFloorId ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.setHeatFloorWidth(id, widthM.coerceIn(3f, 60f)) }
            reload()
        }
    }

    // ------------------------------------------------------------ modo caminata

    private val sensors = app.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private var listener: SensorEventListener? = null
    private var azimuth = 0f
    private var refAzimuth: Float? = null
    private var accFiltered = SensorManager.GRAVITY_EARTH
    private var aboveThreshold = false
    private var lastStepAt = 0L
    private var lastSampleX = 0f
    private var lastSampleY = 0f
    private var lastSampleAt = 0L
    private val rotation = FloatArray(9)

    // ---- Corrección del recorrido (todo en metros dentro del piso)
    /** Una muestra guardada en este recorrido: dónde quedó y cuántos metros llevabas al tomarla. */
    private class WalkSample(val id: Long, var xM: Float, var yM: Float, val dist: Float)
    private val walkSamples = ArrayList<WalkSample>()
    /** Metros caminados en este recorrido (según los pasos). */
    private var walkDist = 0f
    /** Desde dónde se cuenta el tramo actual: la última vez que tocaste dónde estabas. */
    private var anchorXM = 0f
    private var anchorYM = 0f
    private var anchorDist = 0f
    private var anchorAt = 0L
    private var anchorSteps = 0
    /** Dónde empezó el recorrido (para girarlo). */
    private var startXM = 0f
    private var startYM = 0f
    /** Giro que el usuario le dio al recorrido con la brújula (radianes). */
    private var headingOffset = 0f
    /** Desvío del giroscopio que la app va descontando sola mientras caminas derecho. */
    private var driftBias = 0f
    /** Último giro leído del sensor (con tu corrección de brújula, sin enderezar). */
    private var rawHeading = 0f
    private val stepM = STEP_M
    /** Detector de pasos: último valle, y pasos "candidatos" antes de empezar a contar. */
    private var belowValley = true
    private var pendingSteps = 0

    private fun floorH(widthM: Float) = widthM / 0.75f

    /**
     * Empieza en la cruz. La dirección en que miras al empezar es la "parte de
     * arriba" del plano; desde ahí contamos pasos (con el acelerómetro) y giros
     * (con el giroscopio/brújula) para saber por dónde vas.
     */
    fun startWalk() {
        val s = _state.value
        // Si no tocaste el plano, empezamos en el centro
        val x = s.cursorX ?: 0.5f
        val y = s.cursorY ?: 0.5f
        val sm = sensors ?: return
        val rot = sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) ?: sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (rot == null || acc == null) {
            _state.update { it.copy(message = tr("Tu teléfono no tiene los sensores necesarios para el modo caminata. Mide punto por punto.")) }
            return
        }
        refAzimuth = null
        val widthM = s.selectedFloor?.widthM ?: 12f
        finishErase()
        walkSamples.clear()
        walkDist = 0f
        startXM = x * widthM
        startYM = y * floorH(widthM)
        anchorXM = startXM
        anchorYM = startYM
        anchorDist = 0f
        anchorAt = System.currentTimeMillis()
        anchorSteps = 0
        headingOffset = 0f
        driftBias = 0f
        rawHeading = 0f
        belowValley = true
        pendingSteps = 0
        accFiltered = SensorManager.GRAVITY_EARTH
        aboveThreshold = false
        lastSampleX = x
        lastSampleY = y
        lastSampleAt = 0L
        _state.update {
            it.copy(
                walking = true, walkPaused = false, walkX = x, walkY = y, steps = 0, cursorX = null, cursorY = null,
                selectedPointId = null, message = null, walkInfo = null, walkRotationDeg = 0f,
            )
        }
        lastStepAt = 0L
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                when (e.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> onAccel(e.values)
                    else -> onRotation(e.values)
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        listener = l
        sm.registerListener(l, rot, SensorManager.SENSOR_DELAY_GAME)
        sm.registerListener(l, acc, SensorManager.SENSOR_DELAY_GAME)
        // La primera muestra, justo donde empiezas
        sampleAt(x, y, force = true)
    }

    fun stopWalk() {
        listener?.let { sensors?.unregisterListener(it) }
        listener = null
        if (_state.value.walking) _state.update { it.copy(walking = false, walkPaused = false) }
    }

    // ---- Borrador ----
    // Los puntos que tocas se esconden al momento; se borran de verdad al tocar "Listo"
    // (así "Deshacer" los devuelve tal cual, con su hora y su señal).
    private val eraseStrokes = ArrayList<List<HeatPoint>>()
    private val pendingErase = mutableSetOf<Long>()
    private var strokeOpen = false

    fun startErase() {
        val st = _state.value
        // También se puede borrar mientras caminas (el recorrido sigue)
        if (st.measuring || st.points.isEmpty()) return
        eraseStrokes.clear()
        strokeOpen = false
        _state.update {
            it.copy(
                erasing = true, eraseUndoCount = 0, selectedPointId = null, cursorX = null, cursorY = null,
                placingRouter = false, message = null,
            )
        }
    }

    /** Quita los puntos que toca el dedo. newStroke = el dedo recién se apoyó (una pasada nueva). */
    fun erasePoints(ids: Set<Long>, newStroke: Boolean) {
        if (!_state.value.erasing) return
        if (newStroke) strokeOpen = true
        if (ids.isEmpty()) return
        val gone = _state.value.points.filter { it.id in ids }
        if (gone.isEmpty()) return
        if (strokeOpen || eraseStrokes.isEmpty()) {
            eraseStrokes.add(gone)
            strokeOpen = false
        } else {
            eraseStrokes[eraseStrokes.lastIndex] = eraseStrokes.last() + gone
        }
        val goneIds = gone.map { it.id }.toSet()
        pendingErase += goneIds
        _state.update { it.copy(points = it.points.filter { p -> p.id !in goneIds }, eraseUndoCount = eraseStrokes.size) }
    }

    /** Devuelve los puntos de la última pasada del borrador. */
    fun undoErase() {
        if (eraseStrokes.isEmpty()) return
        val last = eraseStrokes.removeAt(eraseStrokes.lastIndex)
        pendingErase -= last.map { it.id }.toSet()
        _state.update { it.copy(points = (it.points + last).sortedBy { p -> p.at }, eraseUndoCount = eraseStrokes.size) }
    }

    /** "Listo": se borran de verdad los puntos quitados con el borrador. */
    fun finishErase() {
        val ids = pendingErase.toList()
        pendingErase.clear()
        eraseStrokes.clear()
        strokeOpen = false
        if (_state.value.erasing) _state.update { it.copy(erasing = false, eraseUndoCount = 0) }
        // Lo movido o girado que falte guardar va en la misma tanda, antes de recargar,
        // para que la recarga no lo pise
        val moves = takePendingMoves()
        if (ids.isEmpty() && moves.isEmpty()) return
        walkSamples.removeAll { it.id in ids }
        viewModelScope.launch {
            withContext(Dispatchers.IO + NonCancellable) {
                moves.forEach { repo.moveHeatPoint(it.id, it.x, it.y) }
                ids.forEach { repo.deleteHeatPoint(it) }
            }
            reload()
        }
    }

    private fun onRotation(v: FloatArray) {
        SensorManager.getRotationMatrixFromVector(rotation, v)
        // "Adelante": con el teléfono acostado o inclinado usamos solo el borde superior, que no
        // se tuerce si ladeas un poco la mano (antes se sumaba la cámara y, con el teléfono
        // inclinado y ladeado, la flecha se iba varios grados hacia un lado). Solo si lo llevas
        // casi parado usamos la dirección de la cámara; entre medio se mezclan suave.
        val yE = rotation[1]
        val yN = rotation[4]
        val camE = -rotation[2]
        val camN = -rotation[5]
        val yLen = hypot(yE, yN)
        val camLen = hypot(camE, camN)
        val w = ((yLen - 0.35f) / 0.3f).coerceIn(0f, 1f)
        var east = 0f
        var north = 0f
        if (yLen > 0.05f) { east += w * yE / yLen; north += w * yN / yLen }
        if (camLen > 0.05f) { east += (1 - w) * camE / camLen; north += (1 - w) * camN / camLen }
        if (hypot(east, north) < 0.2f) return
        azimuth = atan2(east, north)
        val ref = refAzimuth ?: azimuth.also { refAzimuth = it }
        rawHeading = azimuth - ref + headingOffset
        val h = rawHeading + driftBias
        // Al soltar la brújula vuelve el enderezado automático (con tu corrección incluida)
        _state.update { it.copy(walkHeading = if (adjustingHeading) h else snapToWalls(h)) }
    }

    /**
     * En una casa casi siempre caminas derecho, siguiendo las paredes (arriba, abajo, izquierda,
     * derecha del plano). Si el giro está cerca de una de esas 4 direcciones, lo enderezamos:
     * así el pequeño desvío del sensor no hace que el camino se vaya en diagonal.
     */
    /**
     * El giroscopio se va corriendo de a poco (unos grados por minuto). Antes eso se acumulaba
     * hasta pasar el límite del enderezado y el camino saltaba de golpe en diagonal. Ahora, en
     * cada paso que das casi derecho junto a una pared, la app descuenta un poquito de ese
     * desvío, así nunca llega a acumularse.
     */
    private fun learnDrift() {
        if (adjustingHeading) return
        val h = rawHeading + driftBias
        val quarter = PI_F / 2f
        val err = kotlin.math.round(h / quarter) * quarter - h
        if (kotlin.math.abs(err) <= LEARN_RAD) driftBias += err * 0.2f
    }

    private fun snapToWalls(h: Float): Float {
        val quarter = PI_F / 2f
        val nearest = kotlin.math.round(h / quarter) * quarter
        return if (kotlin.math.abs(h - nearest) <= SNAP_RAD) nearest else h
    }

    /**
     * Reconoce un paso: la aceleración sube bien por encima de la gravedad (el pie apoya) y
     * después baja por debajo (el cuerpo sube). Para no avanzar cuando estás quieto y solo
     * mueves la mano: umbrales más exigentes, un ritmo de paso real (0,3 a 2 s) y los dos
     * primeros pasos solo cuentan si llega un tercero seguido (es decir, si de verdad caminas).
     */
    /** Pausa el recorrido: puedes moverte sin que cuente pasos ni mida. */
    fun pauseWalk() {
        if (!_state.value.walking) return
        _state.update { it.copy(walkPaused = true) }
    }

    /** Sigue el recorrido desde donde está el punto azul (si te moviste, tócalo antes en el plano). */
    fun resumeWalk() {
        val s = _state.value
        if (!s.walking || !s.walkPaused) return
        // La detección de pasos empieza de cero, como al arrancar
        pendingSteps = 0
        lastStepAt = 0L
        belowValley = true
        aboveThreshold = false
        accFiltered = SensorManager.GRAVITY_EARTH
        _state.update { it.copy(walkPaused = false) }
        val x = s.walkX ?: return
        val y = s.walkY ?: return
        sampleAt(x, y, force = true)
    }

    private fun onAccel(v: FloatArray) {
        if (_state.value.walkPaused) return
        val mag = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
        accFiltered = accFiltered * 0.75f + mag * 0.25f
        val now = System.currentTimeMillis()
        if (accFiltered < STEP_LOW) belowValley = true
        if (belowValley && accFiltered > STEP_HIGH) {
            belowValley = false
            val gap = now - lastStepAt
            if (gap < 300) return
            lastStepAt = now
            if (gap > 2000) {
                // Después de una pausa: esperamos a ver si sigues caminando
                pendingSteps = 1
                return
            }
            if (pendingSteps in 1..2) {
                pendingSteps++
                if (pendingSteps < 3) return
                // Ya son 3 seguidos: caminas de verdad, contamos también los dos de espera
                pendingSteps = 0
                onStep(); onStep()
            }
            onStep()
        }
    }

    private fun onStep() {
        val s = _state.value
        if (s.walkPaused) return
        val floor = s.selectedFloor ?: return
        val x0 = s.walkX ?: return
        val y0 = s.walkY ?: return
        learnDrift()
        val heading = if (adjustingHeading) rawHeading + driftBias else snapToWalls(rawHeading + driftBias)
        val widthM = floor.widthM
        val heightM = widthM / 0.75f
        // Sin límites: si caminas fuera del recuadro, el mapa se agranda para mostrarlo
        val rawX = x0 + sin(heading) * stepM / widthM
        val rawY = y0 - cos(heading) * stepM / heightM
        // Con un plano dibujado, el paso no puede atravesar una pared: o pasa por una puerta,
        // o se desliza a lo largo de la pared. Así los pequeños errores de giro no te sacan
        // de la habitación ni de la casa.
        // Prueba: las paredes ya no frenan el recorrido (constrainStep queda sin usar por ahora)
        val x = rawX
        val y = rawY
        walkDist += stepM
        _state.update { it.copy(walkX = x, walkY = y, steps = it.steps + 1) }
        sampleAt(x, y, force = false)
    }

    /**
     * Ajusta un paso para que no cruce paredes del plano (sí puede pasar por puertas).
     * Todo en fracciones del piso; los cálculos, en metros.
     */
    private fun constrainStep(
        x0: Float, y0: Float, x1: Float, y1: Float,
        plan: List<com.xyntra.wifiscanner.data.PlanItem>, widthM: Float, heightM: Float,
    ): Pair<Float, Float> {
        val walls = plan.filter {
            it.kind == com.xyntra.wifiscanner.data.PlanKind.WALL || it.kind == com.xyntra.wifiscanner.data.PlanKind.WINDOW
        }
        if (walls.isEmpty()) return x1 to y1
        val doors = plan.filter { it.kind == com.xyntra.wifiscanner.data.PlanKind.DOOR }
        val ax = x0 * widthM; val ay = y0 * heightM
        var bx = x1 * widthM; var by = y1 * heightM

        fun blocking(ex: Float, ey: Float): com.xyntra.wifiscanner.data.PlanItem? = walls.firstOrNull { w ->
            val hit = segHit(ax, ay, ex, ey, w.x1 * widthM, w.y1 * heightM, w.x2 * widthM, w.y2 * heightM) ?: return@firstOrNull false
            // Cerca de una puerta (menos de 0,9 m) sí se puede pasar
            doors.none { d -> distToSeg(hit.first, hit.second, d.x1 * widthM, d.y1 * heightM, d.x2 * widthM, d.y2 * heightM) < 0.9f }
        }

        val wall = blocking(bx, by) ?: return x1 to y1
        // Deslizar a lo largo de la pared: se queda solo la parte del paso paralela a ella
        val wx = (wall.x2 - wall.x1) * widthM; val wy = (wall.y2 - wall.y1) * heightM
        val len = hypot(wx, wy)
        if (len < 1e-3f) return x0 to y0
        val ux = wx / len; val uy = wy / len
        val dot = (bx - ax) * ux + (by - ay) * uy
        bx = ax + dot * ux * 0.9f
        by = ay + dot * uy * 0.9f
        // Si deslizando igual choca con otra pared (una esquina), se queda donde estaba
        return if (blocking(bx, by) != null) x0 to y0 else (bx / widthM) to (by / heightM)
    }

    /** Punto donde se cruzan los segmentos A-B y C-D, o null si no se cruzan. */
    private fun segHit(
        ax: Float, ay: Float, bx: Float, by: Float,
        cx: Float, cy: Float, dx: Float, dy: Float,
    ): Pair<Float, Float>? {
        val r1 = bx - ax; val r2 = by - ay
        val s1 = dx - cx; val s2 = dy - cy
        val den = r1 * s2 - r2 * s1
        if (kotlin.math.abs(den) < 1e-6f) return null
        val t = ((cx - ax) * s2 - (cy - ay) * s1) / den
        val u = ((cx - ax) * r2 - (cy - ay) * r1) / den
        return if (t in 0f..1f && u in 0f..1f) (ax + t * r1) to (ay + t * r2) else null
    }

    private fun distToSeg(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val vx = bx - ax; val vy = by - ay
        val l2 = vx * vx + vy * vy
        val t = if (l2 < 1e-6f) 0f else (((px - ax) * vx + (py - ay) * vy) / l2).coerceIn(0f, 1f)
        return hypot(px - (ax + t * vx), py - (ay + t * vy))
    }

    /**
     * Tocaste dónde estás de verdad. Dos cosas:
     * 1. El tramo caminado desde la última corrección se "endereza": cada punto se mueve una parte
     *    del error, según cuánto habías caminado (los del principio casi nada, los del final todo).
     * 2. Desde aquí empieza un tramo nuevo.
     */
    private fun correctWalk(x: Float, y: Float) {
        val s = _state.value
        val floor = s.selectedFloor ?: return
        val px = s.walkX ?: return
        val py = s.walkY ?: return
        val widthM = floor.widthM
        val heightM = floorH(widthM)
        val now = System.currentTimeMillis()
        val tx = x * widthM
        val ty = y * heightM
        val ex = tx - px * widthM
        val ey = ty - py * heightM

        // 1) Enderezar el tramo
        val segLen = walkDist - anchorDist
        val moved = ArrayList<WalkSample>()
        if (segLen > 0.01f) {
            walkSamples.filter { it.dist > anchorDist }.forEach { w ->
                val k = ((w.dist - anchorDist) / segLen).coerceIn(0f, 1f)
                w.xM += ex * k
                w.yM += ey * k
                moved += w
            }
        }

        val info = tr("Camino corregido.")

        // 3) Tramo nuevo desde aquí
        anchorXM = tx
        anchorYM = ty
        anchorDist = walkDist
        anchorAt = now
        anchorSteps = s.steps
        lastSampleX = x
        lastSampleY = y
        applyMoved(moved, floor.id, widthM) { it.copy(walkX = x, walkY = y, walkInfo = info) }
    }

    /**
     * Gira todo el recorrido [deg] grados alrededor de donde empezaste (por si arrancaste
     * mirando hacia otro lado). Los pasos que vengan después también siguen el giro.
     */
    fun rotateWalk(deg: Float) {
        val s = _state.value
        if (!s.walking) return
        val floor = s.selectedFloor ?: return
        val widthM = floor.widthM
        val heightM = floorH(widthM)
        val d = deg * PI_F / 180f
        fun rot(xM: Float, yM: Float): Pair<Float, Float> {
            val vx = xM - startXM
            val vy = yM - startYM
            val r = hypot(vx, vy)
            if (r < 1e-4f) return xM to yM
            val h = atan2(vx, -vy) + d
            return (startXM + r * sin(h)) to (startYM - r * cos(h))
        }
        walkSamples.forEach { w -> rot(w.xM, w.yM).let { (a, b) -> w.xM = a; w.yM = b } }
        rot(anchorXM, anchorYM).let { (a, b) -> anchorXM = a; anchorYM = b }
        val (cx, cy) = rot((s.walkX ?: 0f) * widthM, (s.walkY ?: 0f) * heightM)
        headingOffset += d
        lastSampleX = cx / widthM
        lastSampleY = cy / heightM
        applyMoved(walkSamples.toList(), floor.id, widthM) {
            it.copy(walkX = cx / widthM, walkY = cy / heightM, walkHeading = it.walkHeading + d, walkRotationDeg = it.walkRotationDeg + deg)
        }
    }

    /**
     * Brújula: corrige solo hacia dónde miras (la flecha azul). El camino ya hecho no se mueve;
     * los pasos que vengan salen en la dirección corregida.
     */
    /** Mientras la brújula está activa no se endereza solo, para que puedas girar la flecha libre. */
    private var adjustingHeading = false

    fun setAdjustingHeading(active: Boolean) {
        adjustingHeading = active
    }

    fun turnHeading(deg: Float) {
        if (!_state.value.walking) return
        val d = deg * PI_F / 180f
        headingOffset += d
        _state.update { it.copy(walkHeading = it.walkHeading + d, walkRotationDeg = it.walkRotationDeg + deg) }
    }

    /**
     * Flechas: lleva el punto azul (tú) a otro lugar del plano, como un mouse. El mapa no se
     * mueve; desde ahí siguen tus pasos.
     */
    fun moveMe(dx: Float, dy: Float) {
        val s = _state.value
        if (!s.walking) return
        val floor = s.selectedFloor ?: return
        val x = (s.walkX ?: return) + dx
        val y = (s.walkY ?: return) + dy
        val widthM = floor.widthM
        anchorXM = x * widthM
        anchorYM = y * floorH(widthM)
        anchorDist = walkDist
        anchorAt = System.currentTimeMillis()
        anchorSteps = s.steps
        lastSampleX = x
        lastSampleY = y
        _state.update { it.copy(walkX = x, walkY = y) }
    }

    /** Enderezar el mapa (girar): gira solo el mapa de calor del piso, no tu punto ni tu flecha. */
    fun rotateMap(deg: Float) = rotateAll(deg)

    /** Gira todos los puntos del piso alrededor de su centro (se guarda al soltar el dedo). */
    private fun rotateAll(deg: Float) {
        val s = _state.value
        val floor = s.selectedFloor ?: return
        if (s.points.isEmpty()) return
        val widthM = floor.widthM
        val heightM = floorH(widthM)
        val cx = s.points.map { it.x * widthM }.average().toFloat()
        val cy = s.points.map { it.y * heightM }.average().toFloat()
        val d = deg * PI_F / 180f
        val c = kotlin.math.cos(d)
        val sn = sin(d)
        fun rot(xM: Float, yM: Float): Pair<Float, Float> {
            val vx = xM - cx
            val vy = yM - cy
            return (cx + vx * c - vy * sn) to (cy + vx * sn + vy * c)
        }
        // Los puntos del recorrido en curso también, para que sigan coincidiendo
        walkSamples.forEach { w -> rot(w.xM, w.yM).let { (x, y) -> w.xM = x; w.yM = y } }
        movedIds += s.points.map { it.id }
        _state.update { st ->
            st.copy(points = st.points.map { p -> rot(p.x * widthM, p.y * heightM).let { (x, y) -> p.copy(x = x / widthM, y = y / heightM) } })
        }
    }

    /** Puntos movidos o girados con el dedo que falta guardar. */
    private val movedIds = mutableSetOf<Long>()

    /** Mover el mapa (dx, dy en fracciones del piso): se corre solo el mapa de calor, tú te quedas donde estás. */
    fun nudgeMap(dx: Float, dy: Float) {
        val s = _state.value
        val floor = s.selectedFloor ?: return
        val widthM = floor.widthM
        val heightM = floorH(widthM)
        walkSamples.forEach { it.xM += dx * widthM; it.yM += dy * heightM }
        movedIds += s.points.map { it.id }
        _state.update { st -> st.copy(points = st.points.map { p -> p.copy(x = p.x + dx, y = p.y + dy) }) }
    }

    /** Al soltar el dedo (mover o girar): se guardan las posiciones nuevas. */
    fun endMapAdjust() {
        val pts = takePendingMoves()
        if (pts.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO + NonCancellable) { pts.forEach { repo.moveHeatPoint(it.id, it.x, it.y) } }
    }

    /** Los puntos movidos o girados que aún no se guardaron (y los da por guardados). */
    private fun takePendingMoves(): List<HeatPoint> {
        if (movedIds.isEmpty()) return emptyList()
        val ids = movedIds.toSet()
        movedIds.clear()
        return _state.value.points.filter { it.id in ids }
    }

    /** Guarda las nuevas posiciones de [moved] y actualiza la pantalla. */
    private fun applyMoved(moved: List<WalkSample>, floorId: Long, widthM: Float, extra: (HeatMapState) -> HeatMapState) {
        val heightM = floorH(widthM)
        val byId = moved.associate { it.id to (it.xM / widthM to it.yM / heightM) }
        _state.update { st ->
            val pts = if (st.selectedFloorId != floorId) st.points else st.points.map { p ->
                byId[p.id]?.let { (nx, ny) -> p.copy(x = nx, y = ny) } ?: p
            }
            extra(st.copy(points = pts))
        }
        if (byId.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            byId.forEach { (id, xy) -> repo.moveHeatPoint(id, xy.first, xy.second) }
        }
    }

    /** Guarda la señal en el lugar actual si avanzaste lo suficiente desde la última muestra. */
    private fun sampleAt(x: Float, y: Float, force: Boolean) {
        val s = _state.value
        val floor = s.selectedFloor ?: return
        val rssi = s.liveRssi ?: return
        val dist = hypot((x - lastSampleX) * floor.widthM, (y - lastSampleY) * floor.widthM / 0.75f)
        val now = System.currentTimeMillis()
        // Un punto cada 30 cm caminados (o cada 4 s si sigues dando pasos)
        if (!force && dist < 0.30f && now - lastSampleAt < 4000) return
        lastSampleX = x
        lastSampleY = y
        lastSampleAt = now
        viewModelScope.launch {
            val mbps = s.liveMbps
            val dist = walkDist
            val id = withContext(Dispatchers.IO) { repo.addHeatPoint(floor.id, x, y, rssi, null, mbps) }
            if (_state.value.walking) walkSamples += WalkSample(id, x * floor.widthM, y * floorH(floor.widthM), dist)
            val point = HeatPoint(id = id, x = x, y = y, rssi = rssi, pingMs = null, mbps = mbps, at = now)
            _state.update { if (it.selectedFloorId == floor.id) it.copy(points = it.points + point) else it }
        }
    }

    // ------------------------------------------------------------ exportar imagen

    private suspend fun renderImage(): Bitmap? {
        val s = _state.value
        val floor = s.selectedFloor ?: return null
        if (s.points.isEmpty()) return null
        return withContext(Dispatchers.Default) {
            HeatExport.render(
                floorName = floor.name,
                points = s.points,
                widthM = floor.widthM,
                routerX = floor.routerX,
                routerY = floor.routerY,
                summary = HeatTexts.summary(s.points).orEmpty(),
                verdict = HeatTexts.verdict(s.points),
                planItems = s.planItems,
                context = app,
            )
        }
    }

    /** Guarda la imagen del mapa donde el usuario eligió (galería, Descargas…). */
    fun saveImage(uri: Uri) {
        viewModelScope.launch {
            val bmp = renderImage() ?: return@launch
            val ok = withContext(Dispatchers.IO) {
                try {
                    app.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } == true
                } catch (_: Exception) {
                    false
                }
            }
            _state.update { it.copy(message = if (ok) tr("Imagen guardada.") else tr("No se pudo guardar la imagen. Inténtalo de nuevo.")) }
        }
    }

    /** Prepara la imagen para compartirla (WhatsApp, correo…) y devuelve su dirección. */
    fun shareImage(onReady: (Uri) -> Unit) {
        viewModelScope.launch {
            val bmp = renderImage() ?: return@launch
            val uri = withContext(Dispatchers.IO) {
                try {
                    val dir = File(app.cacheDir, "shared").apply { mkdirs() }
                    val file = File(dir, "mapa-wifi.png")
                    file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
                } catch (_: Exception) {
                    null
                }
            }
            if (uri != null) onReady(uri)
            else _state.update { it.copy(message = tr("No se pudo preparar la imagen. Inténtalo de nuevo.")) }
        }
    }

    /** Al volver de la realidad aumentada, recargamos lo que se guardó. */
    fun refresh() {
        viewModelScope.launch { reload() }
    }

    fun deleteSelectedPoint() {
        val id = _state.value.selectedPointId ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.deleteHeatPoint(id) }
            _state.update { it.copy(selectedPointId = null) }
            reload()
        }
    }

    /**
     * Mide en el lugar de la cruz: lee la señal varias veces durante unos
     * segundos (Android la actualiza cada poco) y hace ping al router.
     */
    fun measureHere() {
        val s = _state.value
        val floorId = s.selectedFloorId ?: return
        val x = s.cursorX ?: return
        val y = s.cursorY ?: return
        if (measureJob?.isActive == true) return
        measureJob = viewModelScope.launch {
            _state.update { it.copy(measuring = true, measureProgress = 0f, message = null) }
            try {
                val readings = ArrayList<Int>()
                val speeds = ArrayList<Int>()
                val pings = ArrayList<Long>()
                val steps = 8
                for (i in 0 until steps) {
                    val started = System.currentTimeMillis()
                    withContext(Dispatchers.IO) { NetworkInfoProvider.current(app) }?.let { net ->
                        net.wifiRssi?.let { readings += it }
                        net.linkSpeedMbps?.let { speeds += it }
                    }
                    if (i % 3 == 0) {
                        s.gateway?.let { gw -> withContext(Dispatchers.IO) { LatencyProbe.router(gw) } }?.let { pings += it }
                    }
                    _state.update { it.copy(measureProgress = (i + 1f) / steps) }
                    delay((500 - (System.currentTimeMillis() - started)).coerceAtLeast(50))
                }
                if (readings.isEmpty()) {
                    _state.update { it.copy(message = tr("No pudimos leer la señal WiFi. Revisa que sigas conectado a tu WiFi.")) }
                    return@launch
                }
                // Usamos la mediana: un valor raro aislado no cambia el resultado
                val rssi = readings.sorted()[readings.size / 2]
                val ping = pings.takeIf { it.isNotEmpty() }?.sorted()?.get(pings.size / 2)?.toInt()
                val mbps = speeds.takeIf { it.isNotEmpty() }?.sorted()?.get(speeds.size / 2)
                withContext(Dispatchers.IO) { repo.addHeatPoint(floorId, x, y, rssi, ping, mbps) }
                _state.update { it.copy(cursorX = null, cursorY = null) }
                reload()
            } finally {
                _state.update { it.copy(measuring = false) }
            }
        }
    }

    override fun onCleared() {
        stopWalk()
        // Si se cerró con el borrador abierto o a medio mover el mapa, igual lo guardamos
        val ids = pendingErase.toList()
        pendingErase.clear()
        val moves = takePendingMoves()
        if (ids.isNotEmpty() || moves.isNotEmpty()) {
            val r = repo
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                moves.forEach { r.moveHeatPoint(it.id, it.x, it.y) }
                ids.forEach { r.deleteHeatPoint(it) }
            }
        }
    }

    private companion object {
        /** Largo promedio de un paso, en metros (la app lo ajusta con cada corrección). */
        const val STEP_M = 0.65f
        const val PI_F = Math.PI.toFloat()
        /** Hasta cuántos grados de desvío se endereza el camino hacia la pared más cercana (20°). */
        const val SNAP_RAD = 20f * PI_F / 180f
        /** Hasta cuántos grados de desvío la app lo va descontando sola al caminar (15°). */
        const val LEARN_RAD = 15f * PI_F / 180f
        /** Umbrales de aceleración (m/s²) para reconocer un paso (la gravedad sola es ~9,8). */
        const val STEP_HIGH = 11.4f
        const val STEP_LOW = 9.3f
    }
}

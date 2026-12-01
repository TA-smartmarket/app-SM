package id.smartmarket.app

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import dagger.Lazy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.room.withTransaction
import id.smartmarket.app.data.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject
import kotlin.random.Random

enum class TripState { IDLE, PREVIEW, NAVIGATING, PAUSED, WAITING_FOR_USER, COMPLETED, EMERGENCY_STOP, CONNECTION_LOST, ERROR }
enum class MarketMode { OFFLINE_DEMO, INTEGRATED_SIMULATION, REAL_HARDWARE }
data class TripUi(
    val state: TripState = TripState.IDLE, val stops: List<Int> = emptyList(),
    val activeIndex: Int = 0, val route: Route? = null, val poseX: Float = 0.9f,
    val poseY: Float = 1.2f, val headingRad: Float = 0f, val progress: Float = 0f,
    val message: String = "", val poseValid: Boolean = true, val nextPointIndex: Int = 0,
    val activeWaypointNode: Int = -1
)

@HiltViewModel
class MarketViewModel @Inject constructor(
    private val seedProvider: Lazy<SeedData>,
    private val db: StoreDatabase,
    private val payments: PaymentRepository,
    private val settingsStore: SettingsStore
) : ViewModel() {
    lateinit var seed: SeedData
        private set
    private val _ready = MutableStateFlow(false)
    val ready = _ready.asStateFlow()
    private val _loadError = MutableStateFlow<String?>(null)
    val loadError = _loadError.asStateFlow()
    private val _connecting = MutableStateFlow(false)
    val connecting = _connecting.asStateFlow()
    private var loadJob: Job? = null
    fun loadCatalog() {
        if (_ready.value || loadJob?.isActive == true) return
        _loadError.value = null
        loadJob = viewModelScope.launch {
            try {
                seed = withContext(Dispatchers.IO) { seedProvider.get() }
                _ready.value = true
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { _loadError.value = "Katalog gagal dimuat: ${e.message}" }
        }
    }
    private val dao = db.dao()
    private var paymentSubmitting = false
    private val _planned = MutableStateFlow<List<PlannedItem>>(emptyList())
    val planned: StateFlow<List<PlannedItem>> = _planned.asStateFlow()
    private val _basket = MutableStateFlow<List<BasketItem>>(emptyList())
    val basket: StateFlow<List<BasketItem>> = _basket.asStateFlow()
    private val _receipts = MutableStateFlow<List<Receipt>>(emptyList())
    val receipts: StateFlow<List<Receipt>> = _receipts.asStateFlow()
    private val _trip = MutableStateFlow(TripUi())
    val trip: StateFlow<TripUi> = _trip.asStateFlow()
    private val _paired = MutableStateFlow(false)
    val paired: StateFlow<Boolean> = _paired.asStateFlow()
    private val _onboarded = MutableStateFlow<Boolean?>(null)
    val onboarded: StateFlow<Boolean?> = _onboarded.asStateFlow()
    private val _budget = MutableStateFlow(0L)
    val budget: StateFlow<Long> = _budget.asStateFlow()
    private val _mode = MutableStateFlow(MarketMode.OFFLINE_DEMO)
    val mode: StateFlow<MarketMode> = _mode.asStateFlow()
    private val _gatewayUrl = MutableStateFlow("http://10.0.2.2:8765")
    val gatewayUrl: StateFlow<String> = _gatewayUrl.asStateFlow()
    private val _connectionMessage = MutableStateFlow("")
    val connectionMessage: StateFlow<String> = _connectionMessage.asStateFlow()
    private var gateway: GatewayClient? = null
    private var reconcileJob: Job? = null
    private var lastRemoteUpdateMs = 0L
    private var lastTelemetryTimestampMs = 0L
    private var expectedMissionId = ""
    private var drive: Job? = null

    init {
        loadCatalog()
        viewModelScope.launch { dao.planned().collectLatest { _planned.value = it } }
        viewModelScope.launch { dao.basket().collectLatest { _basket.value = it } }
        viewModelScope.launch { dao.receipts().collectLatest { _receipts.value = it } }
        viewModelScope.launch {
            val saved = settingsStore.settings.first()
            _onboarded.value = saved.onboarded
            _budget.value = saved.budgetIdr
            _gatewayUrl.value = saved.gatewayUrl
            _mode.value = saved.mode
        }
        viewModelScope.launch {
            while (true) {
                delay(500)
                if (_mode.value == MarketMode.INTEGRATED_SIMULATION && _paired.value && lastRemoteUpdateMs > 0 &&
                    SystemClock.elapsedRealtime() - lastRemoteUpdateMs > 2000 && _trip.value.state != TripState.CONNECTION_LOST) {
                    _trip.value = _trip.value.copy(state = TripState.CONNECTION_LOST, poseValid = false,
                        message = "Telemetri terputus >2 dtk; berhenti belum terkonfirmasi")
                }
            }
        }
    }
    fun product(id: String) = seed.productsById[id]
    fun enterGuest() { _onboarded.value = true; viewModelScope.launch { settingsStore.setOnboarded() } }
    fun setGatewayUrl(value: String) {
        if (_paired.value || _connecting.value || !GatewayClient.validUrl(value)) {
            _connectionMessage.value = "Putuskan koneksi atau periksa URL"; return
        }
        _gatewayUrl.value = value.trim().trimEnd('/'); viewModelScope.launch { settingsStore.setGatewayUrl(_gatewayUrl.value) }
    }
    fun setMode(value: MarketMode) {
        if (_paired.value || _connecting.value) { _connectionMessage.value = "Putuskan troli sebelum mengganti mode"; return }
        if (_mode.value == MarketMode.OFFLINE_DEMO && _trip.value.state == TripState.EMERGENCY_STOP) { _connectionMessage.value = "Reset E-stop demo secara eksplisit"; return }
        if (value == MarketMode.REAL_HARDWARE) { _connectionMessage.value = "Mode perangkat nyata terkunci sampai validasi keselamatan"; return }
        _mode.value = value; _trip.value = TripUi(); _connectionMessage.value = ""; expectedMissionId = ""; lastRemoteUpdateMs = 0
        viewModelScope.launch { settingsStore.setMode(value) }
    }
    fun pair() {
        if (!_ready.value || _paired.value || _connecting.value) return
        if (_mode.value == MarketMode.OFFLINE_DEMO) {
            _paired.value = true; return
        }
        _connecting.value = true
        val url = _gatewayUrl.value
        viewModelScope.launch {
            var client: GatewayClient? = null
            try {
                client = withContext(Dispatchers.IO) { GatewayClient(url) }
                client.connect()
                val snapshot = client.snapshot()
                require(snapshot.optString("map_id") == seed.map.getString("map_id") &&
                    snapshot.optInt("map_version") == seed.map.getInt("map_version")) { "Versi peta gateway berbeda" }
                gateway = client
                expectedMissionId = ""; lastTelemetryTimestampMs = 0
                applySnapshot(snapshot)
                _paired.value = true
                _connectionMessage.value = "Simulator terhubung. Pilih tujuan, lalu tekan Mulai."
                observeGateway(client)
            } catch (e: CancellationException) { client?.close(); throw e
            } catch (e: Exception) {
                client?.close(); gateway = null; _paired.value = false
                _connectionMessage.value = "Gagal terhubung: ${e.message}"
            } finally { _connecting.value = false }
        }
    }
    private fun observeGateway(client: GatewayClient) {
        client.stream(
            { snapshot -> viewModelScope.launch {
                if (gateway !== client) return@launch
                try { applySnapshot(snapshot) }
                catch (e: Exception) { onStreamFailure("Telemetri tidak valid: ${e.message}") }
            } },
            { error -> viewModelScope.launch { if (gateway === client) onStreamFailure(error) } }
        )
    }
    fun unpair() {
        if (_mode.value == MarketMode.INTEGRATED_SIMULATION && _trip.value.state == TripState.NAVIGATING) {
            remote("stop"); _connectionMessage.value = "Hentikan simulasi dulu, lalu putuskan koneksi"; return
        }
        if (_mode.value == MarketMode.INTEGRATED_SIMULATION && _trip.value.state !in listOf(TripState.EMERGENCY_STOP, TripState.COMPLETED)) {
            viewModelScope.launch {
                try {
                    gateway?.command("cancel")
                    finishUnpair()
                } catch (e: CancellationException) { throw e
                } catch (e: Exception) {
                    _connectionMessage.value = "Pembatalan belum terkonfirmasi: ${e.message}"
                }
            }
            return
        }
        finishUnpair()
    }
    private fun finishUnpair() {
        val latched = _trip.value.state == TripState.EMERGENCY_STOP
        reconcileJob?.cancel()
        if (_mode.value == MarketMode.OFFLINE_DEMO && !latched) cancel() else gateway?.close()
        gateway = null; _paired.value = false
        if (!latched) _trip.value = TripUi()
        lastRemoteUpdateMs = 0; expectedMissionId = ""
    }
    fun setBudget(value: Long) { if (value >= 0) { _budget.value = value; viewModelScope.launch { settingsStore.setBudget(value) } } }
    fun changePlanned(id: String, delta: Int) {
        val product = product(id) ?: return
        if (delta !in -1..1 || delta == 0) return
        viewModelScope.launch { db.withTransaction {
            val quantity = (dao.plannedQuantity(id) ?: 0) + delta
            if (quantity !in 0..product.stock) return@withTransaction
            if (quantity == 0) dao.removePlanned(id) else dao.putPlanned(PlannedItem(id, quantity))
        } }
    }
    fun changeBasket(id: String, delta: Int) {
        val product = product(id) ?: return
        if (delta !in -1..1 || delta == 0) return
        viewModelScope.launch { db.withTransaction {
            val quantity = (dao.basketQuantity(id) ?: 0) + delta
            if (quantity !in 0..product.stock) return@withTransaction
            if (quantity == 0) dao.removeBasket(id) else dao.putBasket(BasketItem(id, quantity, product.priceIdr))
        } }
    }
    fun basketTotal(): Long = Money.sum(_basket.value.map { it.unitPriceIdr to it.quantity })
    fun plannedTotal(): Long = Money.sum(_planned.value.mapNotNull { p -> product(p.productId)?.let { it.priceIdr to p.quantity } })

    fun previewSingle(id: String) { product(id)?.let { preview(listOf(it.nodeId)) } }
    fun previewPlanned() { preview(_planned.value.mapNotNull { product(it.productId)?.nodeId }.distinct()) }
    fun previewCheckout() { preview(listOf(4)) }
    fun reorderStop(index: Int, delta: Int) {
        val old = _trip.value
        if (old.state != TripState.PREVIEW || delta !in listOf(-1, 1) || index !in old.stops.indices || index + delta !in old.stops.indices) return
        val reordered = old.stops.toMutableList().apply { val other = this[index + delta]; this[index + delta] = this[index]; this[index] = other }
        if (_mode.value == MarketMode.INTEGRATED_SIMULATION) {
            viewModelScope.launch {
                try {
                    val result = gateway?.reorder(reordered, seed.map.getString("map_id"), seed.map.getInt("map_version")) ?: error("Gateway tidak terhubung")
                    val leg = result.getJSONObject("first_leg")
                    val nodes = leg.getJSONArray("nodes").let { a -> (0 until a.length()).map(a::getInt) }
                    _trip.value = _trip.value.copy(stops = reordered, route = Route(nodes, leg.getDouble("distance_m")))
                } catch (e: CancellationException) { throw e
                } catch (e: Exception) { _trip.value = _trip.value.copy(message = "Urutan gagal: ${e.message}") }
            }
        } else {
            _trip.value = old.copy(stops = reordered,
                route = seed.route(nearestNode(old.poseX, old.poseY), reordered.first()), nextPointIndex = 0)
        }
    }
    fun skipNextStop() {
        val old = _trip.value
        if (old.state != TripState.WAITING_FOR_USER || old.activeIndex + 1 >= old.stops.size) return
        if (_mode.value == MarketMode.INTEGRATED_SIMULATION) remote("skip", UUID.randomUUID().toString())
        else _trip.value = old.copy(stops = old.stops.filterIndexed { index, _ -> index != old.activeIndex + 1 }, message = "Perhentian berikutnya dilewati")
    }
    private fun nearestNode(x: Float, y: Float): Int = seed.nodes.values.minBy { n ->
        val dx = n.x - x; val dy = n.y - y; dx * dx + dy * dy
    }.id
    private fun preview(destinations: List<Int>) {
        if (!_paired.value) { _trip.value = _trip.value.copy(message = "Hubungkan troli demo dahulu"); return }
        if (_trip.value.state == TripState.EMERGENCY_STOP) { _trip.value = _trip.value.copy(message = "E-stop masih aktif"); return }
        if (_trip.value.state == TripState.NAVIGATING) { _trip.value = _trip.value.copy(message = "Hentikan rute aktif dahulu"); return }
        if (destinations.isEmpty() || destinations.any { !seed.nodes.containsKey(it) }) {
            _trip.value = _trip.value.copy(message = "Tujuan tidak valid"); return
        }
        if (_mode.value == MarketMode.INTEGRATED_SIMULATION) {
            viewModelScope.launch {
                try {
                    val result = gateway?.preview(destinations, seed.map.getString("map_id"), seed.map.getInt("map_version")) ?: error("Gateway tidak terhubung")
                    expectedMissionId = ""
                    val stops = result.getJSONArray("stops").let { a -> (0 until a.length()).map(a::getInt) }
                    val leg = result.getJSONObject("first_leg")
                    val nodes = leg.getJSONArray("nodes").let { a -> (0 until a.length()).map(a::getInt) }
                    _trip.value = _trip.value.copy(state = TripState.PREVIEW, stops = stops, activeIndex = 0,
                        route = Route(nodes, leg.getDouble("distance_m")), message = "Rute simulator • ${stops.size} perhentian")
                } catch (e: CancellationException) { throw e
                } catch (e: Exception) { _trip.value = _trip.value.copy(state = TripState.ERROR, message = "Rute gagal: ${e.message}") }
            }
            return
        }
        val ordered = StopOrdering.order(nearestNode(_trip.value.poseX, _trip.value.poseY), destinations, seed::route)
            ?: run { _trip.value = _trip.value.copy(message = "Ada tujuan yang tidak terjangkau"); return }
        val route = seed.route(nearestNode(_trip.value.poseX, _trip.value.poseY), ordered.first())
        _trip.value = _trip.value.copy(state = TripState.PREVIEW, stops = ordered, activeIndex = 0,
            route = route, progress = 0f, nextPointIndex = 0, message = "Rute demo • ${ordered.size} perhentian")
    }
    fun start() {
        if (_trip.value.state != TripState.PREVIEW) return
        if (_mode.value == MarketMode.INTEGRATED_SIMULATION) remote("start", UUID.randomUUID().toString()) else runLeg()
    }
    fun next() {
        val old = _trip.value
        if (old.state != TripState.WAITING_FOR_USER) return
        if (_mode.value == MarketMode.INTEGRATED_SIMULATION) { remote("next", UUID.randomUUID().toString()); return }
        if (old.activeIndex + 1 >= old.stops.size) { _trip.value = old.copy(state = TripState.COMPLETED, message = "Semua perhentian selesai"); return }
        val nextIndex = old.activeIndex + 1
        _trip.value = old.copy(activeIndex = nextIndex, route = seed.route(old.stops[old.activeIndex], old.stops[nextIndex]), progress = 0f, nextPointIndex = 0)
        runLeg()
    }
    private fun runLeg() {
        val old = _trip.value
        if (old.state == TripState.EMERGENCY_STOP || old.route == null) return
        val startingProgress = old.progress.coerceIn(0f, 1f)
        drive?.cancel()
        _trip.value = old.copy(state = TripState.NAVIGATING, message = "Simulasi bergerak")
        drive = viewModelScope.launch {
            val path = _trip.value.route?.nodes?.drop(_trip.value.nextPointIndex)?.mapNotNull(seed.nodes::get).orEmpty()
            if (path.isEmpty()) { _trip.value = _trip.value.copy(state = TripState.IDLE, message = "Rute tidak tersedia"); return@launch }
            val points = listOf(_trip.value.poseX to _trip.value.poseY) + path.map { it.x to it.y }
            val segments = points.zipWithNext().map { (a, b) -> kotlin.math.hypot((b.first-a.first).toDouble(), (b.second-a.second).toDouble()) }
            val length = segments.sum().coerceAtLeast(0.001)
            var completedDistance = 0.0
            for (i in segments.indices) {
                val a = points[i]; val b = points[i + 1]
                val steps = (segments[i] / 0.12).toInt().coerceAtLeast(1)
                for (step in 1..steps) {
                    delay(200)
                    val t = step.toFloat() / steps
                    val travelled = completedDistance + segments[i] * t
                    _trip.value = _trip.value.copy(poseX = a.first + (b.first-a.first)*t,
                        poseY = a.second + (b.second-a.second)*t,
                        headingRad = kotlin.math.atan2(b.second-a.second, b.first-a.first),
                        activeWaypointNode = path.getOrNull(i)?.id ?: -1,
                        progress = (startingProgress + (1f - startingProgress) * (travelled / length).toFloat()).coerceIn(0f, 1f))
                }
                completedDistance += segments[i]
                _trip.value = _trip.value.copy(nextPointIndex = _trip.value.nextPointIndex + 1)
            }
            _trip.value = _trip.value.copy(state = TripState.WAITING_FOR_USER, progress = 1f,
                message = "Tiba di tujuan • tekan Lanjut untuk perhentian berikutnya")
        }
    }
    fun pause() {
        if (_trip.value.state != TripState.NAVIGATING) return
        if (_mode.value == MarketMode.INTEGRATED_SIMULATION) remote("stop") else {
            drive?.cancel(); _trip.value = _trip.value.copy(state = TripState.PAUSED, message = "Simulasi dijeda")
        }
    }
    fun resume() {
        if (_trip.value.state != TripState.PAUSED) return
        if (_mode.value == MarketMode.INTEGRATED_SIMULATION) remote("resume", UUID.randomUUID().toString()) else runLeg()
    }
    fun cancel() {
        if (_mode.value == MarketMode.INTEGRATED_SIMULATION) { remote("cancel"); return }
        if (_trip.value.state == TripState.EMERGENCY_STOP) return
        drive?.cancel(); _trip.value = _trip.value.copy(state = TripState.IDLE, stops = emptyList(), route = null, message = "Rute dibatalkan")
    }
    fun estop() {
        if (_mode.value == MarketMode.INTEGRATED_SIMULATION) { remote("estop"); return }
        drive?.cancel(); _trip.value = _trip.value.copy(state = TripState.EMERGENCY_STOP, message = "Demo E-stop aktif. Reset hanya tersedia di mode demo.")
    }
    fun resetDemoEstop() { if (_mode.value == MarketMode.OFFLINE_DEMO && _trip.value.state == TripState.EMERGENCY_STOP) _trip.value = TripUi(message = "Demo E-stop direset") }
    private fun remote(action: String, missionId: String? = null) {
        viewModelScope.launch {
            try {
                val response = gateway?.command(action, missionId) ?: error("Gateway tidak terhubung")
                if (missionId != null && action != "skip") expectedMissionId = missionId
                applySnapshot(response)
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { _trip.value = _trip.value.copy(state = TripState.CONNECTION_LOST, poseValid = false, message = "Perintah $action belum terkonfirmasi: ${e.message}") }
        }
    }
    private fun onStreamFailure(error: String) {
        _trip.value = _trip.value.copy(state = TripState.CONNECTION_LOST, poseValid = false,
            message = "$error • status berhenti belum terkonfirmasi")
        if (reconcileJob?.isActive == true) return
        reconcileJob = viewModelScope.launch {
            repeat(3) { attempt ->
                delay((500L shl attempt) + Random.nextLong(0, 250))
                val client = gateway ?: return@launch
                try {
                    val snapshot = client.snapshot()
                    applySnapshot(snapshot)
                    observeGateway(client)
                    _connectionMessage.value = "Snapshot simulator dipulihkan; tidak ada perintah gerak dikirim ulang"
                    return@launch
                } catch (e: CancellationException) { throw e
                } catch (_: Exception) { /* next bounded attempt */ }
            }
            _connectionMessage.value = "Gateway tidak tersedia; status berhenti belum terkonfirmasi"
        }
    }
    private fun applySnapshot(snapshot: JSONObject) {
        if (expectedMissionId.isNotEmpty() && snapshot.optString("mission_id") != expectedMissionId) return
        lastRemoteUpdateMs = SystemClock.elapsedRealtime()
        if (snapshot.optString("map_id") != seed.map.getString("map_id") || snapshot.optInt("map_version") != seed.map.getInt("map_version")) {
            _trip.value = _trip.value.copy(state = TripState.ERROR, message = "Versi peta gateway berbeda"); return
        }
        val state = when (snapshot.optString("state")) {
            "ROUTE_PREVIEW" -> TripState.PREVIEW; "NAVIGATING" -> TripState.NAVIGATING
            "PAUSED" -> TripState.PAUSED; "WAITING_FOR_USER" -> TripState.WAITING_FOR_USER
            "COMPLETED" -> TripState.COMPLETED; "EMERGENCY_STOP" -> TripState.EMERGENCY_STOP
            "ERROR" -> TripState.ERROR; else -> TripState.IDLE
        }
        val tele = snapshot.optJSONObject("telemetry")
        val telemetryTimestamp = tele?.optLong("timestamp_ms", 0L) ?: 0L
        val ordered = telemetryTimestamp >= lastTelemetryTimestampMs
        if (ordered && telemetryTimestamp > 0) lastTelemetryTimestampMs = telemetryTimestamp
        val fresh = tele?.optBoolean("fresh", false) == true && tele.optBoolean("position_fresh", false)
        val x = tele?.optDouble("x_m", Double.NaN) ?: Double.NaN
        val y = tele?.optDouble("y_m", Double.NaN) ?: Double.NaN
        val heading = tele?.optDouble("heading_rad", Double.NaN) ?: Double.NaN
        val minX = seed.map.getDouble("origin_x_m"); val minY = seed.map.getDouble("origin_y_m")
        val valid = ordered && fresh && tele?.optBoolean("position_valid", false) == true && x.isFinite() && y.isFinite() &&
            heading.isFinite() && x in minX..(minX + seed.map.getDouble("width_m")) && y in minY..(minY + seed.map.getDouble("height_m"))
        val routeNodes = tele?.optJSONArray("route")?.let { a -> (0 until a.length()).map(a::getInt) }.orEmpty()
        val stops = snapshot.optJSONArray("stops")?.let { a -> (0 until a.length()).map(a::getInt) } ?: _trip.value.stops
        _trip.value = _trip.value.copy(state = state,
            poseX = if (valid) x.toFloat() else _trip.value.poseX, poseY = if (valid) y.toFloat() else _trip.value.poseY,
            headingRad = if (valid) heading.toFloat() else _trip.value.headingRad,
            route = if (routeNodes.isNotEmpty()) Route(routeNodes, _trip.value.route?.distanceM ?: 0.0) else _trip.value.route,
            stops = stops,
            activeIndex = snapshot.optInt("active_index", 0),
            activeWaypointNode = tele?.optInt("active_waypoint_node", -1) ?: -1,
            poseValid = valid,
            message = if (valid) "Telemetri simulator • ${tele?.optString("core_state")}" else "Posisi belum valid atau sudah kedaluwarsa")
    }
    override fun onCleared() { gateway?.close(); super.onCleared() }
    fun payDemo(outcome: DemoPaymentOutcome) {
        val amount = basketTotal()
        if (amount <= 0 || paymentSubmitting) return
        paymentSubmitting = true
        val requestId = UUID.randomUUID().toString()
        viewModelScope.launch {
            try {
                val payment = payments.resolve(requestId, amount, outcome)
                val label = when (payment.outcome) {
                    DemoPaymentOutcome.SUCCESS -> "TEST BERHASIL"
                    DemoPaymentOutcome.FAILURE -> "TEST GAGAL"
                    DemoPaymentOutcome.CANCELLED -> "TEST DIBATALKAN"
                }
                db.withTransaction {
                    dao.putReceipt(Receipt(payment.requestId, payment.amountIdr, label, System.currentTimeMillis()))
                    if (payment.outcome == DemoPaymentOutcome.SUCCESS) dao.clearBasket()
                }
            } finally {
                paymentSubmitting = false
            }
        }
    }
}

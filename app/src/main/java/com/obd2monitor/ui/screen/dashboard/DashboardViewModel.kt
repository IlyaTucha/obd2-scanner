package com.obd2monitor.ui.screen.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.obd2monitor.data.obd.FuelCalculator
import com.obd2monitor.data.obd.ReadingMetrics
import com.obd2monitor.domain.model.ConnectionState
import com.obd2monitor.domain.model.ConnectionStatus
import com.obd2monitor.domain.model.OBDData
import com.obd2monitor.domain.model.VehicleProfile
import com.obd2monitor.domain.repository.OBDRepository
import com.obd2monitor.domain.repository.TripRepository
import com.obd2monitor.domain.repository.VehicleProfileRepository
import com.obd2monitor.service.ActiveTripTracker
import com.obd2monitor.service.LiveTripStats
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Метрика для sparkline-карточки: ключ + последние значения в памяти.
 *  Полная история сессии (на детальном экране) подгружается из БД. */
data class MetricHistory(
    val key: String,
    val values: List<Float> = emptyList(),
    private val sampleCount: Int = values.size,
    private val stride: Int = 1,
) {
    fun add(v: Float?): MetricHistory {
        if (v == null || !v.isFinite()) return this
        val count = sampleCount + 1
        if (sampleCount % stride != 0) return copy(sampleCount = count)
        if (values.size < CAPACITY) return copy(values = values + v, sampleCount = count)
        // Прореживаем весь ряд, чтобы начало поездки оставалось видно и спустя несколько часов.
        return MetricHistory(key, values.filterIndexed { i, _ -> i % 2 == 0 } + v, count, stride * 2)
    }

    companion object {
        private const val CAPACITY = 240

        fun restore(key: String, series: List<Float>): MetricHistory {
            var stride = 1
            while (series.size.toLong() > CAPACITY.toLong() * stride) stride *= 2
            return MetricHistory(key, series.filterIndexed { i, _ -> i % stride == 0 }, series.size, stride)
        }
    }
}

/** История параметра за сессию; [times] — время каждой точки, мс, [moving] — ехала ли
 *  машина в этой точке (оба null — неизвестно, ряд из памяти). */
data class SessionSeries(val values: List<Float>, val times: List<Long>? = null, val moving: List<Boolean>? = null)

data class DashboardUiState(
    val data: OBDData = OBDData(),
    val connection: ConnectionStatus = ConnectionStatus(),
    val activeProfile: VehicleProfile? = null,
    val histories: Map<String, MetricHistory> = emptyMap(),
    val trip: LiveTripStats = LiveTripStats(),
    /** Средний расход за сессию, л/100км = литры / пробег × 100 (как в отчёте сессии).
     *  null если данных мало (поездка только началась). */
    val tripAvgConsumption: Float? = null,
    /** Запас хода до пустого бака, км. null если уровень бака не известен или расход 0. */
    val rangeKm: Float? = null,
    /** Стоимость топлива за активную сессию, ₽. null если в профиле не задана цена. */
    val tripCostRub: Float? = null,
    /** Мгновенная стоимость на 100 км, ₽. null если в профиле не задана цена. */
    val costPer100Rub: Float? = null,
    /** Ускорение по последним замерам сессии, м/с². */
    val accelMs2: Float = 0f,
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val obdRepo: OBDRepository,
    vehicleRepo: VehicleProfileRepository,
    private val tripRepo: TripRepository,
    tracker: ActiveTripTracker,
) : ViewModel() {

    private val _state = MutableStateFlow(DashboardUiState())
    val state: StateFlow<DashboardUiState> = _state.asStateFlow()
    private var activeTripId: String? = null
    private var firstLiveAt: Long? = null

    init {
        obdRepo.liveData.onEach(::onLive).launchIn(viewModelScope)
        vehicleRepo.observeActive().onEach { profile ->
            _state.value = _state.value.copy(activeProfile = profile)
            recomputeSessionMetrics()
        }.launchIn(viewModelScope)
        obdRepo.connectionStatus.onEach { status ->
            _state.value = _state.value.copy(connection = status)
            resetIfIdle()
        }.launchIn(viewModelScope)
        tracker.stats.onEach { stats ->
            if (stats.tripId != activeTripId) return@onEach
            _state.value = _state.value.copy(trip = stats)
            recomputeSessionMetrics()
        }.launchIn(viewModelScope)
        viewModelScope.launch {
            // Room подтверждает, открыта ли сессия; обрыв OBD сам по себе её не закрывает.
            tripRepo.observeActiveTrip().distinctUntilChangedBy { it?.id }.collectLatest { trip ->
                if (activeTripId != null && activeTripId != trip?.id) {
                    firstLiveAt = null
                    _state.value = _state.value.copy(histories = emptyMap())
                }
                activeTripId = trip?.id
                _state.value = _state.value.copy(trip = tracker.stats.value.takeIf { it.tripId == activeTripId } ?: LiveTripStats())
                if (trip == null) {
                    resetIfIdle()
                    recomputeSessionMetrics()
                    return@collectLatest
                }
                recomputeSessionMetrics()
                val profile = vehicleRepo.getById(trip.vehicleProfileId) ?: vehicleRepo.observeActive().first()
                // Один снимок из БД на открытие поездки, затем дополняем показаниями в памяти.
                val readings = tripRepo.readingsFor(trip.id)
                val cutoff = firstLiveAt
                val restored = withContext(Dispatchers.Default) {
                    val past = readings.takeWhile { cutoff == null || it.timestamp < cutoff }
                    RECORDED_METRICS.mapNotNull { key ->
                        val values = ReadingMetrics.series(key, past, profile).filter(Float::isFinite)
                        if (values.none { it != 0f } && key !in ZERO_VALID_METRICS) null
                        else key to MetricHistory.restore(key, values)
                    }.toMap()
                }
                val s = _state.value
                val merged = restored.mapValues { (key, history) ->
                    s.histories[key]?.values.orEmpty().fold(history) { result, value -> result.add(value) }
                }
                _state.value = s.copy(histories = s.histories + merged)
            }
        }
    }

    private fun resetIfIdle() {
        val s = _state.value
        val offline = s.connection.state == ConnectionState.DISCONNECTED || s.connection.state == ConnectionState.ERROR
        if (activeTripId == null && offline) {
            firstLiveAt = null
            _state.value = DashboardUiState(connection = s.connection, activeProfile = s.activeProfile)
        }
    }

    /** Пересчёт показателей сессии из накопленной статистики, live-снимка и профиля. */
    private fun recomputeSessionMetrics() {
        val s = _state.value
        if (activeTripId == null && s.connection.state != ConnectionState.CONNECTED) return
        val live = s.data
        val price = s.activeProfile?.fuelPrice ?: 0f
        val tank = s.activeProfile?.tankCapacity ?: 0f
        val liters = s.trip.fuelLiters
        val avg = s.trip.avgConsumption

        // Запас хода: остаток в баке / средний расход; пока среднего нет — мгновенный.
        val consForRange = avg ?: live.instantFuelLPer100?.takeIf { it > 0.5f }
        val rangeKm = if (tank > 0f && live.fuelLevelPercent != null && consForRange != null && consForRange > 0.5f) {
            (live.fuelLevelPercent / 100f * tank / consForRange * 100f).coerceAtLeast(0f)
        } else null
        val tripCost = if (price > 0f && liters > 0.001f) liters * price else null
        val costPer100 = FuelCalculator.displayConsumption(live.instantFuelLPer100)
            ?.takeIf { price > 0f && it > 0f }
            ?.let { it * price }

        val histories = s.histories.toMutableMap()
        fun upd(key: String, value: Float?) {
            histories[key] = (histories[key] ?: MetricHistory(key)).add(value)
        }
        upd("range", rangeKm)
        upd("tripcost", tripCost)
        upd("cost100", costPer100)
        upd("accel", s.trip.accelMs2)

        _state.value = s.copy(
            tripAvgConsumption = avg,
            rangeKm = rangeKm,
            tripCostRub = tripCost,
            costPer100Rub = costPer100,
            accelMs2 = s.trip.accelMs2,
            histories = histories,
        )
    }

    /**
     * Полная история параметра за активную сессию — из БД; если сессии нет или
     * параметр не пишется в замеры (запас хода, стоимость) — то, что есть в памяти.
     * Время точек есть только у ряда из БД; у ряда из памяти — null (ось в %).
     */
    suspend fun sessionSeries(key: String): SessionSeries {
        val tripId = activeTripId ?: _state.value.trip.tripId
        val inMemory = SessionSeries(_state.value.histories[key]?.values.orEmpty())
        if (tripId == null) return inMemory
        val profile = _state.value.activeProfile
        val fromDb = withContext(Dispatchers.Default) {
            val readings = tripRepo.readingsFor(tripId)
            if (key == "accel" || readings.isNotEmpty() && ReadingMetrics.value(key, readings.first(), profile) != null) {
                SessionSeries(
                    ReadingMetrics.series(key, readings, profile),
                    ReadingMetrics.seriesTimes(key, readings),
                    ReadingMetrics.seriesMoving(key, readings),
                )
            } else null
        }
        if ((activeTripId ?: _state.value.trip.tripId) != tripId) return SessionSeries(emptyList())
        return fromDb?.takeIf { s -> s.values.any { it.isFinite() && (it != 0f || key in ZERO_VALID_METRICS) } } ?: inMemory
    }

    private fun onLive(data: OBDData) {
        // SharedFlow отдаёт последний снимок даже после отключения адаптера.
        if (obdRepo.connectionStatus.value.state != ConnectionState.CONNECTED) return
        if (firstLiveAt == null) firstLiveAt = data.timestamp
        val histories = _state.value.histories.toMutableMap()
        fun upd(key: String, value: Float?) {
            histories[key] = (histories[key] ?: MetricHistory(key)).add(value)
        }
        upd("speed", data.speedKmh)
        upd("rpm", data.rpm?.toFloat())
        upd("coolant", data.coolantTempC?.toFloat())
        upd("intake", data.intakeTempC?.toFloat())
        upd("battery", data.batteryVoltage)
        upd("throttle", data.throttlePercent)
        upd("load", data.engineLoadPercent)
        upd("fuel", FuelCalculator.displayConsumption(data.instantFuelLPer100))
        upd("fuelh", data.instantFuelLPerH)
        upd("map", data.mapKpa?.toFloat())
        upd("maf", data.mafGs)
        upd("timing", data.ignitionTimingDeg)
        upd("oil", data.oilTempC?.toFloat())
        upd("stft", data.shortFuelTrim1Pct)
        upd("ltft", data.longFuelTrim1Pct)
        upd("fuellevel", data.fuelLevelPercent)
        upd("distmil", data.distanceMilKm?.toFloat())
        upd("distclear", data.distanceSinceClearKm?.toFloat())
        upd("ambient", data.ambientTempC?.toFloat())
        upd("power", data.powerKw?.let { it * ReadingMetrics.KW_TO_HP })
        upd("torque", data.torqueNm)
        upd("vacuum", data.vacuumKpa)
        upd("warmup", data.warmupPct)
        upd("cutoff", if (data.fuelCutoffActive) 1f else 0f)
        _state.value = _state.value.copy(data = data, histories = histories)
        recomputeSessionMetrics()
    }

    /** Переподключение к OBD кнопкой в шапке. Репозиторий держит адрес устройства и
     *  инвариант «реконнект не закрывает сессию» (см. OBDRepositoryImpl.reconnect). */
    fun reconnect() {
        viewModelScope.launch { obdRepo.reconnect() }
    }

    private companion object {
        val RECORDED_METRICS = listOf(
            "speed", "rpm", "coolant", "intake", "battery", "throttle", "load", "fuel", "fuelh",
            "map", "timing", "oil", "stft", "ltft", "fuellevel", "maf", "distmil", "distclear",
            "power", "torque", "vacuum", "warmup", "accel",
        )
        val ZERO_VALID_METRICS = setOf("speed", "rpm", "throttle", "load", "timing", "accel")
    }
}

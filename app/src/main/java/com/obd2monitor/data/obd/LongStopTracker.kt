package com.obd2monitor.data.obd

import com.obd2monitor.domain.model.GeoPoint
import com.obd2monitor.domain.model.OBDReading

/** Одна отметка на остановку. Используем первую GPS-точку внутри неё. */
class LongStopTracker {
    private var start: Long? = null
    private var previous = 0L
    private var point: GeoPoint? = null
    private var marked = false

    fun add(r: OBDReading): GeoPoint? {
        val gap = r.timestamp - previous > TripMath.MAX_GAP_MS
        previous = r.timestamp
        val stopped = r.speedKmh < TripMath.MOVING_THRESHOLD_KMH
        if (gap || start == null) {
            start = r.timestamp
            point = null
            marked = false
        }
        if (stopped && point == null && r.latitude != null && r.longitude != null) {
            point = GeoPoint(r.latitude, r.longitude, r.timestamp)
        }
        // Как в TripMath.stops, первый замер в движении завершает стоянку.
        val duration = r.timestamp - requireNotNull(start)
        if (!stopped) start = null
        if (marked || duration <= LIMIT_MS) return null
        return point?.also { marked = true }
    }

    companion object {
        private const val LIMIT_MS = 5 * 60_000L

        fun points(readings: List<OBDReading>) = readings.mapNotNull(LongStopTracker()::add)
    }
}

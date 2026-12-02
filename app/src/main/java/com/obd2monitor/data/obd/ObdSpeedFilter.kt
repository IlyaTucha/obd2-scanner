package com.obd2monitor.data.obd

import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/** Последняя скорость от геопровайдера с известной точностью, без расчёта по координатам. */
@Singleton
class GpsSpeedReference @Inject constructor() {
    data class Fix(val speedKmh: Float, val accuracyMps: Float, val elapsedMs: Long) {
        fun contradicts(obdKmh: Int, nowMs: Long): Boolean {
            val ageMs = nowMs - elapsedMs
            if (ageMs !in 0L..3_000L || accuracyMps !in 0f..2f || speedKmh !in 0f..255f) return false
            return abs(obdKmh - speedKmh) > 10f
        }
    }

    @Volatile
    var fix: Fix? = null
}

/** Вызывается последовательно из циклов OBD-опроса. */
internal class ObdSpeedFilter {
    private var accepted: Float? = null
    private var acceptedAt = 0L
    private var pending: Int? = null

    fun reset() {
        accepted = null
        pending = null
    }

    fun filter(raw: Int?, nowMs: Long, gps: GpsSpeedReference.Fix?): Float? {
        if (raw == null) {
            pending = null
            return null
        }
        // Повторяющийся мусор в PID 0D может выглядеть как плавный разгон.
        // При явном расхождении свежая скорость GPS надёжнее даже двух ответов ЭБУ.
        if (gps != null && gps.contradicts(raw, nowMs)) return accept(gps.speedKmh, nowMs)

        if (raw > 220) {
            pending = null
            return accepted?.takeIf { nowMs - acceptedAt <= 2_000L }
        }
        val last = accepted
        val confirmed = pending?.let { abs(raw - it) <= 6 } == true
        if (last == null || nowMs - acceptedAt > 2_000L) {
            if (confirmed) return accept(raw.toFloat(), nowMs)
            pending = raw
            return null
        }
        val maxDelta = maxOf(10f, (nowMs - acceptedAt) * 0.035f)
        if (abs(raw - last) <= maxDelta) return accept(raw.toFloat(), nowMs)

        // Некоторые ELM-клоны возвращают скорость с установленным старшим битом.
        val masked = raw and 0x7F
        if (raw > 0x7F && abs(masked - last) <= maxDelta && gps?.contradicts(masked, nowMs) != true) {
            return accept(masked.toFloat(), nowMs)
        }
        if (confirmed) return accept(raw.toFloat(), nowMs)
        pending = raw
        return last
    }

    private fun accept(speedKmh: Float, nowMs: Long): Float {
        accepted = speedKmh
        acceptedAt = nowMs
        pending = null
        return speedKmh
    }
}

package com.obd2monitor

import com.obd2monitor.data.obd.GpsSpeedReference
import com.obd2monitor.data.obd.ObdSpeedFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ObdSpeedFilterTest {
    @Test
    fun repeatedSpikeFallsBackToGps() {
        val filter = ObdSpeedFilter()
        val gps = GpsSpeedReference.Fix(24f, 0.6f, 1_000L)
        assertNull(filter.filter(23, 1_000L, gps))
        assertEquals(24f, filter.filter(24, 1_500L, gps))
        for ((i, raw) in listOf(62, 145, 171, 171).withIndex()) {
            assertEquals(24f, filter.filter(raw, 2_000L + i * 500, gps))
        }
        assertEquals(29f, filter.filter(29, 4_000L, gps))
    }

    @Test
    fun differenceOverTenUsesGpsBetweenFixes() {
        val filter = ObdSpeedFilter()
        val gps = GpsSpeedReference.Fix(40f, 0.7f, 1_000L)
        assertNull(filter.filter(49, 1_000L, gps))
        assertEquals(50f, filter.filter(50, 1_500L, gps))
        assertEquals(40f, filter.filter(51, 2_500L, gps))
        assertEquals(40f, filter.filter(60, 3_000L, gps))
    }

    @Test
    fun staleOrImpreciseGpsDoesNotOverrideObd() {
        val filter = ObdSpeedFilter()
        val stale = GpsSpeedReference.Fix(0f, 0.5f, 1_000L)
        val imprecise = GpsSpeedReference.Fix(0f, 5f, 4_500L)
        assertNull(filter.filter(60, 4_250L, stale))
        assertEquals(61f, filter.filter(61, 4_500L, imprecise))
    }

    @Test
    fun missingResponseBreaksConfirmation() {
        val filter = ObdSpeedFilter()
        assertNull(filter.filter(24, 1_000L, null))
        assertEquals(24f, filter.filter(24, 1_500L, null))
        assertEquals(24f, filter.filter(107, 2_000L, null))
        assertNull(filter.filter(null, 2_250L, null))
        assertEquals(24f, filter.filter(107, 2_500L, null))
    }
}

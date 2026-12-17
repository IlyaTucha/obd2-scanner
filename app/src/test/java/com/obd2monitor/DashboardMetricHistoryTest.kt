package com.obd2monitor

import com.obd2monitor.ui.screen.dashboard.MetricHistory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardMetricHistoryTest {
    @Test
    fun restoredTrendKeepsEarlyReadingsAfterLiveUpdates() {
        val saved = List(480) { it.toFloat() }
        val restored = MetricHistory.restore("rpm", saved)
        val updated = (480 until 960).fold(restored) { history, sample ->
            history.add(sample.toFloat())
        }

        assertEquals(0f, updated.values.first(), 0f)
        assertTrue(updated.values.any { it in 200f..300f })
        assertTrue(updated.values.last() >= 950f)
        assertTrue(updated.values.size <= 240)
    }

    @Test
    fun liveTrendKeepsStartWhenItReachesItsPointLimit() {
        val history = (0..1000).fold(MetricHistory("speed")) { trend, sample ->
            trend.add(sample.toFloat())
        }

        assertEquals(0f, history.values.first(), 0f)
        assertEquals(1000f, history.values.last(), 0f)
        assertTrue(history.values.size <= 240)
    }
}

package com.obd2monitor

import com.obd2monitor.ui.screen.trip.historyPeriod
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryPeriodTest {
    private val zone = ZoneOffset.ofHours(5)
    private val start = Instant.parse("2026-12-31T18:45:00Z").toEpochMilli()

    @Test fun sameDay() = assertEquals("23:45 – 23:55", historyPeriod(start, start + 600_000, zone))

    @Test fun midnight() = assertEquals("23:45 – 00:00 (01.01.2027)", historyPeriod(start, start + 900_000, zone))

    @Test fun openTrip() = assertEquals("С 23:45", historyPeriod(start, null, zone))
}

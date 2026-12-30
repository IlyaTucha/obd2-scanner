package com.obd2monitor.ui.screen.trip

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val clockFormat = DateTimeFormatter.ofPattern("HH:mm")
private val endDateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy")

internal fun historyPeriod(startMs: Long, endMs: Long?, zone: ZoneId = ZoneId.systemDefault()): String {
    val start = Instant.ofEpochMilli(startMs).atZone(zone)
    val from = start.format(clockFormat)
    if (endMs == null) return "С $from"
    val end = Instant.ofEpochMilli(endMs).atZone(zone)
    val range = "$from – ${end.format(clockFormat)}"
    // В заголовке дня указана дата начала. После полуночи уточняем дату окончания.
    return if (start.toLocalDate() == end.toLocalDate()) range else "$range (${end.format(endDateFormat)})"
}

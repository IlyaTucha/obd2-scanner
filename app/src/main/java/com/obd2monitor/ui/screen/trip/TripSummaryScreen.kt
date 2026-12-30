package com.obd2monitor.ui.screen.trip

import com.obd2monitor.ui.components.CompactTrend
import com.obd2monitor.ui.components.ListGroup
import com.obd2monitor.ui.components.CompactStats
import com.obd2monitor.ui.theme.isListInterface
import com.obd2monitor.ui.theme.panelShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Flag
import com.obd2monitor.ui.components.AppAlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.obd2monitor.domain.model.GeoPoint
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.obd2monitor.ui.components.LineChart
import com.obd2monitor.ui.components.MaxContentWidth
import com.obd2monitor.ui.components.mapHeight
import com.obd2monitor.ui.components.YandexMapView
import com.obd2monitor.ui.theme.actionShape
import com.obd2monitor.ui.theme.ColorCard
import com.obd2monitor.ui.theme.ColorNeutral
import com.obd2monitor.ui.theme.ColorTextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TripSummaryScreen(
    onBack: () -> Unit,
    onOpenParam: (String) -> Unit = {},
    viewModel: TripSummaryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val trip = state.trip
    var confirmDelete by remember { mutableStateOf(false) }
    var exportMessage by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    var captureBounds by remember { mutableStateOf<Rect?>(null) }
    var screenshotMode by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onGloballyPositioned { captureBounds = it.boundsInRoot() }
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().padding(8.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
            }
            Icon(Icons.Filled.Flag, contentDescription = null, tint = ColorNeutral, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(trip?.displayNumber?.let { "Отчёт сессии №$it" } ?: "Отчёт сессии", modifier = Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
            if (state.trip != null && !screenshotMode) {
                Box {
                    var expanded by remember { mutableStateOf(false) }
                    IconButton(onClick = { expanded = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Действия с отчётом")
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Сохранить TXT") },
                            onClick = {
                                expanded = false
                                scope.launch {
                                    exportMessage = if (withContext(Dispatchers.IO) { saveTripTextReport(context, state) } != null) {
                                        "Текстовый отчёт сохранён в Downloads/OBD2"
                                    } else {
                                        "Не удалось сохранить текстовый отчёт"
                                    }
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Сохранить скриншот") },
                            onClick = {
                                expanded = false
                                scope.launch {
                                    screenshotMode = true
                                    // Yandex MapView рисуется через OpenGL-surface и в скриншот
                                    // через view.draw(canvas) попадает чёрной (тайлы рендерятся
                                    // на отдельном surface, не на canvas-окна). Поэтому на время
                                    // скриншота переключаемся на RoutePreview — Canvas-полилинию,
                                    // которая корректно сохраняется. Одного кадра
                                    // (withFrameNanos { }) здесь мало: AndroidView не успевает
                                    // убраться, и на скриншот попадает чёрный surface.
                                    // 250 мс хватает чтобы:
                                    //   1) Compose снёс AndroidView и положил RoutePreview;
                                    //   2) Canvas нарисовал свой полилайн;
                                    //   3) View дерево перерисовалось до начала захвата.
                                    repeat(3) { withFrameNanos { } }
                                    delay(250)
                                    exportMessage = try {
                                        if (saveTripScreenScreenshot(context, view, scrollState, state, captureBounds) != null) {
                                            "Скриншот отчёта сохранён в Downloads/OBD2"
                                        } else {
                                            "Не удалось сохранить скриншот"
                                        }
                                    } finally {
                                        screenshotMode = false
                                    }
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Удалить сессию") },
                            onClick = { expanded = false; confirmDelete = true },
                        )
                    }
                }
            }
        }

        if (!screenshotMode) {
            exportMessage?.let {
                Text(it, Modifier.padding(horizontal = 16.dp), color = ColorTextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (state.loading) {
            TripSummaryPlaceholder()
            return
        }
        if (trip == null) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text("Сессия не найдена")
            }
            return
        }

        val df = SimpleDateFormat("dd MMMM yyyy HH:mm", Locale.getDefault())
        val tf = SimpleDateFormat("HH:mm", Locale.getDefault())
        val period = "${df.format(Date(trip.startTime))} — ${trip.endTime?.let { tf.format(Date(it)) } ?: "сейчас"}"
        // Подробная разбивка времени: «всего» = startTime → endTime, «на паузе» —
        // накоплено TripController'ом, «в пути» = всего − пауза. Без разбивки один
        // trip.durationMs (всего) вводил бы в заблуждение, если поездка долго стояла
        // на паузе из-за разрывов OBD.

        Column(
            modifier = Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(period, color = ColorTextSecondary, style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("Всего" to trip.durationMs, "В пути" to trip.activeMs, "На паузе" to trip.pausedMs).forEach { (label, ms) ->
                    Column {
                        Text(label, color = ColorTextSecondary, style = MaterialTheme.typography.bodySmall)
                        Text(formatHms(ms), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            // Маршрут
            if (state.routePoints.isNotEmpty()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(mapHeight(260.dp))
                        .clip(panelShape())
                        .background(ColorCard),
                ) {
                    if (screenshotMode) {
                        RoutePreview(points = state.routePoints, longStops = state.longStops, modifier = Modifier.fillMaxSize())
                    } else {
                        YandexMapView(points = state.routePoints, longStops = state.longStops, modifier = Modifier.fillMaxSize())
                    }
                }
            } else {
                Text(
                    "Маршрут не записан: не было доступа к геолокации или сигнала GPS.",
                    color = ColorTextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            // Итоги поездки под картой, время — в строке под датой.
            TotalsCard(
                distanceKm = trip.distanceKm,
                avgSpeedKmh = trip.avgSpeedKmh,
                maxSpeedKmh = trip.maxSpeedKmh,
                fuelLiters = trip.fuelUsedLiters,
                avgConsumption = trip.avgFuelConsumption,
                tripCostRub = state.tripCostRub,
            )

            // Параметры — мин/сред/макс + кривая по каждому
            if (state.parameters.isNotEmpty()) {
                Text(
                    "Параметры за сессию",
                    style = MaterialTheme.typography.labelMedium,
                    color = ColorNeutral,
                )
                if (isListInterface) {
                    ListGroup(state.parameters) { p -> ParameterRow(p) { onOpenParam(p.key) } }
                } else {
                    state.parameters.forEach { p ->
                        ParameterCard(p, onClick = { onOpenParam(p.key) })
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmDelete) {
        AppAlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = com.obd2monitor.ui.theme.ColorDialogScrim,
            title = { Text("Удалить сессию?") },
            text = { Text("Запись поездки и все её показатели будут удалены без возможности восстановления.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete(onDone = onBack)
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun TripSummaryPlaceholder() {
    val block = Modifier.clip(panelShape()).background(ColorCard)
    Column(
        modifier = Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().padding(horizontal = 14.dp)
            .semantics { contentDescription = "Загрузка отчёта" },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.fillMaxWidth(0.65f).height(20.dp).then(block))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            repeat(3) { Spacer(Modifier.width(72.dp).height(36.dp).then(block)) }
        }
        Spacer(Modifier.fillMaxWidth().height(mapHeight(260.dp)).then(block))
        Spacer(Modifier.fillMaxWidth().height(104.dp).then(block))
    }
}

@Composable
private fun ParameterRow(p: ParamSummary, onClick: () -> Unit) {
    val stats = p.stats ?: listOf(
        "Мин." to "%.1f".format(p.min),
        "Ср." to "%.1f".format(p.avg),
        "Ср. на ходу" to (p.movingAvg?.let { "%.1f".format(it) } ?: "—"),
        "Макс." to "%.1f".format(p.max),
    )
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                if (p.unit.isEmpty()) p.title else "${p.title}, ${p.unit}",
                style = MaterialTheme.typography.titleSmall,
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                stats.forEachIndexed { index, (label, value) ->
                    if (index > 0) {
                        Spacer(Modifier.width(1.dp).height(22.dp).background(MaterialTheme.colorScheme.outlineVariant))
                    }
                    Column(
                        Modifier.weight(1f).align(Alignment.Top).padding(horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(label, color = ColorTextSecondary, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                        Text(value, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        val trend = if (p.series.size <= 80) p.series else List(80) { i -> p.series[i * p.series.lastIndex / 79] }
        CompactTrend(trend, ColorNeutral, Modifier.width(54.dp).height(28.dp))
    }
}

@Composable
private fun RoutePreview(points: List<GeoPoint>, longStops: List<GeoPoint>, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.background(ColorCard)) {
        if (points.isEmpty()) return@Canvas
        val minLat = points.minOf { it.latitude }
        val maxLat = points.maxOf { it.latitude }
        val minLon = points.minOf { it.longitude }
        val maxLon = points.maxOf { it.longitude }
        val latSpan = (maxLat - minLat).takeIf { it > 0.000001 } ?: 0.000001
        val lonSpan = (maxLon - minLon).takeIf { it > 0.000001 } ?: 0.000001
        val padding = 28f
        val plotW = (size.width - padding * 2f).coerceAtLeast(1f)
        val plotH = (size.height - padding * 2f).coerceAtLeast(1f)

        // Сохраняем аспект: на 1° широты на экране уходит столько же пикселей,
        // сколько на 1° долготы, скорректированной на cos(средней широты)
        // (на наших широтах 1° долготы примерно cos(lat) × 111 км). Иначе
        // короткий и широкий маршрут «сплющивается» в горизонтальную полосу,
        // а длинный и узкий — в вертикальную: лат и лон масштабировались
        // независимо и вытягивали bbox под форму канваса. Теперь маршрут
        // выглядит как на бумажной карте — просто отдалён до нужного зума.
        val midLat = (minLat + maxLat) / 2.0
        val lonScale = kotlin.math.cos(Math.toRadians(midLat)).coerceAtLeast(0.1)
        val effLonSpan = lonSpan * lonScale
        val scale = kotlin.math.min(plotW / effLonSpan, plotH / latSpan).toFloat()
        val routeWPx = (effLonSpan * scale).toFloat()
        val routeHPx = (latSpan * scale).toFloat()
        val offsetX = padding + (plotW - routeWPx) / 2f
        val offsetY = padding + (plotH - routeHPx) / 2f

        fun x(lon: Double): Float = offsetX + ((lon - minLon) * lonScale * scale).toFloat()
        fun y(lat: Double): Float = size.height - offsetY - ((lat - minLat) * scale).toFloat()
        val path = Path()
        points.forEachIndexed { index, point ->
            val px = x(point.longitude)
            val py = y(point.latitude)
            if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(path, ColorNeutral, style = Stroke(width = 6f))
        longStops.forEach {
            val center = androidx.compose.ui.geometry.Offset(x(it.longitude), y(it.latitude))
            drawCircle(androidx.compose.ui.graphics.Color.White, 9f, center)
            drawCircle(com.obd2monitor.ui.theme.ColorLongStop, 7f, center)
        }
        val start = points.first()
        val finish = points.last()
        drawCircle(com.obd2monitor.ui.theme.ColorSuccess, radius = 9f, center = androidx.compose.ui.geometry.Offset(x(start.longitude), y(start.latitude)))
        drawCircle(com.obd2monitor.ui.theme.ColorPrimary, radius = 9f, center = androidx.compose.ui.geometry.Offset(x(finish.longitude), y(finish.latitude)))
    }
}

@Composable
private fun ParameterCard(p: ParamSummary, onClick: (() -> Unit)? = null) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ColorCard)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(14.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(p.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(p.unit, style = MaterialTheme.typography.labelSmall, color = ColorTextSecondary)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                val stats = p.stats
                if (stats != null) {
                    stats.forEach { (label, value) -> StatTriple(label, value) }
                } else {
                    StatTriple("Мин.", "%.1f".format(p.min))
                    StatTriple("Ср.", "%.1f".format(p.avg))
                    p.movingAvg?.let { StatTriple("Ср. на ходу", "%.1f".format(it)) }
                    StatTriple("Макс.", "%.1f".format(p.max))
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(4.dp),
            ) {
                if (p.key == "stops") {
                    LineChart(
                        values = p.series, color = ColorNeutral, pointTimes = p.times,
                        gridLines = 1, valueFormatter = ::stopLabel,
                    )
                } else {
                    LineChart(values = p.series, color = ColorNeutral, zeroCentered = p.key == "accel", pointTimes = p.times)
                }
            }
        }
    }
}

/** Подпись оси и подсказки графика остановок: ряд 0/1. */
internal fun stopLabel(v: Float): String = if (v >= 0.5f) "стоял" else "ехал"

@Composable
private fun StatTriple(label: String, value: String) {
    Column {
        Text(label, color = ColorTextSecondary, style = MaterialTheme.typography.labelSmall)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

/**
 * Итоги поездки сеткой в две колонки: путь и макс. скорость, затем топливо.
 * У сессии, записанной только по GPS, данных о топливе нет — строки топлива скрыты.
 * Стоимость — только когда в профиле задана цена топлива (Настройки → Цена топлива).
 */
@Composable
private fun TotalsCard(
    distanceKm: Float,
    avgSpeedKmh: Float,
    maxSpeedKmh: Float,
    fuelLiters: Float,
    avgConsumption: Float,
    tripCostRub: Float?,
) {
    val rows = buildList {
        add(("Путь" to "%.1f км".format(distanceKm)) to ("Макс. скорость" to "%.0f км/ч".format(maxSpeedKmh)))
        if (fuelLiters > 0f) {
            add(("Топливо" to "%.2f л".format(fuelLiters)) to ("Ср. расход" to "%.1f л/100 км".format(avgConsumption)))
            if (tripCostRub != null) add(("Стоимость" to "%.0f ₽".format(tripCostRub)) to null)
        }
    }
    if (isListInterface) {
        val items = rows.flatMap { (left, right) -> listOfNotNull(left, right) }.toMutableList()
        items.add(1, "Ср. скорость" to "%.1f км/ч".format(avgSpeedKmh))
        CompactStats(items, centered = true, maxColumns = 3)
        return
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ColorCard)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        rows.forEach { (left, right) ->
            Row {
                TotalsCell(left, Modifier.weight(1f))
                if (right != null) TotalsCell(right, Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TotalsCell(item: Pair<String, String>, modifier: Modifier) {
    Column(modifier) {
        Text(item.first, color = ColorTextSecondary, style = MaterialTheme.typography.labelSmall)
        Text(item.second, style = MaterialTheme.typography.headlineSmall)
    }
}


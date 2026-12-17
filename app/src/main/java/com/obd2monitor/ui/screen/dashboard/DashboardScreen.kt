package com.obd2monitor.ui.screen.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.BatteryFull
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.OilBarrel
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.Whatshot
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.obd2monitor.data.obd.ReadingMetrics
import com.obd2monitor.domain.model.MetricNames
import com.obd2monitor.domain.model.ConnectionState
import com.obd2monitor.ui.components.ConnectionBar
import com.obd2monitor.ui.components.ConnectionDiagnostics
import com.obd2monitor.ui.components.AdaptiveGrid
import com.obd2monitor.ui.components.CompactTrend
import com.obd2monitor.ui.components.DataCard
import com.obd2monitor.ui.components.GaugeWidget
import com.obd2monitor.ui.components.ListGroup
import com.obd2monitor.ui.components.ScreenColumn
import com.obd2monitor.ui.components.SectionHeader
import com.obd2monitor.ui.theme.ColorAccent
import com.obd2monitor.ui.theme.ColorCard
import com.obd2monitor.ui.theme.ColorError
import com.obd2monitor.ui.theme.ColorNeutral
import com.obd2monitor.ui.theme.ColorPrimary
import com.obd2monitor.ui.theme.ColorSuccess
import com.obd2monitor.ui.theme.ColorTextPrimary
import com.obd2monitor.ui.theme.ColorTextSecondary
import com.obd2monitor.ui.theme.ColorWarning
import com.obd2monitor.ui.theme.ListCornerShape
import com.obd2monitor.ui.theme.isListInterface

@Composable
fun DashboardScreen(
    onOpenSettings: () -> Unit,
    onOpenDetail: (String) -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val data = state.data
    val list = isListInterface

    ScreenColumn {
        ConnectionBar(
            status = state.connection,
            activeProfileName = state.activeProfile?.name,
            onSettingsClick = onOpenSettings,
            onReconnectClick = { viewModel.reconnect() },
        )
        ConnectionDiagnostics(status = state.connection)

        if (list) Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ListCornerShape)
                .background(ColorCard),
        ) {
            DigitalMetric(
                label = "Обороты",
                value = data.rpm?.toString() ?: "—",
                unit = "об/мин",
                modifier = Modifier.weight(1f),
                onClick = { onOpenDetail("rpm") },
            )
            DigitalMetric(
                label = "Скорость",
                value = data.speedKmh?.let { "%.0f".format(it) } ?: "—",
                unit = "км/ч",
                modifier = Modifier.weight(1f),
                onClick = { onOpenDetail("speed") },
            )
            DigitalMetric(
                label = "Ср. расход",
                value = state.tripAvgConsumption?.let { "%.1f".format(it) } ?: "—",
                unit = "л/100 км",
                modifier = Modifier.weight(1f),
                onClick = { onOpenDetail("fuel") },
            )
        } else {
            TileMeters(state, onOpenDetail)
        }

        val configuration = LocalConfiguration.current
        val showTrend = configuration.screenWidthDp >= 360 && configuration.fontScale <= 1.3f
        val connected = state.connection.state == ConnectionState.CONNECTED
        val groups = buildMetricGroups(state, list)
        val unitWidth = if (list) {
            val units = groups.flatMap { (_, metrics) -> metrics.map { it.unit } }.toSet()
            val measurer = rememberTextMeasurer()
            val unitStyle = MaterialTheme.typography.labelSmall
            val pixels = remember(units, measurer, unitStyle) {
                units.maxOfOrNull { measurer.measure(it, style = unitStyle, maxLines = 1).size.width } ?: 0
            }
            with(LocalDensity.current) { pixels.toDp() }
        } else 0.dp
        groups.forEach { (title, metrics) ->
            if (metrics.isEmpty()) return@forEach
            SectionHeader(title)
            if (list) {
                ListGroup(metrics) { metric ->
                    MetricRow(
                        metric = metric,
                        history = state.histories[metric.historyKey]?.values.orEmpty(),
                        valueColor = if (connected) metric.valueColor else ColorTextSecondary,
                        unitWidth = unitWidth,
                        showTrend = showTrend,
                        onClick = { onOpenDetail(metric.key) },
                    )
                }
            } else {
                AdaptiveGrid(metrics) { metric, modifier ->
                    DataCard(
                        icon = metric.icon,
                        title = metric.title,
                        value = metric.value,
                        unit = metric.unit,
                        history = state.histories[metric.historyKey]?.values.orEmpty(),
                        valueColor = if (connected) metric.valueColor else ColorTextPrimary.copy(alpha = 0.6f),
                        onClick = { onOpenDetail(metric.key) },
                        modifier = modifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun TileMeters(state: DashboardUiState, onOpenDetail: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GaugeWidget(
            value = state.data.rpm?.toFloat() ?: 0f,
            minValue = 0f,
            maxValue = (state.activeProfile?.normalRpm?.last ?: 7000).toFloat(),
            label = "Обороты",
            unit = "об/мин",
            modifier = Modifier.weight(1f),
            accentColor = ColorWarning,
            icon = Icons.AutoMirrored.Outlined.RotateRight,
            onClick = { onOpenDetail("rpm") },
        )
        GaugeWidget(
            value = state.data.speedKmh ?: 0f,
            minValue = 0f,
            maxValue = 200f,
            label = "Скорость",
            unit = "км/ч",
            modifier = Modifier.weight(1f),
            accentColor = ColorAccent,
            icon = Icons.Outlined.DirectionsCar,
            onClick = { onOpenDetail("speed") },
        )
        GaugeWidget(
            value = state.tripAvgConsumption ?: 0f,
            minValue = 0f,
            maxValue = 20f,
            label = "Ср. расход",
            unit = "л/100 км",
            modifier = Modifier.weight(1f),
            accentColor = ColorPrimary,
            icon = Icons.Outlined.LocalGasStation,
            formatter = { "%.1f".format(it) },
            onClick = { onOpenDetail("fuel") },
        )
    }
}

@Composable
private fun DigitalMetric(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier.clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = ColorTextSecondary)
        Text(value, style = MaterialTheme.typography.headlineLarge, maxLines = 1)
        Text(unit, style = MaterialTheme.typography.labelSmall, color = ColorTextSecondary)
    }
}

@Composable
private fun MetricRow(
    metric: MetricSpec,
    history: List<Float>,
    valueColor: Color,
    unitWidth: Dp,
    showTrend: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(metric.icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = ColorNeutral)
        Text(metric.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(metric.value, color = valueColor, style = MaterialTheme.typography.titleMedium)
            if (metric.unit.isNotEmpty()) {
                Text(
                    metric.unit,
                    Modifier.width(unitWidth),
                    color = ColorTextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                )
            } else {
                Spacer(Modifier.width(unitWidth))
            }
        }
        if (showTrend) {
            CompactTrend(history, ColorNeutral, Modifier.width(54.dp))
        }
    }
}

private data class MetricSpec(
    val key: String,
    val icon: ImageVector,
    val title: String,
    val value: String,
    val unit: String,
    val valueColor: Color = ColorTextPrimary,
    val historyKey: String = key,
)

/** Строки «Главной», разложенные по группам. Строка расчётного или
 *  необязательного параметра появляется, только когда у неё есть значение. */
private fun buildMetricGroups(state: DashboardUiState, list: Boolean): List<Pair<String, List<MetricSpec>>> {
    val data = state.data
    val profile = state.activeProfile
    fun has(key: String, v: Any?) = v != null || state.histories[key]?.values?.isNotEmpty() == true
    fun f0(v: Float?) = v?.let { "%.0f".format(it) } ?: "—"
    fun f1(v: Float?) = v?.let { "%.1f".format(it) } ?: "—"

    val coolantColor = profile?.normalCoolantTempC?.let { range ->
        data.coolantTempC?.let { c ->
            when {
                c in range -> ColorSuccess
                c < range.first -> ColorNeutral
                else -> ColorError
            }
        }
    } ?: ColorTextPrimary
    val batteryColor = profile?.normalBatteryV?.let { range ->
        data.batteryVoltage?.let { v ->
            when {
                v in range -> ColorSuccess
                v < range.start -> ColorWarning
                else -> ColorError
            }
        }
    } ?: ColorTextPrimary

    val engine = buildList {
        add(MetricSpec("coolant", Icons.Outlined.Thermostat, MetricNames.of("coolant"),
            data.coolantTempC?.toString() ?: "—", "°C", coolantColor))
        add(MetricSpec("battery", Icons.Outlined.BatteryFull, MetricNames.of("battery"), data.batteryVoltage?.let { "%.2f".format(it) } ?: "—", "В", batteryColor))
        add(MetricSpec("load", Icons.Outlined.Memory, MetricNames.of("load"), f0(data.engineLoadPercent), "%"))
        add(MetricSpec("throttle", Icons.Outlined.Tune, MetricNames.of("throttle"), f1(data.throttlePercent), "%"))
        // Прогрев актуален, пока двигатель холодный.
        if (has("warmup", data.warmupPct)) add(MetricSpec("warmup", Icons.Outlined.Whatshot, MetricNames.of("warmup"), f0(data.warmupPct), "%",
            if ((data.warmupPct ?: 0f) >= 99f) ColorSuccess else ColorWarning))
        if (has("oil", data.oilTempC)) add(MetricSpec("oil", Icons.Outlined.OilBarrel, MetricNames.of("oil"), data.oilTempC?.toString() ?: "—", "°C"))
        add(MetricSpec("intake", Icons.Outlined.Air, MetricNames.of("intake"), data.intakeTempC?.toString() ?: "—", "°C"))
        add(MetricSpec("timing", Icons.Outlined.Timer, MetricNames.of("timing"), f1(data.ignitionTimingDeg), "°"))
        if (has("ambient", data.ambientTempC)) add(MetricSpec("ambient", Icons.Outlined.AcUnit, MetricNames.of("ambient"), data.ambientTempC?.toString() ?: "—", "°C"))
    }

    val fuel = buildList {
        add(MetricSpec("fuelh", Icons.Outlined.LocalGasStation, MetricNames.of("fuelh"), f1(data.instantFuelLPerH), "л/ч"))
        if (has("fuellevel", data.fuelLevelPercent)) add(MetricSpec("fuellevel", Icons.Outlined.Opacity, MetricNames.of("fuellevel"), f0(data.fuelLevelPercent), "%"))
        if (has("range", state.rangeKm)) add(MetricSpec("range", Icons.Outlined.Route, MetricNames.of("range"), f0(state.rangeKm), "км"))
        if (has("tripcost", state.tripCostRub)) add(MetricSpec("tripcost", Icons.Outlined.Payments, "Стоимость сессии", f0(state.tripCostRub), "₽"))
        if (has("cost100", state.costPer100Rub)) add(MetricSpec("cost100", Icons.Outlined.Payments, "Цена 100 км", f0(state.costPer100Rub), "₽"))
        if (has("stft", data.shortFuelTrim1Pct)) add(MetricSpec("stft", Icons.Outlined.WaterDrop, MetricNames.of("stft"),
            data.shortFuelTrim1Pct?.let { "%+.1f".format(it) } ?: "—", "%"))
        if (has("ltft", data.longFuelTrim1Pct)) add(MetricSpec("ltft", Icons.Outlined.WaterDrop, MetricNames.of("ltft"),
            data.longFuelTrim1Pct?.let { "%+.1f".format(it) } ?: "—", "%"))
    }

    val dynamics = buildList {
        if (has("power", data.powerKw)) add(MetricSpec("power", Icons.Outlined.Bolt, MetricNames.of("power"),
            f0(data.powerKw?.let { it * ReadingMetrics.KW_TO_HP }), "л.с."))
        if (has("torque", data.torqueNm)) add(MetricSpec("torque", Icons.Outlined.Settings, MetricNames.of("torque"), f0(data.torqueNm), "Н·м"))
        if (kotlin.math.abs(state.accelMs2) > 0.05f || state.histories["accel"]?.values?.any { kotlin.math.abs(it) > 0.05f } == true) {
            add(MetricSpec("accel", Icons.Outlined.Speed, MetricNames.of("accel"), "%+.1f".format(state.accelMs2), "м/с²",
                if (state.accelMs2 >= 0f) ColorAccent else ColorWarning))
        }
        add(MetricSpec("map", Icons.Outlined.Compress, MetricNames.of("map"), data.mapKpa?.toString() ?: "—", "кПа"))
        if (has("vacuum", data.vacuumKpa)) add(MetricSpec("vacuum", Icons.Outlined.Compress, MetricNames.of("vacuum"), f0(data.vacuumKpa), "кПа"))
        if (has("maf", data.mafGs)) add(MetricSpec("maf", Icons.Outlined.Air, MetricNames.of("maf"), f1(data.mafGs), "г/с"))
        // Накат без подачи топлива: форсунки отключены (нагрузка < 8 %, обороты выше
        // холостых, скорость > 15 км/ч, дроссель закрыт). Открывает график нагрузки.
        if (data.fuelCutoffActive) add(MetricSpec("load", Icons.Outlined.Eco, "Накат без топлива", "Да",
            "", ColorSuccess, historyKey = "cutoff"))
    }

    val diagnostics = buildList {
        if ((data.distanceMilKm ?: 0) > 0 || state.histories["distmil"]?.values?.any { it > 0f } == true) {
            add(MetricSpec("distmil", Icons.Outlined.Route, MetricNames.of("distmil"), data.distanceMilKm?.toString() ?: "—", "км", ColorWarning))
        }
        if (has("distclear", data.distanceSinceClearKm)) add(MetricSpec("distclear", Icons.Outlined.Route, MetricNames.of("distclear"),
            data.distanceSinceClearKm?.toString() ?: "—", "км"))
    }

    if (!list) return listOf(
        "Двигатель" to engine,
        "Топливо" to fuel,
        "Динамика" to dynamics,
        "Пробег" to diagnostics,
    )
    val thermalKeys = setOf("coolant", "battery", "warmup", "oil", "intake", "ambient")
    val intakeKeys = setOf("map", "vacuum", "maf")
    val trimKeys = setOf("stft", "ltft")
    return listOf(
        "Двигатель и питание" to engine.filter { it.key in thermalKeys },
        "Нагрузка и впуск" to (engine.filterNot { it.key in thermalKeys } + dynamics.filter { it.key in intakeKeys }),
        "Топливо" to fuel.filterNot { it.key in trimKeys },
        "Топливные коррекции" to fuel.filter { it.key in trimKeys },
        "Динамика" to dynamics.filterNot { it.key in intakeKeys },
        "Диагностика · пробег" to diagnostics,
    )
}

package com.obd2monitor.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.obd2monitor.ui.theme.ColorCard
import com.obd2monitor.ui.theme.ColorTextSecondary
import com.obd2monitor.ui.theme.isListInterface
import com.obd2monitor.ui.theme.panelShape

@Composable
fun StatBox(
    items: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    if (isListInterface) {
        CompactStats(items, modifier, minCellWidth = 72.dp, centered = true)
        return
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ColorCard)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        items.forEach { (label, value) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = ColorTextSecondary)
                Text(value, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
fun CompactStats(
    items: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
    minCellWidth: Dp = 108.dp,
    centered: Boolean = false,
    maxColumns: Int = 4,
) {
    if (items.isEmpty()) return
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(panelShape()).background(ColorCard).padding(10.dp),
    ) {
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val columns = (maxWidth / (minCellWidth * fontScale)).toInt()
            .coerceIn(1, minOf(maxColumns, items.size))
        val alignment = if (centered) Alignment.CenterHorizontally else Alignment.Start
        val textAlign = if (centered) TextAlign.Center else TextAlign.Start
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (label, value) ->
                        Column(
                            Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            horizontalAlignment = alignment,
                        ) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = ColorTextSecondary, textAlign = textAlign)
                            Text(value, style = MaterialTheme.typography.titleSmall, textAlign = textAlign)
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

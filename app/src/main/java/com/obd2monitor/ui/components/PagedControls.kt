package com.obd2monitor.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.obd2monitor.ui.theme.ColorNeutral
import com.obd2monitor.ui.theme.ColorTextSecondary
import com.obd2monitor.ui.theme.panelShape

/**
 * Постраничный показ длинного списка: «Показать ещё N» добавляет [pageSize] записей,
 * «Свернуть» возвращает к [initial]. Сотни записей не рисуются разом.
 */
@Composable
internal fun PagedControls(
    shown: Int,
    total: Int,
    initial: Int,
    pageSize: Int,
    onShownChange: (Int) -> Unit,
) {
    if (total <= initial) return
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (shown < total) {
            val next = minOf(pageSize, total - shown)
            Text(
                if (next < total - shown) "Показать ещё $next из ${total - shown}" else "Показать оставшиеся $next",
                modifier = Modifier
                    .clip(panelShape(8.dp))
                    .clickable { onShownChange(shown + next) }
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                color = ColorNeutral,
            )
        }
        Spacer(Modifier.weight(1f))
        if (shown > initial) {
            Text(
                "Свернуть",
                modifier = Modifier
                    .clip(panelShape(8.dp))
                    .clickable { onShownChange(initial) }
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                color = ColorTextSecondary,
            )
        }
    }
}

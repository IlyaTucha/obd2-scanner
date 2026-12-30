package com.obd2monitor.ui.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.obd2monitor.domain.model.InterfaceStyle

val LocalInterfaceStyle = compositionLocalOf { InterfaceStyle.TILES }
val ListCornerShape = RoundedCornerShape(8.dp)

val isListInterface: Boolean
    @Composable get() = LocalInterfaceStyle.current == InterfaceStyle.LIST

@Composable
fun panelShape(tileRadius: Dp = 16.dp): RoundedCornerShape =
    if (isListInterface) ListCornerShape else RoundedCornerShape(tileRadius)

@Composable
fun actionShape(): Shape = if (isListInterface) ListCornerShape else ButtonDefaults.shape

val ActionPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)

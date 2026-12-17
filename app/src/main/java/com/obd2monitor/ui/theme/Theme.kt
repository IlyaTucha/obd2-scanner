package com.obd2monitor.ui.theme

import android.app.Activity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkScheme = darkColorScheme(
    primary = ColorPrimary,
    onPrimary = ColorOnPrimary,        // ← тёмный текст ПОВЕРХ светло-серой Primary-плашки
    secondary = ColorAccent,
    onSecondary = ColorOnPrimary,      // ← тоже тёмный, ColorAccent — средне-серый
    tertiary = ColorSuccess,
    background = ColorBackground,
    onBackground = ColorTextPrimary,
    surface = ColorSurface,
    onSurface = ColorTextPrimary,
    surfaceVariant = ColorCard,
    onSurfaceVariant = ColorTextPrimary,
    error = ColorError,
    onError = ColorOnPrimary,
    outline = ColorTextSecondary,
)

// В токенах Material 3 контейнеры, инверсия и выделение используют собственную палитру.
private val ListScheme = DarkScheme.copy(
    primary = Color(0xFFD0D0D0),
    onPrimary = Color(0xFF171717),
    primaryContainer = Color(0xFF424242),
    onPrimaryContainer = Color(0xFFF3F3F3),
    inversePrimary = Color(0xFF555555),
    secondary = Color(0xFFBDBDBD),
    onSecondary = Color(0xFF171717),
    secondaryContainer = Color(0xFF424242),
    onSecondaryContainer = Color(0xFFF3F3F3),
    tertiary = Color(0xFFC5C5C5),
    onTertiary = Color(0xFF171717),
    tertiaryContainer = Color(0xFF383838),
    onTertiaryContainer = Color(0xFFF0F0F0),
    surfaceTint = Color(0xFFBDBDBD),
    inverseSurface = Color(0xFFE2E2E2),
    inverseOnSurface = Color(0xFF282828),
    outline = Color(0xFF9A9A9A),
    outlineVariant = Color(0xFF444444),
    surfaceBright = Color(0xFF353535),
    surfaceDim = Color(0xFF151515),
    surfaceContainerLowest = Color(0xFF101010),
    surfaceContainerLow = Color(0xFF191919),
    surfaceContainer = Color(0xFF202020),
    surfaceContainerHigh = Color(0xFF292929),
    surfaceContainerHighest = Color(0xFF333333),
)

private val ListShapes = Shapes(
    extraSmall = ListCornerShape,
    small = ListCornerShape,
    medium = ListCornerShape,
    large = ListCornerShape,
    extraLarge = ListCornerShape,
)

@Composable
fun OBD2Theme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = ColorBackground.toArgb()
            window.navigationBarColor = ColorBackground.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
        }
    }
    MaterialTheme(
        colorScheme = if (isListInterface) ListScheme else DarkScheme,
        typography = AppTypography,
        shapes = if (isListInterface) ListShapes else MaterialTheme.shapes,
    ) {
        // Surface задаёт LocalContentColor = onBackground (белый) для всего дерева,
        // иначе Text без явного color рисуется чёрным на тёмном фоне.
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = ColorBackground,
            contentColor = ColorTextPrimary,
            content = content,
        )
    }
}

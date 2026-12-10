package com.aplicacionventas.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val coloresClaros = lightColorScheme(
    primary = Color(0xFF245B50),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB8ECD8),
    secondary = Color(0xFF52655B),
    background = Color(0xFFF7FAF5),
    surface = Color(0xFFF7FAF5),
    surfaceContainer = Color(0xFFEAF1EB),
    onSurface = Color(0xFF17201B),
    onSurfaceVariant = Color(0xFF435249)
)

private val coloresOscuros = darkColorScheme(
    primary = Color(0xFF9AD3BF),
    onPrimary = Color(0xFF00382E),
    primaryContainer = Color(0xFF175144),
    secondary = Color(0xFFB9CCBF),
    background = Color(0xFF101512),
    surface = Color(0xFF101512),
    surfaceContainer = Color(0xFF1C241F),
    onSurface = Color(0xFFDFE5DF),
    onSurfaceVariant = Color(0xFFBECAC1)
)

@Composable
fun TemaVentas(
    oscuro: Boolean = isSystemInDarkTheme(),
    contenido: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (oscuro) coloresOscuros else coloresClaros,
        content = contenido
    )
}

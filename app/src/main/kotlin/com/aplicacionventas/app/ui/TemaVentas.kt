package com.aplicacionventas.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val coloresClaros = lightColorScheme(
    primary = Color(0xff3e2723),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF5A5177),
    secondary = Color(0xFF6D5A9F),
    background = Color(0xFF002440),
    surface = Color(0xFF171F50),
    surfaceContainer = Color(0xFF312761),
    onSurface = Color(0xFF51367C),
    onSurfaceVariant = Color(0xFF8F4993)
)

private val coloresOscuros = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF002238),
    primaryContainer = Color(0xFFDCCC85),
    secondary = Color(0xFFB9CCBF),
    background = Color(0xFF070505),
    surface = Color(0xFF778D82),
    surfaceContainer = Color(0xFF192F72),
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

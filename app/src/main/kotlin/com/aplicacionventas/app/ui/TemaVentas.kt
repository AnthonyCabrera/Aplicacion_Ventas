package com.aplicacionventas.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val champan = Color(0xFFF8D9C0)
private val trigo = Color(0xFFE9B98F)
private val camel = Color(0xFFD89B72)
private val terracota = Color(0xFFB87A56)
private val canela = Color(0xFF8A5A3C)
private val tinta = Color(0xFF2C1C14)

private val coloresClaros = lightColorScheme(
    primary = canela, onPrimary = Color.White,
    primaryContainer = trigo, onPrimaryContainer = tinta,
    secondary = canela, onSecondary = Color.White,
    secondaryContainer = camel, onSecondaryContainer = tinta,
    tertiary = canela, onTertiary = Color.White,
    tertiaryContainer = champan, onTertiaryContainer = tinta,
    background = Color(0xFFFFF8F3), onBackground = tinta,
    surface = Color(0xFFFFF8F3), onSurface = tinta,
    surfaceVariant = champan, onSurfaceVariant = Color(0xFF594232),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFEFE2),
    surfaceContainer = champan,
    surfaceContainerHigh = Color(0xFFF1CBAA),
    surfaceContainerHighest = trigo,
    outline = canela, outlineVariant = terracota,
    inverseSurface = tinta, inverseOnSurface = champan, inversePrimary = trigo,
    surfaceTint = canela
)

private val coloresOscuros = darkColorScheme(
    primary = trigo, onPrimary = tinta,
    primaryContainer = canela, onPrimaryContainer = Color.White,
    secondary = camel, onSecondary = tinta,
    secondaryContainer = Color(0xFF5A3928), onSecondaryContainer = champan,
    tertiary = terracota, onTertiary = Color(0xFF160E09),
    tertiaryContainer = canela, onTertiaryContainer = Color.White,
    background = Color(0xFF19120E), onBackground = champan,
    surface = Color(0xFF19120E), onSurface = champan,
    surfaceVariant = Color(0xFF493326), onSurfaceVariant = Color(0xFFE5C3A9),
    surfaceContainerLowest = Color(0xFF120C09),
    surfaceContainerLow = Color(0xFF241A14),
    surfaceContainer = Color(0xFF302219),
    surfaceContainerHigh = Color(0xFF3C2B20),
    surfaceContainerHighest = Color(0xFF493326),
    outline = camel, outlineVariant = canela,
    inverseSurface = champan, inverseOnSurface = tinta, inversePrimary = canela,
    surfaceTint = trigo
)

@Composable
fun TemaVentas(oscuro: Boolean = isSystemInDarkTheme(), contenido: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (oscuro) coloresOscuros else coloresClaros, content = contenido)
}

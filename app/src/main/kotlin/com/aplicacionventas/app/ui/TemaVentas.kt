package com.aplicacionventas.app.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val champan = Color(0xFFF8D9C0)
private val trigo = Color(0xFFE9B98F)
private val camel = Color(0xFFD89B72)
private val canela = Color(0xFF8A5A3C)

// Fondo fijo blanco; la paleta cálida se limita a botones e indicadores.
private val colores = lightColorScheme(
    primary = trigo, onPrimary = Color.Black,
    primaryContainer = champan, onPrimaryContainer = Color.Black,
    secondary = camel, onSecondary = Color.Black,
    secondaryContainer = champan, onSecondaryContainer = Color.Black,
    tertiary = trigo, onTertiary = Color.Black,
    tertiaryContainer = champan, onTertiaryContainer = Color.Black,
    background = Color.White, onBackground = Color.Black,
    surface = Color.White, onSurface = Color.Black,
    surfaceVariant = Color.White, onSurfaceVariant = Color.Black,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color.White,
    surfaceBright = Color.White, surfaceDim = Color.White,
    outline = canela, outlineVariant = camel,
    inverseSurface = Color.White, inverseOnSurface = Color.Black, inversePrimary = Color.Black,
    surfaceTint = Color.White
)

// Incluye etiquetas de TextButton y campos: no heredan el acento claro como color de texto.
// Los errores que especifican un color explícito conservan su señal visual.
private val textos = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.copy(color = Color.Black, fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
        displayMedium = t.displayMedium.copy(color = Color.Black, fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
        displaySmall = t.displaySmall.copy(color = Color.Black, fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Normal, letterSpacing = 0.sp, fontStyle = FontStyle.Italic),
        headlineLarge = t.headlineLarge.copy(color = Color.Black, fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
        headlineMedium = t.headlineMedium.copy(color = Color.Black, fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
        headlineSmall = t.headlineSmall.copy(color = Color.Black, fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
        titleLarge = t.titleLarge.copy(color = Color.Black, fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
        titleMedium = t.titleMedium.copy(color = Color.Black),
        titleSmall = t.titleSmall.copy(color = Color.Black),
        bodyLarge = t.bodyLarge.copy(color = Color.Black),
        bodyMedium = t.bodyMedium.copy(color = Color.Black),
        bodySmall = t.bodySmall.copy(color = Color.Black),
        labelLarge = t.labelLarge.copy(color = Color.Black),
        labelMedium = t.labelMedium.copy(color = Color.Black),
        labelSmall = t.labelSmall.copy(color = Color.Black)
    )
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun TemaVentas(oscuro: Boolean = false, contenido: @Composable () -> Unit) {
    // Se conserva el parámetro para las previews existentes; el sistema no cambia esta apariencia.
    MaterialTheme(colorScheme = colores, typography = textos) {
        Surface(Modifier.fillMaxSize(), color = Color.White, contentColor = Color.Black) { contenido() }
    }
}

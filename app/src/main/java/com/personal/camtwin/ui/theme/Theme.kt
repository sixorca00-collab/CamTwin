package com.personal.camtwin.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Accent = Color(0xFF9D7BFF)
val SimilarityLow = Color(0xFFFF5A5F)
val SimilarityStabilizing = Color(0xFFFFC940)
val SimilarityCounting = Color(0xFF3DDC84)

private val CamTwinColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF1A0B3D),
    primaryContainer = Color(0xFF3B2A7A),
    onPrimaryContainer = Color(0xFFE6DEFF),
    secondary = Color(0xFFC9BFFF),
    onSecondary = Color(0xFF221A4A),
    background = Color(0xFF0E0F13),
    onBackground = Color(0xFFECEEF2),
    surface = Color(0xFF0E0F13),
    onSurface = Color(0xFFECEEF2),
    surfaceVariant = Color(0xFF2A2E36),
    onSurfaceVariant = Color(0xFFC3C7D0),
    surfaceContainerLowest = Color(0xFF0A0B0E),
    surfaceContainerLow = Color(0xFF15171C),
    surfaceContainer = Color(0xFF1B1E24),
    surfaceContainerHigh = Color(0xFF22252C),
    surfaceContainerHighest = Color(0xFF2A2E36),
    outline = Color(0xFF5A606C),
    error = SimilarityLow,
    onError = Color(0xFF3A0508),
)

// Esquinas muy redondeadas para el estilo burbuja en tarjetas y diálogos
private val CamTwinShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
)

// Siempre oscuro: la app no sigue el tema del sistema
@Composable
fun CamTwinTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CamTwinColors,
        shapes = CamTwinShapes,
        typography = Typography(),
        content = content,
    )
}

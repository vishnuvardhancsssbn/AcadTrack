package com.acadtrack.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val IndigoPrimary = Color(0xFF2D3A8C)
val PeriwinkleContainer = Color(0xFFE8ECFF)
val AcademicTeal = Color(0xFF0D9488)
val OffWhiteBg = Color(0xFFF7F8FC)
val SurfaceWhite = Color(0xFFFFFFFF)
val BorderLight = Color(0xFFE2E8F0)
val EmeraldPresent = Color(0xFF16A34A)
val CoralAbsent = Color(0xFFDC2626)
val SlateText = Color(0xFF1E293B)
val CoolGrayText = Color(0xFF64748B)

private val AcadTrackColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = PeriwinkleContainer,
    onPrimaryContainer = IndigoPrimary,
    secondary = AcademicTeal,
    onSecondary = Color.White,
    background = OffWhiteBg,
    onBackground = SlateText,
    surface = SurfaceWhite,
    onSurface = SlateText,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = CoolGrayText,
    error = CoralAbsent,
    outline = BorderLight
)

@Composable
fun AcadTrackTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AcadTrackColorScheme,
        content = content
    )
}

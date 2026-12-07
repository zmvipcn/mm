package cn.zmvip.mm.admin.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val Indigo600 = Color(0xFF4F46E5)
val Indigo500 = Color(0xFF6366F1)
val Violet500 = Color(0xFF8B5CF6)
val Violet400 = Color(0xFFA78BFA)
val SurfaceSoft = Color(0xFFF6F6FB)

val BrandGradient = Brush.linearGradient(listOf(Indigo500, Violet500))
val BrandGradientSoft = Brush.linearGradient(listOf(Color(0xFFEEF0FF), Color(0xFFF8EEFF)))

private val LightColors = lightColorScheme(
    primary = Indigo600,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Violet500,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3E8FF),
    onSecondaryContainer = Color(0xFF3B0764),
    background = Color(0xFFF7F7FB),
    onBackground = Color(0xFF17171F),
    surface = Color.White,
    onSurface = Color(0xFF17171F),
    surfaceVariant = Color(0xFFF0F0F7),
    onSurfaceVariant = Color(0xFF5A5A6B),
    outline = Color(0xFFD7D7E2),
    error = Color(0xFFDC2626)
)

private val DarkColors = darkColorScheme(
    primary = Violet400,
    onPrimary = Color(0xFF1E1B4B),
    primaryContainer = Color(0xFF312E81),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFFC4B5FD),
    onSecondary = Color(0xFF2E1065),
    background = Color(0xFF0F0F15),
    onBackground = Color(0xFFF4F4F7),
    surface = Color(0xFF17171F),
    onSurface = Color(0xFFF4F4F7),
    surfaceVariant = Color(0xFF23232E),
    onSurfaceVariant = Color(0xFFB9B9C6),
    outline = Color(0xFF3A3A48),
    error = Color(0xFFF87171)
)

@Composable
fun AdminTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
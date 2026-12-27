package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class VaultThemeMode(val storageKey: String, val displayName: String, val subtitle: String) {
    MIDNIGHT_VELVET("midnight_velvet", "Midnight Velvet", "Deep plum & rose glow"),
    WARM_ROSE_CREAM("warm_rose_cream", "Warm Rose Cream", "Soft ivory & berry tint");

    companion object {
        fun fromKey(key: String?): VaultThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: MIDNIGHT_VELVET
    }
}

@Immutable
data class VaultPalette(
    val mode: VaultThemeMode,
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceSubtle: Color,
    val border: Color,
    val primary: Color,
    val secondary: Color,
    val onPrimary: Color,
    val sentBubbleStart: Color,
    val sentBubbleEnd: Color,
    val receivedBubble: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val online: Color,
    val error: Color
)

val MidnightVelvetPalette = VaultPalette(
    mode = VaultThemeMode.MIDNIGHT_VELVET,
    isDark = true,
    background = VelvetBackground,
    surface = VelvetSurface,
    surfaceElevated = VelvetSurfaceElevated,
    surfaceSubtle = VelvetSurfaceSubtle,
    border = VelvetBorder,
    primary = VelvetPrimary,
    secondary = VelvetSecondary,
    onPrimary = VelvetOnPrimary,
    sentBubbleStart = VelvetSentStart,
    sentBubbleEnd = VelvetSentEnd,
    receivedBubble = VelvetReceivedBubble,
    textPrimary = VelvetTextPrimary,
    textSecondary = VelvetTextSecondary,
    online = VelvetOnline,
    error = VelvetError
)

val WarmRoseCreamPalette = VaultPalette(
    mode = VaultThemeMode.WARM_ROSE_CREAM,
    isDark = false,
    background = CreamBackground,
    surface = CreamSurface,
    surfaceElevated = CreamSurfaceElevated,
    surfaceSubtle = CreamSurfaceSubtle,
    border = CreamBorder,
    primary = CreamPrimary,
    secondary = CreamSecondary,
    onPrimary = CreamOnPrimary,
    sentBubbleStart = CreamSentStart,
    sentBubbleEnd = CreamSentEnd,
    receivedBubble = CreamReceivedBubble,
    textPrimary = CreamTextPrimary,
    textSecondary = CreamTextSecondary,
    online = CreamOnline,
    error = CreamError
)

private val VelvetDarkColorScheme = darkColorScheme(
    primary = VelvetPrimary,
    onPrimary = VelvetOnPrimary,
    secondary = VelvetSecondary,
    onSecondary = Color.White,
    background = VelvetBackground,
    onBackground = VelvetTextPrimary,
    surface = VelvetSurface,
    onSurface = VelvetTextPrimary,
    surfaceVariant = VelvetSurfaceElevated,
    onSurfaceVariant = VelvetTextSecondary,
    outline = VelvetBorder,
    error = VelvetError,
    onError = Color.White
)

private val CreamLightColorScheme = lightColorScheme(
    primary = CreamPrimary,
    onPrimary = CreamOnPrimary,
    secondary = CreamSecondary,
    onSecondary = Color.White,
    background = CreamBackground,
    onBackground = CreamTextPrimary,
    surface = CreamSurface,
    onSurface = CreamTextPrimary,
    surfaceVariant = CreamSurfaceElevated,
    onSurfaceVariant = CreamTextSecondary,
    outline = CreamBorder,
    error = CreamError,
    onError = Color.White
)

private val MemoriShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val LocalVaultPalette = staticCompositionLocalOf { MidnightVelvetPalette }

@Composable
fun MemoriVaultTheme(
    mode: VaultThemeMode = VaultThemeMode.MIDNIGHT_VELVET,
    content: @Composable () -> Unit
) {
    val palette = if (mode == VaultThemeMode.MIDNIGHT_VELVET) {
        MidnightVelvetPalette
    } else {
        WarmRoseCreamPalette
    }
    val colorScheme = if (mode == VaultThemeMode.MIDNIGHT_VELVET) {
        VelvetDarkColorScheme
    } else {
        CreamLightColorScheme
    }

    CompositionLocalProvider(LocalVaultPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MemoriTypography,
            shapes = MemoriShapes,
            content = content
        )
    }
}

val AvatarPalettePairs: List<Pair<Color, Color>> = listOf(
    Color(0xFFE14D88) to Color(0xFF8B5CF6),
    Color(0xFF0EA5E9) to Color(0xFF6366F1),
    Color(0xFFEC4899) to Color(0xFFF97316),
    Color(0xFF10B981) to Color(0xFF06B6D4),
    Color(0xFFA855F7) to Color(0xFFEC4899),
    Color(0xFFF43F5E) to Color(0xFFEAB308),
    Color(0xFF14B8A6) to Color(0xFF3B82F6),
    Color(0xFF8B5CF6) to Color(0xFF38BDF8)
)

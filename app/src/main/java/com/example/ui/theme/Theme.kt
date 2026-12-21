package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = Graphite900,
    onPrimary = Color.White,
    primaryContainer = SurfaceVariantWarm,
    onPrimaryContainer = Graphite900,
    secondary = AmberObra,
    onSecondary = Color.White,
    secondaryContainer = AmberSoft,
    onSecondaryContainer = AmberInk,
    tertiary = EmeraldVerified,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldSoft,
    onTertiaryContainer = EmeraldInk,
    background = BoneBackground,
    onBackground = Graphite900,
    surface = SurfaceWhite,
    onSurface = Graphite900,
    surfaceVariant = SurfaceVariantWarm,
    onSurfaceVariant = Graphite600,
    outline = OutlineSand,
    outlineVariant = Color(0xFFECE8DF),
    error = CrimsonDispute,
    onError = Color.White,
    errorContainer = CrimsonSoft,
    onErrorContainer = CrimsonInk,
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFF3EFE6),
    onPrimary = Graphite900,
    primaryContainer = DarkSurfaceVariant,
    onPrimaryContainer = Color(0xFFF3EFE6),
    secondary = Color(0xFFF59E0B),
    onSecondary = Graphite900,
    secondaryContainer = Color(0xFF452707),
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = Color(0xFF2DD4BF),
    onTertiary = Color(0xFF042F2E),
    tertiaryContainer = Color(0xFF134E4A),
    onTertiaryContainer = Color(0xFF99F6E4),
    background = DarkBg,
    onBackground = Color(0xFFF3EFE6),
    surface = DarkSurface,
    onSurface = Color(0xFFF3EFE6),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFB3BCC8),
    outline = DarkOutline,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFECACA),
)

val ObraLinkShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

@Composable
fun ObraLinkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = ObraLinkTypography,
        shapes = ObraLinkShapes,
        content = content
    )
}

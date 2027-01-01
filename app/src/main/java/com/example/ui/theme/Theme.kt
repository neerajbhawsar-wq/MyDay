package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class SemanticColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val accentPurple: Color,
    val accentPurpleContainer: Color,
)

val LocalSemanticColors = staticCompositionLocalOf {
    SemanticColors(
        success = EmeraldLight,
        successContainer = EmeraldContainerLight,
        warning = AmberLight,
        warningContainer = AmberContainerLight,
        danger = CrimsonLight,
        dangerContainer = CrimsonContainerLight,
        accentPurple = Violet500,
        accentPurpleContainer = Violet100,
    )
}

private val LightColorScheme = lightColorScheme(
    primary = Navy900,
    onPrimary = Color.White,
    primaryContainer = Navy100,
    onPrimaryContainer = Navy950,
    secondary = Violet500,
    onSecondary = Color.White,
    secondaryContainer = Violet100,
    onSecondaryContainer = Violet900,
    tertiary = Navy600,
    onTertiary = Color.White,
    tertiaryContainer = Navy50,
    onTertiaryContainer = Navy900,
    background = LightCanvas,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceAlt,
    onSurfaceVariant = LightOnSurfaceMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFBFD),
    surfaceContainer = LightSurfaceAlt,
    surfaceContainerHigh = Color(0xFFE6ECF5),
    surfaceContainerHighest = Color(0xFFDDE5F2),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = CrimsonLight,
    onError = Color.White,
    errorContainer = CrimsonContainerLight,
    onErrorContainer = Color(0xFF69000D),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFACC6F7),
    onPrimary = Navy950,
    primaryContainer = Navy800,
    onPrimaryContainer = Color(0xFFE6EEFF),
    secondary = Violet300,
    onSecondary = Violet900,
    secondaryContainer = Violet900,
    onSecondaryContainer = Violet100,
    tertiary = Color(0xFF7FA3E0),
    onTertiary = Navy950,
    tertiaryContainer = Color(0xFF1A2D4F),
    onTertiaryContainer = Color(0xFFD7E5FC),
    background = DarkCanvas,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceAlt,
    onSurfaceVariant = DarkOnSurfaceMuted,
    surfaceContainerLowest = Color(0xFF080E1A),
    surfaceContainerLow = Color(0xFF0F182A),
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceAlt,
    surfaceContainerHighest = Color(0xFF223352),
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = CrimsonDark,
    onError = Color(0xFF450A0A),
    errorContainer = CrimsonContainerDark,
    onErrorContainer = Color(0xFFFEE2E2),
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

object MyDayColors {
    val semantic: SemanticColors
        @Composable
        get() = LocalSemanticColors.current
}

@Composable
fun MyDayTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semantics = if (darkTheme) {
        SemanticColors(
            success = EmeraldDark,
            successContainer = EmeraldContainerDark,
            warning = AmberDark,
            warningContainer = AmberContainerDark,
            danger = CrimsonDark,
            dangerContainer = CrimsonContainerDark,
            accentPurple = Violet300,
            accentPurpleContainer = Violet900,
        )
    } else {
        SemanticColors(
            success = EmeraldLight,
            successContainer = EmeraldContainerLight,
            warning = AmberLight,
            warningContainer = AmberContainerLight,
            danger = CrimsonLight,
            dangerContainer = CrimsonContainerLight,
            accentPurple = Violet500,
            accentPurpleContainer = Violet100,
        )
    }

    CompositionLocalProvider(LocalSemanticColors provides semantics) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

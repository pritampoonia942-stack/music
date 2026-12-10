package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

val LocalAuraPalette = staticCompositionLocalOf { DynamicAlbumPalette.Default }
val LocalIsDarkTheme = staticCompositionLocalOf { true }

val AuraShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun AuraPlayTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    dynamicPalette: DynamicAlbumPalette = DynamicAlbumPalette.Default,
    dynamicColorEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val effectivePalette = if (dynamicColorEnabled) dynamicPalette else DynamicAlbumPalette.Default

    val animatedAccent by animateColorAsState(
        targetValue = effectivePalette.accent,
        animationSpec = tween(durationMillis = 550),
        label = "accent_color"
    )
    val animatedSecondary by animateColorAsState(
        targetValue = effectivePalette.secondaryAccent,
        animationSpec = tween(durationMillis = 550),
        label = "secondary_color"
    )
    val animatedAmbientTop by animateColorAsState(
        targetValue = effectivePalette.ambientTop,
        animationSpec = tween(durationMillis = 700),
        label = "ambient_top"
    )
    val animatedAmbientMid by animateColorAsState(
        targetValue = effectivePalette.ambientMid,
        animationSpec = tween(durationMillis = 700),
        label = "ambient_mid"
    )

    val animatedPalette = DynamicAlbumPalette(
        accent = animatedAccent,
        secondaryAccent = animatedSecondary,
        ambientTop = animatedAmbientTop,
        ambientMid = animatedAmbientMid,
        ambientBottom = ObsidianBackground,
        onAccent = Color.White
    )

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = animatedAccent,
            onPrimary = Color.White,
            primaryContainer = lerp(animatedAccent, CharcoalSurfaceElevated, 0.72f),
            onPrimaryContainer = TextPrimaryDark,
            secondary = animatedSecondary,
            onSecondary = Color.White,
            secondaryContainer = lerp(animatedSecondary, CharcoalSurfaceElevated, 0.72f),
            onSecondaryContainer = TextPrimaryDark,
            tertiary = AuraTealAccent,
            background = ObsidianBackground,
            onBackground = TextPrimaryDark,
            surface = CharcoalSurface,
            onSurface = TextPrimaryDark,
            surfaceVariant = CharcoalSurfaceElevated,
            onSurfaceVariant = TextSecondaryDark,
            surfaceContainerHighest = CharcoalSurfaceBright,
            outline = GlassBorderDark,
            outlineVariant = Color(0x18FFFFFF)
        )
    } else {
        lightColorScheme(
            primary = animatedAccent,
            onPrimary = Color.White,
            primaryContainer = lerp(animatedAccent, FrostedWhiteSurface, 0.84f),
            onPrimaryContainer = TextPrimaryLight,
            secondary = animatedSecondary,
            onSecondary = Color.White,
            secondaryContainer = lerp(animatedSecondary, FrostedWhiteSurface, 0.84f),
            onSecondaryContainer = TextPrimaryLight,
            tertiary = AuraTealAccent,
            background = AlabasterBackground,
            onBackground = TextPrimaryLight,
            surface = FrostedWhiteSurface,
            onSurface = TextPrimaryLight,
            surfaceVariant = SoftMistSurface,
            onSurfaceVariant = TextSecondaryLight,
            surfaceContainerHighest = SoftMistElevated,
            outline = GlassBorderLight,
            outlineVariant = Color(0x1412131A)
        )
    }

    CompositionLocalProvider(
        LocalAuraPalette provides animatedPalette,
        LocalIsDarkTheme provides isDark
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AuraTypography,
            shapes = AuraShapes,
            content = content
        )
    }
}

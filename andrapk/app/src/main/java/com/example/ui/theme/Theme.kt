package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(GlassRadius.Small),
    medium = RoundedCornerShape(GlassRadius.Button),
    large = RoundedCornerShape(GlassRadius.Card),
    extraLarge = RoundedCornerShape(GlassRadius.Pill)
)

/** Aksen monokrom halus untuk identitas merek. */
val AuroraGradient: Brush = Brush.linearGradient(
    listOf(JarvisCyan, JarvisCyanDark)
)

/** Permukaan kartu utama dengan pencahayaan vertikal lembut. */
val HeroCardGradient: Brush = Brush.verticalGradient(
    listOf(GlassElevatedTint, GlassSurfaceTint)
)

/** Garis tepi hairline kaca asap. */
val GlassBorderBrush: Brush = SolidColor(JarvisBorder)

val CardBorderCyanViolet: Brush = Brush.verticalGradient(
    listOf(GlassRimBright, JarvisBorder)
)

val CardBorderTealViolet: Brush = SolidColor(JarvisBorder)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val cfg by ThemeSettingsStore.config.collectAsStateWithLifecycle()
    val animMs = if (cfg.reduceMotion) 0 else 360

    val bgTop by animateColorAsState(
        targetValue = Color(cfg.bgTopColor),
        animationSpec = tween(animMs),
        label = "theme_bg_top"
    )
    val bgBottom by animateColorAsState(
        targetValue = Color(cfg.bgBottomColor),
        animationSpec = tween(animMs),
        label = "theme_bg_bottom"
    )
    val accent by animateColorAsState(
        targetValue = Color(cfg.accentColor),
        animationSpec = tween(animMs),
        label = "theme_accent"
    )
    val onlineTarget = when (cfg.onlineOption) {
        OnlineAccentOption.EMERALD -> JarvisEmerald
        OnlineAccentOption.ICE_BLUE -> JarvisIceBlue
        OnlineAccentOption.WHITE -> SlateAccentWhite
        OnlineAccentOption.FOLLOW_ACCENT -> Color(cfg.accentColor)
    }
    val onlineColor by animateColorAsState(
        targetValue = onlineTarget,
        animationSpec = tween(animMs),
        label = "theme_online"
    )

    val resolved = ResolvedAndraTheme(
        config = cfg,
        bgTop = bgTop,
        bgBottom = bgBottom,
        accent = accent,
        accentContent = contrastContentColor(accent),
        onlineColor = onlineColor,
        textPrimary = JarvisTextPrimary,
        textSecondary = JarvisTextSecondary,
        textTertiary = JarvisTextTertiary,
        glassFill = Color.White.copy(alpha = cfg.glassOpacity.coerceIn(0.04f, 0.18f)),
        glassFillElevated = Color.White.copy(alpha = (cfg.glassOpacity + 0.04f).coerceIn(0.07f, 0.24f)),
        glassBorder = Color.White.copy(alpha = 0.14f),
        glassBorderTop = Color.White.copy(alpha = 0.22f),
        glassOpacity = cfg.glassOpacity.coerceIn(0.04f, 0.18f),
        lightLevel = cfg.lightLevel,
        reduceMotion = cfg.reduceMotion
    )

    val colorScheme = darkColorScheme(
        primary = accent,
        onPrimary = resolved.accentContent,
        primaryContainer = PrimaryContainerDark,
        onPrimaryContainer = OnPrimaryContainerDark,
        secondary = JarvisTeal,
        onSecondary = SecondaryOnDark,
        secondaryContainer = JarvisSurfaceHighlight,
        onSecondaryContainer = SecondaryContainerOnDark,
        tertiary = onlineColor,
        onTertiary = contrastContentColor(onlineColor),
        tertiaryContainer = TertiaryContainerDark,
        onTertiaryContainer = OnTertiaryContainerDark,
        background = bgTop,
        onBackground = JarvisTextPrimary,
        surface = JarvisSurface,
        onSurface = JarvisTextPrimary,
        surfaceVariant = JarvisSurfaceVariant,
        onSurfaceVariant = JarvisTextSecondary,
        surfaceContainerLowest = SurfaceContainerLowestDark,
        surfaceContainerLow = SurfaceContainerLowDark,
        surfaceContainer = JarvisSurface,
        surfaceContainerHigh = JarvisSurfaceVariant,
        surfaceContainerHighest = JarvisSurfaceHighlight,
        outline = JarvisBorderStrong,
        outlineVariant = JarvisBorder,
        error = JarvisRed,
        onError = ErrorOnDark,
        errorContainer = ErrorContainerDark,
        onErrorContainer = OnErrorContainerDark
    )

    CompositionLocalProvider(LocalAndraTheme provides resolved) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}

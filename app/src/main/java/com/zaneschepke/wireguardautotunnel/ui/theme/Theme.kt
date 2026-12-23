package com.zaneschepke.wireguardautotunnel.ui.theme

import android.app.Activity
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.RippleDefaults
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.materialkolor.dynamicColorScheme
import com.zaneschepke.wireguardautotunnel.ui.LocalIsAndroidTV
import androidx.core.graphics.drawable.toDrawable

enum class Theme {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class DarkBackground(val color: Color) {
    DEFAULT(BalticSea),
    DARKER(DeepShark),
    DARKEST(Color(0xFF121212)),
    BLACK(Color.Black),
}

data class ThemeConfig(
    val theme: Theme = Theme.SYSTEM,
    val darkBackground: DarkBackground = DarkBackground.DEFAULT,
    val useSystemColors: Boolean = false,
    val seedColor: Int? = null,
) {
    val accent: Color
        get() = seedColor?.let { Color(it) } ?: Aqua

    fun isDark(systemDark: Boolean): Boolean =
        when (theme) {
            Theme.SYSTEM -> systemDark
            Theme.LIGHT -> false
            Theme.DARK -> true
        }

    /** System colors are only available on Android 12+ */
    val systemColorsActive: Boolean
        get() = useSystemColors && supportsSystemColors
}

val supportsSystemColors: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * The scheme for [config] and whether it is dark, shared with surfaces outside the app like widgets
 */
fun colorSchemeFor(
    config: ThemeConfig,
    context: Context,
    systemDark: Boolean,
): Pair<ColorScheme, Boolean> {
    val isDark = config.isDark(systemDark)
    val scheme =
        if (config.systemColorsActive) {
            val system =
                if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            // The system's own backgrounds are the default for its colors
            if (isDark && config.darkBackground != DarkBackground.DEFAULT) {
                system.withDarkBackground(config.darkBackground)
            } else {
                system
            }
        } else {
            accentColorScheme(config, isDark)
        }
    return scheme to isDark
}

/** The scheme generated from the chosen accent, everything except system colors */
internal fun accentColorScheme(config: ThemeConfig, isDark: Boolean): ColorScheme {
    val accent = config.accent
    return dynamicColorScheme(
            seedColor = accent,
            isDark = isDark,
        )
        .let {
            if (isDark) it.withDarkBackground(config.darkBackground) else it.withLightBackground()
        }
        .let {
            // The swatch the user picks is the color they get, unless it would be unreadable as
            // text on the screens' surface, then the generated shade of it is used
            val primary =
                if (contrast(accent, it.surface) >= MIN_ACCENT_CONTRAST) accent else it.primary
            it.copy(primary = primary, onPrimary = contentColorFor(primary))
        }
}

/** Sets the background, surface and the lighter container shades sheets and dialogs use */
private fun ColorScheme.withDarkBackground(shade: DarkBackground): ColorScheme {
    val background = shade.color
    // The default dark keeps its lighter surface for rows
    val surface = if (shade == DarkBackground.DEFAULT) Shark else background
    return copy(
        background = background,
        surface = surface,
        surfaceDim = background,
        surfaceBright = surface.lighten(0.12f),
        surfaceContainerLowest = background,
        surfaceContainerLow = surface.lighten(0.04f),
        surfaceContainer = surface.lighten(0.06f),
        surfaceContainerHigh = surface.lighten(0.09f),
        surfaceContainerHighest = surface.lighten(0.12f),
        surfaceVariant = surface.lighten(0.12f),
    )
}

/** Keeps the app's light background and surface, the rest comes from the accent */
private fun ColorScheme.withLightBackground(): ColorScheme =
    copy(background = LightBackground, surface = OffWhite)

/** Blends toward white in sRGB. Compose's lerp works in Oklab, where small steps barely show. */
private fun Color.lighten(fraction: Float): Color =
    Color(
        red = red + (1f - red) * fraction,
        green = green + (1f - green) * fraction,
        blue = blue + (1f - blue) * fraction,
        alpha = alpha,
    )

/** Every preset clears this on every background, so only very pale or very dark picks change */
internal const val MIN_ACCENT_CONTRAST = 1.5f

/** WCAG contrast ratio between two opaque colors */
internal fun contrast(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/** Dark or white text, whichever reads better on [background] */
fun contentColorFor(background: Color): Color =
    if (contrast(background, BalticSea) >= contrast(background, Color.White)) BalticSea
    else Color.White

/**
 * The surface for sheets, dialogs and menus. Where rows already sit on the background color, as on
 * the darker backgrounds and system colors, it's a step lighter so they stand out.
 */
val ColorScheme.raisedSurface: Color
    get() = if (surface == background) surfaceContainer else surface

/** Lifts [content]'s surface to [raisedSurface], so rows inside a sheet match the sheet */
@Composable
fun RaisedSurfaceTheme(content: @Composable () -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    MaterialTheme(
        colorScheme = colorScheme.copy(surface = colorScheme.raisedSurface),
        shapes = MaterialTheme.shapes,
        typography = MaterialTheme.typography,
        content = content,
    )
}

/** Darkest and Black, where faint highlights disappear. Screens are drawn in the surface color. */
val ColorScheme.isNearBlack: Boolean
    get() = surface.luminance() < 0.008f

/** Background tint for a selected row, stronger on near-black backgrounds so it stays visible */
val ColorScheme.selectedTint: Color
    get() = primary.copy(alpha = if (isNearBlack) 0.2f else 0.1f)

/**
 * @param drawWindowBackground paints the window in the theme's surface, so the moment between the
 *   splash screen and the first frame matches. Off for translucent activities.
 */
@Composable
fun WireguardAutoTunnelTheme(
    config: ThemeConfig = ThemeConfig(),
    drawWindowBackground: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val isTv = LocalIsAndroidTV.current
    val systemDark = isSystemInDarkTheme()
    val [colorScheme, isDark] =
        remember(config, systemDark) { colorSchemeFor(config, context, systemDark) }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.setDecorFitsSystemWindows(window, false)
            // For API 33+, use WindowInsetsControllerCompat for appearance control
            val insetsController = WindowInsetsControllerCompat(window, window.decorView)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
            // Screens are drawn in the surface color
            if (drawWindowBackground) {
                window.setBackgroundDrawable(colorScheme.surface.toArgb().toDrawable())
            }
        }
    }

    // A ring reads better across a room than a tint, so TV focus uses Material's inset ring
    val rippleThemeConfig =
        if (isTv) RippleDefaults.InsetFocusRingThemeConfiguration
        else RippleDefaults.OpacityFocusThemeConfiguration
    val rippleConfig =
        if (isTv) {
            RippleConfiguration(
                focus =
                    RippleConfiguration.Focus.InsetRing(
                        outerStrokeColor = colorScheme.primary,
                        innerStrokeColor = colorScheme.onPrimary,
                    ),
                color = colorScheme.primary,
            )
        } else {
            // The replacement API can't set strengths, and faint ripples vanish on near-black
            @Suppress("DEPRECATION")
            RippleConfiguration(
                color = colorScheme.primary,
                rippleAlpha =
                    if (colorScheme.isNearBlack) {
                        RippleAlpha(
                            pressedAlpha = 0.3f,
                            focusedAlpha = 0.2f,
                            draggedAlpha = 0.3f,
                            hoveredAlpha = 0.2f,
                        )
                    } else {
                        RippleAlpha(
                            pressedAlpha = 0.2f,
                            focusedAlpha = 0.1f,
                            draggedAlpha = 0.2f,
                            hoveredAlpha = 0.1f,
                        )
                    },
            )
        }

    CompositionLocalProvider(
        LocalRippleThemeConfiguration provides rippleThemeConfig,
        LocalRippleConfiguration provides rippleConfig,
    ) {
        MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
    }
}

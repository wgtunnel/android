package com.zaneschepke.wireguardautotunnel.ui.theme

import android.app.Activity
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.zaneschepke.wireguardautotunnel.ui.LocalIsAndroidTV

private val DarkColorScheme =
    darkColorScheme(
        primary = ThemeColors.Dark.primary,
        surface = ThemeColors.Dark.surface,
        background = ThemeColors.Dark.background,
        secondary = ThemeColors.Dark.secondary,
        onSurface = ThemeColors.Dark.onSurface,
        onSecondaryContainer = ThemeColors.Dark.primary,
        outline = ThemeColors.Dark.outline,
        onBackground = ThemeColors.Dark.onBackground,
    )

private val LightColorScheme =
    lightColorScheme(
        primary = ThemeColors.Light.primary,
        surface = ThemeColors.Light.surface,
        background = ThemeColors.Light.background,
        secondary = ThemeColors.Light.secondary,
        onSurface = ThemeColors.Light.onSurface,
        onSecondaryContainer = ThemeColors.Light.primary,
        outline = ThemeColors.Light.outline,
        onBackground = ThemeColors.Light.onBackground,
    )

enum class Theme {
    AUTOMATIC,
    LIGHT,
    DARK,
    DARKER,
    AMOLED,
    DYNAMIC,
    AMOLED_DYNAMIC,
}

/**
 * The scheme for [theme] and whether it is dark, shared with surfaces outside the app like widgets
 */
fun colorSchemeFor(
    theme: Theme,
    context: Context,
    systemDark: Boolean,
): Pair<ColorScheme, Boolean> {
    val dynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val amoled =
        DarkColorScheme.copy(
            surface = Color.Black,
            background = Color.Black,
            primary = ElectricTeal,
        )
    return when (theme) {
        Theme.AUTOMATIC -> (if (systemDark) DarkColorScheme else LightColorScheme) to systemDark
        Theme.DARK -> DarkColorScheme to true
        Theme.DARKER -> DarkColorScheme.copy(surface = BalticSea, background = BalticSea) to true
        Theme.AMOLED -> amoled to true
        Theme.LIGHT -> LightColorScheme to false
        Theme.DYNAMIC ->
            when {
                !dynamic -> if (systemDark) DarkColorScheme else LightColorScheme
                systemDark -> dynamicDarkColorScheme(context)
                else -> dynamicLightColorScheme(context)
            } to systemDark
        Theme.AMOLED_DYNAMIC ->
            if (dynamic) {
                dynamicDarkColorScheme(context)
                    .copy(surface = Color.Black, background = Color.Black) to true
            } else {
                amoled to true
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WireguardAutoTunnelTheme(theme: Theme = Theme.AUTOMATIC, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val isTv = LocalIsAndroidTV.current
    val (colorScheme, isDark) = colorSchemeFor(theme, context, isSystemInDarkTheme())

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.setDecorFitsSystemWindows(window, false)
            // For API 33+, use WindowInsetsControllerCompat for appearance control
            val insetsController = WindowInsetsControllerCompat(window, window.decorView)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    val rippleConfig =
        RippleConfiguration(
            color = colorScheme.primary,
            rippleAlpha =
                if (isTv)
                    RippleAlpha(
                        pressedAlpha = 0.5f,
                        focusedAlpha = 0.4f,
                        draggedAlpha = 0.2f,
                        hoveredAlpha = 0.4f,
                    )
                else
                    RippleAlpha(
                        pressedAlpha = 0.2f,
                        focusedAlpha = 0.1f,
                        draggedAlpha = 0.2f,
                        hoveredAlpha = 0.1f,
                    ),
        )

    CompositionLocalProvider(LocalRippleConfiguration provides rippleConfig) {
        MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
    }
}

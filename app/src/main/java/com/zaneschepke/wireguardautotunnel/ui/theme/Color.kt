package com.zaneschepke.wireguardautotunnel.ui.theme

import androidx.compose.ui.graphics.Color

val OffWhite = Color(0xFFF2F2F4)
val CoolGray = Color(0xFF8D9D9F)
val LightGrey = Color(0xFFECEDEF)
val Aqua = Color(0xFF76BEBD)
val Plantation = Color(0xFF2E3538)
val Shark = Color(0xFF21272A)
val BalticSea = Color(0xFF1C1B1F)

// A darker Shark, for the Darker dark background
val DeepShark = Color(0xFF1A1F21)

// The old AMOLED theme's accent
val ElectricTeal = Color(0xFF4DD0E1)

// Status colors
val SilverTree = Color(0xFF6DB58B)
val AlertRed = Color(0xFFCF6679)
val Straw = Color(0xFFD4C483)

val Disabled = CoolGray.copy(alpha = 0.4f)

// Config syntax colors, fixed so they stand out from the accent. Darker on light backgrounds.
val ConfigHeaderColor = Color(0xFFBB86FC)
val ConfigKeyColor = Color(0xFF03DAC5)
val ConfigHeaderColorLight = Color(0xFF7B3FC4)
val ConfigKeyColorLight = Color(0xFF00796B)

// Other colors
val Heart = Color(0xFFDB61A2)

// Light mode's background, kept from the original light theme
val LightBackground = LightGrey.copy(alpha = 0.95f)

/** Accent swatches, around the hue wheel starting with the app's default Aqua */
val AccentPresets =
    listOf(
        Aqua,
        Color(0xFF6A9FE8),
        Color(0xFF8A85E6),
        Color(0xFFB57EDC),
        Color(0xFFE07BA6),
        Color(0xFFE5826F),
        Color(0xFFE2B45A),
        Color(0xFF7DBF7A),
    )

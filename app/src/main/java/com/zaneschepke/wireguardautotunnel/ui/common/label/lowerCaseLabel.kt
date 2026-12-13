package com.zaneschepke.wireguardautotunnel.ui.common.label

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLocale

@Composable
fun lowercaseLabel(text: String): String {
    val locale = LocalLocale.current.platformLocale
    return text.lowercase(locale)
}

package com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow

@Composable
fun StatText(text: String, style: TextStyle, color: Color, singleLine: Boolean = false) {
    Text(
        text = text.lowercase(),
        style = style,
        color = color,
        maxLines = if (singleLine) 1 else Int.MAX_VALUE,
        overflow = if (singleLine) TextOverflow.Ellipsis else TextOverflow.Clip,
    )
}

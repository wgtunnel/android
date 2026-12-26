package com.zaneschepke.wireguardautotunnel.ui.common.label

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

data class Status(val text: String, val tone: Tone) {
    enum class Tone {
        GOOD,
        NEUTRAL,
        ERROR,
    }
}

@Composable
fun StatusLine(status: Status, modifier: Modifier = Modifier) {
    val [icon, color] =
        when (status.tone) {
            Status.Tone.GOOD -> Icons.Outlined.CheckCircle to MaterialTheme.colorScheme.primary
            Status.Tone.NEUTRAL -> Icons.Outlined.ErrorOutline to MaterialTheme.colorScheme.outline
            Status.Tone.ERROR -> Icons.Outlined.ErrorOutline to MaterialTheme.colorScheme.error
        }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(status.text, style = MaterialTheme.typography.bodySmall, color = color)
    }
}

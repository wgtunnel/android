package com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.ui.common.EmptyStateHeader

@Composable
fun GettingStartedSection(
    onAddTunnel: () -> Unit,
    onOpenGuide: (url: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val url = stringResource(id = R.string.docs_url)
    val buttonPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.padding(horizontal = 40.dp).fillMaxSize(),
    ) {
        EmptyStateHeader(
            icon = painterResource(R.drawable.qs_logo),
            title = stringResource(R.string.no_tunnels_title),
            message = stringResource(R.string.getting_started_client_hint),
        )

        Spacer(modifier = Modifier.height(24.dp))

        Column(modifier = Modifier.width(IntrinsicSize.Max)) {
            Button(
                onClick = onAddTunnel,
                colors =
                    ButtonDefaults.buttonColors(contentColor = MaterialTheme.colorScheme.surface),
                contentPadding = buttonPadding,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ButtonContent(Icons.Rounded.Add, stringResource(R.string.add_tunnel))
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = { onOpenGuide(url) },
                colors =
                    ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                border =
                    BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
                contentPadding = buttonPadding,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ButtonContent(Icons.Outlined.Book, stringResource(R.string.getting_started_guide))
            }
        }
    }
}

@Composable
private fun ButtonContent(icon: ImageVector, label: String) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
    Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
    Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
}

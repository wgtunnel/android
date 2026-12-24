package com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.rounded.Add
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.ui.common.EmptyStateHeader
import com.zaneschepke.wireguardautotunnel.ui.common.button.EmptyStatePrimaryButton
import com.zaneschepke.wireguardautotunnel.ui.common.button.EmptyStateSecondaryButton

@Composable
fun GettingStartedSection(
    onAddTunnel: () -> Unit,
    onOpenGuide: (url: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val url = stringResource(id = R.string.docs_url)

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
            EmptyStatePrimaryButton(
                icon = Icons.Rounded.Add,
                label = stringResource(R.string.add_tunnel),
                onClick = onAddTunnel,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(12.dp))

            EmptyStateSecondaryButton(
                icon = Icons.Outlined.Book,
                label = stringResource(R.string.getting_started_guide),
                onClick = { onOpenGuide(url) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

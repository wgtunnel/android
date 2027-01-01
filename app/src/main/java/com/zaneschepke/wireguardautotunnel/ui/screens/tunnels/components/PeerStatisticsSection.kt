package com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wgtunnel.parser.ActivePeer
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.domain.model.DisplaySettings
import com.zaneschepke.wireguardautotunnel.ui.theme.AlertRed
import com.zaneschepke.wireguardautotunnel.util.extensions.abbreviateKey
import com.zaneschepke.wireguardautotunnel.util.extensions.toAgoDisplay
import com.zaneschepke.wireguardautotunnel.util.extensions.transferText

@Composable
fun PeerStatisticsSection(peer: ActivePeer, now: Long, display: DisplaySettings) {
    val context = LocalContext.current
    val style = MaterialTheme.typography.bodySmall
    val color = MaterialTheme.colorScheme.outline

    val rx = context.transferText(peer.rxBytes ?: 0L, peer.rxBytesPerSecond)

    val tx = context.transferText(peer.txBytes ?: 0L, peer.txBytesPerSecond)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (display.showPeerDetails) {
            StatText(
                text = stringResource(R.string.peer_template, peer.publicKey.abbreviateKey()),
                style = style,
                color = color,
            )
        }

        if (display.showPeerDetails) {
            TransferStatsRow(rx = rx, tx = tx, style = style, color = color)
        }

        if (display.showPeerDetails) {
            StatText(
                text =
                    stringResource(
                        R.string.handshake_template,
                        peer.lastHandshakeSeconds?.toAgoDisplay(now)
                            ?: stringResource(R.string.never).lowercase(),
                    ),
                style = style,
                color = color,
            )
        }
        if (display.showEndpoint) {
            peer.endpoint?.let {
                StatText(
                    stringResource(R.string.endpoint_template, it),
                    style = style,
                    color = color,
                    singleLine = true,
                )
            }
        }

        if (display.showPeerDetails && peer.health == ActivePeer.Health.UNHEALTHY) {
            StatText(
                text = stringResource(R.string.peer_status_template, peer.failingLabel()),
                style = style,
                color = AlertRed,
            )
        }
    }
}

@Composable
private fun ActivePeer.failingLabel(): String {
    val reason =
        when (val raw = healthReason) {
            null -> return stringResource(R.string.tunnel_state_failing)
            "no_response" -> stringResource(R.string.peer_reason_no_response)
            "send_unreachable" -> stringResource(R.string.peer_reason_unreachable)
            "send_address_family" -> stringResource(R.string.peer_reason_address_family)
            "send_blocked" -> stringResource(R.string.peer_reason_blocked)
            "send_failed" -> stringResource(R.string.peer_reason_send_failed)
            "rejected" -> stringResource(R.string.peer_reason_rejected)
            "busy" -> stringResource(R.string.peer_reason_busy)
            else -> raw
        }
    return stringResource(R.string.peer_failing_reason, reason)
}

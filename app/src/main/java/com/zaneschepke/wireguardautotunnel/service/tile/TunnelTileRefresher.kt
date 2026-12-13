package com.zaneschepke.wireguardautotunnel.service.tile

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import co.touchlab.kermit.Logger

private val log = Logger.withTag("TunnelTileRefresher")

object TunnelTileRefresher : TileRefresher {
    override fun refresh(context: Context) {
        // requestListeningState throws IllegalArgumentException on some OEMs andAndroid 13+ devices
        // when
        // called from a work profile
        runCatching {
            TileService.requestListeningState(
                context,
                ComponentName(context, TunnelControlTile::class.java),
            )
        }
            .onFailure { log.w(it) { "Tunnel tile refresh failed" } }
    }
}

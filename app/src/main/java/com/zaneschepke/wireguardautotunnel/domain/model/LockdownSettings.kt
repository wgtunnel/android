package com.zaneschepke.wireguardautotunnel.domain.model

import com.wgtunnel.backend.model.KillSwitchConfig
import com.wgtunnel.parser.util.AllowedIpsCalculator

/** The kill switch, which works in any app mode. */
data class LockdownSettings(
    val id: Long = 0L,
    val enabled: Boolean = false,
    val bypassLan: Boolean = false,
    val metered: Boolean = false,
    val dualStack: Boolean = false,
) {
    fun toKillSwitchConfig() = KillSwitchConfig(metered = metered, dualStack = dualStack)

    fun localNetworks(): Set<String> =
        if (bypassLan) AllowedIpsCalculator.LOCAL_NETWORKS else emptySet()
}

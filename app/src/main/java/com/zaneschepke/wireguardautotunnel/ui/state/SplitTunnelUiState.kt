package com.zaneschepke.wireguardautotunnel.ui.state

import com.zaneschepke.wireguardautotunnel.domain.model.InstalledPackage
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.splittunnel.state.SplitBehavior

data class SplitTunnelUiState(
    val installedPackages: List<InstalledPackage> = emptyList(),
    val isLoading: Boolean = true,
    val tunnel: TunnelConfig? = null,
    val tunnels: List<TunnelSummary> = emptyList(),
    val activeBehavior: SplitBehavior = SplitBehavior.ALL,
    val includedPackages: Set<String> = emptySet(),
    val excludedPackages: Set<String> = emptySet(),
    // Set once. Later emissions must not replace the app sets.
    val initialized: Boolean = false,
    val needsRestart: Boolean = false,
    // Null on the global editor.
    val globalOverride: SplitAppListSummary? = null,
    // Null where strict split tunneling can't apply, like before Android 10 or outside VPN mode.
    val strictSplitEnabled: Boolean? = null,
    // This tunnel's multihop entry, when its app list changes this tunnel's list
    val multihopEntry: TunnelConfig? = null,
    // Exit tunnels that use this tunnel as their entry, when its app list changes their app list
    val entryFor: List<String> = emptyList(),
) {
    fun selectedPackages(): Set<String> =
        when (activeBehavior) {
            SplitBehavior.INCLUDE -> includedPackages
            SplitBehavior.EXCLUDE -> excludedPackages
            SplitBehavior.ALL -> emptySet()
        }

    /** What [multihopEntry] changes, for the lists as edited. */
    fun multihopNote(): MultihopSplitNote? {
        val entry = multihopEntry ?: return null
        val config = runCatching { tunnel?.getConfig() }.getOrNull() ?: return null
        val [included, excluded] =
            when (activeBehavior) {
                SplitBehavior.ALL -> emptyList<String>() to emptyList()
                SplitBehavior.INCLUDE -> includedPackages.toList() to emptyList()
                SplitBehavior.EXCLUDE -> emptyList<String>() to excludedPackages.toList()
            }
        val edited =
            config.copy(
                `interface` =
                    config.`interface`.copy(
                        includedApplications = included,
                        excludedApplications = excluded,
                    ),
            )
        return multihopSplitNote(edited, entry)
    }
}

package com.zaneschepke.wireguardautotunnel.ui.state

import com.wgtunnel.parser.Config
import com.wgtunnel.parser.MultihopApps
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig

/** How a multihop entry tunnel changes the exit's app list in VPN mode, see [MultihopApps]. */
sealed interface MultihopSplitNote {
    val entryName: String

    /** Bypass mode, apps the entry bypasses that this tunnel doesn't. */
    data class EntryBypassesMore(override val entryName: String, val count: Int) : MultihopSplitNote

    /** Tunnel mode, selected apps the entry bypasses, so they bypass the exit tunnel too. */
    data class EntryBypassesSelected(override val entryName: String, val count: Int) :
        MultihopSplitNote

    /** The entry's tunneled apps aren't used. */
    data class EntryTunneledIgnored(override val entryName: String) : MultihopSplitNote

    /** The entry bypasses every app this tunnel tunnels, so the tunnel can't be started. */
    data class NoAppsLeft(override val entryName: String) : MultihopSplitNote
}

/**
 * What [entry] changes about [exit]'s app list. Null when there's no entry, global split tunneling
 * replaces both lists, or the entry changes nothing.
 */
fun multihopSplitNote(
    exit: TunnelConfig,
    entry: TunnelConfig?,
    globallyManaged: Boolean,
): MultihopSplitNote? {
    if (entry == null || globallyManaged) return null
    val exitConfig = runCatching { exit.getConfig() }.getOrNull() ?: return null
    return multihopSplitNote(exitConfig, entry)
}

fun multihopSplitNote(exit: Config, entry: TunnelConfig): MultihopSplitNote? {
    val entryConfig = runCatching { entry.getConfig() }.getOrNull() ?: return null
    val entryIface = entryConfig.`interface`
    val entryBypassed = entryIface.allExcludedApps.toSet()
    if (entryBypassed.isEmpty()) {
        return if (entryIface.allIncludedApps.isNotEmpty()) {
            MultihopSplitNote.EntryTunneledIgnored(entry.name)
        } else {
            null
        }
    }
    if (MultihopApps.merge(exit, entryConfig) is MultihopApps.Result.NoAppsLeft) {
        return MultihopSplitNote.NoAppsLeft(entry.name)
    }
    val exitIface = exit.`interface`
    val tunneled = exitIface.allIncludedApps
    return if (tunneled.isNotEmpty()) {
        tunneled
            .count { it in entryBypassed }
            .takeIf { it > 0 }
            ?.let { MultihopSplitNote.EntryBypassesSelected(entry.name, it) }
    } else {
        (entryBypassed - exitIface.allExcludedApps.toSet())
            .size
            .takeIf { it > 0 }
            ?.let { MultihopSplitNote.EntryBypassesMore(entry.name, it) }
    }
}

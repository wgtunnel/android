package com.zaneschepke.wireguardautotunnel.core.shortcut

import android.content.Context
import android.content.Intent
import android.os.PersistableBundle
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import co.touchlab.kermit.Logger
import com.zaneschepke.wireguardautotunnel.R
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

class DynamicShortcutManager(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher,
) : ShortcutManager {

    private enum class AppShortcut(
        val id: String,
        val label: Int,
        val icon: Int,
        val className: String,
        val action: ShortcutContract.Action,
        val quickStart: Boolean = false,
    ) {
        VPN_OFF(
            id = "vpn_off",
            label = R.string.vpn_off,
            icon = R.drawable.ic_shortcut_vpn_off,
            className = ShortcutContract.Legacy.TUNNEL_SERVICE_NAME,
            action = ShortcutContract.Action.STOP,
        ),
        VPN_ON(
            id = "vpn_on",
            label = R.string.vpn_on,
            icon = R.drawable.ic_shortcut_vpn_on,
            className = ShortcutContract.Legacy.TUNNEL_SERVICE_NAME,
            action = ShortcutContract.Action.START,
            quickStart = true,
        ),
        AUTO_START(
            id = "auto_tunnel_start",
            label = R.string.start_auto,
            icon = R.drawable.ic_shortcut_auto_start,
            className = ShortcutContract.Legacy.AUTO_TUNNEL_SERVICE_NAME,
            action = ShortcutContract.Action.START,
        ),
        AUTO_STOP(
            id = "auto_tunnel_stop",
            label = R.string.stop_auto,
            icon = R.drawable.ic_shortcut_auto_stop,
            className = ShortcutContract.Legacy.AUTO_TUNNEL_SERVICE_NAME,
            action = ShortcutContract.Action.STOP,
        ),
    }

    override suspend fun addShortcuts() {
        withContext(ioDispatcher) {
            // Replaces every dynamic shortcut, including ones under the old localized ids
            ShortcutManagerCompat.setDynamicShortcuts(
                context,
                AppShortcut.entries.map { buildShortcut(it.id, it, intentFor(it)) },
            )
            refreshLegacyPinned()
        }
    }

    override suspend fun removeShortcuts() {
        withContext(ioDispatcher) {
            // Old versions used the label as the id, so match none of ours by id
            ShortcutManagerCompat.removeAllDynamicShortcuts(context)
        }
    }

    /**
     * Shortcuts pinned to the home screen keep the id they were pinned with, which before was the
     * label in the language at the time. Give them the current icon and label once, keeping their
     * id and intent so anything that launches them still works.
     */
    private fun refreshLegacyPinned() {
        val ourIds = AppShortcut.entries.map { it.id }.toSet()
        val updates = runCatching {
            ShortcutManagerCompat.getShortcuts(
                context,
                ShortcutManagerCompat.FLAG_MATCH_PINNED,
            )
        }
            .getOrDefault(emptyList())
            .filter { it.id !in ourIds }
            .filter { it.extras?.getInt(EXTRA_ICON_VERSION) != ICON_VERSION }
            .mapNotNull { pinned ->
                val intent = pinned.intent
                val shortcut = matchLegacy(intent) ?: return@mapNotNull null
                buildShortcut(pinned.id, shortcut, intent)
            }
        if (updates.isEmpty()) return
        runCatching { ShortcutManagerCompat.updateShortcuts(context, updates) }
            .onFailure { Logger.w(it) { "Failed to refresh pinned shortcuts" } }
    }

    private fun matchLegacy(intent: Intent): AppShortcut? {
        // A tunnel name means a shortcut someone built for one tunnel, not one of ours
        if (intent.hasExtra(ShortcutContract.EXTRA_TUNNEL_NAME)) return null
        val className = intent.getStringExtra(ShortcutContract.EXTRA_CLASS_NAME) ?: return null
        val action =
            ShortcutContract.Action.entries.firstOrNull { it.name == intent.action } ?: return null
        val autoTunnel =
            when (className) {
                ShortcutContract.Legacy.TUNNEL_SERVICE_NAME,
                ShortcutContract.Legacy.TUNNEL_PROVIDER_NAME -> false
                ShortcutContract.Legacy.AUTO_TUNNEL_SERVICE_NAME,
                ShortcutContract.Legacy.AUTO_TUNNEL_SERVICE_CLASS_NAME -> true
                else -> return null
            }
        return AppShortcut.entries.first {
            (it.className == ShortcutContract.Legacy.AUTO_TUNNEL_SERVICE_NAME) == autoTunnel &&
                it.action == action
        }
    }

    private fun intentFor(shortcut: AppShortcut): Intent =
        Intent(context, ShortcutsActivity::class.java).apply {
            putExtra(ShortcutContract.EXTRA_CLASS_NAME, shortcut.className)
            if (shortcut.quickStart) putExtra(ShortcutContract.EXTRA_QUICK_START, true)
            action = shortcut.action.name
        }

    private fun buildShortcut(
        id: String,
        shortcut: AppShortcut,
        intent: Intent,
    ): ShortcutInfoCompat {
        val label = context.getString(shortcut.label)
        return ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(label)
            .setLongLabel(label)
            .setIntent(intent)
            .setIcon(IconCompat.createWithResource(context, shortcut.icon))
            .setExtras(PersistableBundle().apply { putInt(EXTRA_ICON_VERSION, ICON_VERSION) })
            .build()
    }

    private companion object {
        const val EXTRA_ICON_VERSION = "icon_version"
        const val ICON_VERSION = 2
    }
}

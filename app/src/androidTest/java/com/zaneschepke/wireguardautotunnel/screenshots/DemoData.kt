package com.zaneschepke.wireguardautotunnel.screenshots

import com.wgtunnel.parser.crypto.Key
import com.zaneschepke.wireguardautotunnel.core.orchestration.AutoTunnelCoordinator
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelGroup
import com.zaneschepke.wireguardautotunnel.domain.repository.AppStateRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.AutoTunnelSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.SecuritySettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelGroupRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository
import java.security.MessageDigest
import org.koin.core.context.GlobalContext

/** Made-up tunnels for store screenshots. */
object DemoData {
    const val SHOWN_TUNNEL = "Home"
    const val GROUP = "VPS"

    suspend fun seed() {
        val koin = GlobalContext.get()
        val tunnels = koin.get<TunnelRepository>()
        val groups = koin.get<TunnelGroupRepository>()
        val appState = koin.get<AppStateRepository>()
        val autoTunnel = koin.get<AutoTunnelSettingsRepository>()

        koin.get<AutoTunnelCoordinator>().disable()
        tunnels.getAll().filterNot { it.isGlobalConfig }.forEach { tunnels.delete(it) }
        groups.getAll().forEach { groups.delete(it) }

        val groupId = groups.save(TunnelGroup(name = GROUP, position = 2, expanded = true))
        tunnels.saveAll(
            listOf(
                TunnelConfig(
                    name = SHOWN_TUNNEL,
                    quickConfig =
                        config(
                            seed = SHOWN_TUNNEL,
                            address = "10.66.0.2/32",
                            endpoint = "192.0.2.10:51820",
                            excludedApps =
                                listOf("com.android.chrome", "com.google.android.youtube"),
                        ),
                    position = 0,
                    isPrimaryTunnel = true,
                ),
                TunnelConfig(
                    name = "Office",
                    quickConfig =
                        config(
                            seed = "Office",
                            address = "10.20.0.8/32",
                            endpoint = "198.51.100.24:51820",
                        ),
                    position = 1,
                ),
                TunnelConfig(
                    name = "Travel",
                    quickConfig =
                        config(
                            seed = "Travel",
                            address = "10.8.0.5/32",
                            endpoint = "198.51.100.77:51820",
                        ),
                    position = 0,
                    groupId = groupId,
                    isMobileDataTunnel = true,
                ),
                TunnelConfig(
                    name = "Amnezia",
                    quickConfig =
                        config(
                            seed = "Amnezia",
                            address = "10.13.0.3/32",
                            endpoint = "203.0.113.5:51820",
                            amnezia = true,
                        ),
                    position = 1,
                    groupId = groupId,
                ),
            ),
        )

        appState.setNotificationPermissionRequested(true)
        appState.setBatteryOptimizationDisableShown(true)
        appState.setShouldShowDonationSnackbar(false)
        appState.setDesktopPromptShown(true)
        appState.setStrictSplitDecided(true)
        // Otherwise screens showing tunnel details capture as black
        koin.get<SecuritySettingsRepository>().updateScreenRecordingSecurity(false)

        autoTunnel.upsert(
            autoTunnel
                .getAutoTunnelSettings()
                .copy(
                    // The emulators are on Wi-Fi or Ethernet, so auto-tunnel keeps every tunnel off
                    isTunnelOnWifiEnabled = false,
                    isTunnelOnEthernetEnabled = false,
                    isTunnelOnMobileDataEnabled = true,
                    isStopOnNoInternetEnabled = true,
                    // Wi-Fi rules show a location notice on TV, where location stays off
                    trustedNetworkSSIDs = emptyList(),
                    trustedNetworkBSSIDs = emptyList(),
                ),
        )
    }

    suspend fun startAutoTunnel() {
        GlobalContext.get().get<AutoTunnelCoordinator>().enable()
    }

    private fun config(
        seed: String,
        address: String,
        endpoint: String,
        excludedApps: List<String> = emptyList(),
        amnezia: Boolean = false,
    ): String {
        val privateKey = demoKey("$seed-client")
        val peerKey = Key.generatePublicKey(demoKey("$seed-server"))
        return buildString {
            appendLine("[Interface]")
            appendLine("PrivateKey = ${privateKey.toBase64()}")
            appendLine("Address = $address")
            appendLine("DNS = 1.1.1.1, 1.0.0.1")
            if (excludedApps.isNotEmpty()) {
                appendLine("ExcludedApplications = ${excludedApps.joinToString(", ")}")
            }
            if (amnezia) {
                appendLine("Jc = 4")
                appendLine("Jmin = 40")
                appendLine("Jmax = 70")
            }
            appendLine()
            appendLine("[Peer]")
            appendLine("PublicKey = ${peerKey.toBase64()}")
            appendLine("AllowedIPs = 0.0.0.0/0, ::/0")
            appendLine("Endpoint = $endpoint")
            appendLine("PersistentKeepalive = 25")
        }
    }

    private fun demoKey(seed: String): Key =
        Key.fromBytes(MessageDigest.getInstance("SHA-256").digest(seed.toByteArray()))
}

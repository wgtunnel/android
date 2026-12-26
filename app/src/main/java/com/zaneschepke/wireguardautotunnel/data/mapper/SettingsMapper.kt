package com.zaneschepke.wireguardautotunnel.data.mapper

import com.zaneschepke.wireguardautotunnel.data.entity.DisplaySettings as DisplayEntity
import com.zaneschepke.wireguardautotunnel.data.entity.GeneralSettings as GeneralEntity
import com.zaneschepke.wireguardautotunnel.data.entity.IntegrationSettings as IntegrationEntity
import com.zaneschepke.wireguardautotunnel.data.entity.NotificationSettings as NotificationEntity
import com.zaneschepke.wireguardautotunnel.data.entity.SecuritySettings as SecurityEntity
import com.zaneschepke.wireguardautotunnel.domain.model.DisplaySettings
import com.zaneschepke.wireguardautotunnel.domain.model.GeneralSettings
import com.zaneschepke.wireguardautotunnel.domain.model.IntegrationSettings
import com.zaneschepke.wireguardautotunnel.domain.model.NotificationSettings
import com.zaneschepke.wireguardautotunnel.domain.model.SecuritySettings
import com.zaneschepke.wireguardautotunnel.ui.theme.DarkBackground
import com.zaneschepke.wireguardautotunnel.ui.theme.Theme
import com.zaneschepke.wireguardautotunnel.ui.theme.ThemeConfig

fun GeneralEntity.toDomain(): GeneralSettings =
    GeneralSettings(
        id = id,
        tunnelMode = tunnelMode,
        isMultiTunnelEnabled = isMultiTunnelEnabled,
        isGlobalSplitTunnelEnabled = isGlobalSplitTunnelEnabled,
        isGlobalAmneziaEnabled = isGlobalAmneziaEnabled,
        strictSplitTunnelEnabled = strictSplitTunnelEnabled,
        tunnelScriptingEnabled = tunnelScriptingEnabled,
        packetTtl = packetTtl,
    )

fun DisplayEntity.toDomain(): DisplaySettings =
    DisplaySettings(
        id = id,
        themeConfig =
            ThemeConfig(
                theme = enumOrDefault(theme, Theme.SYSTEM),
                darkBackground = enumOrDefault(darkBackground, DarkBackground.DEFAULT),
                useSystemColors = useSystemColors,
                seedColor = customSeedColor,
            ),
        locale = locale,
        showStatus = showStatus,
        showUptime = showUptime,
        showPeerDetails = showPeerDetails,
        showEndpoint = showEndpoint,
        showProxy = showProxy,
        showRestoreCount = showRestoreCount,
        alreadyDonated = alreadyDonated,
    )

fun NotificationEntity.toDomain(): NotificationSettings =
    NotificationSettings(
        id = id,
        isLiveUpdatesEnabled = isLiveUpdatesEnabled,
        showOrigin = showOrigin,
        showTransfer = showTransfer,
        showRecovery = showRecovery,
        failureTint = failureTint,
    )

fun SecurityEntity.toDomain(): SecuritySettings =
    SecuritySettings(
        id = id,
        isAppLockEnabled = isPinLockEnabled,
        screenRecordingSecurityEnabled = screenRecordingSecurityEnabled,
        appLockMethod = appLockMethod,
        lockQuickControls = lockQuickControls,
    )

fun IntegrationEntity.toDomain(): IntegrationSettings =
    IntegrationSettings(
        id = id,
        isShortcutsEnabled = isShortcutsEnabled,
        isRestoreOnBootEnabled = isRestoreOnBootEnabled,
        isAlwaysOnVpnEnabled = isAlwaysOnVpnEnabled,
        isRemoteControlEnabled = isRemoteControlEnabled,
        remoteKey = remoteKey,
    )

/** Unknown values, from a newer version or a bad restore, fall back instead of crashing */
private inline fun <reified T : Enum<T>> enumOrDefault(value: String, default: T): T =
    enumValues<T>().firstOrNull { it.name.equals(value, ignoreCase = true) } ?: default

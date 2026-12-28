package com.zaneschepke.wireguardautotunnel.ui.state

import com.wgtunnel.parser.Config
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig

data class ConfigUiState(
    val isLoading: Boolean = true,
    val initialized: Boolean = false,

    // persisted/backend state
    val tunnel: TunnelConfig? = null,
    val tunnels: List<TunnelSummary> = emptyList(),
    val isRunning: Boolean = false,

    // editable draft
    val draft: ConfigDraft = ConfigDraft(),

    // persisted settings
    val globalSettings: GlobalSettingsState = GlobalSettingsState(),
    val globalInterface: EditableInterface? = null,

    // ui
    val ui: ConfigEditUiState = ConfigEditUiState(),
) {

    val isAmneziaCompatibilitySet: Boolean
        get() = draft.config.`interface`.isAmneziaCompatibilityModeSet()

    val isTunnelNameTaken: Boolean
        get() = tunnels.any { (val id, val name) -> id != tunnel?.id && name == draft.tunnelName }
}

data class ConfigEditUiState(
    val showScripts: Boolean = false,
    val showSensitiveData: Boolean = false,
    val showAmneziaValues: Boolean = false,
    val isInterfaceDropdownExpanded: Boolean = false,
    val isPeerDropdownExpanded: Boolean = false,
    val pendingKeyUpdate: Config? = null,
)

enum class ConfigUpdateMode {
    Keys,
    Replace,
}

data class GlobalSettingsState(val dnsEnabled: Boolean = false, val amneziaEnabled: Boolean = false)

data class ConfigDraft(val tunnelName: String = "", val config: EditableConfig = EditableConfig())

data class TunnelSummary(val id: Int, val name: String)

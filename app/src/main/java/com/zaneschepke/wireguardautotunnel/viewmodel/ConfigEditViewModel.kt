package com.zaneschepke.wireguardautotunnel.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import co.touchlab.kermit.Logger
import com.dokar.sonner.ToastType
import com.wgtunnel.parser.AmneziaPresets.Mimic
import com.wgtunnel.parser.Config
import com.wgtunnel.parser.ConfigParseException
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.core.orchestration.TunnelCoordinator
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.domain.repository.DnsSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.GeneralSettingRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.GlobalEffectRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelGroupRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository
import com.zaneschepke.wireguardautotunnel.domain.sideeffect.GlobalSideEffect
import com.zaneschepke.wireguardautotunnel.ui.state.ConfigDraft
import com.zaneschepke.wireguardautotunnel.ui.state.ConfigEditUiState
import com.zaneschepke.wireguardautotunnel.ui.state.ConfigUiState
import com.zaneschepke.wireguardautotunnel.ui.state.ConfigUpdateMode
import com.zaneschepke.wireguardautotunnel.ui.state.EditableConfig
import com.zaneschepke.wireguardautotunnel.ui.state.EditableInterface
import com.zaneschepke.wireguardautotunnel.ui.state.EditablePeer
import com.zaneschepke.wireguardautotunnel.ui.state.GlobalSettingsState
import com.zaneschepke.wireguardautotunnel.ui.state.TunnelSummary
import com.zaneschepke.wireguardautotunnel.ui.state.mayBeOtherTunnel
import com.zaneschepke.wireguardautotunnel.ui.state.shiftRootPositionsBy
import com.zaneschepke.wireguardautotunnel.ui.state.withKeysFrom
import com.zaneschepke.wireguardautotunnel.util.FileUtils
import com.zaneschepke.wireguardautotunnel.util.StringValue
import com.zaneschepke.wireguardautotunnel.util.extensions.asStringValue
import com.zaneschepke.wireguardautotunnel.util.extensions.isFileAccessDenied
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.syntax.Syntax
import org.orbitmvi.orbit.viewmodel.orbitContainer

private val log = Logger.withTag("ConfigEditViewModel")

class ConfigEditViewModel(
    private val tunnelRepository: TunnelRepository,
    private val tunnelGroupRepository: TunnelGroupRepository,
    private val dnsSettingsRepository: DnsSettingsRepository,
    private val settingsRepository: GeneralSettingRepository,
    private val globalEffectRepository: GlobalEffectRepository,
    private val tunnelCoordinator: TunnelCoordinator,
    private val fileUtils: FileUtils,
    val tunnelId: Int?,
) : OrbitContainerHost<ConfigUiState, ConfigUiState, Nothing>, ViewModel() {

    override val container =
        orbitContainer<ConfigUiState, Nothing>(
            ConfigUiState(),
            buildSettings = { repeatOnSubscribedStopTimeout = 5000L },
        ) {
            combine(
                    tunnelCoordinator.backendStatus,
                    tunnelRepository.flow,
                    dnsSettingsRepository.flow.map { it.isGlobalTunnelConfigDnsEnabled },
                    settingsRepository.flow.map { it.isGlobalAmneziaEnabled },
                ) { backendStatus, tunnels, globalDnsEnabled, globalAmneziaEnabled ->
                    val tunnel = tunnels.firstOrNull { it.id == tunnelId }
                    val globalInterface =
                        tunnels
                            .firstOrNull { it.isGlobalConfig }
                            ?.let { global ->
                                runCatching {
                                    EditableInterface.from(global.getConfig().`interface`)
                                }
                                    .getOrNull()
                            }

                    ConfigEditSnapshot(
                        tunnel = tunnel,
                        tunnels = tunnels.filterNot { it.isGlobalConfig }.map { it.toSummary() },
                        isRunning = backendStatus.activeTunnels.containsKey(tunnelId),
                        globalSettings =
                            GlobalSettingsState(
                                dnsEnabled = globalDnsEnabled,
                                amneziaEnabled = globalAmneziaEnabled,
                            ),
                        globalInterface = globalInterface,
                    )
                }
                .collect { snapshot ->
                    val tunnel = snapshot.tunnel

                    intent {
                        if (!state.initialized && tunnel != null) {

                            val config = EditableConfig.from(tunnel.getConfig())

                            reduce {
                                state.copy(
                                    initialized = true,
                                    isLoading = false,
                                    tunnel = tunnel,
                                    tunnels = snapshot.tunnels,
                                    isRunning = snapshot.isRunning,
                                    globalSettings = snapshot.globalSettings,
                                    globalInterface = snapshot.globalInterface,
                                    ui =
                                        ConfigEditUiState(
                                            showScripts = config.`interface`.hasScripts(),
                                            showAmneziaValues =
                                                config.`interface`.isAmneziaEnabled(),
                                        ),
                                    draft = ConfigDraft(tunnelName = tunnel.name, config = config),
                                )
                            }

                            return@intent
                        }

                        reduce {
                            state.copy(
                                isLoading = false,
                                tunnel = tunnel,
                                tunnels = snapshot.tunnels,
                                isRunning = snapshot.isRunning,
                                globalSettings = snapshot.globalSettings,
                                globalInterface = snapshot.globalInterface,
                            )
                        }
                    }
                }
        }

    fun save(restart: Boolean = false) = intent {
        if (state.isTunnelNameTaken) {

            postSideEffect(
                GlobalSideEffect.Snackbar(
                    StringValue.StringResource(R.string.tunnel_name_taken),
                    ToastType.Error,
                ),
            )

            return@intent
        }

        if (state.draft.tunnelName.isBlank()) {
            postSideEffect(
                GlobalSideEffect.Snackbar(
                    StringValue.StringResource(R.string.name_error_empty),
                    ToastType.Error,
                ),
            )
            return@intent
        }

        try {
            val config = state.draft.config.validatedConfig(state.draft.tunnelName)

            val tunnelConfig =
                if (tunnelId == null) {
                    // New tunnels land at the top
                    val groups = tunnelGroupRepository.getAll()
                    val tunnels = tunnelRepository.getAll()
                    val [shiftedGroups, shiftedTunnels] =
                        shiftRootPositionsBy(groups, tunnels, count = 1)
                    tunnelGroupRepository.saveAll(shiftedGroups)
                    if (shiftedTunnels.isNotEmpty()) tunnelRepository.updateAll(shiftedTunnels)
                    TunnelConfig.fromConfig(config, state.draft.tunnelName).copy(position = 0)
                } else {
                    state.tunnel?.copy(
                        name = state.draft.tunnelName,
                        quickConfig = config.asQuickString(),
                    )
                }

            tunnelConfig?.let {
                tunnelRepository.save(it)

                if (restart && state.isRunning) {
                    tunnelCoordinator.stopTunnel(it.id)
                    tunnelCoordinator.startTunnel(it)
                }

                postSideEffect(
                    GlobalSideEffect.Snackbar(
                        StringValue.StringResource(R.string.config_changes_saved),
                        ToastType.Success,
                    ),
                )

                postSideEffect(GlobalSideEffect.PopBackStack)
            }
        } catch (e: Exception) {
            if (e is CancellationException) currentCoroutineContext().ensureActive()
            log.e(e) { e.message ?: "Error" }

            val message =
                when (e) {
                    is ConfigParseException -> e.asStringValue()
                    else -> StringValue.StringResource(R.string.unknown_error)
                }

            postSideEffect(GlobalSideEffect.Snackbar(message, ToastType.Error))
        }
    }

    fun onRemovePeer(index: Int) = intent {
        val updatedPeers = state.draft.config.peers.toMutableList().apply { removeAt(index) }

        reduce {
            state.copy(
                draft = state.draft.copy(config = state.draft.config.copy(peers = updatedPeers)),
            )
        }
    }

    suspend fun postSideEffect(globalSideEffect: GlobalSideEffect) {
        globalEffectRepository.post(globalSideEffect)
    }

    fun onToggleLan(index: Int) = intent {
        val updatedPeers =
            state.draft.config.peers.toMutableList().apply {
                val peer = get(index)

                val updated =
                    if (peer.isLanExcluded()) {
                        peer.includeLan()
                    } else {
                        val dnsServers =
                            state.draft.config.`interface`.dnsServers.split(",").map { it.trim() }
                        peer.excludeLan(dnsServers)
                    }

                set(index, updated)
            }

        reduce {
            state.copy(
                draft = state.draft.copy(config = state.draft.config.copy(peers = updatedPeers)),
            )
        }
    }

    fun onUpdatePeer(peer: EditablePeer, index: Int) = intent {
        val updatedPeers = state.draft.config.peers.toMutableList().apply { set(index, peer) }

        reduce {
            state.copy(
                draft = state.draft.copy(config = state.draft.config.copy(peers = updatedPeers)),
            )
        }
    }

    fun onTunnelNameChange(name: String) = intent {
        reduce { state.copy(draft = state.draft.copy(tunnelName = name)) }
    }

    fun onAddPeer() = intent {
        reduce {
            state.copy(
                draft =
                    state.draft.copy(
                        config =
                            state.draft.config.copy(
                                peers = state.draft.config.peers + EditablePeer(),
                            ),
                    ),
            )
        }
    }

    fun onInterfaceChange(editableInterface: EditableInterface) = intent {
        reduce {
            state.copy(
                draft =
                    state.draft.copy(
                        config = state.draft.config.copy(`interface` = editableInterface),
                    ),
            )
        }
    }

    fun applyCopySource(sourceId: Int) = intent {
        val tunnel = tunnelRepository.getById(sourceId) ?: return@intent

        reduce {
            state.copy(draft = state.draft.copy(config = EditableConfig.from(tunnel.getConfig())))
        }
        postSideEffect(
            GlobalSideEffect.Snackbar(
                StringValue.StringResource(R.string.config_replaced),
                ToastType.Success,
            ),
        )
    }

    fun updateFromUri(uri: Uri, mode: ConfigUpdateMode) = intent {
        fileUtils
            .readConfigsFromUri(uri, allowZip = false)
            .onSuccess { configs -> updateFrom(configs.keys.single(), mode) }
            .onFailure { error ->
                val message =
                    when {
                        error.isFileAccessDenied() ->
                            StringValue.StringResource(R.string.error_no_file_explorer)
                        error is FileUtils.UnsupportedFileTypeException ->
                            StringValue.StringResource(R.string.error_not_conf_file)
                        else -> StringValue.StringResource(R.string.unknown_error)
                    }
                postSideEffect(GlobalSideEffect.Snackbar(message, ToastType.Error))
            }
    }

    fun updateFrom(conf: String?, mode: ConfigUpdateMode) = intent {
        val scanned =
            try {
                Config.parseQuickString(requireNotNull(conf)).also {
                    when (mode) {
                        ConfigUpdateMode.Keys -> state.draft.config.withKeysFrom(it)
                        ConfigUpdateMode.Replace -> EditableConfig.from(it)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) currentCoroutineContext().ensureActive()
                log.e(e) { "Config update failed" }
                postSideEffect(
                    GlobalSideEffect.Snackbar(
                        StringValue.StringResource(R.string.config_error),
                        ToastType.Error,
                    ),
                )
                return@intent
            }

        if (
            mode == ConfigUpdateMode.Keys && state.draft.config.withKeysFrom(scanned).second.isEmpty
        ) {
            postSideEffect(
                GlobalSideEffect.Snackbar(
                    StringValue.StringResource(R.string.no_new_keys),
                    ToastType.Info,
                ),
            )
            return@intent
        }

        when (mode) {
            ConfigUpdateMode.Keys ->
                if (state.draft.config.mayBeOtherTunnel(scanned)) {
                    reduce { state.copy(ui = state.ui.copy(pendingKeyUpdate = scanned)) }
                } else {
                    applyKeys(scanned)
                }
            ConfigUpdateMode.Replace -> {
                reduce {
                    state.copy(draft = state.draft.copy(config = EditableConfig.from(scanned)))
                }
                postSideEffect(
                    GlobalSideEffect.Snackbar(
                        StringValue.StringResource(R.string.config_replaced),
                        ToastType.Success,
                    ),
                )
            }
        }
    }

    fun confirmKeyUpdate() = intent {
        val pending = state.ui.pendingKeyUpdate ?: return@intent
        reduce { state.copy(ui = state.ui.copy(pendingKeyUpdate = null)) }
        applyKeys(pending)
    }

    fun dismissKeyUpdate() = intent {
        reduce { state.copy(ui = state.ui.copy(pendingKeyUpdate = null)) }
    }

    private suspend fun Syntax<ConfigUiState, Nothing>.applyKeys(scanned: Config) {
        val (updated, update) = state.draft.config.withKeysFrom(scanned)
        reduce { state.copy(draft = state.draft.copy(config = updated)) }

        val parts = buildList {
            if (update.privateKey)
                add(StringValue.StringResource(R.string.keys_updated_private_key))
            update.peers.forEach { peer ->
                val number = (peer.index + 1).toString()
                if (peer.publicKey) {
                    add(StringValue.StringResource(R.string.keys_updated_peer_public_key, number))
                }
                if (peer.presharedKey) {
                    add(
                        StringValue.StringResource(
                            R.string.keys_updated_peer_preshared_key,
                            number,
                        ),
                    )
                }
            }
        }
        postSideEffect(
            GlobalSideEffect.Snackbar(
                StringValue.StringResource(R.string.keys_updated, StringValue.Joined(parts)),
                ToastType.Success,
            ),
        )
    }

    fun onMimicChange(mimic: Mimic) = intent {
        val current = state.draft.config.`interface`

        val updated = current.setMimic(mimic)

        onInterfaceChange(updated)
        reduce { state.copy(ui = state.ui.copy(showAmneziaValues = true)) }
    }

    fun toggleShowScripts() = intent {
        reduce { state.copy(ui = state.ui.copy(showScripts = !state.ui.showScripts)) }
    }

    fun toggleShowAmneziaValues() = intent {
        reduce { state.copy(ui = state.ui.copy(showAmneziaValues = !state.ui.showAmneziaValues)) }
    }

    fun toggleAmneziaCompat() = intent {
        val current = state.draft.config.`interface`

        val [show, updated] =
            if (current.isAmneziaCompatibilityModeSet()) {
                false to current.resetAmneziaProperties()
            } else {
                true to current.applyAmneziaDefaults()
            }

        reduce {
            state.copy(
                draft = state.draft.copy(config = state.draft.config.copy(`interface` = updated)),
                ui = state.ui.copy(showAmneziaValues = show),
            )
        }
    }

    fun toggleShowSensitiveData() = intent {
        reduce { state.copy(ui = state.ui.copy(showSensitiveData = !state.ui.showSensitiveData)) }
    }

    fun setInterfaceDropdownExpanded(expanded: Boolean) = intent {
        reduce { state.copy(ui = state.ui.copy(isInterfaceDropdownExpanded = expanded)) }
    }

    fun setPeerDropdownExpanded(expanded: Boolean) = intent {
        reduce { state.copy(ui = state.ui.copy(isPeerDropdownExpanded = expanded)) }
    }
}

private data class ConfigEditSnapshot(
    val tunnel: TunnelConfig?,
    val tunnels: List<TunnelSummary>,
    val isRunning: Boolean,
    val globalSettings: GlobalSettingsState,
    val globalInterface: EditableInterface?,
)

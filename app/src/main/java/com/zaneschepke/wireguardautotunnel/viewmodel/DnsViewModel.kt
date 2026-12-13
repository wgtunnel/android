package com.zaneschepke.wireguardautotunnel.viewmodel

import androidx.lifecycle.ViewModel
import com.dokar.sonner.ToastType
import com.wgtunnel.backend.model.dns.DnsValidationError
import com.wgtunnel.backend.model.dns.DnsValidator
import com.wgtunnel.parser.ConfigParseException
import com.zaneschepke.networkmonitor.NetworkMonitor
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.core.orchestration.DnsSettingsCoordinator
import com.zaneschepke.wireguardautotunnel.core.orchestration.TunnelCoordinator
import com.zaneschepke.wireguardautotunnel.domain.enums.BootstrapDnsProtocol
import com.zaneschepke.wireguardautotunnel.domain.enums.ForeignDnsPolicy
import com.zaneschepke.wireguardautotunnel.domain.enums.SplitDnsSuffixTarget
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelDnsMode
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelDnsProtocol
import com.zaneschepke.wireguardautotunnel.domain.repository.DnsSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.GlobalEffectRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository
import com.zaneschepke.wireguardautotunnel.domain.sideeffect.GlobalSideEffect
import com.zaneschepke.wireguardautotunnel.ui.state.DnsUiState
import com.zaneschepke.wireguardautotunnel.ui.state.EditableConfig
import com.zaneschepke.wireguardautotunnel.util.StringValue
import com.zaneschepke.wireguardautotunnel.util.extensions.asStringValue
import com.zaneschepke.wireguardautotunnel.util.extensions.labelRes
import kotlinx.coroutines.flow.combine
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

class DnsViewModel(
    private val dnsSettingsRepository: DnsSettingsRepository,
    private val tunnelRepository: TunnelRepository,
    private val networkMonitor: NetworkMonitor,
    private val globalEffectRepository: GlobalEffectRepository,
    private val dnsSettingsCoordinator: DnsSettingsCoordinator,
    private val tunnelCoordinator: TunnelCoordinator,
) : OrbitContainerHost<DnsUiState, DnsUiState, Nothing>, ViewModel() {

    override val container =
        orbitContainer<DnsUiState, Nothing>(
            DnsUiState(),
            buildSettings = { repeatOnSubscribedStopTimeout = 5000L },
        ) {
            combine(
                    dnsSettingsRepository.flow,
                    tunnelRepository.globalTunnelFlow,
                    networkMonitor.connectivityStateFlow,
                    tunnelCoordinator.backendStatus,
                ) { dnsSettings, globalTunnelConfig, connectivity, backendStatus ->
                    if (state.isLoading) {
                        state.copy(
                            dnsSettings = dnsSettings,
                            globalTunnelConfig = globalTunnelConfig,
                            globalDnsServers =
                                globalTunnelConfig?.getConfig()?.`interface`?.dns.orEmpty(),
                            systemDnsInfo = connectivity?.underlyingDnsInfo,
                            isLoading = false,
                            hasActiveTunnel = backendStatus.activeTunnels.isNotEmpty(),
                        )
                    } else {
                        state.copy(
                            systemDnsInfo = connectivity?.underlyingDnsInfo,
                            hasActiveTunnel = backendStatus.activeTunnels.isNotEmpty(),
                        )
                    }
                }
                .collect { newState -> reduce { newState } }
        }

    fun setBootstrapDnsProtocol(to: BootstrapDnsProtocol) = intent {
        reduce {
            state.copy(
                dnsSettings =
                    state.dnsSettings.copy(bootstrapDnsProtocol = to, bootstrapDnsEndpoint = null),
                bootstrapEndpointError = null,
            )
        }
    }

    fun setTunnelDnsProtocol(to: TunnelDnsProtocol) = intent {
        reduce {
            state.copy(
                dnsSettings = state.dnsSettings.copy(tunnelDnsProtocol = to),
                tunnelEndpointError = null,
            )
        }
    }

    fun setGlobalTunnelDnsEnabled(to: Boolean) = intent {
        reduce {
            state.copy(dnsSettings = state.dnsSettings.copy(isGlobalTunnelConfigDnsEnabled = to))
        }
    }

    fun setGlobalDnsServers(input: String) = intent {
        reduce { state.copy(globalDnsServers = input) }
    }

    fun save(restart: Boolean = false) = intent {
        if (!saveGlobalDnsServers()) return@intent
        val settings = state.dnsSettings

        when (
            val r =
                DnsValidator.validateEndpoint(
                    settings.bootstrapDnsProtocol.toCore(),
                    settings.bootstrapDnsEndpoint,
                )
        ) {
            is DnsValidator.Result.Invalid -> {
                reduce { state.copy(bootstrapEndpointError = r.error) }
                postSideEffect(
                    GlobalSideEffect.Snackbar(
                        StringValue.StringResource(r.error.labelRes()),
                        type = ToastType.Error,
                    ),
                )
                return@intent
            }
            DnsValidator.Result.Valid -> Unit
        }

        val usesTunnelDns =
            settings.tunnelDnsProtocol == TunnelDnsProtocol.Auto ||
                (settings.tunnelDnsMode.isSplitMode() &&
                    settings.tunnelDnsProtocol == TunnelDnsProtocol.Plain &&
                    settings.useTunnelDnsServersInSplit)

        val usesEncryptedEndpoint =
            (settings.tunnelDnsMode == TunnelDnsMode.Encrypted ||
                settings.tunnelDnsMode.isSplitMode()) && !usesTunnelDns
        val usesResolver =
            usesEncryptedEndpoint && settings.tunnelDnsProtocol != TunnelDnsProtocol.Plain

        val usesServerName =
            settings.tunnelDnsProtocol == TunnelDnsProtocol.Auto &&
                (settings.tunnelDnsMode == TunnelDnsMode.Encrypted ||
                    settings.tunnelDnsMode.isSplitMode())
        val serverName =
            settings.tunnelDnsServerName?.trim()?.trimEnd('.')?.lowercase().orEmpty().takeIf {
                usesServerName
            }
        // A name only: discovery supplies the address, port and path
        if (!serverName.isNullOrEmpty() && !HOSTNAME.matches(serverName)) {
            reduce { state.copy(tunnelServerNameError = DnsValidationError.InvalidHost) }
            postSideEffect(
                GlobalSideEffect.Snackbar(
                    StringValue.StringResource(DnsValidationError.InvalidHost.labelRes()),
                    type = ToastType.Error,
                ),
            )
            return@intent
        }

        if (
            settings.tunnelDnsMode == TunnelDnsMode.Encrypted ||
                settings.tunnelDnsMode.isSplitMode()
        ) {
            if (!usesTunnelDns) {
                when (
                    val r =
                        DnsValidator.validateEndpoint(
                            settings.tunnelDnsProtocol.toCore(),
                            settings.tunnelDnsEndpoint,
                        )
                ) {
                    is DnsValidator.Result.Invalid -> {
                        reduce { state.copy(tunnelEndpointError = r.error) }
                        postSideEffect(
                            GlobalSideEffect.Snackbar(
                                StringValue.StringResource(r.error.labelRes()),
                                type = ToastType.Error,
                            ),
                        )
                        return@intent
                    }
                    DnsValidator.Result.Valid -> Unit
                }
                if (usesResolver) {
                    when (
                        val r = DnsValidator.validateUpstreamResolvers(settings.tunnelDnsResolver)
                    ) {
                        is DnsValidator.Result.Invalid -> {
                            reduce { state.copy(tunnelResolverError = r.error) }
                            postSideEffect(
                                GlobalSideEffect.Snackbar(
                                    StringValue.StringResource(r.error.labelRes()),
                                    type = ToastType.Error,
                                ),
                            )
                            return@intent
                        }
                        DnsValidator.Result.Valid -> Unit
                    }
                }
            }
        }

        if (settings.tunnelDnsMode.isSplitMode()) {
            when (
                val r =
                    DnsValidator.validateLocalSuffixes(
                        requiresSuffixes = true,
                        input = settings.localSuffixes,
                    )
            ) {
                is DnsValidator.Result.Invalid -> {
                    reduce { state.copy(localSuffixesError = r.error) }
                    postSideEffect(
                        GlobalSideEffect.Snackbar(
                            StringValue.StringResource(r.error.labelRes()),
                            type = ToastType.Error,
                        ),
                    )
                    return@intent
                }
                DnsValidator.Result.Valid -> Unit
            }
        }

        val updated =
            settings.copy(
                bootstrapDnsEndpoint =
                    DnsValidator.normalizeEndpoint(
                            settings.bootstrapDnsProtocol.toCore(),
                            settings.bootstrapDnsEndpoint,
                        )
                        .ifEmpty { null },
                tunnelDnsEndpoint =
                    when (settings.tunnelDnsMode) {
                        TunnelDnsMode.Encrypted,
                        TunnelDnsMode.Split ->
                            if (!usesTunnelDns) {
                                DnsValidator.normalizeEndpoint(
                                    settings.tunnelDnsProtocol.toCore(),
                                    settings.tunnelDnsEndpoint,
                                )
                            } else {
                                null
                            }
                        else -> null
                    },
                tunnelDnsServerName = serverName?.ifEmpty { null },
                tunnelDnsResolver =
                    if (usesResolver) {
                        DnsValidator.normalizeUpstreamResolvers(settings.tunnelDnsResolver)
                            .ifEmpty { null }
                    } else {
                        null
                    },
                localSuffixes =
                    when {
                        settings.tunnelDnsMode.isSplitMode() ->
                            DnsValidator.normalizeLocalSuffixes(settings.localSuffixes).ifEmpty {
                                null
                            }
                        else -> null
                    },
            )

        dnsSettingsRepository.upsert(updated)
        dnsSettingsCoordinator.appyDnsSettings(updated)
        if (restart) tunnelCoordinator.restartActiveTunnels()
        postSideEffect(GlobalSideEffect.PopBackStack)
        postSideEffect(
            GlobalSideEffect.Snackbar(
                StringValue.StringResource(R.string.config_changes_saved),
                ToastType.Success,
            ),
        )
    }

    fun setBootstrapDnsEndpoint(input: String) = intent {
        reduce {
            state.copy(
                dnsSettings = state.dnsSettings.copy(bootstrapDnsEndpoint = input),
                bootstrapEndpointError = null,
            )
        }
    }

    fun setLocalDomainSuffixes(input: String) = intent {
        reduce {
            state.copy(
                dnsSettings = state.dnsSettings.copy(localSuffixes = input),
                localSuffixesError = null,
            )
        }
    }

    fun setTunnelDnsMode(tunnelDnsMode: TunnelDnsMode) = intent {
        reduce {
            val protocol =
                if (
                    state.dnsSettings.tunnelDnsProtocol == TunnelDnsProtocol.Plain &&
                        tunnelDnsMode == TunnelDnsMode.Encrypted
                ) {
                    TunnelDnsProtocol.Doh
                } else {
                    state.dnsSettings.tunnelDnsProtocol
                }
            state.copy(
                dnsSettings =
                    state.dnsSettings.copy(
                        tunnelDnsMode = tunnelDnsMode,
                        tunnelDnsProtocol = protocol,
                    ),
                tunnelEndpointError = null,
                localSuffixesError = null,
            )
        }
    }

    fun setTunnelDnsEndpoint(input: String) = intent {
        reduce {
            state.copy(
                dnsSettings = state.dnsSettings.copy(tunnelDnsEndpoint = input),
                tunnelEndpointError = null,
            )
        }
    }

    fun setTunnelDnsServerName(input: String) = intent {
        reduce {
            state.copy(
                dnsSettings = state.dnsSettings.copy(tunnelDnsServerName = input),
                tunnelServerNameError = null,
            )
        }
    }

    fun setTunnelDnsResolver(input: String) = intent {
        reduce {
            state.copy(
                dnsSettings = state.dnsSettings.copy(tunnelDnsResolver = input),
                tunnelResolverError = null,
            )
        }
    }

    fun setUseTunnelDnsServersInSplit(to: Boolean) = intent {
        reduce { state.copy(dnsSettings = state.dnsSettings.copy(useTunnelDnsServersInSplit = to)) }
    }

    fun setForeignDnsPolicy(policy: ForeignDnsPolicy) = intent {
        reduce { state.copy(dnsSettings = state.dnsSettings.copy(foreignDnsPolicy = policy)) }
    }

    fun setSplitSuffixTarget(target: SplitDnsSuffixTarget) = intent {
        reduce { state.copy(dnsSettings = state.dnsSettings.copy(splitSuffixTarget = target)) }
    }

    suspend fun postSideEffect(globalSideEffect: GlobalSideEffect) {
        globalEffectRepository.post(globalSideEffect)
    }

    private suspend fun saveGlobalDnsServers(): Boolean {
        val uiState = container.stateFlow.value
        if (uiState.dnsSettings.tunnelDnsMode != TunnelDnsMode.Off) return true
        val stored =
            uiState.globalTunnelConfig?.let { tunnelRepository.getById(it.id) } ?: return true
        val current = stored.getConfig()
        val edited = EditableConfig.from(current).withDnsServers(uiState.globalDnsServers)
        if (current.`interface`.dns == edited.`interface`.dnsServers.ifBlank { null }) return true
        val updated =
            try {
                edited.validatedConfig(stored.name)
            } catch (e: ConfigParseException) {
                postSideEffect(GlobalSideEffect.Snackbar(e.asStringValue(), ToastType.Error))
                return false
            }
        tunnelRepository.save(
            stored.copy(quickConfig = updated.withName(stored.name).asQuickString()),
        )
        return true
    }

    private companion object {
        // Dot separated labels with a letter in the last one, which rules out IP addresses
        val HOSTNAME =
            Regex(
                "^(?=.{1,253}$)([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\.)+" +
                    "(?=[a-z0-9-]*[a-z])[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$",
            )
    }
}

package com.zaneschepke.wireguardautotunnel.viewmodel

import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.dokar.sonner.ToastType
import com.wgtunnel.backend.autotunnel.UnreachableAction
import com.wgtunnel.parser.Config
import com.wgtunnel.parser.ConfigParseException
import com.wgtunnel.parser.archive.ConfigArchive
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.core.lock.AppLockChange
import com.zaneschepke.wireguardautotunnel.core.lock.AppLockManager
import com.zaneschepke.wireguardautotunnel.core.lock.AppLockState
import com.zaneschepke.wireguardautotunnel.core.lock.LockConfirmation
import com.zaneschepke.wireguardautotunnel.core.orchestration.AutoTunnelCoordinator
import com.zaneschepke.wireguardautotunnel.core.orchestration.TunnelBackendCoordinator
import com.zaneschepke.wireguardautotunnel.core.orchestration.TunnelCoordinator
import com.zaneschepke.wireguardautotunnel.core.tunnel.StrictSplitDefaults
import com.zaneschepke.wireguardautotunnel.domain.enums.AppLockMethod
import com.zaneschepke.wireguardautotunnel.domain.enums.MainScreenItem
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelMode
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelGroup
import com.zaneschepke.wireguardautotunnel.domain.repository.AppStateRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.DisplaySettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.GlobalEffectRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.SecuritySettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.SelectedTunnelsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.SettingsStore
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelGroupRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelsSelection
import com.zaneschepke.wireguardautotunnel.domain.sideeffect.GlobalSideEffect
import com.zaneschepke.wireguardautotunnel.domain.sideeffect.NotificationPendingAction
import com.zaneschepke.wireguardautotunnel.service.ServiceManager
import com.zaneschepke.wireguardautotunnel.service.autotunnel.AutoTunnelStateHolder
import com.zaneschepke.wireguardautotunnel.ui.sideeffect.LocalSideEffect
import com.zaneschepke.wireguardautotunnel.ui.state.DisplayTunnelState
import com.zaneschepke.wireguardautotunnel.ui.state.GlobalAppUiState
import com.zaneschepke.wireguardautotunnel.ui.state.TunnelsUiState
import com.zaneschepke.wireguardautotunnel.ui.state.nextChildPosition
import com.zaneschepke.wireguardautotunnel.ui.state.nextRootPosition
import com.zaneschepke.wireguardautotunnel.ui.state.shiftForInsertAfter
import com.zaneschepke.wireguardautotunnel.ui.state.shiftRootPositionsBy
import com.zaneschepke.wireguardautotunnel.ui.state.sortGroupChildrenByName
import com.zaneschepke.wireguardautotunnel.ui.state.sortRootByName
import com.zaneschepke.wireguardautotunnel.ui.state.ungroupKeepingOrder
import com.zaneschepke.wireguardautotunnel.ui.state.uniqueDisplayName
import com.zaneschepke.wireguardautotunnel.ui.theme.DarkBackground
import com.zaneschepke.wireguardautotunnel.ui.theme.Theme
import com.zaneschepke.wireguardautotunnel.util.FileUtils
import com.zaneschepke.wireguardautotunnel.util.LocaleUtil
import com.zaneschepke.wireguardautotunnel.util.StringValue
import com.zaneschepke.wireguardautotunnel.util.extensions.QuickConfig
import com.zaneschepke.wireguardautotunnel.util.extensions.TunnelName
import com.zaneschepke.wireguardautotunnel.util.extensions.asExportFileName
import com.zaneschepke.wireguardautotunnel.util.extensions.asFileExportName
import com.zaneschepke.wireguardautotunnel.util.extensions.asStringValue
import com.zaneschepke.wireguardautotunnel.util.extensions.isFileAccessDenied
import com.zaneschepke.wireguardautotunnel.util.extensions.saveTunnelsUniquely
import com.zaneschepke.wireguardautotunnel.util.network.NetworkUtils
import io.ktor.client.HttpClient
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.syntax.Syntax
import org.orbitmvi.orbit.viewmodel.orbitContainer

private val log = Logger.withTag("SharedAppViewModel")

class SharedAppViewModel(
    private val appStateRepository: AppStateRepository,
    private val serviceManager: ServiceManager,
    private val tunnelCoordinator: TunnelCoordinator,
    private val autoTunnelCoordinator: AutoTunnelCoordinator,
    private val globalEffectRepository: GlobalEffectRepository,
    private val tunnelRepository: TunnelRepository,
    private val tunnelGroupRepository: TunnelGroupRepository,
    private val settingsStore: SettingsStore,
    private val displayRepository: DisplaySettingsRepository,
    private val securityRepository: SecuritySettingsRepository,
    private val autoTunnelStateHolder: AutoTunnelStateHolder,
    private val selectedTunnelsRepository: SelectedTunnelsRepository,
    private val tunnelBackendCoordinator: TunnelBackendCoordinator,
    private val httpClient: HttpClient,
    private val fileUtils: FileUtils,
    private val networkUtils: NetworkUtils,
    private val appLockManager: AppLockManager,
    private val strictSplitDefaults: StrictSplitDefaults,
) : OrbitContainerHost<GlobalAppUiState, GlobalAppUiState, LocalSideEffect>, ViewModel() {

    val globalSideEffect = globalEffectRepository.flow

    private val _supportAutoUpdateRequests = MutableSharedFlow<Boolean>(extraBufferCapacity = 1)
    val supportAutoUpdateRequests = _supportAutoUpdateRequests.asSharedFlow()

    fun requestSupportAutoUpdate(startDownload: Boolean) {
        _supportAutoUpdateRequests.tryEmit(startDownload)
    }

    // Sticky, the Support screen may not be composed yet when this is requested
    private val _showUpdateStatusRequested = MutableStateFlow(false)
    val showUpdateStatusRequested = _showUpdateStatusRequested.asStateFlow()

    fun requestShowUpdateStatus() {
        _showUpdateStatusRequested.value = true
    }

    fun consumeShowUpdateStatus() {
        _showUpdateStatusRequested.value = false
    }

    private val _showSplitSystemApps = MutableStateFlow(false)
    val showSplitSystemApps = _showSplitSystemApps.asStateFlow()
    private var splitSystemAppsTunnelId: Int? = null

    fun prepareSplitSystemApps(tunnelId: Int) {
        if (splitSystemAppsTunnelId != tunnelId) {
            splitSystemAppsTunnelId = tunnelId
            _showSplitSystemApps.value = false
        }
    }

    fun setShowSplitSystemApps(show: Boolean) {
        _showSplitSystemApps.value = show
    }

    fun clearSplitSystemApps(tunnelId: Int) {
        if (splitSystemAppsTunnelId == tunnelId) {
            splitSystemAppsTunnelId = null
            _showSplitSystemApps.value = false
            _splitAppListSize.value = null
        }
    }

    // How many apps the split tunnel screen has selected, null when it shows no app list
    private val _splitAppListSize = MutableStateFlow<Int?>(null)
    val splitAppListSize = _splitAppListSize.asStateFlow()

    fun setSplitAppListSize(size: Int?) {
        _splitAppListSize.value = size
    }

    val strictSplitNotice =
        strictSplitDefaults.notice.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000L),
            null,
        )

    fun acknowledgeStrictSplitNotice() = intent { strictSplitDefaults.acknowledge() }

    fun answerStrictSplitSuggestion(enable: Boolean) = intent {
        strictSplitDefaults.answer(enable)
        if (enable) tunnelCoordinator.restartActiveTunnels()
    }

    private val reorderDraft = MutableStateFlow<ReorderDraft?>(null)
    private val pingLatencies = MutableStateFlow<Map<Int, Double>>(emptyMap())
    private val pingInFlight = MutableStateFlow(false)

    val tunnelsUiState =
        combine(
                combine(
                    tunnelRepository.userTunnelsFlow,
                    tunnelGroupRepository.flow,
                    tunnelCoordinator.backendStatus,
                    selectedTunnelsRepository.flow,
                    reorderDraft,
                ) {
                    tunnels,
                    groups,
                    backendStatus,
                    (val tunnels1 = tunnels, val groups1 = groups),
                    draft ->
                    val displayStates =
                        backendStatus.activeTunnels.mapValues { [_, activeTunnel] ->
                            DisplayTunnelState.from(activeTunnel)
                        }

                    TunnelsUiState(
                        tunnels = draft?.tunnels ?: tunnels,
                        groups = draft?.groups ?: groups,
                        backendStatus = backendStatus,
                        displayStates = displayStates,
                        selectedTunnels = tunnels1,
                        selectedGroups = groups1,
                        isLoading = false,
                        isReorderMode = draft != null,
                        reorderScopeGroupId = draft?.scopeGroupId,
                        reorderLatencies = draft?.latencies.orEmpty(),
                    )
                },
                pingLatencies,
                displayRepository.flow,
            ) { ui, latencies, display ->
                ui.copy(
                    pingLatencies =
                        if (ui.backendStatus.activeTunnels.isEmpty()) latencies else emptyMap(),
                    display = display,
                )
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), TunnelsUiState())

    override val container =
        orbitContainer<GlobalAppUiState, LocalSideEffect>(
            GlobalAppUiState(),
            buildSettings = { repeatOnSubscribedStopTimeout = 5_000L },
        ) {
            intent {
                combine(
                        tunnelRepository.userTunnelsFlow
                            .map { tuns ->
                                tuns.associate { (val id, val name) -> id to name } to
                                    tuns.any { it.onUnreachable == UnreachableAction.Stop }
                            }
                            .distinctUntilChanged(),
                        combine(settingsStore.flow, appLockManager.deviceLockAvailable, ::Pair),
                        autoTunnelStateHolder.active,
                        tunnelsUiState
                            .map {
                                TunnelListSummary(
                                    loading = it.isLoading,
                                    selectedTunCount = it.selectedCount,
                                    canMoveToGroup = it.canMoveToGroup,
                                    isReorderMode = it.isReorderMode,
                                    reorderScopeTitle = it.reorderScopeGroup?.name,
                                    hasGroups = it.groups.isNotEmpty(),
                                    canReorder = it.tunnels.size + it.groups.size > 1,
                                    hasActiveTunnel = it.hasActiveTunnel,
                                )
                            }
                            .distinctUntilChanged(),
                        appStateRepository.flow,
                    ) {
                        [tunNames, anyStopsWhenUnreachable],
                        [settings, deviceLockAvailable],
                        autoTunnelActive,
                        (
                            val loading,
                            val selectedTunCount,
                            val canMoveToGroup,
                            val isReorderMode,
                            val reorderScopeTitle,
                            val hasGroups,
                            val canReorder,
                            val hasActiveTunnel),
                        (
                            val isLocationDisclosureShown,
                            val isBatteryOptimizationDisableShown,
                            val shouldShowDonationSnackbar,
                            val isDesktopPromptShown) ->
                        state.copy(
                            tunnelMode = settings.general.tunnelMode,
                            killSwitchEnabled = settings.lockdown.enabled,
                            tunnelNames = tunNames,
                            anyTunnelStopsWhenUnreachable = anyStopsWhenUnreachable,
                            alreadyDonated = settings.display.alreadyDonated,
                            isAutoTunnelActive = autoTunnelActive,
                            isLocationDisclosureShown = isLocationDisclosureShown,
                            isBatteryOptimizationShown = isBatteryOptimizationDisableShown,
                            shouldShowDonationSnackbar = shouldShowDonationSnackbar,
                            isDesktopPromptShown = isDesktopPromptShown,
                            selectedTunnelCount = selectedTunCount,
                            canMoveToGroup = canMoveToGroup,
                            isReorderMode = isReorderMode,
                            reorderScopeTitle = reorderScopeTitle,
                            hasGroups = hasGroups,
                            canReorder = canReorder,
                            hasActiveTunnel = hasActiveTunnel,
                            appLock = AppLockState.from(settings.security, deviceLockAvailable),
                            isScreenRecordingProtectionEnabled =
                                settings.security.screenRecordingSecurityEnabled,
                            display = settings.display,
                            isAppLoaded = !loading,
                        )
                    }
                    .collect { newState -> reduce { newState } }
            }
            intent {
                appLockManager.unlocked.collect { unlocked ->
                    reduce { state.copy(isPinVerified = unlocked) }
                }
            }
            intent {
                // Clear ping results when tunnel is active
                tunnelCoordinator.backendStatus
                    .map { it.activeTunnels.isNotEmpty() }
                    .distinctUntilChanged()
                    .collect { hasActiveTunnel ->
                        if (hasActiveTunnel) pingLatencies.value = emptyMap()
                    }
            }
        }

    fun startTunnel(tunnelConfig: TunnelConfig) = intent {
        if (state.tunnelMode == TunnelMode.VPN) {
            if (!serviceManager.hasVpnPermission())
                return@intent postSideEffect(
                    GlobalSideEffect.RequestVpnPermission(TunnelMode.VPN, tunnelConfig),
                )
        }
        if (
            !serviceManager.hasNotificationPermission() &&
                !appStateRepository.isNotificationPermissionRequested()
        ) {
            appStateRepository.setNotificationPermissionRequested(true)
            return@intent postSideEffect(
                GlobalSideEffect.RequestNotificationPermission(
                    NotificationPendingAction.StartTunnel(tunnelConfig),
                ),
            )
        }
        tunnelCoordinator.startTunnel(tunnelConfig)
    }

    fun toggleAutoTunnel() = intent { autoTunnelCoordinator.toggle() }

    fun postSideEffect(localSideEffect: LocalSideEffect) = intent {
        postSideEffect(localSideEffect)
    }

    fun setLocationDisclosureShown() = intent {
        appStateRepository.setLocationDisclosureShown(true)
    }

    fun setTheme(theme: Theme) = intent { displayRepository.updateTheme(theme) }

    fun setDarkBackground(darkBackground: DarkBackground) = intent {
        displayRepository.updateDarkBackground(darkBackground)
    }

    fun setUseSystemColors(enabled: Boolean) = intent {
        displayRepository.updateUseSystemColors(enabled)
    }

    /** Null resets to the default accent */
    fun setSeedColor(color: Int?) = intent { displayRepository.updateSeedColor(color) }

    fun setMainScreenItem(item: MainScreenItem, visible: Boolean) = intent {
        displayRepository.updateMainScreenItem(item, visible)
    }

    fun setLocale(locale: String) = intent {
        // pre-T the stored value is reapplied on startup, on T+ the system persists it
        if (!LocaleUtil.isSystemManaged) displayRepository.updateLocale(locale)
        withContext(Dispatchers.Main) { LocaleUtil.changeLocale(locale) }
    }

    fun syncLocale() = intent {
        val stored = displayRepository.flow.firstOrNull()?.locale ?: return@intent
        if (stored == LocaleUtil.OPTION_PHONE_LANGUAGE) return@intent
        if (LocaleUtil.isSystemManaged) {
            // one-time handoff to the system, without overriding a locale set in system settings
            if (AppCompatDelegate.getApplicationLocales().isEmpty) {
                withContext(Dispatchers.Main) { LocaleUtil.changeLocale(stored) }
            }
            displayRepository.updateLocale(LocaleUtil.OPTION_PHONE_LANGUAGE)
        } else {
            withContext(Dispatchers.Main) { LocaleUtil.changeLocale(stored) }
        }
    }

    fun setAppLock(enabled: Boolean, method: AppLockMethod) = intent {
        // A PIN left behind by device lock would come back if app PIN is chosen again
        if (!enabled || method == AppLockMethod.DEVICE) appLockManager.clearPin()
        securityRepository.updateAppLock(enabled, method)
    }

    fun setLockQuickControls(enabled: Boolean) = intent {
        securityRepository.updateLockQuickControls(enabled)
    }

    /** Applies [change] once the user unlocks with the current method */
    fun requestLockChange(change: AppLockChange) = intent {
        val method = state.appLock.activeMethod
        if (method == null) applyLockChange(change, confirmedWith = null)
        else confirmLockChange(change, method)
    }

    fun cancelLockChange() = intent { reduce { state.copy(lockConfirmation = null) } }

    private suspend fun Syntax<GlobalAppUiState, LocalSideEffect>.confirmLockChange(
        change: AppLockChange,
        method: AppLockMethod,
    ) {
        reduce { state.copy(lockConfirmation = LockConfirmation(change, method)) }
        // The PIN is asked for by the lock overlay, which shows while confirming
        if (method == AppLockMethod.DEVICE) postSideEffect(GlobalSideEffect.PromptDeviceLock)
    }

    private suspend fun Syntax<GlobalAppUiState, LocalSideEffect>.applyLockChange(
        change: AppLockChange,
        confirmedWith: AppLockMethod?,
    ) {
        when (change) {
            AppLockChange.TURN_OFF -> setAppLock(false, state.appLock.method)
            AppLockChange.USE_PIN -> postSideEffect(GlobalSideEffect.CreateAppPin)
            AppLockChange.UNLOCK_QUICK_CONTROLS -> setLockQuickControls(false)
            // Only saved once device lock itself has worked, so it can't lock the user out
            AppLockChange.USE_DEVICE_LOCK ->
                if (confirmedWith == AppLockMethod.DEVICE) {
                    setAppLock(true, AppLockMethod.DEVICE)
                } else {
                    confirmLockChange(change, AppLockMethod.DEVICE)
                }
        }
    }

    fun stopTunnel(tunnelConfig: TunnelConfig) = intent {
        tunnelCoordinator.stopTunnel(tunnelConfig.id)
    }

    fun setAppMode(mode: TunnelMode) = intent {
        if (mode == TunnelMode.VPN) {
            if (!serviceManager.hasVpnPermission()) {
                return@intent postSideEffect(GlobalSideEffect.RequestVpnPermission(mode, null))
            }
        }

        tunnelBackendCoordinator.changeMode(mode).onFailure {
            log.e(it) { "Failed to change app mode to $mode" }
            postSideEffect(
                GlobalSideEffect.Snackbar(
                    StringValue.StringResource(R.string.mode_change_failed),
                    ToastType.Error,
                ),
            )
        }
    }

    fun setKillSwitchEnabled(enabled: Boolean) = intent {
        if (enabled && !serviceManager.hasVpnPermission()) {
            return@intent postSideEffect(
                GlobalSideEffect.RequestVpnPermission(null, null, enableKillSwitch = true),
            )
        }
        tunnelBackendCoordinator.setKillSwitchEnabled(enabled).onFailure {
            log.e(it) { "Failed to turn the kill switch ${if (enabled) "on" else "off"}" }
            postSideEffect(
                GlobalSideEffect.Snackbar(
                    StringValue.StringResource(R.string.lockdown_apply_failed),
                    ToastType.Error,
                ),
            )
        }
    }

    fun setShouldShowDonationSnackbar(to: Boolean) = intent {
        appStateRepository.setShouldShowDonationSnackbar(to)
    }

    fun setDesktopPromptShown(shown: Boolean) = intent {
        appStateRepository.setDesktopPromptShown(shown)
    }

    fun showSnackMessage(message: StringValue, type: ToastType) = intent {
        postGlobalSideEffect(GlobalSideEffect.Snackbar(message, type))
    }

    suspend fun postSideEffect(globalSideEffect: GlobalSideEffect) {
        globalEffectRepository.post(globalSideEffect)
    }

    fun authenticated() {
        // Unlocked first, so the change below doesn't bring the lock back up
        appLockManager.unlock()
        intent {
            (val change, val method) = state.lockConfirmation ?: return@intent
            reduce { state.copy(lockConfirmation = null) }
            applyLockChange(change, method)
        }
    }

    suspend fun postGlobalSideEffect(sideEffect: GlobalSideEffect) {
        globalEffectRepository.post(sideEffect)
    }

    fun disableBatteryOptimizationsShown() = intent {
        appStateRepository.setBatteryOptimizationDisableShown(true)
    }

    fun enterReorderMode() = intent {
        (val tunnels, val groups) = tunnelsUiState.value
        clearSelectedTunnels()
        reorderDraft.value =
            ReorderDraft(
                tunnels = tunnels,
                groups = groups,
                scopeGroupId = null,
                originalTunnels = tunnels,
                originalGroups = groups,
            )
    }

    fun cancelReorder() = intent { reorderDraft.value = null }

    fun exitReorderScope() = intent {
        reorderDraft.update { draft -> draft?.copy(scopeGroupId = null, sortAscending = null) }
    }

    fun enterReorderScope(groupId: Int) = intent {
        reorderDraft.update { draft -> draft?.copy(scopeGroupId = groupId, sortAscending = null) }
    }

    fun applyReorderDraft(groups: List<TunnelGroup>, tunnels: List<TunnelConfig>) {
        reorderDraft.update { draft -> draft?.copy(groups = groups, tunnels = tunnels) }
    }

    fun saveReorder() = intent {
        (val tunnels, val groups, val originalTunnels) = reorderDraft.value ?: return@intent
        tunnelGroupRepository.saveAll(groups)
        val changedTunnels = changedFrom(originalTunnels, tunnels)
        if (changedTunnels.isNotEmpty()) tunnelRepository.updateAll(changedTunnels)
        reorderDraft.value = null
        postSideEffect(
            GlobalSideEffect.Snackbar(
                StringValue.StringResource(R.string.config_changes_saved),
                ToastType.Success,
            ),
        )
    }

    fun sortReorderByName() = intent {
        val draft = reorderDraft.value ?: return@intent
        val nextAscending =
            when (draft.sortAscending) {
                null -> true
                true -> false
                false -> null
            }
        if (nextAscending == null) {
            reorderDraft.value =
                draft.copy(
                    tunnels = draft.originalTunnels,
                    groups = draft.originalGroups,
                    sortAscending = null,
                )
            return@intent
        }
        val [groups, tunnels] =
            if (draft.scopeGroupId != null) {
                draft.groups to
                    sortGroupChildrenByName(draft.tunnels, draft.scopeGroupId, nextAscending)
            } else {
                sortRootByName(draft.groups, draft.tunnels, nextAscending)
            }
        reorderDraft.value =
            draft.copy(tunnels = tunnels, groups = groups, sortAscending = nextAscending)
    }

    fun sortReorderByLatency() = intent {
        val draft = reorderDraft.value ?: return@intent
        if (pingInFlight.value) return@intent
        pingInFlight.value = true
        postSideEffect(
            GlobalSideEffect.Snackbar(
                StringValue.StringResource(R.string.pinging_servers),
                ToastType.Info,
            ),
        )
        try {
            val scopeId = draft.scopeGroupId
            val targets =
                if (scopeId != null) draft.tunnels.filter { it.groupId == scopeId }
                else draft.tunnels.filter { it.groupId == null }
            val results = pingSorted(targets)
            val ordered = results.map { it.first }
            val tunnels =
                if (scopeId != null) {
                    val others = draft.tunnels.filter { it.groupId != scopeId }
                    others + ordered.mapIndexed { index, tunnel -> tunnel.copy(position = index) }
                } else {
                    val grouped = draft.tunnels.filter { it.groupId != null }
                    val slots =
                        draft.tunnels
                            .filter { it.groupId == null }
                            .sortedBy { it.position }
                            .map { it.position }
                    val rewritten = ordered.mapIndexed { index, tunnel ->
                        tunnel.copy(position = slots.getOrElse(index) { tunnel.position })
                    }
                    grouped + rewritten
                }
            val measured = results.associate { [tunnel, ms] -> tunnel.id to ms }
            reorderDraft.value =
                draft.copy(
                    tunnels = tunnels,
                    sortAscending = null,
                    latencies = draft.latencies + measured,
                )
            if (tunnelCoordinator.backendStatus.first().activeTunnels.isEmpty()) {
                pingLatencies.value += measured
            }
        } finally {
            pingInFlight.value = false
        }
    }

    fun pingTunnels() = intent {
        if (pingInFlight.value) return@intent
        if (tunnelCoordinator.backendStatus.first().activeTunnels.isNotEmpty()) return@intent
        pingInFlight.value = true
        postSideEffect(
            GlobalSideEffect.Snackbar(
                StringValue.StringResource(R.string.pinging_servers),
                ToastType.Info,
            ),
        )
        try {
            val results = pingSorted(tunnelRepository.userTunnelsFlow.first())
            if (tunnelCoordinator.backendStatus.first().activeTunnels.isEmpty()) {
                pingLatencies.value = results.associate { [tunnel, ms] -> tunnel.id to ms }
            }
        } finally {
            pingInFlight.value = false
        }
    }

    fun createGroupAndMoveSelected(name: String) = intent {
        (val tunnels, val groups, val selected = selectedTunnels) = tunnelsUiState.value
        if (selected.isEmpty()) return@intent
        val unique = uniqueDisplayName(name, groups.map { it.name }, "Group")
        // New groups land at the top
        val [shiftedGroups, shiftedTunnels] = shiftRootPositionsBy(groups, tunnels, 1)
        tunnelGroupRepository.saveAll(shiftedGroups)
        if (shiftedTunnels.isNotEmpty()) tunnelRepository.updateAll(shiftedTunnels)
        val groupId =
            tunnelGroupRepository.save(TunnelGroup(name = unique, position = 0, expanded = true))
        moveToGroup(groupId, selected, tunnels)
    }

    fun renameGroup(group: TunnelGroup, name: String) = intent {
        val unique =
            uniqueDisplayName(
                name,
                tunnelsUiState.value.groups.filter { it.id != group.id }.map { it.name },
                "Group",
            )
        tunnelGroupRepository.save(group.copy(name = unique))
    }

    fun toggleGroupExpanded(group: TunnelGroup) = intent {
        tunnelGroupRepository.setExpanded(group.id, !group.expanded)
    }

    fun ungroup(group: TunnelGroup) = intent {
        (val tunnels1 = tunnels, val groups1 = groups) = tunnelsUiState.value
        val [groups, tunnels] = ungroupKeepingOrder(groups1, tunnels1, group.id)
        val changedTunnels = changedFrom(tunnels1, tunnels)
        if (changedTunnels.isNotEmpty()) tunnelRepository.updateAll(changedTunnels)
        tunnelGroupRepository.saveAll(groups)
        tunnelGroupRepository.delete(group)
        selectedTunnelsRepository.clear()
    }

    fun deleteGroupAndTunnels(group: TunnelGroup) = intent {
        val children = tunnelsUiState.value.tunnels.filter { it.groupId == group.id }
        val activeTunIds =
            tunnelCoordinator.backendStatus.firstOrNull()?.activeTunnels?.map { it.key }
        if (children.any { activeTunIds?.contains(it.id) == true })
            return@intent postSideEffect(
                GlobalSideEffect.Snackbar(
                    StringValue.StringResource(R.string.delete_active_message),
                    ToastType.Error,
                ),
            )
        if (children.isNotEmpty()) tunnelRepository.delete(children)
        tunnelGroupRepository.delete(group)
        selectedTunnelsRepository.clear()
    }

    fun moveSelectedToGroup(groupId: Int) = intent {
        (val tunnels, val selectedTunnels) = tunnelsUiState.value
        if (selectedTunnels.isEmpty()) return@intent
        moveToGroup(groupId, selectedTunnels, tunnels)
    }

    private fun changedFrom(
        before: List<TunnelConfig>,
        after: List<TunnelConfig>,
    ): List<TunnelConfig> {
        val beforeById = before.associateBy { it.id }
        return after.filter { (val id, val position, val groupId) ->
            val prior = beforeById[id]
            prior == null || prior.position != position || prior.groupId != groupId
        }
    }

    private suspend fun moveToGroup(
        groupId: Int,
        selected: List<TunnelConfig>,
        all: List<TunnelConfig>,
    ) {
        var next = nextChildPosition(all, groupId)
        val ids = selected.map { it.id }.toSet()
        tunnelRepository.updateAll(
            all.filter { it.id in ids }.map { it.copy(groupId = groupId, position = next++) },
        )
        clearSelectedTunnels()
    }

    // Releases only the selected tunnels from their groups
    fun ungroupSelected() = intent {
        val ui = tunnelsUiState.value
        if (!ui.canUngroup) return@intent
        var next = nextRootPosition(ui.groups, ui.tunnels)
        val ids = ui.selectedTunnels.map { it.id }.toSet()
        val tunnels =
            ui.tunnels.filter { it.id in ids }.map { it.copy(groupId = null, position = next++) }
        if (tunnels.isNotEmpty()) tunnelRepository.updateAll(tunnels)
        clearSelectedTunnels()
    }

    fun exportGroup(group: TunnelGroup, uri: Uri?) = intent {
        val children = tunnelsUiState.value.tunnels.filter { it.groupId == group.id }
        if (children.isEmpty()) {
            postSideEffect(
                GlobalSideEffect.Snackbar(
                    StringValue.StringResource(R.string.no_tunnels_in_group),
                    ToastType.Warning,
                ),
            )
            return@intent
        }
        val [fileName, mimeType] = group.asExportFileName()
        postSideEffect(
            GlobalSideEffect.ExportFile(
                uri = uri,
                fileName = fileName,
                mimeType = mimeType,
                successMessage = StringValue.StringResource(R.string.export_success),
                prepareFile = { shareFile ->
                    // Always a zip, even for one tunnel, so the group name survives the export
                    fileUtils
                        .writeConfigArchive(shareFile, children.asArchiveEntries())
                        .getOrThrow()
                },
                onComplete = {},
            ),
        )
    }

    private suspend fun pingSorted(tunnels: List<TunnelConfig>): List<Pair<TunnelConfig, Double>> {
        return withContext(Dispatchers.IO) {
            tunnels
                .map { tunnel ->
                    async {
                        val config =
                            try {
                                tunnel.getConfig()
                            } catch (_: Exception) {
                                null
                            }
                        val endpoint = config?.peers?.firstOrNull()?.host
                        val latency =
                            if (endpoint != null) {
                                try {
                                    // 3 pings, a single dropped packet on an otherwise reachable
                                    // server would otherwise show as unreachable. Each tunnel is
                                    // pinged concurrently, so this doesn't multiply by tunnel count
                                    (val rttAvg, val isReachable) =
                                        networkUtils.pingWithStats(endpoint, 3)
                                    if (isReachable) rttAvg else Double.MAX_VALUE
                                } catch (_: Exception) {
                                    ensureActive()
                                    Double.MAX_VALUE
                                }
                            } else {
                                Double.MAX_VALUE
                            }
                        tunnel to latency
                    }
                }
                .awaitAll()
                .sortedBy { it.second }
        }
    }

    fun importTunnelConfigs(configs: Map<QuickConfig, TunnelName>) = intent {
        try {
            (val tunnels, val groups) = tunnelsUiState.value
            val tunnelConfigs =
                configs.entries.mapIndexed { index, [quick, name] ->
                    val config = Config.parseQuickString(quick)
                    config.validate()
                    // Final positions assigned after validation below, placed at the top.
                    TunnelConfig.fromConfig(config, name).copy(position = index)
                }
            // New tunnels land at the top
            val [shiftedGroups, shiftedTunnels] =
                shiftRootPositionsBy(groups, tunnels, tunnelConfigs.size)
            tunnelGroupRepository.saveAll(shiftedGroups)
            if (shiftedTunnels.isNotEmpty()) tunnelRepository.updateAll(shiftedTunnels)
            tunnelRepository.saveTunnelsUniquely(tunnelConfigs, state.tunnelNames.map { it.value })
        } catch (e: Exception) {
            if (e is CancellationException) {
                currentCoroutineContext().ensureActive()
            }
            if (e is ConfigParseException) {
                postSideEffect(GlobalSideEffect.Snackbar(e.asStringValue(), ToastType.Error))
            } else {
                postSideEffect(
                    GlobalSideEffect.Snackbar(
                        StringValue.StringResource(R.string.config_error),
                        ToastType.Error,
                    ),
                )
            }
        }
    }

    fun importFromClipboard(conf: String) {
        importTunnelConfigs(mapOf(conf to null))
    }

    fun importFromQr(conf: String) = intent { importFromClipboard(conf) }

    fun promptWgImport(url: String) = intent { reduce { state.copy(pendingWgImportUrl = url) } }

    fun dismissWgImport() = intent { reduce { state.copy(pendingWgImportUrl = null) } }

    fun importFromUrl(url: String) = intent {
        reduce { state.copy(pendingWgImportUrl = null) }
        try {
            httpClient.prepareGet(url).execute { response ->
                if (response.status.value !in 200..299) {
                    throw IOException("Server returned error: ${response.status.value}")
                }

                val body = response.bodyAsText()

                val contentType = response.contentType()
                val isHtml =
                    (contentType?.match(ContentType.Text.Html) == true) ||
                        body.trimStart().let {
                            it.startsWith("<!DOCTYPE", ignoreCase = true) ||
                                it.startsWith("<html", ignoreCase = true)
                        }

                if (isHtml) {
                    postSideEffect(
                        GlobalSideEffect.Snackbar(
                            StringValue.StringResource(R.string.error_invalid_config_url),
                            ToastType.Error,
                        ),
                    )
                    return@execute
                }

                importFromClipboard(body)
            }
        } catch (e: Exception) {
            if (e is CancellationException) {
                currentCoroutineContext().ensureActive()
            }
            log.e(e) { e.message ?: "Error" }
            postSideEffect(
                GlobalSideEffect.Snackbar(
                    StringValue.StringResource(R.string.error_download_failed),
                    ToastType.Error,
                ),
            )
        }
    }

    fun importFromUri(uri: Uri) = intent {
        fileUtils
            .readConfigsFromUri(uri)
            .onSuccess { configs -> importTunnelConfigs(configs) }
            .onFailure { error ->
                val message =
                    when {
                        // Broken Android TV and legacy pickers can return file:// without a read
                        // grant
                        error.isFileAccessDenied() ->
                            StringValue.StringResource(R.string.error_no_file_explorer)
                        error is IOException ->
                            StringValue.StringResource(R.string.error_download_failed)
                        else -> StringValue.StringResource(R.string.error_file_extension)
                    }
                postSideEffect(GlobalSideEffect.Snackbar(message, ToastType.Error))
            }
    }

    fun toggleSelectAllTunnels() = intent {
        (val tunnels, val selectedTunnels, val selectedGroups) = tunnelsUiState.value
        // Configs only, a folder is selected only by tapping it
        val allSelected = selectedTunnels.size == tunnels.size
        if (allSelected) {
            selectedTunnelsRepository.clear()
        } else {
            selectedTunnelsRepository.set(
                TunnelsSelection(tunnels = tunnels, groups = selectedGroups),
            )
        }
    }

    fun clearSelectedTunnels() = intent { selectedTunnelsRepository.clear() }

    fun toggleSelectedTunnel(tunnelId: Int) = intent {
        (val tunnels, val selectedTunnels, val selectedGroups) = tunnelsUiState.value
        val selectedTuns =
            selectedTunnels.toMutableList().apply {
                val removed = removeIf { it.id == tunnelId }
                if (!removed) addAll(tunnels.filter { it.id == tunnelId })
            }
        selectedTunnelsRepository.set(
            TunnelsSelection(tunnels = selectedTuns, groups = selectedGroups),
        )
    }

    fun toggleSelectedGroup(groupId: Int) = intent {
        (val groups, val selectedTunnels, val selectedGroups1 = selectedGroups) =
            tunnelsUiState.value
        val selectedGroups =
            selectedGroups1.toMutableList().apply {
                val removed = removeIf { it.id == groupId }
                if (!removed) addAll(groups.filter { it.id == groupId })
            }
        selectedTunnelsRepository.set(
            TunnelsSelection(tunnels = selectedTunnels, groups = selectedGroups),
        )
    }

    fun deleteSelectedTunnels() = intent {
        val ui = tunnelsUiState.value
        val activeTunIds =
            tunnelCoordinator.backendStatus.firstOrNull()?.activeTunnels?.map { it.key }.orEmpty()
        val selectedTuns = ui.selectedTunnels
        if (selectedTuns.any { activeTunIds.contains(it.id) })
            return@intent postSideEffect(
                GlobalSideEffect.Snackbar(
                    StringValue.StringResource(R.string.delete_active_message),
                    ToastType.Error,
                ),
            )
        if (selectedTuns.isNotEmpty()) tunnelRepository.delete(selectedTuns)
        var groups = ui.groups
        val beforeUngroup = ui.tunnels.filter { tun -> selectedTuns.none { it.id == tun.id } }
        var tunnels = beforeUngroup
        ui.selectedGroups.forEach { group ->
            (val first, val second) = ungroupKeepingOrder(groups, tunnels, group.id)
            groups = first
            tunnels = second
            tunnelGroupRepository.delete(group)
        }
        if (ui.selectedGroups.isNotEmpty()) {
            val changedTunnels = changedFrom(beforeUngroup, tunnels)
            if (changedTunnels.isNotEmpty()) tunnelRepository.updateAll(changedTunnels)
            tunnelGroupRepository.saveAll(groups)
        }
        clearSelectedTunnels()
    }

    fun copySelectedTunnel() = intent {
        val selected = tunnelsUiState.value.selectedTunnels.firstOrNull() ?: return@intent
        val config = selected.getConfig()
        (val tunnels, val groups) = tunnelsUiState.value
        // Placed right after the original, not appended to the end - shift everything after it
        // in the same scope (its group, or root) forward by one to open that slot.
        val [shiftedGroups, shiftedTunnels] =
            shiftForInsertAfter(groups, tunnels, selected.groupId, selected.position)
        val copy =
            TunnelConfig.fromConfig(config, selected.name)
                .copy(groupId = selected.groupId, position = selected.position + 1)
        tunnelGroupRepository.saveAll(shiftedGroups)
        if (shiftedTunnels.isNotEmpty()) tunnelRepository.updateAll(shiftedTunnels)
        tunnelRepository.saveTunnelsUniquely(listOf(copy), state.tunnelNames.map { it.value })
        clearSelectedTunnels()
    }

    fun exportSelectedTunnels(uri: Uri?) = intent {
        (val tunnels, val selectedTunnels1 = selectedTunnels, val selectedGroups) =
            tunnelsUiState.value
        val selectedTunnels =
            (selectedTunnels1 +
                    selectedGroups.flatMap { group ->
                        tunnels.filter { it.groupId == group.id }
                    })
                .distinctBy { it.id }
        if (selectedTunnels.isEmpty()) return@intent

        val [fileName, mimeType] = selectedTunnels.asFileExportName()
        postSideEffect(
            GlobalSideEffect.ExportFile(
                uri = uri,
                fileName = fileName,
                mimeType = mimeType,
                successMessage = StringValue.StringResource(R.string.export_success),
                prepareFile = { shareFile ->
                    if (selectedTunnels.size == 1) {
                        val tunnel = selectedTunnels.first()
                        shareFile.writeText(
                            ConfigArchive.withNameComment(tunnel.exportQuickConfig(), tunnel.name),
                        )
                        if (shareFile.length() == 0L) {
                            throw IOException("Failed to create config file")
                        }
                    } else {
                        fileUtils
                            .writeConfigArchive(shareFile, selectedTunnels.asArchiveEntries())
                            .getOrThrow()
                    }
                },
                onComplete = { clearSelectedTunnels() },
            ),
        )
    }

    fun setScreenRecordingSecurity(to: Boolean) = intent {
        securityRepository.updateScreenRecordingSecurity(to)
    }

    private fun Collection<TunnelConfig>.asArchiveEntries(): List<ConfigArchive.Entry> = filter {
        it.quickConfig.isNotBlank()
    }
        .map { ConfigArchive.Entry(it.name, it.exportQuickConfig()) }
}

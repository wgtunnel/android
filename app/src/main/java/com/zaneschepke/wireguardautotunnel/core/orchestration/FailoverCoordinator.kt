package com.zaneschepke.wireguardautotunnel.core.orchestration

import android.content.Context
import android.os.SystemClock
import co.touchlab.kermit.Logger
import com.dokar.sonner.ToastType
import com.wgtunnel.backend.Tunnel
import com.wgtunnel.backend.event.TunnelEvent
import com.zaneschepke.networkmonitor.ActiveNetwork
import com.zaneschepke.networkmonitor.NetworkMonitor
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.core.failover.FailoverPolicy
import com.zaneschepke.wireguardautotunnel.core.failover.NetworkContext
import com.zaneschepke.wireguardautotunnel.core.failover.TunnelSnapshot
import com.zaneschepke.wireguardautotunnel.core.tunnel.TunnelProvider
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelActionSource
import com.zaneschepke.wireguardautotunnel.domain.model.FailoverSettings
import com.zaneschepke.wireguardautotunnel.domain.model.MonitoringSettings
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.domain.repository.FailoverSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.GlobalEffectRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.LockdownSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.MonitoringSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository
import com.zaneschepke.wireguardautotunnel.domain.sideeffect.GlobalSideEffect
import com.zaneschepke.wireguardautotunnel.notification.TunnelNotificationService
import com.zaneschepke.wireguardautotunnel.util.StringValue
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext

/**
 * Automatic fail-over between user tunnels (issue #985).
 *
 * Design (security-reviewed over 3 rounds x 4 models): purely event-driven; zero polling while
 * healthy (a 30s ticker runs only while a failure episode or fail-over is pending). All decisions
 * are re-validated inside [TunnelCoordinator.exclusively] before any mutation. Never stops all
 * tunnels: with no eligible candidate it HOLDS the current tunnel and notifies. Fail-over requires
 * the backend kill switch engaged at decision time; with Android always-on lockdown enabled the OS
 * covers the unavoidable stop->start gap (one VpnService per app).
 *
 * This class only ever logs/notifies tunnel ids and names — it never touches quickConfig.
 */
class FailoverCoordinator(
    private val tunnelProvider: TunnelProvider,
    private val tunnelCoordinator: TunnelCoordinator,
    private val tunnelRepository: TunnelRepository,
    private val failoverSettingsRepository: FailoverSettingsRepository,
    private val monitoringSettingsRepository: MonitoringSettingsRepository,
    private val lockdownSettingsRepository: LockdownSettingsRepository,
    private val networkMonitor: NetworkMonitor,
    private val notificationService: TunnelNotificationService,
    private val globalEffectRepository: GlobalEffectRepository,
    private val context: Context,
) {
    private val log = Logger.withTag("FailoverCoordinator")

    /**
     * Boot identifier persisted in Room: survives process death within the same boot (reconciled in
     * [bind] against elapsedRealtime monotonicity), regenerated on actual reboot.
     */
    private var bootId = UUID.randomUUID().toString()

    private var scope: CoroutineScope? = null

    private data class Episode(
        val activeId: Int,
        val firstUnhealthyElapsedMs: Long,
        val attemptsAtStart: Int,
        val healthySinceElapsedMs: Long? = null,
    )

    private data class PendingFailover(
        val fromId: Int,
        val queue: List<Int>,
        val currentId: Int?,
        val startedElapsedMs: Long,
    )

    @Volatile private var episode: Episode? = null

    @Volatile private var pending: PendingFailover? = null

    // -1 = "never happened": gates must pass right after boot, not block for threshold seconds
    @Volatile private var lastUserActionElapsedMs = -1L

    @Volatile private var lastNetworkChangeElapsedMs = -1L

    // F5: written/read from multiple coroutines; ConcurrentHashMap keeps the RMW safe
    private val cooldownUntilElapsedMs = java.util.concurrent.ConcurrentHashMap<Int, Long>()

    companion object {
        const val TICKER_MS = 30_000L
        const val HANDSHAKE_TIMEOUT_MS = 15_000L
        const val NETWORK_CHANGE_SUPPRESSION_MS = 30_000L
        const val SUSTAINED_HEALTHY_MS = 60_000L
        const val HANDOVER_GRACE_MS = 5_000L
        const val PENDING_TTL_MS = 60_000L
    }

    private val bound = java.util.concurrent.atomic.AtomicBoolean(false)

    fun bind(scope: CoroutineScope) {
        if (!bound.compareAndSet(false, true)) return // idempotency: never double-bind collectors
        this.scope = scope

        // Reconcile the boot id: if the persisted elapsed anchor is not in the future, the process
        // died but the device did not reboot -> keep the persisted boot id so backoff still applies.
        scope.launch {
            val s = failoverSettingsRepository.get()
            if (s.bootId.isNotEmpty() && s.lastFailoverElapsedMs <= SystemClock.elapsedRealtime()) {
                bootId = s.bootId
            } else if (s.bootId != bootId) {
                failoverSettingsRepository.updateBootId(bootId)
            }
        }

        tunnelCoordinator.actions
            .filter { it.source == TunnelActionSource.USER }
            .onEach {
                lastUserActionElapsedMs = SystemClock.elapsedRealtime()
                // an explicit user action cancels any in-flight fail-over
                val s = scope
                if (pending != null && s != null) {
                    s.launch { tunnelCoordinator.exclusively { pending = null } }
                }
            }
            .launchIn(scope)

        networkMonitor.connectivityStateFlow
            .map { it?.activeNetwork }
            .distinctUntilChanged()
            .onEach { lastNetworkChangeElapsedMs = SystemClock.elapsedRealtime() }
            .launchIn(scope)

        tunnelProvider.events
            .filterIsInstance<TunnelEvent.StartFailed>()
            .onEach { event -> onCandidateStartFailed(event.tunnelId) }
            .launchIn(scope)

        // Event-driven main loop (fires on any status/settings/tunnel change). The ticker below
        // runs ONLY while an episode/pending exists (flatMapLatest cancels it when healthy), so
        // there is zero polling when healthy and no bootstrap deadlock (episode is set inside
        // evaluate, which the main flow drives).
        val episodeActive = kotlinx.coroutines.flow.MutableStateFlow(false)

        combine(
                tunnelProvider.backendStatus,
                failoverSettingsRepository.flow,
                tunnelRepository.userTunnelsFlow,
                monitoringSettingsRepository.flow,
                lockdownSettingsRepository.flow,
            ) { status, settings, tunnels, monitoring, lockdown ->
                Snapshot(status, settings, tunnels, monitoring, lockdown)
            }
            .onEach {
                lastSnap = it
                evaluate(it)
            }
            .launchIn(scope)

        scope.launch {
            episodeActive
                .flatMapLatest { on ->
                    if (on) {
                        flow {
                            while (coroutineContext.isActive) {
                                delay(TICKER_MS)
                                emit(Unit)
                            }
                        }
                    } else {
                        kotlinx.coroutines.flow.emptyFlow()
                    }
                }
                .collect {
                    val s = lastSnap ?: return@collect
                    evaluate(s)
                }
        }

        // keep the ticker's on/off in sync with episode/pending state
        scope.launch {
            while (coroutineContext.isActive) {
                episodeActive.value = episode != null || pending != null
                delay(1_000)
            }
        }
    }

    @Volatile private var lastSnap: Snapshot? = null

    @Volatile private var lastActiveId: Int? = null

    private data class Snapshot(
        val status: com.wgtunnel.backend.state.BackendStatus,
        val settings: FailoverSettings,
        val tunnels: List<TunnelConfig>,
        val monitoring: MonitoringSettings,
        val lockdown: com.zaneschepke.wireguardautotunnel.domain.model.LockdownSettings,
    )

    private suspend fun evaluate(snap: Snapshot) {
        val now = SystemClock.elapsedRealtime()
        val active = snap.status.activeTunnels

        // Pending fail-over resolution
        val pend = pending
        if (pend != null && pend.currentId != null) {
            val current = active.entries.firstOrNull()
            when {
                current != null && current.key == pend.currentId &&
                    current.value.transportState is Tunnel.State.Up.Healthy -> {
                    finalizeSuccess(pend)
                    return
                }
                current != null && current.key == pend.currentId &&
                    now - pend.startedElapsedMs > HANDSHAKE_TIMEOUT_MS -> {
                    onCandidateStartFailed(pend.currentId)
                    return
                }
                // grace window: backend briefly reports "no active tunnels" during the
                // stop->start handover; only count it as failure after the grace period
                active.isEmpty() && now - pend.startedElapsedMs > HANDOVER_GRACE_MS -> {
                    onCandidateStartFailed(pend.currentId)
                    return
                }
                // absolute pending TTL: never let a stuck pending silently disable fail-over
                now - pend.startedElapsedMs > PENDING_TTL_MS -> {
                    pending = null
                    holdAndNotify(pend.fromId, snap.settings, HoldReason.PENDING_TIMEOUT)
                    return
                }
            }
        }

        if (active.size > 1) {
            episode = null // multihop/multi-active: v1 does not fail over from these
            return
        }
        val activeId: Int
        val unhealthy: Boolean
        val attemptsNow: Int
        if (active.isEmpty()) {
            // hard-down: backend reports no active tunnel; treat last known active as Down so the
            // episode can still anchor and fail over (size 1->0 transition)
            val lastId = lastActiveId
            if (lastId == null) return
            activeId = lastId
            unhealthy = true
            attemptsNow = 0
        } else {
            val (id, at) = active.entries.first()
            lastActiveId = id
            activeId = id
            val state = at.transportState
            unhealthy = state is Tunnel.State.Up.HandshakeFailure || state == Tunnel.State.Down
            attemptsNow = at.recoveryAttempts
        }
        val activeTunnelState: Tunnel.State? =
            if (active.isEmpty()) Tunnel.State.Down else active.entries.first().value.transportState

        val ep = episode
        if (unhealthy) {
            if (ep == null || ep.activeId != activeId) {
                episode = Episode(activeId, now, attemptsNow)
                log.d { "Failover: episode opened for tunnel $activeId" }
            }
        } else if (ep != null && ep.activeId == activeId) {
            // time-based sustained health (emission-count based closes can be gamed by flapping)
            val healthySince = ep.healthySinceElapsedMs ?: now
            episode =
                if (now - healthySince >= SUSTAINED_HEALTHY_MS) {
                    log.d { "Failover: episode closed for tunnel $activeId (sustained healthy)" }
                    null
                } else ep.copy(healthySinceElapsedMs = healthySince)
        }

        val current = episode ?: return
        if (current.activeId != activeId) return
        val stillUnhealthy = unhealthy
        if (!stillUnhealthy) return

        val settings = snap.settings
        if (!settings.enabled) return
        if (pending != null) return
        if (now - current.firstUnhealthyElapsedMs < settings.failureThresholdSec * 1000L) return
        if (lastNetworkChangeElapsedMs >= 0 &&
            now - lastNetworkChangeElapsedMs < NETWORK_CHANGE_SUPPRESSION_MS
        ) return
        if (lastUserActionElapsedMs >= 0 && lastUserActionElapsedMs > current.firstUnhealthyElapsedMs) {
            return
        }
        // settling window: honor an explicit USER start for at least the failure threshold
        if (lastUserActionElapsedMs >= 0 &&
            now - lastUserActionElapsedMs < settings.failureThresholdSec * 1000L
        ) return
        // episode TTL: never let an episode (and its ticker) live longer than the budget window
        if (now - current.firstUnhealthyElapsedMs > settings.windowSec * 1000L) {
            episode = null
            return
        }

        if (attemptsNow < current.attemptsAtStart) {
            // counter regressed (backend restart): re-anchor instead of deadlocking the trigger
            episode = current.copy(attemptsAtStart = attemptsNow)
        }
        val attemptsDelta = (attemptsNow - current.attemptsAtStart).coerceAtLeast(0)
        val recoverySatisfied =
            activeTunnelState == Tunnel.State.Down ||
                !snap.monitoring.seamlessRecoveryEnabled ||
                attemptsDelta >= settings.recoveryAttemptsThreshold
        if (!recoverySatisfied) return

        if (!backoffOk(settings, now)) return
        if (budgetExhausted(settings)) {
            holdAndNotify(activeId, settings, HoldReason.BUDGET_EXHAUSTED)
            return
        }

        // v1: never fail over away from a multihop session (entry or exit side)
        val activeCfg = snap.tunnels.firstOrNull { it.id == activeId }
        val referencedAsEntry = snap.tunnels.mapNotNull { it.entryTunnelId }.toSet()
        if (activeCfg?.entryTunnelId != null || activeId in referencedAsEntry) {
            log.d { "Failover: active tunnel $activeId is multihop, skipping (v1)" }
            return
        }

        launchFailover(activeId, snap)
    }

    private fun backoffOk(settings: FailoverSettings, nowElapsedMs: Long): Boolean {
        val wallNow = System.currentTimeMillis()
        if (settings.lastFailoverWallMs > 0 &&
            wallNow - settings.lastFailoverWallMs < settings.minFailoverIntervalSec * 1000L
        ) return false
        if (settings.bootId == bootId && settings.lastFailoverElapsedMs > 0 &&
            nowElapsedMs - settings.lastFailoverElapsedMs < settings.minFailoverIntervalSec * 1000L
        ) return false
        return true
    }

    private fun budgetExhausted(settings: FailoverSettings): Boolean {
        val wallNow = System.currentTimeMillis()
        return settings.recentFailovers.count { wallNow - it <= settings.windowSec * 1000L } >=
            settings.maxFailoversPerWindow
    }

    private fun currentNetworkContext(): NetworkContext {
        val active = networkMonitor.connectivityStateFlow.value?.activeNetwork
        return when (active) {
            is ActiveNetwork.Wifi ->
                NetworkContext(ssid = active.ssid, bssid = active.bssid, isCellular = false)
            is ActiveNetwork.Cellular -> NetworkContext(ssid = null, bssid = null, isCellular = true)
            else -> NetworkContext(ssid = null, bssid = null, isCellular = false)
        }
    }

    private fun launchFailover(activeId: Int, snap: Snapshot) {
        scope?.launch {
            // UI/notification effects must not be posted while holding `exclusively` — collect the
            // hold reason under the lock and notify after it is released.
            var hold: HoldReason? = null
            tunnelCoordinator.exclusively { ex ->
                val status = tunnelProvider.backendStatus.value
                val settings = failoverSettingsRepository.get()
                if (!settings.enabled) return@exclusively
                if (pending != null) return@exclusively // double-fire guard (check-and-set under the lock)
                val active = status.activeTunnels
                // F3: hard-down (size 0, anchored to lastActiveId) must also be able to fail over
                if (active.isNotEmpty() && (active.size != 1 || active.keys.first() != activeId)) {
                    return@exclusively
                }
                val at = active.values.firstOrNull()
                val unhealthy =
                    at == null || // hard-down: no active tunnel at all
                        at.transportState is Tunnel.State.Up.HandshakeFailure ||
                        at.transportState == Tunnel.State.Down
                if (!unhealthy) return@exclusively
                if (lastUserActionElapsedMs >= 0 &&
                    lastUserActionElapsedMs > (episode?.firstUnhealthyElapsedMs ?: 0L)
                ) {
                    return@exclusively
                }
                if (!status.killSwitch.enabled) {
                    hold = HoldReason.NO_KILL_SWITCH
                    return@exclusively
                }
                if (budgetExhausted(settings)) {
                    hold = HoldReason.BUDGET_EXHAUSTED
                    return@exclusively
                }

                val all =
                    tunnelRepository.userTunnelsFlow.first().map { it.toSnapshot() }
                val referencedAsEntry = all.mapNotNull { it.entryTunnelId }.toSet()
                val failedHosts =
                    all.firstOrNull { it.id == activeId }?.endpointHost?.let { setOf(it) }
                        ?: emptySet()
                val now = SystemClock.elapsedRealtime()
                val candidates =
                    FailoverPolicy.eligibleCandidates(
                        all,
                        activeId,
                        currentNetworkContext(),
                        referencedAsEntry,
                        failedHosts,
                        cooldownUntilElapsedMs,
                        now,
                    )
                if (candidates.isEmpty()) {
                    hold = HoldReason.NO_CANDIDATES
                    return@exclusively
                }
                val queue = candidates.map { it.id }
                pending = PendingFailover(activeId, queue, null, now)
                episode = null // fail-over in flight; a fresh episode anchors on the new tunnel if it fails
                hold = startNextCandidate(ex, activeId, queue, settings)
            }
            hold?.let { holdAndNotify(activeId, snap.settings, it) }
        }
    }

    /** @return the hold reason if no candidate could be started, null if one was started. */
    private suspend fun startNextCandidate(
        ex: TunnelCoordinator.Exclusive,
        fromId: Int,
        queue: List<Int>,
        settings: FailoverSettings,
    ): HoldReason? {
        val pend = pending ?: return null
        // F4: a USER action after this fail-over started must abort it (re-checked under lock)
        if (lastUserActionElapsedMs >= 0 && lastUserActionElapsedMs > pend.startedElapsedMs) {
            log.i { "Failover: aborted, user acted after fail-over started" }
            pending = null
            return null
        }
        // exclude the current candidate AND anything in cooldown (prevents ping-pong B->C->B)
        val nowElapsed = SystemClock.elapsedRealtime()
        val remaining =
            queue.filter { it != pend.currentId && (cooldownUntilElapsedMs[it] ?: 0L) <= nowElapsed }
        val nextId = remaining.firstOrNull()
        if (nextId == null) {
            // Last resort: restart the original tunnel rather than resting in "no tunnel".
            // The kill-switch gate above still governs the stop->start gap. Skip the revert if
            // the original is in cooldown (it just failed) or was deleted mid-episode.
            val nowElapsed = SystemClock.elapsedRealtime()
            val prev =
                if ((cooldownUntilElapsedMs[fromId] ?: 0L) > nowElapsed) null
                else tunnelRepository.getById(fromId)
            if (prev != null && safeParse { prev.getConfig() } != null) {
                log.w { "Failover: all candidates failed, reverting to tunnel $fromId" }
                pending = pend.copy(currentId = fromId, startedElapsedMs = nowElapsed)
                ex.start(prev, TunnelActionSource.FAILOVER)
            } else {
                pending = null
            }
            return HoldReason.ALL_CANDIDATES_FAILED
        }
        val cfg = tunnelRepository.getById(nextId)
        val parsed = cfg?.let { safeParse { it.getConfig() } }
        if (cfg == null || parsed == null) {
            log.w { "Failover: candidate $nextId unusable, skipping" }
            cooldownUntilElapsedMs[nextId] =
                SystemClock.elapsedRealtime() + settings.perTunnelCooldownSec * 1000L
            return startNextCandidate(ex, fromId, remaining, settings)
        }
        pending = pend.copy(currentId = nextId, startedElapsedMs = SystemClock.elapsedRealtime())
        log.i { "Failover: switching from tunnel $fromId to candidate $nextId" }
        // startExclusive stops the active (failed) tunnel, then starts the candidate
        ex.start(cfg, TunnelActionSource.FAILOVER)
        return null
    }

    private fun onCandidateStartFailed(tunnelId: Int) {
        log.w { "Failover: candidate $tunnelId failed to start" }
        scope?.launch {
            val settings = failoverSettingsRepository.get()
            val fromId = pending?.fromId ?: tunnelId
            var hold: HoldReason? = null
            tunnelCoordinator.exclusively { ex ->
                // F2: check-and-set under the lock FIRST — cooldown + budget side effects only
                // happen if this failure is still the current pending candidate (no poisoning by
                // unrelated StartFailed events).
                val p = pending
                if (p == null || p.currentId != tunnelId) return@exclusively
                // F4: user acted after this fail-over started -> abort, no side effects
                if (lastUserActionElapsedMs >= 0 &&
                    lastUserActionElapsedMs > p.startedElapsedMs
                ) {
                    pending = null
                    return@exclusively
                }
                cooldownUntilElapsedMs[tunnelId] =
                    SystemClock.elapsedRealtime() + settings.perTunnelCooldownSec * 1000L
                // count failed ATTEMPTS against the persisted budget too (not just successes)
                val wallNow = System.currentTimeMillis()
                val recent =
                    (settings.recentFailovers + wallNow).filter {
                        wallNow - it <= settings.windowSec * 1000L
                    }
                failoverSettingsRepository.recordFailover(
                    wallNow,
                    SystemClock.elapsedRealtime(),
                    bootId,
                    recent,
                )
                // re-run the full gate set on the advancement path too
                if (!settings.enabled) return@exclusively
                if (!tunnelProvider.backendStatus.value.killSwitch.enabled) {
                    pending = null
                    hold = HoldReason.NO_KILL_SWITCH
                    return@exclusively
                }
                if (budgetExhausted(settings)) {
                    pending = null
                    hold = HoldReason.BUDGET_EXHAUSTED
                    return@exclusively
                }
                hold = startNextCandidate(ex, p.fromId, p.queue, settings)
            }
            hold?.let { holdAndNotify(fromId, settings, it) }
        }
    }

    private fun finalizeSuccess(pend: PendingFailover) {
        scope?.launch {
            // currency check under the lock: only finalize if this pending is still the live one
            // and the active tunnel really is the candidate (no phantom failovers)
            var confirmed = false
            tunnelCoordinator.exclusively {
                val p = pending
                if (p != null && p.currentId == pend.currentId &&
                    tunnelProvider.backendStatus.value.activeTunnels.keys.singleOrNull() == pend.currentId
                ) {
                    pending = null
                    confirmed = true
                }
            }
            if (!confirmed) return@launch
            episode = null
            val now = SystemClock.elapsedRealtime()
            val wallNow = System.currentTimeMillis()
            val settings = failoverSettingsRepository.get()
            val recent =
                (settings.recentFailovers + wallNow).filter {
                    wallNow - it <= settings.windowSec * 1000L
                }
            failoverSettingsRepository.recordFailover(wallNow, now, bootId, recent)
            val fromName = tunnelRepository.getById(pend.fromId)?.name ?: "${pend.fromId}"
            val toName = tunnelRepository.getById(pend.currentId ?: -1)?.name ?: "${pend.currentId}"
            log.i { "Failover: switched from id=${pend.fromId} to id=${pend.currentId}" }
            notificationService.showFailover(fromName, toName)
        }
    }

    private enum class HoldReason {
        NO_KILL_SWITCH,
        NO_CANDIDATES,
        BUDGET_EXHAUSTED,
        ALL_CANDIDATES_FAILED,
        PENDING_TIMEOUT,
    }

    @Volatile private var lastHoldNotifyElapsedMs = 0L

    private suspend fun holdAndNotify(
        activeId: Int,
        settings: FailoverSettings,
        reason: HoldReason,
    ) {
        log.w { "Failover: HOLD on tunnel $activeId, reason=$reason (current tunnel stays up)" }
        // Throttle repeat HOLD notifications AND the snackbar (HOLD paths do not consume the
        // fail-over budget, and callers must never post UI effects while holding `exclusively`).
        val now = SystemClock.elapsedRealtime()
        if (now - lastHoldNotifyElapsedMs >= settings.minFailoverIntervalSec * 1000L) {
            lastHoldNotifyElapsedMs = now
            notificationService.showFailoverHold(reason.name)
            globalEffectRepository.post(
                GlobalSideEffect.Snackbar(
                    message = StringValue.StringResource(R.string.failover_hold_snackbar, reason.name),
                    type = ToastType.Warning,
                ),
            )
        }
    }

    /** runCatching that does not swallow cancellation. */
    private inline fun <T> safeParse(block: () -> T): T? =
        try {
            block()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

    private fun TunnelConfig.toSnapshot(): TunnelSnapshot {
        val rawHost = safeParse { getConfig().peers.firstOrNull()?.host }
        val host =
            rawHost?.let { h ->
                // normalize IPv6 [addr]:port and host:port to a comparable bare host
                // F6: "[2001:db8::1]:51820" -> "2001:db8::1" (the old code produced "")
                val bare =
                    if (h.startsWith("[")) h.removePrefix("[").substringBefore("]")
                    else h.substringBefore(':')
                bare.lowercase()
            }
        return TunnelSnapshot(
            id = id,
            name = name,
            position = position,
            isPrimary = isPrimaryTunnel,
            failoverEligible = failoverEligible,
            tunnelNetworks = tunnelNetworks,
            tunnelBSSIDs = tunnelBSSIDs,
            isMobileDataTunnel = isMobileDataTunnel,
            entryTunnelId = entryTunnelId,
            endpointHost = host,
        )
    }
}

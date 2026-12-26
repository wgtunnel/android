package com.zaneschepke.wireguardautotunnel.core.event

import android.content.Context
import com.dokar.sonner.ToastType
import com.wgtunnel.backend.event.TunnelEvent
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.domain.repository.GlobalEffectRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository
import com.zaneschepke.wireguardautotunnel.domain.sideeffect.GlobalSideEffect.Snackbar
import com.zaneschepke.wireguardautotunnel.lifecyle.AppVisibilityObserver
import com.zaneschepke.wireguardautotunnel.notification.TunnelNotificationService
import com.zaneschepke.wireguardautotunnel.util.StringValue.DynamicString
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

class TunnelEventDispatcher(
    private val notificationManager: TunnelNotificationService,
    private val tunnelRepository: TunnelRepository,
    private val context: Context,
    private val appVisibilityObserver: AppVisibilityObserver,
    private val globalEffectRepository: GlobalEffectRepository,
) {

    fun bind(
        scope: CoroutineScope,
        providerEvents: Flow<TunnelEvent>,
        coordinatorErrors: Flow<TunnelErrorEvent>,
    ) {

        // Informational events from tunnel backend
        providerEvents
            .onEach { event ->
                when (event) {
                    is TunnelEvent.FallbackToIpv4 -> {
                        val name = getTunnelName(event.tunnelId)
                        showOrNotify(
                            scope = scope,
                            foregroundAction = {
                                globalEffectRepository.post(
                                    Snackbar(
                                        message =
                                            DynamicString(
                                                context.getString(
                                                    R.string.notification_ipv4_fallback_message,
                                                    name,
                                                ),
                                            ),
                                        type = ToastType.Success,
                                    ),
                                )
                            },
                            backgroundAction = { notificationManager.showIpv4Fallback(name) },
                        )
                    }

                    is TunnelEvent.RecoveredToIpv6 -> {
                        val name = getTunnelName(event.tunnelId)
                        showOrNotify(
                            scope = scope,
                            foregroundAction = {
                                globalEffectRepository.post(
                                    Snackbar(
                                        message =
                                            DynamicString(
                                                context.getString(
                                                    R.string.notification_ipv6_recovery_message,
                                                    name,
                                                ),
                                            ),
                                        type = ToastType.Success,
                                    ),
                                )
                            },
                            backgroundAction = { notificationManager.showIpv6Recovery(name) },
                        )
                    }

                    is TunnelEvent.DynamicDnsUpdate -> {
                        val name = getTunnelName(event.tunnelId)
                        showOrNotify(
                            scope = scope,
                            foregroundAction = {
                                globalEffectRepository.post(
                                    Snackbar(
                                        message =
                                            DynamicString(
                                                context.getString(
                                                    R.string.notification_dynamic_dns_message,
                                                    name,
                                                ),
                                            ),
                                        type = ToastType.Success,
                                    ),
                                )
                            },
                            backgroundAction = { notificationManager.showDynamicDnsUpdate(name) },
                        )
                    }

                    is TunnelEvent.NoRootShellAccess -> {
                        showOrNotify(
                            scope = scope,
                            foregroundAction = {
                                globalEffectRepository.post(
                                    Snackbar(
                                        message =
                                            DynamicString(
                                                context.getString(R.string.error_root_denied),
                                            ),
                                        type = ToastType.Error,
                                    ),
                                )
                            },
                            backgroundAction = { notificationManager.showRootShellAccess() },
                        )
                    }

                    is TunnelEvent.SeamlessRecoveryAttempted -> {
                        val name = getTunnelName(event.tunnelId)
                        showOrNotify(
                            scope = scope,
                            foregroundAction = {
                                globalEffectRepository.post(
                                    Snackbar(
                                        message =
                                            DynamicString(
                                                context.getString(
                                                    R.string.snackbar_seamless_recovery_attempt,
                                                    name,
                                                ),
                                            ),
                                        type = ToastType.Info,
                                    ),
                                )
                            },
                            backgroundAction = {
                                notificationManager.showSeamlessRecoveryAttempt(name)
                            },
                        )
                    }

                    is TunnelEvent.FailedOver -> {
                        val from = getTunnelName(event.fromTunnelId)
                        val to = getTunnelName(event.toTunnelId)
                        showOrNotify(
                            scope = scope,
                            foregroundAction = {
                                globalEffectRepository.post(
                                    Snackbar(
                                        message =
                                            DynamicString(
                                                context.getString(
                                                    R.string.fallback_switched_message,
                                                    from,
                                                    to,
                                                ),
                                            ),
                                        type = ToastType.Info,
                                    ),
                                )
                            },
                            backgroundAction = { notificationManager.showFailedOver(from, to) },
                        )
                    }

                    is TunnelEvent.StoppedUnreachable -> {
                        val name = getTunnelName(event.tunnelId)
                        showOrNotify(
                            scope = scope,
                            foregroundAction = {
                                globalEffectRepository.post(
                                    Snackbar(
                                        message =
                                            DynamicString(
                                                context.getString(
                                                    R.string.fallback_stopped_message,
                                                    name,
                                                ),
                                            ),
                                        type = ToastType.Warning,
                                    ),
                                )
                            },
                            backgroundAction = { notificationManager.showStoppedUnreachable(name) },
                        )
                    }

                    // Shown with the coordinator's errors below
                    is TunnelEvent.StartFailed -> Unit
                }
            }
            .launchIn(scope)

        // Errors from our tunnel coordinator, and starts that failed after bootstrap
        val startFailures =
            providerEvents.filterIsInstance<TunnelEvent.StartFailed>().map {
                (val tunnelId, val error) ->
                TunnelErrorEvent.from(error, tunnelId)
            }
        merge(coordinatorErrors, startFailures)
            .onEach { error ->
                when (error) {
                    is TunnelErrorEvent.VpnPermissionDenied -> {
                        showOrNotify(
                            scope = scope,
                            foregroundAction = {
                                globalEffectRepository.post(
                                    Snackbar(
                                        message =
                                            DynamicString(
                                                context.getString(R.string.vpn_permission_required),
                                            ),
                                        type = ToastType.Error,
                                    ),
                                )
                            },
                            backgroundAction = { notificationManager.showVpnRequired() },
                        )
                    }

                    is TunnelErrorEvent.InternalFailure -> {
                        showOrNotify(
                            scope = scope,
                            foregroundAction = {
                                globalEffectRepository.post(
                                    Snackbar(
                                        message = DynamicString(error.message),
                                        type = ToastType.Error,
                                    ),
                                )
                            },
                            backgroundAction = { notificationManager.showError(error.message) },
                        )
                    }

                    is TunnelErrorEvent.Socks5PortUnavailable -> {
                        val name = getTunnelName(error.tunnelId)
                        val message =
                            context.getString(R.string.error_socks5_port_unavailable, error.port)

                        showOrNotify(
                            scope = scope,
                            foregroundAction = {
                                globalEffectRepository.post(
                                    Snackbar(
                                        message = DynamicString(message),
                                        type = ToastType.Error,
                                    ),
                                )
                            },
                            backgroundAction = {
                                notificationManager.showSocks5PortUnavailable(error.port, name)
                            },
                        )
                    }

                    is TunnelErrorEvent.HttpPortUnavailable -> {
                        val name = getTunnelName(error.tunnelId)
                        val message =
                            context.getString(R.string.error_http_port_unavailable, error.port)

                        showOrNotify(
                            scope = scope,
                            foregroundAction = {
                                globalEffectRepository.post(
                                    Snackbar(
                                        message = DynamicString(message),
                                        type = ToastType.Error,
                                    ),
                                )
                            },
                            backgroundAction = {
                                notificationManager.showHttpPortUnavailable(error.port, name)
                            },
                        )
                    }

                    is TunnelErrorEvent.ConfigMissingDns -> {
                        val name = getTunnelName(error.tunnelId)
                        val message = context.getString(R.string.error_config_missing_dns, name)
                        showOrNotify(
                            scope = scope,
                            foregroundAction = {
                                globalEffectRepository.post(
                                    Snackbar(
                                        message = DynamicString(message),
                                        type = ToastType.Error,
                                    ),
                                )
                            },
                            backgroundAction = { notificationManager.showConfigMissingDns(name) },
                        )
                    }

                    is TunnelErrorEvent.MultihopNoAppsLeft -> {
                        val name = getTunnelName(error.tunnelId)
                        val message = context.getString(R.string.multihop_no_apps_left_error, name)
                        showOrNotify(
                            scope = scope,
                            foregroundAction = {
                                globalEffectRepository.post(
                                    Snackbar(
                                        message = DynamicString(message),
                                        type = ToastType.Error,
                                    ),
                                )
                            },
                            backgroundAction = { notificationManager.showError(message) },
                        )
                    }
                }
            }
            .launchIn(scope)
    }

    private fun showOrNotify(
        scope: CoroutineScope,
        foregroundAction: suspend () -> Unit,
        backgroundAction: () -> Unit,
    ) {
        if (appVisibilityObserver.isForeground.value) {
            scope.launch { foregroundAction() }
        } else {
            backgroundAction()
        }
    }

    private suspend fun getTunnelName(tunnelId: Int): String {
        return tunnelRepository.getById(tunnelId)?.name ?: context.getString(R.string.unknown)
    }
}

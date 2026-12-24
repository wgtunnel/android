package com.zaneschepke.wireguardautotunnel.service.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import co.touchlab.kermit.Logger
import com.zaneschepke.wireguardautotunnel.core.orchestration.AutoTunnelCoordinator
import com.zaneschepke.wireguardautotunnel.core.orchestration.TunnelCoordinator
import com.zaneschepke.wireguardautotunnel.di.Scope
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.core.qualifier.named

private val log = Logger.withTag("TunnelWidgetActionReceiver")

class TunnelWidgetActionReceiver : BroadcastReceiver(), KoinComponent {

    private val applicationScope: CoroutineScope by inject(named(Scope.APPLICATION))

    override fun onReceive(context: Context, intent: Intent) {
        val action = WidgetAction.from(intent) ?: return
        val pending = goAsync()
        applicationScope.launch {
            // The broadcast has a short deadline, the action itself does not
            val job = launch { WidgetActions.run(action) }
            withTimeoutOrNull(RECEIVER_BUDGET_MS.milliseconds) { job.join() }
            pending.finish()
        }
    }

    companion object {
        private const val RECEIVER_BUDGET_MS = 8_000L
    }
}

sealed interface WidgetAction {
    /** Starts [tunnelId], or the quick start tunnels when null */
    data class Connect(val tunnelId: Int?) : WidgetAction

    /** Stops [tunnelId], or every active tunnel when null */
    data class Disconnect(val tunnelId: Int?) : WidgetAction

    data object ToggleAutoTunnel : WidgetAction

    fun intent(context: Context): Intent =
        Intent(context, TunnelWidgetActionReceiver::class.java).also { putInto(it) }

    fun putInto(intent: Intent) {
        val [name, id] =
            when (this) {
                is Connect -> ACTION_CONNECT to tunnelId
                is Disconnect -> ACTION_DISCONNECT to tunnelId
                ToggleAutoTunnel -> ACTION_TOGGLE_AUTO_TUNNEL to null
            }
        // Unique per target so PendingIntents for different rows don't replace each other
        intent.action = "$name:${id ?: ALL}"
        id?.let { intent.putExtra(EXTRA_TUNNEL_ID, it) }
    }

    companion object {
        private const val ACTION_CONNECT = "com.zaneschepke.wireguardautotunnel.widget.CONNECT"
        private const val ACTION_DISCONNECT =
            "com.zaneschepke.wireguardautotunnel.widget.DISCONNECT"
        private const val ACTION_TOGGLE_AUTO_TUNNEL =
            "com.zaneschepke.wireguardautotunnel.widget.TOGGLE_AUTO_TUNNEL"
        private const val EXTRA_TUNNEL_ID = "widget_tunnel_id"
        private const val ALL = "all"

        fun from(intent: Intent): WidgetAction? {
            val name = intent.action?.substringBefore(':') ?: return null
            val id = intent.getIntExtra(EXTRA_TUNNEL_ID, -1).takeIf { it >= 0 }
            return when (name) {
                ACTION_CONNECT -> Connect(id)
                ACTION_DISCONNECT -> Disconnect(id)
                ACTION_TOGGLE_AUTO_TUNNEL -> ToggleAutoTunnel
                else -> null
            }
        }
    }
}

object WidgetActions : KoinComponent {
    private val tunnelCoordinator: TunnelCoordinator by inject()
    private val tunnelRepository: TunnelRepository by inject()
    private val autoTunnelCoordinator: AutoTunnelCoordinator by inject()

    suspend fun run(action: WidgetAction) {
        // A tap often cold starts the process, so wait for tunnels and status to load
        tunnelCoordinator.awaitReady()
        when (action) {
            is WidgetAction.Connect -> {
                val config = action.tunnelId?.let { tunnelRepository.getById(it) }
                if (config != null) tunnelCoordinator.startTunnel(config)
                else tunnelCoordinator.quickStart()
            }
            is WidgetAction.Disconnect ->
                action.tunnelId?.let { tunnelCoordinator.stopTunnel(it) }
                    ?: tunnelCoordinator.stopActiveTunnels()
            WidgetAction.ToggleAutoTunnel -> autoTunnelCoordinator.toggle()
        }
        log.d { "Widget action $action done" }
    }
}

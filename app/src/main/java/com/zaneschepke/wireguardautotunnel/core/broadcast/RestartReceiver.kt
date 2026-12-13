package com.zaneschepke.wireguardautotunnel.core.broadcast

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import co.touchlab.kermit.Logger
import com.zaneschepke.logcatter.LogReader
import com.zaneschepke.wireguardautotunnel.core.orchestration.StartupCoordinator
import com.zaneschepke.wireguardautotunnel.di.Scope
import com.zaneschepke.wireguardautotunnel.domain.repository.AppStateRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.koin.core.component.inject
import org.koin.core.qualifier.named

private val log = Logger.withTag("RestartReceiver")

class RestartReceiver : BroadcastReceiver(), KoinComponent {

    private val applicationScope: CoroutineScope = get(named(Scope.APPLICATION))

    private val startupCoordinator: StartupCoordinator by inject()

    private val appStateRepository: AppStateRepository by inject()

    private val logReader: LogReader by inject()

    override fun onReceive(context: Context, intent: Intent) {
        log.d { "RestartReceiver triggered with action: ${intent.action}" }

        val pendingResult = goAsync()

        applicationScope.launch {
            try {
                when (intent.action) {
                    Intent.ACTION_BOOT_COMPLETED,
                    "android.intent.action.QUICKBOOT_POWERON",
                    "com.htc.intent.action.QUICKBOOT_POWERON" -> {
                        startupCoordinator.applyStartupPolicy()
                    }

                    Intent.ACTION_MY_PACKAGE_REPLACED -> {
                        log.i { "Restoring runtime state on package upgrade" }
                        startupCoordinator.restoreAfterPackageReplace()
                        logReader.deleteAndClearLogs()
                        appStateRepository.setShouldShowDonationSnackbar(true)
                    }

                    else -> {
                        log.w { "Unhandled action in RestartReceiver: ${intent.action}" }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

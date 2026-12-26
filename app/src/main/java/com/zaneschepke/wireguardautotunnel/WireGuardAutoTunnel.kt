package com.zaneschepke.wireguardautotunnel

import android.app.Application
import android.os.StrictMode
import androidx.core.os.UserManagerCompat
import androidx.work.Configuration
import co.touchlab.kermit.Logger
import com.wgtunnel.backend.BackendLog
import com.wgtunnel.backend.LogLevel
import com.wgtunnel.backend.service.AlwaysOnCallback
import com.wgtunnel.backend.service.RuntimeManager
import com.zaneschepke.logcatter.LogReader
import com.zaneschepke.wireguardautotunnel.core.event.TunnelEventDispatcher
import com.zaneschepke.wireguardautotunnel.core.orchestration.AppBoostrapCoordinator
import com.zaneschepke.wireguardautotunnel.core.orchestration.StartupCoordinator
import com.zaneschepke.wireguardautotunnel.core.orchestration.TunnelCoordinator
import com.zaneschepke.wireguardautotunnel.core.shortcut.ShortcutManager
import com.zaneschepke.wireguardautotunnel.core.tunnel.AppProvider
import com.zaneschepke.wireguardautotunnel.core.tunnel.TunnelOriginHolder
import com.zaneschepke.wireguardautotunnel.core.tunnel.TunnelProvider
import com.zaneschepke.wireguardautotunnel.core.worker.UpdateCheckWorker
import com.zaneschepke.wireguardautotunnel.data.backup.DatabaseBackup
import com.zaneschepke.wireguardautotunnel.di.Dispatcher
import com.zaneschepke.wireguardautotunnel.di.Scope
import com.zaneschepke.wireguardautotunnel.di.appModule
import com.zaneschepke.wireguardautotunnel.di.coordinatorModule
import com.zaneschepke.wireguardautotunnel.di.databaseModule
import com.zaneschepke.wireguardautotunnel.di.dispatchersModule
import com.zaneschepke.wireguardautotunnel.di.networkModule
import com.zaneschepke.wireguardautotunnel.di.tunnelBackendProviderModule
import com.zaneschepke.wireguardautotunnel.di.workerModule
import com.zaneschepke.wireguardautotunnel.domain.repository.IntegrationSettingsRepository
import com.zaneschepke.wireguardautotunnel.notification.NotificationService
import com.zaneschepke.wireguardautotunnel.service.autotunnel.AutoTunnelEvents
import com.zaneschepke.wireguardautotunnel.service.autotunnel.AutoTunnelStateHolder
import com.zaneschepke.wireguardautotunnel.util.Constants
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.androidx.workmanager.factory.KoinWorkerFactory
import org.koin.core.annotation.KoinViewModelScopeApi
import org.koin.core.component.KoinComponent
import org.koin.core.context.GlobalContext.startKoin
import org.koin.core.option.viewModelScopeFactory
import org.koin.core.qualifier.named

private val log = Logger.withTag("WireGuardAutoTunnel")

class WireGuardAutoTunnel : Application(), KoinComponent, Configuration.Provider {

    private val applicationScope: CoroutineScope by inject(named(Scope.APPLICATION))
    private val ioDispatcher: CoroutineDispatcher by inject(named(Dispatcher.IO))

    private val boostrapCoordinator: AppBoostrapCoordinator by inject()

    private val notificationService: NotificationService by inject()

    private val startupCoordinator: StartupCoordinator by inject()

    private val tunnelCoordinator: TunnelCoordinator by inject()

    private val autoTunnelStateHolder: AutoTunnelStateHolder by inject()

    private val alwaysOnCallback =
        object : AlwaysOnCallback {
            override fun alwaysOnTriggered() {
                applicationScope.launch { startupCoordinator.handleAlwaysOnTrigger() }
            }

            override fun onStickyRestart() {
                applicationScope.launch { startupCoordinator.restoreAfterStickyRestart() }
            }

            override fun onVpnRevoked() {
                // Before our tunnels stop, so auto tunnel doesn't take the VPN straight back
                autoTunnelStateHolder.notifyVpnRevoked()
                startupCoordinator.markVpnRevoked()
                applicationScope.launch { startupCoordinator.handleVpnRevoked() }
            }
        }

    @OptIn(KoinViewModelScopeApi::class)
    override fun onCreate() {
        super.onCreate()
        DatabaseBackup.applyPendingRestore(this)
        BackendLog.setMinLevel(if (BuildConfig.DEBUG) LogLevel.Debug else LogLevel.Info)
        startKoin {
            androidContext(this@WireGuardAutoTunnel)
            if (BuildConfig.DEBUG) androidLogger()
            modules(
                dispatchersModule,
                appModule,
                databaseModule,
                tunnelBackendProviderModule,
                workerModule,
                coordinatorModule,
                networkModule,
            )
            options(viewModelScopeFactory())
        }
        instance = this

        notificationService.createAllChannels()

        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build(),
            )
            StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectAll().penaltyLog().build())
        }

        RuntimeManager.alwaysOnCallback = alwaysOnCallback

        val dispatcher = get<TunnelEventDispatcher>()
        val provider = get<TunnelProvider>()

        // for notifications
        dispatcher.bind(
            applicationScope,
            merge(provider.events, get<AutoTunnelEvents>().events),
            tunnelCoordinator.errors,
        )
        get<TunnelOriginHolder>().bind(applicationScope, tunnelCoordinator.actions)
        get<AppProvider>().bind(applicationScope)

        // WorkManager keeps its database in credential encrypted storage, which is locked until the
        // first unlock after boot.
        if (
            BuildConfig.FLAVOR == Constants.STANDALONE_FLAVOR &&
                UserManagerCompat.isUserUnlocked(this)
        ) {
            UpdateCheckWorker.start(this)
        }

        applicationScope.launch(ioDispatcher) {
            boostrapCoordinator.bootstrap(this@WireGuardAutoTunnel)
        }

        refreshShortcuts()
    }

    private fun refreshShortcuts() {
        if (!UserManagerCompat.isUserUnlocked(this)) return
        applicationScope.launch(ioDispatcher) {
            try {
                boostrapCoordinator.isReady.first { it }
                if (
                    get<IntegrationSettingsRepository>().getIntegrationSettings().isShortcutsEnabled
                ) {
                    get<ShortcutManager>().addShortcuts()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.w(e) { "Failed to refresh shortcuts" }
            }
        }
    }

    // WorkManager starts on first use, not with the process, so a process started before the
    // user unlocks after boot never opens its database
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(KoinWorkerFactory()).build()

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // numeric compare also covers the deprecated levels above background on older apis
        if (level >= TRIM_MEMORY_BACKGROUND) {
            applicationScope.launch { get<LogReader>().clearBufferedLogs() }
        }
    }

    companion object {
        lateinit var instance: WireGuardAutoTunnel
            private set
    }
}

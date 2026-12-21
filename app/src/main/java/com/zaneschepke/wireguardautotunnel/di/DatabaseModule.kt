package com.zaneschepke.wireguardautotunnel.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.data.AppDatabase
import com.zaneschepke.wireguardautotunnel.data.DataStoreManager
import com.zaneschepke.wireguardautotunnel.data.DatabaseCallback
import com.zaneschepke.wireguardautotunnel.data.backup.DatabaseBackup
import com.zaneschepke.wireguardautotunnel.data.migrations.MIGRATION_23_24
import com.zaneschepke.wireguardautotunnel.data.migrations.MIGRATION_25_26
import com.zaneschepke.wireguardautotunnel.data.migrations.MIGRATION_28_29
import com.zaneschepke.wireguardautotunnel.data.migrations.MIGRATION_44_45
import com.zaneschepke.wireguardautotunnel.data.migrations.MIGRATION_48_49
import com.zaneschepke.wireguardautotunnel.data.repository.DataStoreAppStateRepository
import com.zaneschepke.wireguardautotunnel.data.repository.InstalledAndroidPackageRepository
import com.zaneschepke.wireguardautotunnel.data.repository.RoomAutoTunnelSettingsRepository
import com.zaneschepke.wireguardautotunnel.data.repository.RoomDisplaySettingsRepository
import com.zaneschepke.wireguardautotunnel.data.repository.RoomFailoverSettingsRepository
import com.zaneschepke.wireguardautotunnel.data.repository.RoomDnsSettingsRepository
import com.zaneschepke.wireguardautotunnel.data.repository.RoomIntegrationSettingsRepository
import com.zaneschepke.wireguardautotunnel.data.repository.RoomLockdownSettingsRepository
import com.zaneschepke.wireguardautotunnel.data.repository.RoomMonitoringSettingsRepository
import com.zaneschepke.wireguardautotunnel.data.repository.RoomNotificationSettingsRepository
import com.zaneschepke.wireguardautotunnel.data.repository.RoomProxySettingsRepository
import com.zaneschepke.wireguardautotunnel.data.repository.RoomSecuritySettingsRepository
import com.zaneschepke.wireguardautotunnel.data.repository.RoomSettingsRepository
import com.zaneschepke.wireguardautotunnel.data.repository.RoomSettingsStore
import com.zaneschepke.wireguardautotunnel.data.repository.RoomTunnelGroupRepository
import com.zaneschepke.wireguardautotunnel.data.repository.RoomTunnelRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.AppStateRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.AutoTunnelSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.DisplaySettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.FailoverSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.DnsSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.GeneralSettingRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.InstalledPackageRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.IntegrationSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.LockdownSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.MonitoringSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.NotificationSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.ProxySettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.SecuritySettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.SettingsStore
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelGroupRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository
import org.koin.android.ext.koin.androidContext
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.annotation.KoinViewModelScopeApi
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.dsl.onClose
import org.koin.viewmodel.scope.viewModelScope

@OptIn(KoinExperimentalAPI::class, KoinViewModelScopeApi::class)
val databaseModule = module {
    single<RoomDatabase.Callback> { DatabaseCallback(lazy { get() }) }

    single {
        Room.databaseBuilder(
                androidContext(),
                AppDatabase::class.java,
                get<Context>().getString(R.string.db_name),
            )
            .addMigrations(
                MIGRATION_23_24(get<DataStoreManager>().dataStore),
                MIGRATION_25_26,
                MIGRATION_28_29,
                MIGRATION_44_45,
                MIGRATION_48_49,
            )
            .fallbackToDestructiveMigration(true)
            .addCallback(get())
            .build()
    }

    single { get<AppDatabase>().generalSettingsDao() }
    single { get<AppDatabase>().displaySettingsDao() }
    single { get<AppDatabase>().notificationSettingsDao() }
    single { get<AppDatabase>().securitySettingsDao() }
    single { get<AppDatabase>().integrationSettingsDao() }
    single { get<AppDatabase>().lockdownSettingsDao() }
    single { get<AppDatabase>().dnsSettingsDao() }
    single { get<AppDatabase>().autoTunnelSettingsDao() }
    single { get<AppDatabase>().monitoringSettingsDao() }
    single { get<AppDatabase>().proxySettingsDoa() }
    single { get<AppDatabase>().tunnelConfigDoa() }
    single { get<AppDatabase>().tunnelGroupDao() }
    single { get<AppDatabase>().failoverSettingsDao() }

    single { DataStoreManager(androidContext(), get(named(Dispatcher.IO))) }

    single<AppStateRepository> {
        DataStoreAppStateRepository(get(), get(named(Scope.APPLICATION)), get(named(Dispatcher.IO)))
    }
    singleOf(::RoomAutoTunnelSettingsRepository) bind AutoTunnelSettingsRepository::class
    singleOf(::RoomDnsSettingsRepository) bind DnsSettingsRepository::class
    singleOf(::RoomLockdownSettingsRepository) bind LockdownSettingsRepository::class
    singleOf(::RoomMonitoringSettingsRepository) bind MonitoringSettingsRepository::class
    singleOf(::RoomFailoverSettingsRepository) bind FailoverSettingsRepository::class
    singleOf(::RoomProxySettingsRepository) bind ProxySettingsRepository::class
    singleOf(::RoomSettingsRepository) bind GeneralSettingRepository::class
    singleOf(::RoomDisplaySettingsRepository) bind DisplaySettingsRepository::class
    singleOf(::RoomNotificationSettingsRepository) bind NotificationSettingsRepository::class
    singleOf(::RoomSecuritySettingsRepository) bind SecuritySettingsRepository::class
    singleOf(::RoomIntegrationSettingsRepository) bind IntegrationSettingsRepository::class
    single<SettingsStore> {
        RoomSettingsStore(
            general = get(),
            display = get(),
            notifications = get(),
            security = get(),
            integrations = get(),
            monitoring = get(),
            dns = get(),
            lockdown = get(),
            autoTunnel = get(),
            proxy = get(),
            failover = get(),
            scope = get(named(Scope.APPLICATION)),
        )
    }
    singleOf(::RoomTunnelRepository) bind TunnelRepository::class
    singleOf(::RoomTunnelGroupRepository) bind TunnelGroupRepository::class
    single {
        DatabaseBackup(
            androidContext(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(named(Dispatcher.IO)),
        )
    }
    viewModelScope {
        scoped<InstalledPackageRepository> {
            InstalledAndroidPackageRepository(androidContext(), get(named(Dispatcher.IO)))
        } onClose { (it as? AutoCloseable)?.close() }
    }
}

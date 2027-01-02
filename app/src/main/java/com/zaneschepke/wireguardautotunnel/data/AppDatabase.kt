package com.zaneschepke.wireguardautotunnel.data

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.DeleteColumn
import androidx.room.RenameColumn
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase
import com.zaneschepke.wireguardautotunnel.data.dao.AutoTunnelSettingsDao
import com.zaneschepke.wireguardautotunnel.data.dao.DisplaySettingsDao
import com.zaneschepke.wireguardautotunnel.data.dao.DnsSettingsDao
import com.zaneschepke.wireguardautotunnel.data.dao.GeneralSettingsDao
import com.zaneschepke.wireguardautotunnel.data.dao.IntegrationSettingsDao
import com.zaneschepke.wireguardautotunnel.data.dao.LockdownSettingsDao
import com.zaneschepke.wireguardautotunnel.data.dao.MonitoringSettingsDao
import com.zaneschepke.wireguardautotunnel.data.dao.NotificationSettingsDao
import com.zaneschepke.wireguardautotunnel.data.dao.ProxySettingsDao
import com.zaneschepke.wireguardautotunnel.data.dao.SecuritySettingsDao
import com.zaneschepke.wireguardautotunnel.data.dao.TunnelConfigDao
import com.zaneschepke.wireguardautotunnel.data.dao.TunnelGroupDao
import com.zaneschepke.wireguardautotunnel.data.entity.AutoTunnelSettings
import com.zaneschepke.wireguardautotunnel.data.entity.DisplaySettings
import com.zaneschepke.wireguardautotunnel.data.entity.DnsSettings
import com.zaneschepke.wireguardautotunnel.data.entity.GeneralSettings
import com.zaneschepke.wireguardautotunnel.data.entity.IntegrationSettings
import com.zaneschepke.wireguardautotunnel.data.entity.LockdownSettings
import com.zaneschepke.wireguardautotunnel.data.entity.MonitoringSettings
import com.zaneschepke.wireguardautotunnel.data.entity.NotificationSettings
import com.zaneschepke.wireguardautotunnel.data.entity.ProxySettings
import com.zaneschepke.wireguardautotunnel.data.entity.SecuritySettings
import com.zaneschepke.wireguardautotunnel.data.entity.TunnelConfig
import com.zaneschepke.wireguardautotunnel.data.entity.TunnelGroup

@Database(
    entities =
        [
            TunnelConfig::class,
            TunnelGroup::class,
            ProxySettings::class,
            GeneralSettings::class,
            AutoTunnelSettings::class,
            MonitoringSettings::class,
            DnsSettings::class,
            LockdownSettings::class,
            DisplaySettings::class,
            NotificationSettings::class,
            SecuritySettings::class,
            IntegrationSettings::class,
        ],
    version = 53,
    autoMigrations =
        [
            AutoMigration(from = 1, to = 2),
            AutoMigration(from = 2, to = 3),
            AutoMigration(from = 3, to = 4),
            AutoMigration(from = 4, to = 5),
            AutoMigration(from = 5, to = 6),
            AutoMigration(from = 6, to = 7, spec = RemoveLegacySettingColumnsMigration::class),
            AutoMigration(7, 8),
            AutoMigration(8, 9),
            AutoMigration(9, 10),
            AutoMigration(from = 10, to = 11, spec = RemoveTunnelPauseMigration::class),
            AutoMigration(from = 11, to = 12),
            AutoMigration(from = 12, to = 13),
            AutoMigration(from = 13, to = 14),
            AutoMigration(from = 14, to = 15),
            AutoMigration(from = 15, to = 16),
            AutoMigration(from = 16, to = 17, spec = WifiDetectionMigration::class),
            AutoMigration(from = 17, to = 18),
            AutoMigration(from = 18, to = 19, spec = PingMigration::class),
            AutoMigration(from = 19, to = 20, spec = ProxyMigration::class),
            AutoMigration(from = 20, to = 21, spec = FixProxySettingsMigration::class),
            AutoMigration(from = 21, to = 22),
            AutoMigration(from = 22, to = 23),
            AutoMigration(from = 24, to = 25),
            AutoMigration(from = 26, to = 27, spec = GlobalsMigration::class),
            AutoMigration(from = 27, to = 28, spec = DonationMigration::class),
            AutoMigration(from = 29, to = 30, spec = SingleConfigMigration::class),
            AutoMigration(from = 30, to = 31),
            AutoMigration(from = 31, to = 32),
            AutoMigration(from = 32, to = 33),
            AutoMigration(from = 33, to = 34, spec = SeamlessRecoveryMigration::class),
            AutoMigration(from = 34, to = 35, spec = TunnelDnsMigration::class),
            AutoMigration(from = 35, to = 36),
            AutoMigration(from = 36, to = 37),
            AutoMigration(from = 37, to = 38),
            AutoMigration(from = 38, to = 39),
            AutoMigration(from = 39, to = 40),
            AutoMigration(from = 40, to = 41),
            AutoMigration(from = 41, to = 42),
            AutoMigration(from = 42, to = 43),
            AutoMigration(from = 43, to = 44),
            AutoMigration(from = 45, to = 46),
            AutoMigration(from = 46, to = 47),
            AutoMigration(from = 47, to = 48, spec = KillSwitchMigration::class),
            AutoMigration(from = 49, to = 50),
            AutoMigration(from = 50, to = 51, spec = ThemeSplitMigration::class),
            AutoMigration(from = 51, to = 52),
            AutoMigration(from = 52, to = 53),
        ],
    exportSchema = true,
)
@TypeConverters(DatabaseConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tunnelConfigDoa(): TunnelConfigDao

    abstract fun tunnelGroupDao(): TunnelGroupDao

    abstract fun proxySettingsDoa(): ProxySettingsDao

    abstract fun generalSettingsDao(): GeneralSettingsDao

    abstract fun autoTunnelSettingsDao(): AutoTunnelSettingsDao

    abstract fun monitoringSettingsDao(): MonitoringSettingsDao

    abstract fun lockdownSettingsDao(): LockdownSettingsDao

    abstract fun dnsSettingsDao(): DnsSettingsDao

    abstract fun displaySettingsDao(): DisplaySettingsDao

    abstract fun notificationSettingsDao(): NotificationSettingsDao

    abstract fun securitySettingsDao(): SecuritySettingsDao

    abstract fun integrationSettingsDao(): IntegrationSettingsDao
}

@DeleteColumn(tableName = "Settings", columnName = "default_tunnel")
@DeleteColumn(tableName = "Settings", columnName = "is_battery_saver_enabled")
class RemoveLegacySettingColumnsMigration : AutoMigrationSpec

@DeleteColumn(tableName = "Settings", columnName = "is_auto_tunnel_paused")
class RemoveTunnelPauseMigration : AutoMigrationSpec

@DeleteColumn(tableName = "Settings", columnName = "is_wifi_by_shell_enabled")
class WifiDetectionMigration : AutoMigrationSpec

@DeleteColumn.Entries(
    DeleteColumn(tableName = "TunnelConfig", columnName = "ping_interval"),
    DeleteColumn(tableName = "TunnelConfig", columnName = "ping_cooldown"),
    DeleteColumn(tableName = "Settings", columnName = "split_tunnel_apps"),
)
@RenameColumn.Entries(
    RenameColumn(
        tableName = "TunnelConfig",
        fromColumnName = "is_ping_enabled",
        toColumnName = "restart_on_ping_failure",
    ),
    RenameColumn(
        tableName = "TunnelConfig",
        fromColumnName = "ping_ip",
        toColumnName = "ping_target",
    ),
)
class PingMigration : AutoMigrationSpec

@DeleteColumn.Entries(
    DeleteColumn(tableName = "Settings", columnName = "is_amnezia_enabled"),
    DeleteColumn(tableName = "Settings", columnName = "is_vpn_kill_switch_enabled"),
    DeleteColumn(tableName = "Settings", columnName = "is_kernel_kill_switch_enabled"),
    DeleteColumn(tableName = "Settings", columnName = "is_kernel_enabled"),
)
class ProxyMigration : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        db.execSQL("INSERT INTO proxy_settings DEFAULT VALUES")
    }
}

class FixProxySettingsMigration : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        val cursor = db.query("SELECT COUNT(*) FROM proxy_settings")
        val count = if (cursor.moveToFirst()) cursor.getInt(0) else 0
        cursor.close()

        if (count == 0) {
            db.execSQL("INSERT INTO proxy_settings DEFAULT VALUES")
        }
    }
}

@RenameColumn.Entries(
    RenameColumn(
        tableName = "general_settings",
        fromColumnName = "is_tunnel_globals_enabled",
        toColumnName = "global_split_tunnel_enabled",
    ),
)
class GlobalsMigration : AutoMigrationSpec

@DeleteColumn(tableName = "general_settings", columnName = "custom_split_packages")
class DonationMigration : AutoMigrationSpec

@RenameColumn.Entries(
    RenameColumn(
        tableName = "tunnel_config",
        fromColumnName = "is_ipv4_preferred",
        toColumnName = "prefer_ipv6",
    ),
    RenameColumn(
        tableName = "tunnel_config",
        fromColumnName = "am_quick",
        toColumnName = "quick_config",
    ),
    RenameColumn(
        tableName = "tunnel_config",
        fromColumnName = "restart_on_ping_failure",
        toColumnName = "dynamic_dns",
    ),
)
@DeleteColumn.Entries(
    DeleteColumn(tableName = "tunnel_config", columnName = "wg_quick"),
    DeleteColumn(tableName = "tunnel_config", columnName = "ping_target"),
    DeleteColumn(tableName = "tunnel_config", columnName = "is_Active"),
    DeleteColumn(tableName = "monitoring_settings", columnName = "is_ping_enabled"),
    DeleteColumn(tableName = "monitoring_settings", columnName = "is_ping_monitoring_enabled"),
    DeleteColumn(tableName = "monitoring_settings", columnName = "tunnel_ping_interval_sec"),
    DeleteColumn(tableName = "monitoring_settings", columnName = "tunnel_ping_attempts"),
    DeleteColumn(tableName = "monitoring_settings", columnName = "tunnel_ping_timeout_sec"),
    DeleteColumn(tableName = "monitoring_settings", columnName = "show_detailed_ping_stats"),
    DeleteColumn(tableName = "auto_tunnel_settings", columnName = "debounce_delay_seconds"),
)
class SingleConfigMigration : AutoMigrationSpec {

    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            UPDATE tunnel_config
            SET prefer_ipv6 =
                CASE prefer_ipv6
                    WHEN 1 THEN 0
                    WHEN 0 THEN 1
                    ELSE 0
                END
        """,
        )

        db.execSQL(
            """
            UPDATE general_settings
            SET app_mode = CASE app_mode
                WHEN 3 THEN 0
                ELSE app_mode
            END
            """
                .trimIndent(),
        )
    }
}

@DeleteColumn.Entries(
    DeleteColumn(tableName = "general_settings", columnName = "seamless_roaming_enabled"),
    DeleteColumn(tableName = "tunnel_config", columnName = "ipv4_fallback"),
    DeleteColumn(tableName = "tunnel_config", columnName = "dynamic_dns"),
)
class SeamlessRecoveryMigration : AutoMigrationSpec

@RenameColumn.Entries(
    RenameColumn(
        tableName = "dns_settings",
        fromColumnName = "dns_protocol",
        toColumnName = "dns_bootstrap_protocol",
    ),
    RenameColumn(
        tableName = "dns_settings",
        fromColumnName = "dns_endpoint",
        toColumnName = "dns_bootstrap_endpoint",
    ),
    RenameColumn(
        tableName = "dns_settings",
        fromColumnName = "global_tunnel_dns_enabled",
        toColumnName = "global_tunnel_config_dns_enabled",
    ),
)
class TunnelDnsMigration : AutoMigrationSpec

// Lockdown was an app mode (2). It's now the kill switch, on top of VPN mode.
class KillSwitchMigration : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "INSERT INTO lockdown_settings (id) SELECT NULL " +
                "WHERE NOT EXISTS (SELECT 1 FROM lockdown_settings)",
        )
        db.execSQL(
            """
            UPDATE lockdown_settings SET enabled = 1
            WHERE EXISTS (SELECT 1 FROM general_settings WHERE app_mode = 2)
            """
                .trimIndent(),
        )
        db.execSQL("UPDATE general_settings SET app_mode = 0 WHERE app_mode = 2")
    }
}

/**
 * Splits the old single theme into light/dark mode, dark background and colors, keeping each user's
 * look. AMOLED's accent becomes a custom color, and AMOLED Dynamic keeps it too, since that's what
 * it fell back to before Android 12.
 */
class ThemeSplitMigration : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        // SQLite reads every SET expression from the row as it was, so theme is rewritten last
        db.execSQL(
            """
            UPDATE display_settings SET
                dark_background = CASE UPPER(theme)
                    WHEN 'DARKER' THEN 'DARKER'
                    WHEN 'AMOLED' THEN 'BLACK'
                    WHEN 'AMOLED_DYNAMIC' THEN 'BLACK'
                    ELSE 'DEFAULT' END,
                use_system_colors = CASE WHEN UPPER(theme) IN ('DYNAMIC', 'AMOLED_DYNAMIC')
                    THEN 1 ELSE 0 END,
                custom_seed_color = CASE WHEN UPPER(theme) IN ('AMOLED', 'AMOLED_DYNAMIC')
                    THEN $ELECTRIC_TEAL_ARGB ELSE NULL END,
                theme = CASE UPPER(theme)
                    WHEN 'LIGHT' THEN 'LIGHT'
                    WHEN 'DARK' THEN 'DARK'
                    WHEN 'DARKER' THEN 'DARK'
                    WHEN 'AMOLED' THEN 'DARK'
                    WHEN 'AMOLED_DYNAMIC' THEN 'DARK'
                    ELSE 'SYSTEM' END
            """
                .trimIndent(),
        )
    }

    private companion object {
        // 0xFF4DD0E1 as a signed ARGB int
        const val ELECTRIC_TEAL_ARGB = -11677471
    }
}

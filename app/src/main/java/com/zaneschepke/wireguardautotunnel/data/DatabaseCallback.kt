package com.zaneschepke.wireguardautotunnel.data

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import co.touchlab.kermit.Logger

private val log = Logger.withTag("DatabaseCallback")

class DatabaseCallback(private val databaseProvider: Lazy<AppDatabase>) : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        log.d { "Database created, inserting default rows" }
        db.execSQL("INSERT INTO proxy_settings DEFAULT VALUES")
        db.execSQL("INSERT INTO general_settings DEFAULT VALUES")
        db.execSQL("INSERT INTO display_settings DEFAULT VALUES")
        db.execSQL("INSERT INTO notification_settings DEFAULT VALUES")
        db.execSQL("INSERT INTO security_settings DEFAULT VALUES")
        // Always-on support is on for new installs only, the column default stays 0 for upgrades
        db.execSQL("INSERT INTO integration_settings (is_always_on_vpn_enabled) VALUES (1)")
        db.execSQL("INSERT INTO auto_tunnel_settings DEFAULT VALUES")
        db.execSQL("INSERT INTO monitoring_settings DEFAULT VALUES")
        db.execSQL("INSERT INTO dns_settings DEFAULT VALUES")
        db.execSQL("INSERT INTO lockdown_settings DEFAULT VALUES")
        db.execSQL("INSERT INTO failover_settings DEFAULT VALUES")
    }
}

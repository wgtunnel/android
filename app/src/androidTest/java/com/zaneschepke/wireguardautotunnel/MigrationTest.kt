package com.zaneschepke.wireguardautotunnel

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zaneschepke.wireguardautotunnel.data.AppDatabase
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val dbName = "migration-test"

    @get:Rule
    val helper: MigrationTestHelper =
        MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    @Throws(IOException::class)
    fun migrate6To7() {
        helper.createDatabase(dbName, 6).apply {
            // Database has schema version 1. Insert some data using SQL queries.
            // You can't use DAO classes because they expect the latest schema.
            // Prepare for the next version.
            close()
        }

        // Re-open the database with version 2 and provide
        // MIGRATION_1_2 as the migration process.
        helper.runMigrationsAndValidate(dbName, 7, true)
        // MigrationTestHelper automatically verifies the schema changes,
        // but you need to validate that the data was migrated properly.
    }

    private data class MigratedTheme(
        val theme: String,
        val darkBackground: String,
        val useSystemColors: Boolean,
        val seedColor: Int?,
    )

    /** Migrates a v50 database with [oldTheme], checking the tunnel survives */
    private fun migrateTheme(oldTheme: String): MigratedTheme {
        val name = "theme-$oldTheme"
        helper.createDatabase(name, 50).apply {
            execSQL("INSERT INTO display_settings (theme) VALUES ('$oldTheme')")
            execSQL("INSERT INTO tunnel_config (name) VALUES ('kept')")
            close()
        }
        val db = helper.runMigrationsAndValidate(name, 51, true)
        db.query("SELECT name FROM tunnel_config").use {
            assertTrue(it.moveToFirst())
            assertEquals("kept", it.getString(0))
        }
        return db.query(
                "SELECT theme, dark_background, use_system_colors, custom_seed_color FROM display_settings",
            )
            .use {
                assertTrue(it.moveToFirst())
                MigratedTheme(
                    theme = it.getString(0),
                    darkBackground = it.getString(1),
                    useSystemColors = it.getInt(2) == 1,
                    seedColor = if (it.isNull(3)) null else it.getInt(3),
                )
            }
            .also { db.close() }
    }

    @Test
    fun migrate50To51KeepsEachTheme() {
        val electricTeal = 0xFF4DD0E1.toInt()
        val expected =
            mapOf(
                "AUTOMATIC" to MigratedTheme("SYSTEM", "DEFAULT", false, null),
                "LIGHT" to MigratedTheme("LIGHT", "DEFAULT", false, null),
                "DARK" to MigratedTheme("DARK", "DEFAULT", false, null),
                "DARKER" to MigratedTheme("DARK", "DARKER", false, null),
                "AMOLED" to MigratedTheme("DARK", "BLACK", false, electricTeal),
                "DYNAMIC" to MigratedTheme("SYSTEM", "DEFAULT", true, null),
                "AMOLED_DYNAMIC" to MigratedTheme("DARK", "BLACK", true, electricTeal),
                // Older versions could store lowercase names
                "amoled" to MigratedTheme("DARK", "BLACK", false, electricTeal),
                // Anything unknown falls back to the default
                "SOMETHING_ELSE" to MigratedTheme("SYSTEM", "DEFAULT", false, null),
            )
        expected.forEach { [oldTheme, migrated] ->
            assertEquals("theme $oldTheme", migrated, migrateTheme(oldTheme))
        }
    }

    @Test
    fun migrate52To53KeepsAutoTunnelSettings() {
        val name = "home-dns"
        helper.createDatabase(name, 52).apply {
            execSQL(
                "INSERT INTO auto_tunnel_settings (is_tunnel_enabled, trusted_network_ssids, " +
                    "wifi_detection_method) VALUES (1, '[\"Home\"]', 3)",
            )
            close()
        }
        val db = helper.runMigrationsAndValidate(name, 53, true)
        db.query(
                "SELECT is_tunnel_enabled, trusted_network_ssids, wifi_detection_method, " +
                    "home_dns_hostname, home_dns_address FROM auto_tunnel_settings",
            )
            .use {
                assertTrue(it.moveToFirst())
                assertEquals(1, it.getInt(0))
                assertEquals("[\"Home\"]", it.getString(1))
                assertEquals(3, it.getInt(2))
                assertEquals("", it.getString(3))
                assertEquals("", it.getString(4))
            }
        db.close()
    }
}

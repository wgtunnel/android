package com.zaneschepke.wireguardautotunnel.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import co.touchlab.kermit.Logger
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val log = Logger.withTag("DataStoreManager")

class DataStoreManager(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher,
) {
    private val preferencesKey = "preferences"
    val Context.dataStore by preferencesDataStore(name = preferencesKey)
    val dataStore = context.dataStore

    companion object {
        val locationDisclosureShown = booleanPreferencesKey("LOCATION_DISCLOSURE_SHOWN")
        val batteryDisableShown = booleanPreferencesKey("BATTERY_OPTIMIZE_DISABLE_SHOWN")
        val notificationPermissionRequested =
            booleanPreferencesKey("NOTIFICATION_PERMISSION_REQUESTED")
        val shouldShowDonationSnackbar = booleanPreferencesKey("SHOW_DONATION_SNACK")
        val desktopPromptShown = booleanPreferencesKey("DESKTOP_PROMPT_SHOWN")
        val strictSplitDecided = booleanPreferencesKey("STRICT_SPLIT_DECIDED")
        val strictSplitNotice = stringPreferencesKey("STRICT_SPLIT_NOTICE")
        val lastActiveTunnelIds = stringPreferencesKey("LAST_ACTIVE_TUNNEL_IDS")
        val lastUsedTunnelIds = stringPreferencesKey("LAST_USED_TUNNEL_IDS")
    }

    suspend fun init() {
        withContext(ioDispatcher) {
            try {
                dataStore.data.first()
            } catch (e: IOException) {
                log.e(e) { e.message ?: "Error" }
            }
        }
    }

    suspend fun <T> saveToDataStore(key: Preferences.Key<T>, value: T) {
        withContext(ioDispatcher) {
            try {
                dataStore.edit { it[key] = value }
            } catch (e: IOException) {
                log.e(e) { e.message ?: "Error" }
            } catch (e: Exception) {
                log.e(e) { e.message ?: "Error" }
            }
        }
    }

    suspend fun <T> removeFromDataStore(key: Preferences.Key<T>) {
        withContext(ioDispatcher) {
            try {
                dataStore.edit { it.remove(key) }
            } catch (e: IOException) {
                log.e(e) { e.message ?: "Error" }
            } catch (e: Exception) {
                log.e(e) { e.message ?: "Error" }
            }
        }
    }

    fun <T> getFromStoreFlow(key: Preferences.Key<T>) = context.dataStore.data.map { it[key] }

    suspend fun <T> getFromStore(key: Preferences.Key<T>): T? {
        return withContext(ioDispatcher) {
            try {
                dataStore.data.map { it[key] }.first()
            } catch (e: IOException) {
                log.e(e) { e.message ?: "Error" }
                null
            }
        }
    }

    val preferencesFlow: Flow<Preferences?> = dataStore.data.flowOn(ioDispatcher)
}

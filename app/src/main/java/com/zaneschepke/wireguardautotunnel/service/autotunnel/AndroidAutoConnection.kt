package com.zaneschepke.wireguardautotunnel.service.autotunnel

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.core.net.toUri
import co.touchlab.kermit.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn

private val log = Logger.withTag("AndroidAutoConnection")

/**
 * Whether Android Auto is projecting to a head unit, wired or wireless. Reads the same state as
 * androidx.car.app.connection.CarConnection, without the library.
 */
object AndroidAutoConnection {
    private const val ACTION_UPDATED = "androidx.car.app.connection.action.CAR_CONNECTION_UPDATED"
    private const val COLUMN_STATE = "CarConnectionState"
    private const val TYPE_PROJECTION = 2
    private val uri = "content://androidx.car.app.connection".toUri()

    fun projecting(context: Context): Flow<Boolean> = callbackFlow {
        val appContext = context.applicationContext
        fun update() {
            trySend(isProjecting(appContext))
        }
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) = update()
            }
        val filter = IntentFilter(ACTION_UPDATED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            appContext.registerReceiver(receiver, filter)
        }
        update()
        awaitClose { appContext.unregisterReceiver(receiver) }
    }
        .conflate()
        .flowOn(Dispatchers.IO)
        .distinctUntilChanged()

    private fun isProjecting(context: Context): Boolean = runCatching {
        context.contentResolver.query(uri, arrayOf(COLUMN_STATE), null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use false
            val index = cursor.getColumnIndex(COLUMN_STATE)
            index >= 0 && cursor.getInt(index) == TYPE_PROJECTION
        } ?: false
    }
        .onFailure { log.w(it) { "Failed to read Android Auto connection state" } }
        .getOrDefault(false)
}

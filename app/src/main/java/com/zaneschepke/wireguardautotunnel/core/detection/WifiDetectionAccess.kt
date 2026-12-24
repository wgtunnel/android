package com.zaneschepke.wireguardautotunnel.core.detection

import android.content.pm.PackageManager
import co.touchlab.kermit.Logger
import com.wgtunnel.backend.shell.ShellExecutor
import com.zaneschepke.wireguardautotunnel.domain.state.ShizukuStatus
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

private val log = Logger.withTag("WifiDetectionAccess")

class WifiDetectionAccess(private val ioDispatcher: CoroutineDispatcher) {

    private val _shizuku = MutableStateFlow(checkShizuku())
    val shizuku: StateFlow<ShizukuStatus> = _shizuku.asStateFlow()

    // Only known once asked this run, as checking again could show the root prompt
    private val _rootGranted =
        MutableStateFlow(
            runCatching { ShellExecutor.hasPrivilegedAccess() }.getOrNull()?.takeIf { it },
        )
    val rootGranted: StateFlow<Boolean?> = _rootGranted.asStateFlow()

    init {
        runCatching {
            // Received also carries the current grant, so it covers starts and reconnects
            Shizuku.addBinderReceivedListenerSticky { update() }
            Shizuku.addBinderDeadListener { update() }
            Shizuku.addRequestPermissionResultListener { _, _ -> update() }
        }
            .onFailure { log.w(it) { "Failed to watch Shizuku" } }
    }

    /**
     * Shizuku pushes no revoke: its library caches a grant for the life of the process, so a revoke
     * is only seen on the next start
     */
    private fun update() {
        _shizuku.value = checkShizuku()
    }

    /** Asks Shizuku for access, returning whether it was granted */
    suspend fun requestShizuku(): Boolean {
        when (checkShizuku().also { _shizuku.value = it }) {
            ShizukuStatus.READY -> return true
            ShizukuStatus.NOT_RUNNING -> return false
            ShizukuStatus.NO_PERMISSION -> Unit
        }
        return suspendCancellableCoroutine { cont ->
            val listener =
                object : Shizuku.OnRequestPermissionResultListener {
                    override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                        if (requestCode != SHIZUKU_REQUEST_CODE) return
                        Shizuku.removeRequestPermissionResultListener(this)
                        if (cont.isActive) {
                            cont.resume(grantResult == PackageManager.PERMISSION_GRANTED)
                        }
                    }
                }
            cont.invokeOnCancellation { Shizuku.removeRequestPermissionResultListener(listener) }
            try {
                Shizuku.addRequestPermissionResultListener(listener)
                Shizuku.requestPermission(SHIZUKU_REQUEST_CODE)
            } catch (e: Exception) {
                log.e(e) { "Shizuku permission request failed" }
                Shizuku.removeRequestPermissionResultListener(listener)
                update()
                if (cont.isActive) cont.resume(false)
            }
        }
    }

    /** Shows the root prompt if root hasn't answered yet, returning whether it was granted */
    suspend fun requestRoot(): Boolean =
        withContext(ioDispatcher) { ShellExecutor.requestPrivilegedAccess() }
            .also { _rootGranted.value = it }

    private fun checkShizuku(): ShizukuStatus =
        try {
            when {
                !Shizuku.pingBinder() -> ShizukuStatus.NOT_RUNNING
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED ->
                    ShizukuStatus.READY
                else -> ShizukuStatus.NO_PERMISSION
            }
        } catch (_: Exception) {
            // Its binder can die between the ping and the check
            ShizukuStatus.NOT_RUNNING
        }

    private companion object {
        const val SHIZUKU_REQUEST_CODE = 123
    }
}

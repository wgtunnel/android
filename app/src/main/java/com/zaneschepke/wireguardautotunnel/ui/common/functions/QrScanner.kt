package com.zaneschepke.wireguardautotunnel.ui.common.functions

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import co.touchlab.kermit.Logger
import com.dokar.sonner.ToastType
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.util.StringValue
import io.github.g00fy2.quickie.QRResult
import io.github.g00fy2.quickie.ScanQRCode

private val log = Logger.withTag("QrScanner")

@Composable
fun rememberQrScanner(
    onScan: (String) -> Unit,
    onMessage: (StringValue, ToastType) -> Unit,
): () -> Unit {
    val currentOnScan by rememberUpdatedState(onScan)
    val currentOnMessage by rememberUpdatedState(onMessage)

    val scanLauncher =
        rememberLauncherForActivityResult(ScanQRCode()) { result ->
            when (result) {
                is QRResult.QRError -> log.e(result.exception) { "QR Code" }
                QRResult.QRMissingPermission ->
                    currentOnMessage(
                        StringValue.StringResource(R.string.camera_permission_required),
                        ToastType.Warning,
                    )
                is QRResult.QRSuccess ->
                    result.content.rawValue?.let(currentOnScan)
                        ?: currentOnMessage(
                            StringValue.StringResource(R.string.config_error),
                            ToastType.Error,
                        )
                QRResult.QRUserCanceled -> Unit
            }
        }

    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                scanLauncher.launch(null)
            } else {
                currentOnMessage(
                    StringValue.StringResource(R.string.camera_permission_required),
                    ToastType.Warning,
                )
            }
        }

    return { permissionLauncher.launch(Manifest.permission.CAMERA) }
}

package com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.settings.config.edit.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.wgtunnel.parser.crypto.Key
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.ui.common.dialog.InfoDialog

@Composable
fun RotateKeysButton(onRotate: (privateKey: String, publicKey: String) -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    if (confirm) {
        InfoDialog(
            onAttest = {
                confirm = false
                val privateKey = Key.generatePrivateKey()
                onRotate(privateKey.toBase64(), Key.generatePublicKey(privateKey).toBase64())
            },
            onDismiss = { confirm = false },
            title = stringResource(R.string.rotate_keys),
            body = { Text(stringResource(R.string.rotate_keys_confirm)) },
            confirmText = stringResource(R.string.rotate_keys),
        )
    }
    IconButton(onClick = { confirm = true }) {
        Icon(
            Icons.Rounded.Refresh,
            stringResource(R.string.rotate_keys),
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
}

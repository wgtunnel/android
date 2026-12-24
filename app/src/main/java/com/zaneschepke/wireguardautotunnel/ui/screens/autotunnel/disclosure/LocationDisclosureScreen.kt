package com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.disclosure

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.ui.LocalIsAndroidTV
import com.zaneschepke.wireguardautotunnel.ui.LocalNavController
import com.zaneschepke.wireguardautotunnel.ui.common.EmptyStateHeader
import com.zaneschepke.wireguardautotunnel.ui.common.button.EmptyStatePrimaryButton
import com.zaneschepke.wireguardautotunnel.ui.common.button.EmptyStateSecondaryButton
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route
import com.zaneschepke.wireguardautotunnel.util.Constants
import com.zaneschepke.wireguardautotunnel.util.extensions.openWebUrl

@Composable
fun LocationDisclosureScreen() {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val navController = LocalNavController.current
    val isTv = LocalIsAndroidTV.current
    val privacyPolicyUrl = stringResource(R.string.privacy_policy_url)

    // Android 10 TVs read Wi-Fi details without background location
    val needsBackground =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            !(Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && isTv)

    fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun done() {
        navController.pop()
    }

    val locationSettingsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            done()
        }

    // Permission alone reads nothing while location is off, so turn it on in the same flow
    fun finish() {
        val locationManager = context.getSystemService(LocationManager::class.java)
        if (locationManager != null && !LocationManagerCompat.isLocationEnabled(locationManager)) {
            runCatching {
                locationSettingsLauncher.launch(
                    Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS),
                )
            }
                .onFailure { done() }
        } else {
            done()
        }
    }

    // Android no longer prompts after repeated denials, only its settings can grant it then
    fun blocked(permission: String) =
        activity?.let { !ActivityCompat.shouldShowRequestPermissionRationale(it, permission) }
            ?: false

    val settingsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            finish()
        }

    fun openAppSettings() {
        settingsLauncher.launch(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            },
        )
    }

    val backgroundLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            when {
                ok -> finish()
                blocked(Constants.BACKGROUND_LOCATION_PERMISSION) -> openAppSettings()
                else -> done()
            }
        }

    fun requestBackground() {
        if (needsBackground && !granted(Constants.BACKGROUND_LOCATION_PERMISSION)) {
            // On Android 11+ this opens the system page with "Allow all the time"
            backgroundLauncher.launch(Constants.BACKGROUND_LOCATION_PERMISSION)
        } else {
            finish()
        }
    }

    val foregroundLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            result ->
            when {
                result[Manifest.permission.ACCESS_FINE_LOCATION] == true -> requestBackground()
                blocked(Manifest.permission.ACCESS_FINE_LOCATION) -> openAppSettings()
                else -> Unit
            }
        }

    fun onContinue() {
        if (!granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
            // Background can't be asked for until foreground is granted
            foregroundLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        } else {
            requestBackground()
        }
    }

    BoxWithConstraints {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier =
                Modifier.verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .fillMaxWidth()
                    .padding(horizontal = 40.dp, vertical = 24.dp),
        ) {
            EmptyStateHeader(
                icon = rememberVectorPainter(Icons.Outlined.LocationOn),
                title = stringResource(R.string.prominent_background_location_title),
                message = stringResource(R.string.prominent_background_location_message),
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Names the option to pick in Android's own wording, which changed across versions
            Text(
                text =
                    AnnotatedString.fromHtml(
                        stringResource(
                            when {
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                                    R.string.location_hint_precise_background
                                needsBackground -> R.string.location_hint_background
                                else -> R.string.location_hint_foreground
                            },
                        ),
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 320.dp),
            )

            Spacer(modifier = Modifier.height(24.dp))

            Column(modifier = Modifier.width(IntrinsicSize.Max)) {
                EmptyStatePrimaryButton(
                    icon = Icons.Outlined.LocationOn,
                    label = stringResource(R.string._continue),
                    onClick = { onContinue() },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(12.dp))

                EmptyStateSecondaryButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                    label = stringResource(R.string.skip),
                    onClick = { done() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            TextButton(
                onClick = {
                    // Back to the methods when they opened this
                    navController.backTo(Route.WifiDetectionMethod)
                },
            ) {
                Text(
                    stringResource(R.string.wifi_detection_use_other_method),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            TextButton(onClick = { context.openWebUrl(privacyPolicyUrl) }) {
                Icon(
                    Icons.Outlined.Policy,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Text(
                    stringResource(R.string.privacy_policy),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

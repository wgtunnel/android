package com.zaneschepke.wireguardautotunnel.service.widget

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import co.touchlab.kermit.Logger
import com.wgtunnel.backend.autotunnel.UnreachableAction
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.core.orchestration.TunnelBackendCoordinator
import com.zaneschepke.wireguardautotunnel.core.orchestration.TunnelCoordinator
import com.zaneschepke.wireguardautotunnel.di.Scope
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelMode
import com.zaneschepke.wireguardautotunnel.domain.repository.DisplaySettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.GeneralSettingRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.LockdownSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository
import com.zaneschepke.wireguardautotunnel.ui.common.dialog.InfoDialog
import com.zaneschepke.wireguardautotunnel.ui.theme.WireguardAutoTunnelTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject
import org.koin.core.qualifier.named

private val log = Logger.withTag("WidgetKillSwitchActivity")

/**
 * Toggles the kill switch from the widget.
 */
class WidgetKillSwitchActivity : ComponentActivity() {

    private val lockdownRepository: LockdownSettingsRepository by inject()
    private val generalSettingRepository: GeneralSettingRepository by inject()
    private val displaySettingsRepository: DisplaySettingsRepository by inject()
    private val tunnelRepository: TunnelRepository by inject()
    private val tunnelCoordinator: TunnelCoordinator by inject()
    private val tunnelBackendCoordinator: TunnelBackendCoordinator by inject()
    private val applicationScope: CoroutineScope by inject(named(Scope.APPLICATION))

    private val vpnPermission =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            awaitingPermission = false
            if (result.resultCode == RESULT_OK) apply(true) else finish()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Recreated after a rotation with the dialog already up
        if (savedInstanceState != null) {
            finish()
            return
        }
        lifecycleScope.launch {
            tunnelCoordinator.awaitReady()
            val enable = !lockdownRepository.getLockdownSettings().enabled
            val vpnMode = generalSettingRepository.getGeneralSettings().tunnelMode == TunnelMode.VPN
            val hasActiveTunnel = tunnelCoordinator.backendStatus.value.activeTunnels.isNotEmpty()
            val anyStopsWhenUnreachable =
                tunnelRepository.getAll().any { it.onUnreachable == UnreachableAction.Stop }
            // The same cases the app's switch asks about
            val warnings = buildList {
                if (hasActiveTunnel) add(R.string.kill_switch_toggle_leak)
                if (enable && vpnMode) add(R.string.kill_switch_limitations)
                if (enable && anyStopsWhenUnreachable) add(R.string.kill_switch_unreachable_stop)
            }
            if (warnings.isEmpty()) {
                confirm(enable)
                return@launch
            }
            val themeConfig = displaySettingsRepository.getDisplaySettings().themeConfig
            setContent {
                WireguardAutoTunnelTheme(config = themeConfig) {
                    InfoDialog(
                        onDismiss = { finish() },
                        onAttest = { confirm(enable) },
                        title =
                            stringResource(
                                if (enable) R.string.kill_switch_turn_on
                                else R.string.kill_switch_turn_off,
                            ),
                        body = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                warnings.forEach { Text(stringResource(it)) }
                            }
                        },
                        confirmText = stringResource(R.string._continue),
                    )
                }
            }
        }
    }

    private var awaitingPermission = false

    override fun onStop() {
        super.onStop()
        // Like noHistory, but kept open while the VPN permission dialog is up
        if (!isChangingConfigurations && !awaitingPermission) finish()
    }

    private fun confirm(enable: Boolean) {
        val permissionRequest = if (enable) VpnService.prepare(this) else null
        if (permissionRequest != null) {
            awaitingPermission = true
            vpnPermission.launch(permissionRequest)
            return
        }
        apply(enable)
    }

    private fun apply(enable: Boolean) {
        val appContext = applicationContext
        // Outlives this activity, which closes right away
        applicationScope.launch {
            tunnelBackendCoordinator.setKillSwitchEnabled(enable).onFailure {
                log.e(it) { "Failed to turn the kill switch ${if (enable) "on" else "off"}" }
                withContext(Dispatchers.Main) {
                    Toast.makeText(appContext, R.string.lockdown_apply_failed, Toast.LENGTH_LONG)
                        .show()
                }
            }
        }
        finish()
    }

    companion object {
        fun intent(context: Context): Intent =
            Intent(context, WidgetKillSwitchActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
    }
}

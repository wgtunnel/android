package com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.detection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zaneschepke.networkmonitor.PrivateDnsMode
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.domain.model.HomeDnsTarget
import com.zaneschepke.wireguardautotunnel.ui.LocalNavController
import com.zaneschepke.wireguardautotunnel.ui.common.banner.InfoNotice
import com.zaneschepke.wireguardautotunnel.ui.common.label.Status
import com.zaneschepke.wireguardautotunnel.ui.common.label.StatusLine
import com.zaneschepke.wireguardautotunnel.ui.common.text.DescriptionText
import com.zaneschepke.wireguardautotunnel.ui.common.textbox.ConfigurationTextBox
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.AutoTunnelScreenSideEffect
import com.zaneschepke.wireguardautotunnel.ui.state.HomeDnsTest
import com.zaneschepke.wireguardautotunnel.util.extensions.launchNetworkAndInternetSettings
import com.zaneschepke.wireguardautotunnel.viewmodel.AutoTunnelViewModel
import org.koin.androidx.compose.koinViewModel
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect

@Composable
fun HomeDnsScreen(viewModel: AutoTunnelViewModel = koinViewModel()) {
    val context = LocalContext.current
    val navController = LocalNavController.current
    val uiState by viewModel.collectAsState()
    val test by viewModel.homeDnsTest.collectAsStateWithLifecycle()

    viewModel.collectSideEffect {
        if (it == AutoTunnelScreenSideEffect.HOME_DNS_SAVED) navController.pop()
    }

    if (uiState.isLoading) return

    var hostname by rememberSaveable { mutableStateOf(uiState.autoTunnelSettings.homeDnsHostname) }
    var address by rememberSaveable { mutableStateOf(uiState.autoTunnelSettings.homeDnsAddress) }
    val target = HomeDnsTarget.of(hostname, address)

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier =
            Modifier.fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
    ) {
        InfoNotice(
            title = stringResource(R.string.home_dns_private_dns_title),
            message = stringResource(R.string.home_dns_private_dns_desc),
            actionLabel = stringResource(R.string.fix),
            onClick = { context.launchNetworkAndInternetSettings() },
            visible =
                uiState.connectivityState?.underlyingDnsInfo?.privateDnsMode ==
                    PrivateDnsMode.HOSTNAME,
        )

        DescriptionText(stringResource(R.string.home_dns_desc))

        ConfigurationTextBox(
            value = hostname,
            label = stringResource(R.string.home_dns_hostname),
            hint = "my-home.home.arpa",
            onValueChange = {
                hostname = it
                viewModel.clearHomeDnsTest()
            },
            isError = hostname.isNotBlank() && !HomeDnsTarget.isHostname(hostname),
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next,
                ),
            modifier = Modifier.fillMaxWidth(),
        )
        ConfigurationTextBox(
            value = address,
            label = stringResource(R.string.home_dns_address),
            hint = "192.168.1.10",
            onValueChange = {
                address = it
                viewModel.clearHomeDnsTest()
            },
            isError = address.isNotBlank() && !HomeDnsTarget.isAddress(address),
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                ),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = { target?.let(viewModel::testHomeDns) },
                enabled = target != null && test != HomeDnsTest.RUNNING,
            ) {
                Text(stringResource(R.string.home_dns_test))
            }
            Button(
                onClick = { target?.let(viewModel::saveHomeDns) },
                enabled = target != null,
            ) {
                Text(stringResource(R.string.home_dns_save))
            }
        }

        test?.let { StatusLine(it.asStatus()) }

        DescriptionText(stringResource(R.string.home_dns_note))
    }
}

@Composable
private fun HomeDnsTest.asStatus(): Status =
    when (this) {
        HomeDnsTest.RUNNING ->
            Status(stringResource(R.string.home_dns_test_running), Status.Tone.NEUTRAL)
        HomeDnsTest.HOME -> Status(stringResource(R.string.home_dns_test_home), Status.Tone.GOOD)
        HomeDnsTest.OTHER_ANSWER ->
            Status(stringResource(R.string.home_dns_test_other_answer), Status.Tone.ERROR)
        HomeDnsTest.NO_ANSWER ->
            Status(stringResource(R.string.home_dns_test_no_answer), Status.Tone.ERROR)
        HomeDnsTest.NO_WIFI ->
            Status(stringResource(R.string.home_dns_test_no_wifi), Status.Tone.NEUTRAL)
    }

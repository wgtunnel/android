package com.zaneschepke.wireguardautotunnel.ui.navigation.components

import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.ContentPasteGo
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.RemoveRedEye
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Reorder
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.ui.common.dropdown.AppDropdownMenu
import com.zaneschepke.wireguardautotunnel.ui.navigation.NavController
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.Addresses
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.Advanced
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.AndroidIntegrations
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.Appearance
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.AutoTunnel
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.Config
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.ConfigEdit
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.ConfigGlobal
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.Display
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.Dns
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.Donate
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.GlobalAmnezia
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.IPv6
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.Language
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.License
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.LocationDisclosure
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.Lock
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.LockdownSettings
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.Logs
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.Monitoring
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.MonitoringAndRecovery
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.Notifications
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.ProxySettings
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.Security
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.Settings
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.SplitTunnel
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.SplitTunnelGlobal
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.Support
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.TunnelGlobals
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.TunnelRecovery
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.TunnelSettings
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.Tunnels
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.WifiDetectionMethod
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route.WifiPreferences
import com.zaneschepke.wireguardautotunnel.ui.sideeffect.LocalSideEffect
import com.zaneschepke.wireguardautotunnel.ui.state.GlobalAppUiState
import com.zaneschepke.wireguardautotunnel.ui.state.NavbarState
import com.zaneschepke.wireguardautotunnel.viewmodel.SharedAppViewModel

@Composable
fun currentRouteAsNavbarState(
    globalState: GlobalAppUiState,
    sharedViewModel: SharedAppViewModel,
    route: Route?,
    navController: NavController,
): State<NavbarState> {
    val keyboardController = LocalSoftwareKeyboardController.current
    val resources = LocalResources.current

    return remember(route, globalState, resources) {
        derivedStateOf {
            when (route) {
                Appearance -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        showBottomItems = true,
                        topTitle = resources.getString(R.string.appearance),
                    )
                }
                AutoTunnel -> {
                    NavbarState(
                        showBottomItems = true,
                        topTitle = resources.getString(R.string.auto_tunnel),
                    )
                }
                Display -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        showBottomItems = true,
                        topTitle = resources.getString(R.string.display_theme),
                    )
                }
                Route.TunnelDetails -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        showBottomItems = true,
                        topTitle = resources.getString(R.string.tunnel_details),
                    )
                }
                Dns -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        showBottomItems = true,
                        topTitle = resources.getString(R.string.dns_settings),
                        topTrailing = {
                            IconButton(
                                onClick = {
                                    keyboardController?.hide()
                                    sharedViewModel.postSideEffect(LocalSideEffect.SaveChanges)
                                },
                            ) {
                                Icon(Icons.Rounded.Save, stringResource(R.string.save))
                            }
                        },
                    )
                }
                Language -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        showBottomItems = true,
                        topTitle = resources.getString(R.string.language),
                    )
                }
                Notifications -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        showBottomItems = true,
                        topTitle = resources.getString(R.string.notifications),
                    )
                }
                LockdownSettings -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        showBottomItems = true,
                        topTitle = resources.getString(R.string.lockdown_settings),
                        topTrailing = {
                            IconButton(
                                onClick = {
                                    keyboardController?.hide()
                                    sharedViewModel.postSideEffect(LocalSideEffect.SaveChanges)
                                },
                            ) {
                                Icon(Icons.Rounded.Save, stringResource(R.string.save))
                            }
                        },
                    )
                }
                License -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        showBottomItems = true,
                        topTitle = resources.getString(R.string.licenses),
                    )
                }
                LocationDisclosure -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        showBottomItems = true,
                    )
                }
                Lock -> {
                    NavbarState(showBottomItems = false)
                }
                Logs -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        showBottomItems = false,
                        topTitle = resources.getString(R.string.logs),
                        topTrailing = {
                            IconButton(
                                onClick = {
                                    sharedViewModel.postSideEffect(
                                        LocalSideEffect.Sheet.LoggerActions,
                                    )
                                },
                            ) {
                                Icon(Icons.Rounded.Menu, stringResource(R.string.quick_actions))
                            }
                        },
                    )
                }
                ProxySettings -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        showBottomItems = true,
                        topTitle = resources.getString(R.string.proxy_settings),
                        topTrailing = {
                            IconButton(
                                onClick = {
                                    keyboardController?.hide()
                                    sharedViewModel.postSideEffect(LocalSideEffect.SaveChanges)
                                },
                            ) {
                                Icon(Icons.Rounded.Save, stringResource(R.string.save))
                            }
                        },
                    )
                }
                Settings -> {
                    NavbarState(
                        showBottomItems = true,
                        topTitle = resources.getString(R.string.settings),
                    )
                }
                is ConfigEdit -> {
                    val tunnelName = globalState.tunnelNames[route.id]
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        showBottomItems = true,
                        topTitle = tunnelName ?: resources.getString(R.string.new_tunnel),
                        topTrailing = {
                            IconButton(
                                onClick = {
                                    keyboardController?.hide()
                                    sharedViewModel.postSideEffect(LocalSideEffect.SaveChanges)
                                },
                            ) {
                                Icon(Icons.Rounded.Save, stringResource(R.string.save))
                            }
                            IconButton(
                                onClick = {
                                    sharedViewModel.postSideEffect(LocalSideEffect.ShowSensitive)
                                },
                            ) {
                                Icon(
                                    Icons.Outlined.RemoveRedEye,
                                    stringResource(R.string.show_password),
                                )
                            }
                            val canUpdateKeys = route.id != null
                            val canCopy = globalState.tunnelNames.isNotEmpty()
                            if (canUpdateKeys || canCopy) {
                                var showOverflowMenu by remember { mutableStateOf(false) }
                                IconButton(onClick = { showOverflowMenu = true }) {
                                    Icon(
                                        Icons.Outlined.MoreVert,
                                        contentDescription = stringResource(R.string.more_options),
                                    )
                                }
                                AppDropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false },
                                ) {
                                    if (canUpdateKeys)
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.update_keys)) },
                                            leadingIcon = {
                                                Icon(Icons.Outlined.Key, contentDescription = null)
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                keyboardController?.hide()
                                                sharedViewModel.postSideEffect(
                                                    LocalSideEffect.Sheet.UpdateKeys,
                                                )
                                            },
                                        )
                                    if (canCopy)
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.copy_from)) },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Outlined.ContentPasteGo,
                                                    contentDescription = null,
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                sharedViewModel.postSideEffect(
                                                    LocalSideEffect.Modal.SelectTunnel,
                                                )
                                            },
                                        )
                                }
                            }
                        },
                    )
                }
                is ConfigGlobal,
                GlobalAmnezia -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        showBottomItems = true,
                        topTitle = resources.getString(R.string.amnezia_for_all_tunnels),
                        topTrailing = {
                            IconButton(
                                onClick = {
                                    keyboardController?.hide()
                                    sharedViewModel.postSideEffect(LocalSideEffect.SaveChanges)
                                },
                            ) {
                                Icon(Icons.Rounded.Save, stringResource(R.string.save))
                            }
                        },
                    )
                }
                is SplitTunnel,
                is SplitTunnelGlobal -> {
                    val tunnelName =
                        if (route is SplitTunnel) globalState.tunnelNames[route.id]
                        else resources.getString(R.string.splt_tunneling)
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        topTitle = tunnelName ?: "",
                        topTrailing = {
                            var showOverflowMenu by remember { mutableStateOf(false) }
                            val showSystemApps by
                                sharedViewModel.showSplitSystemApps.collectAsStateWithLifecycle()
                            val appListSize by
                                sharedViewModel.splitAppListSize.collectAsStateWithLifecycle()
                            Row {
                                IconButton(
                                    onClick = {
                                        sharedViewModel.postSideEffect(LocalSideEffect.SaveChanges)
                                    },
                                ) {
                                    Icon(Icons.Rounded.Save, stringResource(R.string.save))
                                }
                                IconButton(onClick = { showOverflowMenu = true }) {
                                    Icon(
                                        Icons.Outlined.MoreVert,
                                        contentDescription = stringResource(R.string.more_options),
                                    )
                                }
                                AppDropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.copy_from)) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Outlined.ContentPasteGo,
                                                contentDescription = null,
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            sharedViewModel.postSideEffect(
                                                LocalSideEffect.Modal.SelectTunnel,
                                            )
                                        },
                                    )
                                    // Only the include and exclude modes have an app list
                                    appListSize?.let { size ->
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.copy_app_list)) },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Outlined.ContentCopy,
                                                    contentDescription = null,
                                                )
                                            },
                                            enabled = size > 0,
                                            onClick = {
                                                showOverflowMenu = false
                                                sharedViewModel.postSideEffect(
                                                    LocalSideEffect.CopyToClipboard,
                                                )
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(stringResource(R.string.paste_app_list))
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Outlined.ContentPaste,
                                                    contentDescription = null,
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                sharedViewModel.postSideEffect(
                                                    LocalSideEffect.PasteFromClipboard,
                                                )
                                            },
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(
                                                    if (showSystemApps) R.string.hide_system_apps
                                                    else R.string.show_system_apps,
                                                ),
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                if (showSystemApps) Icons.Outlined.VisibilityOff
                                                else Icons.Outlined.Visibility,
                                                contentDescription = null,
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            sharedViewModel.setShowSplitSystemApps(!showSystemApps)
                                        },
                                    )
                                }
                            }
                        },
                        showBottomItems = true,
                    )
                }
                Support -> {
                    NavbarState(
                        topTitle = resources.getString(R.string.support),
                        showBottomItems = true,
                    )
                }
                AndroidIntegrations -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        topTitle = resources.getString(R.string.android_integrations),
                        showBottomItems = true,
                    )
                }
                is TunnelSettings -> {
                    val tunnelName = globalState.tunnelNames[route.id]
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        showBottomItems = true,
                        topTitle = tunnelName ?: "",
                    )
                }
                Tunnels -> {
                    val selecting = globalState.selectedTunnelCount > 0
                    NavbarState(
                        topLeading =
                            when {
                                globalState.isReorderMode -> {
                                    {
                                        TvBackButton {
                                            if (globalState.reorderScopeTitle != null) {
                                                sharedViewModel.exitReorderScope()
                                            } else {
                                                sharedViewModel.cancelReorder()
                                            }
                                        }
                                    }
                                }
                                selecting -> {
                                    {
                                        IconButton(
                                            onClick = sharedViewModel::clearSelectedTunnels,
                                        ) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                stringResource(R.string.cancel),
                                            )
                                        }
                                    }
                                }
                                else -> null
                            },
                        topTitle =
                            when {
                                globalState.isReorderMode &&
                                    globalState.reorderScopeTitle != null ->
                                    globalState.reorderScopeTitle
                                globalState.isReorderMode -> resources.getString(R.string.reorder)
                                selecting ->
                                    resources.getString(
                                        R.string.n_selected,
                                        globalState.selectedTunnelCount,
                                    )
                                else -> resources.getString(R.string.tunnels)
                            },
                        topTrailing = {
                            when {
                                globalState.isReorderMode ->
                                    Row {
                                        IconButton(onClick = sharedViewModel::saveReorder) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                stringResource(R.string.done),
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                sharedViewModel.postSideEffect(
                                                    LocalSideEffect.Sheet.ReorderActions,
                                                )
                                            },
                                        ) {
                                            Icon(
                                                Icons.Outlined.MoreVert,
                                                stringResource(R.string.more_options),
                                            )
                                        }
                                    }
                                selecting ->
                                    Row {
                                        if (globalState.canMoveToGroup) {
                                            IconButton(
                                                onClick = {
                                                    sharedViewModel.postSideEffect(
                                                        LocalSideEffect.Sheet.MoveToGroup,
                                                    )
                                                },
                                            ) {
                                                Icon(
                                                    Icons.Outlined.Folder,
                                                    stringResource(R.string.move_to_group),
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                sharedViewModel.postSideEffect(
                                                    LocalSideEffect.Sheet.SelectionActions,
                                                )
                                            },
                                        ) {
                                            Icon(
                                                Icons.Outlined.MoreVert,
                                                stringResource(R.string.more_options),
                                            )
                                        }
                                    }
                                else -> {
                                    var showOverflowMenu by remember { mutableStateOf(false) }
                                    val showTunnelMenu = globalState.tunnelNames.size > 1
                                    Row {
                                        IconButton(
                                            onClick = {
                                                sharedViewModel.postSideEffect(
                                                    LocalSideEffect.Sheet.ImportTunnels,
                                                )
                                            },
                                        ) {
                                            Icon(
                                                Icons.Rounded.Add,
                                                stringResource(R.string.add_tunnel),
                                            )
                                        }
                                        if (showTunnelMenu) {
                                            IconButton(onClick = { showOverflowMenu = true }) {
                                                Icon(
                                                    Icons.Outlined.MoreVert,
                                                    contentDescription =
                                                        stringResource(R.string.more_options),
                                                )
                                            }
                                            AppDropdownMenu(
                                                expanded = showOverflowMenu,
                                                onDismissRequest = { showOverflowMenu = false },
                                            ) {
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(stringResource(R.string.reorder))
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            Icons.Rounded.Reorder,
                                                            contentDescription = null,
                                                        )
                                                    },
                                                    onClick = {
                                                        showOverflowMenu = false
                                                        sharedViewModel.enterReorderMode()
                                                    },
                                                )
                                                if (!globalState.hasActiveTunnel) {
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                stringResource(
                                                                    R.string.ping_servers,
                                                                ),
                                                            )
                                                        },
                                                        leadingIcon = {
                                                            Icon(
                                                                Icons.Rounded.NetworkCheck,
                                                                contentDescription = null,
                                                            )
                                                        },
                                                        onClick = {
                                                            showOverflowMenu = false
                                                            sharedViewModel.pingTunnels()
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        showBottomItems = true,
                    )
                }
                WifiDetectionMethod -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        topTitle = resources.getString(R.string.wifi_detection_method),
                        showBottomItems = true,
                    )
                }
                Donate -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        topTitle = resources.getString(R.string.donate_title),
                        showBottomItems = true,
                    )
                }
                Addresses -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        topTitle = resources.getString(R.string.addresses),
                        showBottomItems = true,
                    )
                }
                is WifiPreferences -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        topTitle = resources.getString(R.string.wifi_settings),
                        showBottomItems = true,
                    )
                }
                is Route.TunnelPicker -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        topTitle = resources.getString(route.kind.titleRes),
                        showBottomItems = true,
                    )
                }
                is Route.WifiRules -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        topTitle =
                            globalState.tunnelNames[route.id]
                                ?: resources.getString(R.string.tunnel_mapping),
                        showBottomItems = true,
                    )
                }
                is Config -> {
                    val tunnelName = globalState.tunnelNames[route.id] ?: ""
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        topTrailing = {
                            var showOverflowMenu by remember { mutableStateOf(false) }
                            if (!route.live) {
                                IconButton(onClick = { navController.push(ConfigEdit(route.id)) }) {
                                    Icon(
                                        Icons.Outlined.Edit,
                                        contentDescription = stringResource(R.string.edit_tunnel),
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    sharedViewModel.postSideEffect(LocalSideEffect.ShowSensitive)
                                },
                            ) {
                                Icon(
                                    Icons.Outlined.RemoveRedEye,
                                    stringResource(R.string.toggle_sensitive_data_visibility),
                                )
                            }

                            if (!route.live) {
                                IconButton(onClick = { showOverflowMenu = true }) {
                                    Icon(
                                        Icons.Outlined.MoreVert,
                                        contentDescription = stringResource(R.string.more_options),
                                    )
                                }

                                AppDropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.show_qr)) },
                                        leadingIcon = { Icon(Icons.Default.QrCode, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            sharedViewModel.postSideEffect(LocalSideEffect.Modal.QR)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.copy)) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Outlined.ContentCopy,
                                                contentDescription = null,
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            sharedViewModel.postSideEffect(
                                                LocalSideEffect.CopyToClipboard,
                                            )
                                        },
                                    )
                                }
                            }
                        },
                        topTitle = tunnelName,
                        showBottomItems = true,
                    )
                }
                is IPv6 -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        topTitle = resources.getString(R.string.ipv6_settings),
                        showBottomItems = true,
                    )
                }
                is Route.Failover -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        topTitle = resources.getString(R.string.tunnel_fallback),
                        showBottomItems = true,
                    )
                }
                is TunnelGlobals -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        topTitle = resources.getString(R.string.tunnel_globals),
                        showBottomItems = true,
                    )
                }
                is Advanced -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        topTitle = resources.getString(R.string.advanced),
                        showBottomItems = true,
                    )
                }
                is Security -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        topTitle = resources.getString(R.string.security),
                        showBottomItems = true,
                    )
                }
                is Monitoring -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        topTitle = resources.getString(R.string.monitoring),
                        showBottomItems = true,
                    )
                }
                is TunnelRecovery,
                is MonitoringAndRecovery -> {
                    NavbarState(
                        topLeading = { TvBackButton { navController.pop() } },
                        topTitle =
                            resources.getString(
                                if (route is MonitoringAndRecovery) R.string.monitoring_and_recovery
                                else R.string.tunnel_recovery,
                            ),
                        showBottomItems = true,
                    )
                }
                null -> {
                    NavbarState()
                }
            }
        }
    }
}

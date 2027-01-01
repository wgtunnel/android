package com.zaneschepke.wireguardautotunnel

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.app.ActivityCompat
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import co.touchlab.kermit.Logger
import com.dokar.sonner.TextToastAction
import com.dokar.sonner.Toast
import com.dokar.sonner.ToastCloseButton
import com.dokar.sonner.ToastType
import com.dokar.sonner.Toaster
import com.dokar.sonner.rememberToasterState
import com.zaneschepke.networkmonitor.NetworkMonitor
import com.zaneschepke.wireguardautotunnel.core.lock.AppLockManager
import com.zaneschepke.wireguardautotunnel.core.lock.DeviceLock
import com.zaneschepke.wireguardautotunnel.core.orchestration.FileExportCoordinator
import com.zaneschepke.wireguardautotunnel.data.backup.BackupWriteResult
import com.zaneschepke.wireguardautotunnel.data.backup.DatabaseBackup
import com.zaneschepke.wireguardautotunnel.data.backup.RestoreResult
import com.zaneschepke.wireguardautotunnel.di.Scope
import com.zaneschepke.wireguardautotunnel.domain.enums.AppLockMethod
import com.zaneschepke.wireguardautotunnel.domain.enums.StrictSplitNotice
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelMode
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.domain.sideeffect.GlobalSideEffect
import com.zaneschepke.wireguardautotunnel.domain.sideeffect.NotificationPendingAction
import com.zaneschepke.wireguardautotunnel.notification.NotificationService
import com.zaneschepke.wireguardautotunnel.notification.NotificationService.Companion.EXTRA_AUTO_UPDATE
import com.zaneschepke.wireguardautotunnel.notification.NotificationService.Companion.EXTRA_OPEN_SUPPORT
import com.zaneschepke.wireguardautotunnel.notification.NotificationService.Companion.EXTRA_SHOW_UPDATE
import com.zaneschepke.wireguardautotunnel.notification.NotificationService.Companion.UPDATE_AVAILABLE_NOTIFICATION_ID
import com.zaneschepke.wireguardautotunnel.service.tile.TunnelTileRefresher
import com.zaneschepke.wireguardautotunnel.service.widget.TunnelWidgetRefresher
import com.zaneschepke.wireguardautotunnel.ui.LocalIsAndroidTV
import com.zaneschepke.wireguardautotunnel.ui.LocalNavController
import com.zaneschepke.wireguardautotunnel.ui.common.banner.AppAlertBanner
import com.zaneschepke.wireguardautotunnel.ui.common.dialog.InfoDialog
import com.zaneschepke.wireguardautotunnel.ui.common.dialog.LocalNetworkPermissionDialog
import com.zaneschepke.wireguardautotunnel.ui.common.dialog.VpnDeniedDialog
import com.zaneschepke.wireguardautotunnel.ui.common.sheet.StrictSplitNoticeSheet
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route
import com.zaneschepke.wireguardautotunnel.ui.navigation.SecureRoute
import com.zaneschepke.wireguardautotunnel.ui.navigation.Tab
import com.zaneschepke.wireguardautotunnel.ui.navigation.components.BottomNavbar
import com.zaneschepke.wireguardautotunnel.ui.navigation.components.DynamicTopAppBar
import com.zaneschepke.wireguardautotunnel.ui.navigation.components.currentRouteAsNavbarState
import com.zaneschepke.wireguardautotunnel.ui.navigation.functions.rememberNavController
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.AutoTunnelScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.detection.HomeDnsScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.detection.WifiDetectionMethodScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.disclosure.LocationDisclosureScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.wifi.WifiSettingsScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.wifi.rules.WifiRulesScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.pin.LocalAppLocked
import com.zaneschepke.wireguardautotunnel.ui.screens.pin.PinLockOverlay
import com.zaneschepke.wireguardautotunnel.ui.screens.pin.PinLockScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.settings.SettingsScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.settings.advanced.AdvancedScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.settings.amnezia.GlobalAmneziaScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.settings.appearance.AppearanceScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.settings.appearance.details.TunnelDetailsScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.settings.appearance.display.DisplayScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.settings.appearance.language.LanguageScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.settings.appearance.notifications.NotificationsScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.settings.dns.DnsSettingsScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.settings.integrations.AndroidIntegrationsScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.settings.lockdown.LockdownSettingsScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.settings.logs.LogsScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.settings.monitoring.MonitoringScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.settings.proxy.ProxySettingsScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.settings.security.SecurityScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.support.SupportScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.support.donate.DonateScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.support.donate.crypto.AddressesScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.support.license.LicenseScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.TunnelsScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.picker.TunnelPickerScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.settings.TunnelSettingsScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.settings.config.ConfigScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.settings.config.edit.ConfigEditScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.settings.failover.FailoverScreen
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.settings.ipv6.IPv6Screen
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.splittunnel.SplitTunnelScreen
import com.zaneschepke.wireguardautotunnel.ui.theme.AlertRed
import com.zaneschepke.wireguardautotunnel.ui.theme.Heart
import com.zaneschepke.wireguardautotunnel.ui.theme.OffWhite
import com.zaneschepke.wireguardautotunnel.ui.theme.SilverTree
import com.zaneschepke.wireguardautotunnel.ui.theme.Straw
import com.zaneschepke.wireguardautotunnel.ui.theme.WireguardAutoTunnelTheme
import com.zaneschepke.wireguardautotunnel.ui.theme.splashTheme
import com.zaneschepke.wireguardautotunnel.util.FileUtils
import com.zaneschepke.wireguardautotunnel.util.StringValue
import com.zaneschepke.wireguardautotunnel.util.extensions.installApk
import com.zaneschepke.wireguardautotunnel.util.extensions.isRunningOnTv
import com.zaneschepke.wireguardautotunnel.util.extensions.openWebUrl
import com.zaneschepke.wireguardautotunnel.util.permission.LocalNetworkPermissionHelper
import com.zaneschepke.wireguardautotunnel.util.permission.NotificationPermissionHelper
import com.zaneschepke.wireguardautotunnel.viewmodel.ConfigEditViewModel
import com.zaneschepke.wireguardautotunnel.viewmodel.SharedAppViewModel
import com.zaneschepke.wireguardautotunnel.viewmodel.SplitTunnelViewModel
import com.zaneschepke.wireguardautotunnel.viewmodel.TunnelViewModel
import kotlin.system.exitProcess
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.compose.koinViewModel
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.parametersOf
import org.koin.core.qualifier.named
import org.orbitmvi.orbit.compose.collectAsState

private val log = Logger.withTag("MainActivity")

class MainActivity : AppCompatActivity() {

    private val networkMonitor: NetworkMonitor by inject()
    private val fileExportCoordinator: FileExportCoordinator by inject()
    private val notificationService: NotificationService by inject()
    private val databaseBackup: DatabaseBackup by inject()
    private val appLockManager: AppLockManager by inject()

    val viewModel by viewModel<SharedAppViewModel>()
    private val applicationScope: CoroutineScope by inject(named(Scope.APPLICATION))

    private val createBackupLauncher =
        registerForActivityResult(
            ActivityResultContracts.CreateDocument(FileUtils.ZIP_FILE_MIME_TYPE),
        ) { uri ->
            val pending = takePendingBackup()
            if (uri == null) return@registerForActivityResult
            // Lost when the process died while the picker was open. Writing without it could
            // save an unencrypted backup the user asked to encrypt.
            if (pending == null) {
                lifecycleScope.launch { showBackupResult(BackupWriteResult.Failed) }
                return@registerForActivityResult
            }
            runBackup(uri, pending.password)
        }

    private val openBackupLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val pending = takePendingBackup()
            if (uri == null) return@registerForActivityResult
            if (pending == null) {
                lifecycleScope.launch { showRestoreResult(RestoreResult.Failed) }
                return@registerForActivityResult
            }
            restoreFromUri(uri, pending.password)
        }

    private fun runBackup(uri: Uri?, password: String?) {
        lifecycleScope.launch {
            showProgress(R.string.backup_in_progress)
            // In the application scope, so leaving the screen can't cut the backup short
            val result = applicationScope.async { databaseBackup.backupTo(uri, password) }.await()
            showBackupResult(result)
        }
    }

    private suspend fun showProgress(message: Int) {
        viewModel.postSideEffect(
            GlobalSideEffect.Snackbar(StringValue.StringResource(message), ToastType.Info),
        )
    }

    private val snackbarChannel = Channel<GlobalSideEffect.Snackbar>(Channel.UNLIMITED)
    private val supportDeepLinkChannel = Channel<Boolean>(Channel.BUFFERED)
    private val showUpdateChannel = Channel<Unit>(Channel.BUFFERED)
    private val pendingConfigImport = MutableStateFlow<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Before super.onCreate, as it swaps the splash theme for the app theme
        installSplashScreen().apply {
            setKeepOnScreenCondition { !viewModel.container.stateFlow.value.isAppLoaded }
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        super.onCreate(savedInstanceState)

        handleConfigFileIntent(intent)
        handleWgDeepLinkIntent(intent)

        setContent {
            val context = LocalContext.current
            val resources = LocalResources.current
            val isTv = isRunningOnTv()
            val uiState by viewModel.collectAsState()

            // Android 13+ shows this splash on the next launch, so it matches the theme settings
            LaunchedEffect(uiState.isAppLoaded, uiState.display.themeConfig) {
                if (uiState.isAppLoaded && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    splashScreen.setSplashScreenTheme(uiState.display.themeConfig.splashTheme())
                }
            }

            LaunchedEffect(uiState.isAppLoaded) {
                if (uiState.isAppLoaded) {
                    viewModel.syncLocale()
                }
            }

            val toaster = rememberToasterState()
            var showVpnPermissionDialog by remember { mutableStateOf(false) }
            var coldStartAutoUpdate by remember {
                mutableStateOf(intent?.getBooleanExtra(EXTRA_AUTO_UPDATE, false) == true)
            }
            var coldStartShowUpdate by remember {
                mutableStateOf(intent?.getBooleanExtra(EXTRA_SHOW_UPDATE, false) == true)
            }
            var vpnPermissionDenied by remember { mutableStateOf(false) }
            var requestingTunnelMode by remember {
                mutableStateOf<Pair<TunnelMode?, TunnelConfig?>>(Pair(null, null))
            }
            var requestingKillSwitch by remember { mutableStateOf(false) }
            var pendingNotificationAction by remember {
                mutableStateOf<NotificationPendingAction?>(null)
            }
            var showLocalNetworkRationale by remember { mutableStateOf(false) }
            var hasPromptedLocalNetwork by rememberSaveable { mutableStateOf(false) }

            var pendingExport by remember { mutableStateOf<GlobalSideEffect.ExportFile?>(null) }
            val requestPermissionLauncher =
                rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                    isGranted ->
                    val export = pendingExport
                    pendingExport = null
                    if (isGranted && export != null) {
                        lifecycleScope.launch { fileExportCoordinator.execute(export) }
                    }
                }

            fun startExport(export: GlobalSideEffect.ExportFile) {
                if (fileExportCoordinator.needsWritePermission(export.uri)) {
                    pendingExport = export
                    requestPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                } else {
                    lifecycleScope.launch { fileExportCoordinator.execute(export) }
                }
            }

            val localNetworkPermissionLauncher =
                rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                ) { isGranted ->
                    if (!isGranted && LocalNetworkPermissionHelper.shouldRequestPermission()) {
                        val canAskAgain =
                            ActivityCompat.shouldShowRequestPermissionRationale(
                                this,
                                Manifest.permission.ACCESS_LOCAL_NETWORK,
                            )

                        if (!canAskAgain) {
                            val intent =
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", packageName, null)
                                }
                            startActivity(intent)
                        } else {
                            toaster.show(
                                message =
                                    resources.getString(R.string.local_network_permission_denied),
                                type = ToastType.Warning,
                                duration = 6000.milliseconds,
                            )
                        }
                    }
                }

            LaunchedEffect(uiState.isAppLoaded) {
                if (
                    uiState.isAppLoaded &&
                        !hasPromptedLocalNetwork &&
                        LocalNetworkPermissionHelper.shouldRequestPermission() &&
                        !LocalNetworkPermissionHelper.isPermissionGranted(context)
                ) {
                    hasPromptedLocalNetwork = true
                    showLocalNetworkRationale = true
                }
            }

            val startingStack = buildList {
                add(Route.Tunnels)
                if (intent?.action == Intent.ACTION_APPLICATION_PREFERENCES) add(Route.Settings)
                if (
                    intent?.getBooleanExtra(EXTRA_OPEN_SUPPORT, false) == true ||
                        intent?.getBooleanExtra(EXTRA_SHOW_UPDATE, false) == true
                ) {
                    add(Route.Support)
                }
            }

            val backStack = rememberNavBackStack(*startingStack.toTypedArray())
            var previousRoute by remember { mutableStateOf<Route?>(null) }

            val navController =
                rememberNavController(
                    backStack,
                    onChange = { previousKey -> previousRoute = previousKey as? Route },
                    onExitApp = { finish() },
                )

            val vpnActivity =
                rememberLauncherForActivityResult(
                    ActivityResultContracts.StartActivityForResult(),
                    onResult = {
                        if (it.resultCode != RESULT_OK) {
                            showVpnPermissionDialog = true
                            vpnPermissionDenied = true
                        } else {
                            vpnPermissionDenied = false
                            showVpnPermissionDialog = false
                            val [appMode, config] = requestingTunnelMode
                            when {
                                requestingKillSwitch -> viewModel.setKillSwitchEnabled(true)
                                appMode == TunnelMode.VPN && config != null ->
                                    viewModel.startTunnel(config)
                            }
                        }
                        requestingTunnelMode = Pair(null, null)
                        requestingKillSwitch = false
                    },
                )

            val notificationPermissionLauncher =
                rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                    pendingNotificationAction?.let(::runNotificationPendingAction)
                    pendingNotificationAction = null
                }

            LaunchedEffect(uiState.isAppLoaded, coldStartAutoUpdate) {
                if (!uiState.isAppLoaded || !coldStartAutoUpdate) return@LaunchedEffect
                coldStartAutoUpdate = false
                notificationService.remove(UPDATE_AVAILABLE_NOTIFICATION_ID)
                viewModel.requestSupportAutoUpdate(startDownload = true)
            }

            LaunchedEffect(uiState.isAppLoaded, coldStartShowUpdate) {
                if (!uiState.isAppLoaded || !coldStartShowUpdate) return@LaunchedEffect
                coldStartShowUpdate = false
                // Kept across recreation otherwise, which would scroll again on rotation
                intent?.removeExtra(EXTRA_SHOW_UPDATE)
                viewModel.requestShowUpdateStatus()
            }

            LaunchedEffect(Unit) {
                showUpdateChannel.receiveAsFlow().collect {
                    if (previousRoute !is Route.Support) {
                        navController.push(Route.Support)
                    }
                    viewModel.requestShowUpdateStatus()
                }
            }

            LaunchedEffect(Unit) {
                for (autoUpdate in supportDeepLinkChannel) {
                    notificationService.remove(UPDATE_AVAILABLE_NOTIFICATION_ID)
                    if (previousRoute !is Route.Support) {
                        navController.push(Route.Support)
                    }
                    viewModel.requestSupportAutoUpdate(startDownload = autoUpdate)
                }
            }

            LaunchedEffect(Unit) {
                viewModel.globalSideEffect.collectLatest { sideEffect ->
                    when (sideEffect) {
                        GlobalSideEffect.PopBackStack -> navController.pop()
                        is GlobalSideEffect.RequestVpnPermission -> {
                            requestingTunnelMode =
                                Pair(sideEffect.requestingMode, sideEffect.config)
                            requestingKillSwitch = sideEffect.enableKillSwitch
                            vpnActivity.launch(VpnService.prepare(this@MainActivity))
                        }
                        is GlobalSideEffect.RequestNotificationPermission -> {
                            if (NotificationPermissionHelper.shouldRequestPermission()) {
                                pendingNotificationAction = sideEffect.pendingAction
                                notificationPermissionLauncher.launch(
                                    Manifest.permission.POST_NOTIFICATIONS,
                                )
                            } else {
                                runNotificationPendingAction(sideEffect.pendingAction)
                            }
                        }
                        is GlobalSideEffect.Snackbar -> snackbarChannel.send(sideEffect)
                        is GlobalSideEffect.LaunchUrl -> context.openWebUrl(sideEffect.url)
                        is GlobalSideEffect.InstallApk -> context.installApk(sideEffect.apk)
                        is GlobalSideEffect.ExportFile -> startExport(sideEffect)
                        GlobalSideEffect.CreateAppPin -> navController.push(Route.Lock)
                        GlobalSideEffect.PromptDeviceLock ->
                            DeviceLock.authenticate(this@MainActivity) { success ->
                                if (success) viewModel.authenticated()
                                else viewModel.cancelLockChange()
                            }
                    }
                }
            }

            if (!uiState.isAppLoaded) return@setContent

            // Refresh tiles on tunnel size changes to catch deletes and adds
            LaunchedEffect(uiState.tunnelNames.size) {
                TunnelTileRefresher.refresh(context)
                TunnelWidgetRefresher.refresh(context)
            }

            LaunchedEffect(Unit) {
                var currentToast: Toast? = null
                var lastShownTime = 0L

                for ((val message, val type, val durationMs) in snackbarChannel) {
                    val now = System.currentTimeMillis()
                    val timeSinceLastToast = now - lastShownTime

                    // If we have an active toast and hasn't shown for 2 seconds
                    if (currentToast != null && timeSinceLastToast < 2_000L) {
                        delay((2_000L - timeSinceLastToast).milliseconds)
                    }

                    // Dismiss current
                    currentToast?.let { toaster.dismiss(it) }

                    // Show new toast
                    currentToast =
                        toaster.show(
                            message = message.asString(context),
                            type = type,
                            duration = (durationMs ?: 4_000L).milliseconds,
                        )
                    lastShownTime = System.currentTimeMillis()
                }
            }

            val unlocked by appLockManager.unlocked.collectAsStateWithLifecycle()
            val lockMethod = uiState.appLock.activeMethod
            val showLock = lockMethod != null && !unlocked
            val isConfirmingPin = uiState.lockConfirmation?.method == AppLockMethod.PIN
            // Also covers the app while the PIN is asked for again to change app lock
            val showLockOverlay = showLock || isConfirmingPin

            // Keeps tunnels out of the recents screenshot and the app's reopen animation
            LaunchedEffect(lockMethod) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    setRecentsScreenshotEnabled(lockMethod == null)
                }
            }

            // Imports opened from outside the app wait until the PIN has been entered
            val pendingImportUri by pendingConfigImport.collectAsStateWithLifecycle()
            LaunchedEffect(pendingImportUri, showLock) {
                val uri = pendingImportUri ?: return@LaunchedEffect
                if (showLock) return@LaunchedEffect
                pendingConfigImport.value = null
                viewModel.importFromUri(uri)
            }

            CompositionLocalProvider(
                LocalIsAndroidTV provides isTv,
                LocalNavController provides navController,
                LocalAppLocked provides showLockOverlay,
            ) {
                WireguardAutoTunnelTheme(
                    config = uiState.display.themeConfig,
                    drawWindowBackground = true,
                ) {
                    VpnDeniedDialog(
                        showVpnPermissionDialog,
                        onDismiss = {
                            showVpnPermissionDialog = false
                            vpnPermissionDenied = false
                        },
                    )

                    if (showLocalNetworkRationale) {
                        LocalNetworkPermissionDialog(
                            onDismiss = {
                                showLocalNetworkRationale = false
                                toaster.show(
                                    message =
                                        resources.getString(
                                            R.string.local_network_permission_denied,
                                        ),
                                    type = ToastType.Warning,
                                    duration = 6000.milliseconds,
                                )
                            },
                            onAttest = {
                                showLocalNetworkRationale = false
                                if (LocalNetworkPermissionHelper.shouldRequestPermission()) {
                                    localNetworkPermissionLauncher.launch(
                                        Manifest.permission.ACCESS_LOCAL_NETWORK,
                                    )
                                }
                            },
                        )
                    }

                    val strictSplitNotice by
                        viewModel.strictSplitNotice.collectAsStateWithLifecycle()
                    strictSplitNotice
                        ?.takeUnless { showLockOverlay }
                        ?.let { notice ->
                            val openAdvanced = {
                                // Back from Advanced lands on Settings, as if opened from there
                                navController.popUpTo(Route.Settings)
                                navController.push(Route.Advanced)
                            }
                            when (notice) {
                                StrictSplitNotice.ENABLED ->
                                    StrictSplitNoticeSheet(
                                        notice = notice,
                                        onConfirm = viewModel::acknowledgeStrictSplitNotice,
                                        onSecondary = {
                                            viewModel.acknowledgeStrictSplitNotice()
                                            openAdvanced()
                                        },
                                        onDismiss = viewModel::acknowledgeStrictSplitNotice,
                                    )
                                StrictSplitNotice.SUGGESTED ->
                                    StrictSplitNoticeSheet(
                                        notice = notice,
                                        onConfirm = { viewModel.answerStrictSplitSuggestion(true) },
                                        onSecondary = {
                                            viewModel.answerStrictSplitSuggestion(false)
                                        },
                                        onDismiss = {
                                            viewModel.answerStrictSplitSuggestion(false)
                                        },
                                    )
                            }
                        }

                    uiState.pendingWgImportUrl
                        ?.takeUnless { showLockOverlay }
                        ?.let { url ->
                            val host = url.toUri().host ?: url
                            InfoDialog(
                                onDismiss = { viewModel.dismissWgImport() },
                                onAttest = { viewModel.importFromUrl(url) },
                                title = stringResource(R.string.add_from_url),
                                body = {
                                    Text(stringResource(R.string.wg_url_confirm_message, host))
                                },
                                confirmText = stringResource(R.string.okay),
                            )
                        }

                    LaunchedEffect(Unit) {
                        if (uiState.shouldShowDonationSnackbar && !uiState.alreadyDonated) {
                            viewModel.setShouldShowDonationSnackbar(false)
                            toaster.show(
                                message =
                                    resources.getString(R.string.donation_prompt_prefix) +
                                        " " +
                                        resources.getString(R.string.donation_prompt_link) +
                                        " " +
                                        resources.getString(R.string.donation_prompt_suffix),
                                type = ToastType.Normal,
                                duration = 30_000L.milliseconds,
                                action =
                                    TextToastAction(
                                        text = resources.getString(R.string.donate_title),
                                        onClick = { toastId ->
                                            toaster.dismiss(toastId)
                                            navController.push(Route.Donate)
                                        },
                                    ),
                            )
                        }
                    }

                    LaunchedEffect(Unit) {
                        if (!uiState.isDesktopPromptShown) {
                            viewModel.setDesktopPromptShown(true)
                            toaster.show(
                                message = resources.getString(R.string.desktop_prompt_message),
                                icon = Icons.Outlined.Celebration,
                                type = ToastType.Normal,
                                duration = 10_000L.milliseconds,
                            )
                        }
                    }

                    val isPinVisible by remember { derivedStateOf { showLockOverlay } }

                    val currentRoute by remember {
                        derivedStateOf { backStack.lastOrNull() as? Route }
                    }

                    LaunchedEffect(
                        uiState.isScreenRecordingProtectionEnabled,
                        uiState.display.showsSensitiveInfo,
                        currentRoute,
                        isPinVisible,
                    ) {
                        // The tunnel list only needs protecting while it shows server details
                        val isSecureRoute =
                            currentRoute is SecureRoute &&
                                (currentRoute !is Route.Tunnels ||
                                    uiState.display.showsSensitiveInfo)

                        val shouldProtect =
                            uiState.isScreenRecordingProtectionEnabled &&
                                (isSecureRoute || isPinVisible)

                        if (shouldProtect) {
                            window.setFlags(
                                WindowManager.LayoutParams.FLAG_SECURE,
                                WindowManager.LayoutParams.FLAG_SECURE,
                            )
                        } else {
                            delay(500L.milliseconds)
                            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                            awaitCancellation()
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        // Composed behind the lock so unlocking reveals a screen that is already
                        // laid
                        // out. While locked it is hidden from accessibility and cannot take focus.
                        Box(modifier = Modifier.fillMaxSize().lockedContent(showLockOverlay)) {
                            val currentTab by remember {
                                derivedStateOf { Tab.fromRoute(currentRoute ?: Route.Tunnels) }
                            }
                            val navState by
                                currentRouteAsNavbarState(
                                    uiState,
                                    viewModel,
                                    currentRoute,
                                    navController,
                                )

                            Box(modifier = Modifier.fillMaxSize()) {
                                if (uiState.killSwitchEnabled) {
                                    AppAlertBanner(
                                        stringResource(R.string.locked_down)
                                            .uppercase(LocalLocale.current.platformLocale),
                                        OffWhite,
                                        AlertRed,
                                        modifier = Modifier.fillMaxWidth().zIndex(2f),
                                    )
                                }
                                Scaffold(
                                    topBar = { DynamicTopAppBar(navState) },
                                    bottomBar = {
                                        if (navState.showBottomItems) {
                                            BottomNavbar(
                                                uiState.isAutoTunnelActive,
                                                currentTab,
                                                onTabSelected = { tab ->
                                                    navController.popUpTo(tab.startRoute)
                                                },
                                            )
                                        }
                                    },
                                ) { padding ->
                                    Column(
                                        modifier =
                                            Modifier.fillMaxSize()
                                                .background(MaterialTheme.colorScheme.surface)
                                                .padding(
                                                    top = padding.calculateTopPadding().plus(8.dp),
                                                    bottom = padding.calculateBottomPadding(),
                                                )
                                                .consumeWindowInsets(padding),
                                    ) {
                                        BackHandler(enabled = uiState.selectedTunnelCount > 0) {
                                            viewModel.clearSelectedTunnels()
                                        }
                                        NavDisplay(
                                            backStack = backStack,
                                            modifier = Modifier.fillMaxSize(),
                                            onBack = { navController.pop() },
                                            transitionSpec = {
                                                val initialIndex =
                                                    previousRoute?.let(Tab::fromRoute)?.index ?: 0
                                                val targetIndex =
                                                    currentRoute?.let(Tab::fromRoute)?.index ?: 0
                                                if (initialIndex != targetIndex) {
                                                    val dir =
                                                        if (targetIndex > initialIndex) 1 else -1
                                                    (slideInHorizontally { dir * it } +
                                                        fadeIn()) togetherWith
                                                        (slideOutHorizontally { dir * -it } +
                                                            fadeOut())
                                                } else {
                                                    (slideInHorizontally { it } +
                                                        fadeIn()) togetherWith
                                                        (slideOutHorizontally { -it } + fadeOut())
                                                }
                                            },
                                            popTransitionSpec = {
                                                (slideInHorizontally { -it } +
                                                    fadeIn()) togetherWith
                                                    (slideOutHorizontally { it } + fadeOut())
                                            },
                                            predictivePopTransitionSpec = {
                                                (slideInHorizontally { -it } +
                                                    fadeIn()) togetherWith
                                                    (slideOutHorizontally { it } + fadeOut())
                                            },
                                            entryDecorators =
                                                listOf(
                                                    rememberSaveableStateHolderNavEntryDecorator(),
                                                    rememberViewModelStoreNavEntryDecorator(),
                                                ),
                                            entryProvider =
                                                entryProvider {
                                                    entry<Route.Lock> { PinLockScreen() }
                                                    entry<Route.Tunnels> { TunnelsScreen() }
                                                    entry<Route.TunnelSettings> { key ->
                                                        val viewModel: TunnelViewModel =
                                                            koinViewModel(
                                                                parameters = {
                                                                    parametersOf(key.id)
                                                                },
                                                            )
                                                        TunnelSettingsScreen(viewModel)
                                                    }
                                                    entry<Route.Config> { (val id, val live) ->
                                                        val viewModel: TunnelViewModel =
                                                            koinViewModel(
                                                                parameters = {
                                                                    parametersOf(id)
                                                                },
                                                            )
                                                        ConfigScreen(viewModel, live)
                                                    }
                                                    entry<Route.SplitTunnel> { key ->
                                                        val viewModel: SplitTunnelViewModel =
                                                            koinViewModel(
                                                                parameters = {
                                                                    parametersOf(key.id)
                                                                },
                                                            )
                                                        SplitTunnelScreen(viewModel)
                                                    }
                                                    entry<Route.ConfigEdit> { key ->
                                                        val viewModel: ConfigEditViewModel =
                                                            koinViewModel(
                                                                parameters = {
                                                                    parametersOf(key.id)
                                                                },
                                                            )
                                                        ConfigEditScreen(viewModel)
                                                    }
                                                    entry<Route.LocationDisclosure> {
                                                        LocationDisclosureScreen()
                                                    }
                                                    entry<Route.AutoTunnel> { AutoTunnelScreen() }
                                                    entry<Route.WifiPreferences> {
                                                        WifiSettingsScreen()
                                                    }
                                                    entry<Route.WifiDetectionMethod> {
                                                        WifiDetectionMethodScreen()
                                                    }
                                                    entry<Route.HomeDns> { HomeDnsScreen() }
                                                    entry<Route.Settings> { SettingsScreen() }
                                                    entry<Route.AndroidIntegrations> {
                                                        AndroidIntegrationsScreen()
                                                    }
                                                    entry<Route.Dns> { DnsSettingsScreen() }
                                                    entry<Route.ConfigGlobal> {
                                                        GlobalAmneziaScreen()
                                                    }
                                                    entry<Route.GlobalAmnezia> {
                                                        GlobalAmneziaScreen()
                                                    }
                                                    entry<Route.SplitTunnelGlobal> { key ->
                                                        val viewModel: SplitTunnelViewModel =
                                                            koinViewModel(
                                                                parameters = {
                                                                    parametersOf(key.id)
                                                                },
                                                            )
                                                        SplitTunnelScreen(viewModel)
                                                    }
                                                    entry<Route.IPv6> { key ->
                                                        val viewModel: TunnelViewModel =
                                                            koinViewModel(
                                                                parameters = {
                                                                    parametersOf(key.id)
                                                                },
                                                            )
                                                        IPv6Screen(viewModel)
                                                    }
                                                    entry<Route.TunnelPicker> { (val kind, val id)
                                                        ->
                                                        TunnelPickerScreen(kind, id)
                                                    }
                                                    entry<Route.Failover> { key ->
                                                        val viewModel: TunnelViewModel =
                                                            koinViewModel(
                                                                parameters = {
                                                                    parametersOf(key.id)
                                                                },
                                                            )
                                                        FailoverScreen(viewModel)
                                                    }
                                                    entry<Route.LockdownSettings> {
                                                        LockdownSettingsScreen()
                                                    }
                                                    entry<Route.ProxySettings> {
                                                        ProxySettingsScreen()
                                                    }
                                                    entry<Route.Appearance> { AppearanceScreen() }
                                                    entry<Route.Language> { LanguageScreen() }
                                                    entry<Route.Display> { DisplayScreen() }
                                                    entry<Route.TunnelDetails> {
                                                        TunnelDetailsScreen()
                                                    }
                                                    entry<Route.Notifications> {
                                                        NotificationsScreen()
                                                    }
                                                    entry<Route.Logs> { LogsScreen() }
                                                    entry<Route.Support> { SupportScreen() }
                                                    entry<Route.License> { LicenseScreen() }
                                                    entry<Route.Donate> { DonateScreen() }
                                                    entry<Route.Addresses> { AddressesScreen() }
                                                    entry<Route.WifiRules> { key ->
                                                        WifiRulesScreen(key.id)
                                                    }
                                                    entry<Route.TunnelGlobals> { AdvancedScreen() }
                                                    entry<Route.Advanced> { AdvancedScreen() }
                                                    entry<Route.Security> { SecurityScreen() }
                                                    entry<Route.Monitoring> { MonitoringScreen() }
                                                    entry<Route.TunnelRecovery> {
                                                        MonitoringScreen()
                                                    }
                                                    entry<Route.MonitoringAndRecovery> {
                                                        MonitoringScreen()
                                                    }
                                                },
                                        )
                                    }
                                }
                                // Toasts draw in their own window above the lock, so they wait for
                                // unlock
                                if (!showLockOverlay) {
                                    Toaster(
                                        state = toaster,
                                        maxVisibleToasts = 1,
                                        alignment = Alignment.BottomCenter,
                                        offset = IntOffset(0, -220),
                                        richColors = true,
                                        background = {
                                            SolidColor(MaterialTheme.colorScheme.surface)
                                        },
                                        elevation = 1.dp,
                                        shadowAmbientColor =
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                        shadowSpotColor =
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                                        border = {
                                            BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.outlineVariant,
                                            )
                                        },
                                        actionSlot = { toast ->
                                            (toast.action as? TextToastAction)?.let { action ->
                                                TextButton(
                                                    onClick = { action.onClick(toast) },
                                                    colors =
                                                        ButtonDefaults.textButtonColors(
                                                            contentColor =
                                                                MaterialTheme.colorScheme.primary,
                                                        ),
                                                    modifier = Modifier.fillMaxWidth(.25f),
                                                    contentPadding =
                                                        PaddingValues(horizontal = 12.dp),
                                                ) {
                                                    Text(
                                                        text = action.text,
                                                        fontWeight = FontWeight.Medium,
                                                        softWrap = true,
                                                        maxLines = 5,
                                                    )
                                                }
                                            }
                                        },
                                        iconSlot = { toast ->
                                            val [icon, color] =
                                                (toast.icon as? ImageVector)?.let {
                                                    it to MaterialTheme.colorScheme.primary
                                                }
                                                    ?: when (toast.type) {
                                                        ToastType.Success ->
                                                            Icons.Outlined.CheckCircleOutline to
                                                                SilverTree
                                                        ToastType.Error ->
                                                            Icons.Outlined.ErrorOutline to AlertRed
                                                        ToastType.Warning ->
                                                            Icons.Outlined.WarningAmber to Straw
                                                        ToastType.Info ->
                                                            Icons.Outlined.Info to
                                                                MaterialTheme.colorScheme.onSurface
                                                        ToastType.Normal ->
                                                            Icons.Outlined.FavoriteBorder to Heart
                                                    }
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = color,
                                                modifier = Modifier.padding(end = 12.dp),
                                            )
                                        },
                                        contentColor = { MaterialTheme.colorScheme.onSurface },
                                        shape = { RoundedCornerShape(16.dp) },
                                        closeButton = { toast ->
                                            ToastCloseButton(
                                                onClick = { toaster.dismiss(toast) },
                                                modifier = Modifier.align(Alignment.TopEnd),
                                                offset = DpOffset(8.dp, (-8).dp),
                                            )
                                        },
                                    )
                                }
                            }
                        }

                        val lockAlpha = remember { Animatable(if (showLockOverlay) 1f else 0f) }
                        LaunchedEffect(showLockOverlay) {
                            if (showLockOverlay) lockAlpha.snapTo(1f)
                            else lockAlpha.animateTo(0f, tween(durationMillis = LOCK_FADE_OUT_MS))
                        }
                        // Kept while fading out, after the lock method is already cleared
                        var overlayMethod by remember { mutableStateOf(AppLockMethod.PIN) }
                        if (showLockOverlay) {
                            overlayMethod =
                                if (isConfirmingPin) AppLockMethod.PIN
                                else lockMethod ?: AppLockMethod.PIN
                        }
                        if (showLockOverlay || lockAlpha.value > 0f) {
                            Box(
                                modifier =
                                    Modifier.fillMaxSize().graphicsLayer {
                                        alpha = if (showLockOverlay) 1f else lockAlpha.value
                                    },
                            ) {
                                PinLockOverlay(
                                    active = showLockOverlay,
                                    method = overlayMethod,
                                    backKey = backStack.size,
                                ) {
                                    if (isConfirmingPin) viewModel.cancelLockChange() else finish()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun runNotificationPendingAction(action: NotificationPendingAction) {
        when (action) {
            is NotificationPendingAction.StartTunnel -> viewModel.startTunnel(action.config)
            NotificationPendingAction.ToggleAutoTunnel -> viewModel.toggleAutoTunnel()
        }
    }

    private fun handleWgDeepLinkIntent(intent: Intent) {
        if (intent.action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return
            if (uri.scheme == "wg") {
                val httpsUrl = uri.toString().replaceFirst("wg://", "https://")
                viewModel.promptWgImport(httpsUrl)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Before the first frame back, rather than after the foreground event reaches the lock
        appLockManager.relockIfExpired()
    }

    override fun onResume() {
        super.onResume()
        networkMonitor.checkPermissionsAndUpdateState()
    }

    fun beginBackup(password: String?) {
        if (isRunningOnTv()) {
            runBackup(uri = null, password)
        } else {
            pendingBackup = PendingBackup(password)
            createBackupLauncher.launch(databaseBackup.newBackupFileName())
        }
    }

    fun beginRestore(password: String?) {
        pendingBackup = PendingBackup(password)
        openBackupLauncher.launch(
            arrayOf(
                FileUtils.ZIP_FILE_MIME_TYPE,
                FileUtils.OCTET_STREAM_MIME_TYPE,
                "application/vnd.sqlite3",
                FileUtils.ALL_FILE_TYPES,
            ),
        )
    }

    fun restoreFromUri(uri: Uri, password: String?) {
        lifecycleScope.launch {
            showProgress(R.string.restore_in_progress)
            val result = applicationScope.async { databaseBackup.restore(uri, password) }.await()
            finishRestore(result)
        }
    }

    private suspend fun finishRestore(result: RestoreResult) {
        if (result == RestoreResult.Success) {
            restartProcess()
        } else {
            showRestoreResult(result)
        }
    }

    private suspend fun showBackupResult(result: BackupWriteResult) {
        (val first, val second) =
            when (result) {
                BackupWriteResult.Success ->
                    StringValue.StringResource(R.string.backup_success) to ToastType.Success

                is BackupWriteResult.SavedToDownloads ->
                    StringValue.StringResource(R.string.backup_saved_downloads, result.fileName) to
                        ToastType.Success

                BackupWriteResult.Failed ->
                    StringValue.StringResource(R.string.backup_failed) to ToastType.Error
            }
        viewModel.postSideEffect(GlobalSideEffect.Snackbar(first, second))
    }

    private suspend fun showRestoreResult(result: RestoreResult) {
        val message =
            when (result) {
                RestoreResult.WrongPassword -> R.string.restore_failed_wrong_password
                RestoreResult.InvalidFile -> R.string.restore_failed_invalid_file
                RestoreResult.NewerVersion -> R.string.restore_failed_newer_version
                RestoreResult.WrongPlatform -> R.string.restore_failed_wrong_platform
                RestoreResult.PasswordRequired -> R.string.restore_failed_password_required
                RestoreResult.Failed,
                RestoreResult.Success -> R.string.restore_failed
            }
        viewModel.postSideEffect(
            GlobalSideEffect.Snackbar(
                StringValue.StringResource(message),
                ToastType.Error,
            ),
        )
    }

    private fun restartProcess() {
        val intent =
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
        startActivity(intent)
        finishAffinity()
        exitProcess(0)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleConfigFileIntent(intent)
        handleWgDeepLinkIntent(intent)
        enqueueSupportDeepLink(intent)
    }

    private fun enqueueSupportDeepLink(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_SHOW_UPDATE, false) == true) {
            intent.removeExtra(EXTRA_SHOW_UPDATE)
            showUpdateChannel.trySend(Unit)
        }
        if (intent?.getBooleanExtra(EXTRA_OPEN_SUPPORT, false) != true) return
        val autoUpdate = intent.getBooleanExtra(EXTRA_AUTO_UPDATE, false)
        intent.removeExtra(EXTRA_OPEN_SUPPORT)
        intent.removeExtra(EXTRA_AUTO_UPDATE)
        supportDeepLinkChannel.trySend(autoUpdate)
    }

    private fun handleConfigFileIntent(intent: Intent?) {
        intent ?: return
        when (intent.action) {
            Intent.ACTION_VIEW,
            Intent.ACTION_EDIT,
            Intent.ACTION_SEND -> {
                val uri: Uri = intent.data ?: return
                val name = uri.lastPathSegment?.lowercase() ?: return
                if (
                    !name.endsWith(FileUtils.CONF_FILE_EXTENSION) &&
                        !name.endsWith(FileUtils.ZIP_FILE_EXTENSION)
                ) {
                    log.d { "Ignoring non-config URI in handleIncomingIntent: $uri" }
                    return
                }
                pendingConfigImport.value = uri
            }
        }
    }
}

private const val LOCK_FADE_OUT_MS = 220

private fun Modifier.lockedContent(locked: Boolean): Modifier =
    this.then(if (locked) Modifier.clearAndSetSemantics {} else Modifier)
        .focusProperties { onEnter = { if (locked) cancelFocusChange() } }
        .focusGroup()

/** The backup password while the file picker is open. Outlives the activity, not the process. */
private class PendingBackup(val password: String?)

private var pendingBackup: PendingBackup? = null

private fun takePendingBackup(): PendingBackup? = pendingBackup.also { pendingBackup = null }

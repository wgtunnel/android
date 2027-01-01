package com.zaneschepke.networkmonitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.SupplicantState
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import android.system.OsConstants
import co.touchlab.kermit.Logger
import com.zaneschepke.networkmonitor.AndroidNetworkMonitor.WifiDetectionMethod.DEFAULT
import com.zaneschepke.networkmonitor.AndroidNetworkMonitor.WifiDetectionMethod.DNS
import com.zaneschepke.networkmonitor.AndroidNetworkMonitor.WifiDetectionMethod.LEGACY
import com.zaneschepke.networkmonitor.AndroidNetworkMonitor.WifiDetectionMethod.ROOT
import com.zaneschepke.networkmonitor.AndroidNetworkMonitor.WifiDetectionMethod.SHIZUKU
import com.zaneschepke.networkmonitor.model.LinkPropertiesSnapshot
import com.zaneschepke.networkmonitor.shizuku.ShizukuShell
import com.zaneschepke.networkmonitor.util.EXTRA_ACTIVE_LOCAL_ONLY_IFACES
import com.zaneschepke.networkmonitor.util.EXTRA_ACTIVE_TETHER_IFACES
import com.zaneschepke.networkmonitor.util.TETHER_STATE_CHANGED_ACTION
import com.zaneschepke.networkmonitor.util.WifiSecurityType
import com.zaneschepke.networkmonitor.util.getLegacySecurityType
import com.zaneschepke.networkmonitor.util.getWifiSecurityType
import com.zaneschepke.networkmonitor.util.getWifiSsidAndBssid
import com.zaneschepke.networkmonitor.util.hasRequiredLocationPermissions
import com.zaneschepke.networkmonitor.util.isAirplaneModeOn
import com.zaneschepke.networkmonitor.util.isLocationServicesEnabled
import com.zaneschepke.networkmonitor.util.looksLikeServedOrLocalEthernet
import com.zaneschepke.networkmonitor.util.looksLikeServedOrLocalWifi
import com.zaneschepke.networkmonitor.util.readWifiInfo
import java.net.Inet6Address
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private val log = Logger.withTag("AndroidNetworkMonitor")

class AndroidNetworkMonitor(
    private val appContext: Context,
    private val configurationListener: ConfigurationListener,
    private val applicationScope: CoroutineScope,
) : NetworkMonitor {

    interface ConfigurationListener {
        val detectionMethod: Flow<WifiDetectionMethod>

        /** Report a Wi-Fi Android routes around for lack of internet as mobile data. */
        val wifiWithoutInternetAsMobile: Flow<Boolean>

        // maybe this shouldn't just be a string result
        suspend fun runRootShellCommand(cmd: String): String?
    }

    companion object {
        const val LOCATION_SERVICES_FILTER: String = "android.location.PROVIDERS_CHANGED"
        const val ANDROID_UNKNOWN_SSID: String = "<unknown ssid>"
        const val ANDROID_UNKNOWN_BSSID: String = "02:00:00:00:00:00"
        const val WIFI_INFO_SHELL_COMMAND = "cmd wifi status"
        const val SHELL_COMMAND_TIMEOUT_MS = 2_000L

        // Wi-Fi addresses start tentative, and Android sends no update when only
        // the flags change, so the address would look tentative for the whole connection
        private const val IPV6_RELOG_MS = 30_000L
        private const val ASSOCIATION_LOG_MS = 60_000L

        private val UNUSABLE_ADDRESS_FLAGS =
            OsConstants.IFA_F_DEPRECATED or OsConstants.IFA_F_DADFAILED
    }

    enum class WifiDetectionMethod(val value: Int) {
        DEFAULT(0),
        LEGACY(1),
        ROOT(2),
        SHIZUKU(3),

        // Never reads the SSID or BSSID, nor anything else Android counts as a location access
        DNS(4);

        companion object {
            fun fromValue(value: Int): WifiDetectionMethod =
                entries.find { it.value == value } ?: DEFAULT
        }

        fun needsLocationPermissions(): Boolean {
            return this == DEFAULT || this == LEGACY
        }
    }

    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager?
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager?
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager?

    private val permissionsChangedFlow = MutableStateFlow(false)

    private val airplaneModeState = MutableStateFlow(appContext.isAirplaneModeOn())
    private val activeCellularNetworks =
        MutableStateFlow<Map<Network, NetworkCapabilities>>(emptyMap())

    private val needsUnderlyingWifiFallback: Boolean = run {
        val manufacturer = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()

        val problematic =
            setOf(
                // Vivo family
                "vivo",
                "iqoo",
                // OPPO family
                "oppo",
                "realme",
                "oneplus",
                // Xiaomi family
                "xiaomi",
                "redmi",
                "poco",
                "blackshark",
                // Honor
                "honor",
                // Samsung
                "samsung",
            )

        (manufacturer in problematic || brand in problematic).also {
            log.i { "Underlying Wi-Fi fallback for VPN callbacks: $it ($manufacturer/$brand)" }
        }
    }

    private val locationServicesFlow: Flow<Unit> = callbackFlow {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    if (intent.action == LOCATION_SERVICES_FILTER) {
                        val enabled = locationManager?.isLocationServicesEnabled() ?: false
                        log.i { "Location services changed: $enabled" }

                        if (
                            connectivityStateFlow.replayCache
                                .firstOrNull()
                                ?.locationServicesEnabled != enabled
                        ) {
                            log.i { "Location services changed, restarting flows" }
                            permissionsChangedFlow.update { !permissionsChangedFlow.value }
                        }
                    }
                }
            }

        val flags =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Context.RECEIVER_EXPORTED
            } else 0

        appContext.registerReceiver(receiver, IntentFilter(LOCATION_SERVICES_FILTER), flags)
        awaitClose { appContext.unregisterReceiver(receiver) }
    }

    private fun invalidateRadiosExceptEthernet() {
        lastKnownActiveNetwork.update { current ->
            current as? ActiveNetwork.Ethernet ?: ActiveNetwork.Disconnected()
        }
    }

    private val airplaneModeReceiverFlow: Flow<Boolean> = callbackFlow {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    if (intent.action == Intent.ACTION_AIRPLANE_MODE_CHANGED) {
                        val isOn = intent.getBooleanExtra("state", false)
                        log.i { "Airplane mode changed: $isOn" }
                        if (isOn) {
                            activeCellularNetworks.value = emptyMap()
                            invalidateRadiosExceptEthernet()
                        }
                        airplaneModeState.update { isOn }
                    }
                }
            }

        val flags =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Context.RECEIVER_EXPORTED
            } else 0

        appContext.registerReceiver(
            receiver,
            IntentFilter(Intent.ACTION_AIRPLANE_MODE_CHANGED),
            flags,
        )
        awaitClose { appContext.unregisterReceiver(receiver) }
    }

    init {
        applicationScope.launch { locationServicesFlow.collect() }
        applicationScope.launch { airplaneModeReceiverFlow.collect() }

        // Set initial airplane mode state
        airplaneModeState.update { appContext.isAirplaneModeOn() }
    }

    // tracking to prevent races that occur when VPN is first activated and to prevent redundant
    // location queries in all detection modes
    private val lastKnownActiveNetwork =
        MutableStateFlow<ActiveNetwork>(ActiveNetwork.Disconnected())

    private data class WifiDetails(
        val ssid: String,
        val bssid: String,
        // Set when the details came from a WifiInfo read, so the security type needs no second read
        val securityType: WifiSecurityType? = null,
    )

    /** Which path picked the active network, for the state log. */
    private enum class NetworkSource {
        ETHERNET_CALLBACK,
        WIFI_CALLBACK,
        DEFAULT_WIFI,
        DEFAULT_ETHERNET,
        OEM_FALLBACK,
        CELLULAR,
        CACHED,
        WIFI_SCAN,
        NONE,
    }

    private fun parseWifiStatusOutput(output: String): WifiDetails {
        val ssidRegex = Regex("""(?i)connected to\s*"([^"]+)"""")
        val bssidRegex = Regex("""(?i)BSSID:\s*([a-fA-F0-9:]{17})""")

        val ssidMatch = ssidRegex.find(output)
        val bssidMatch = bssidRegex.find(output)

        val ssid =
            ssidMatch
                ?.groupValues
                ?.get(1)
                // Removes all whitespaces and newlines
                ?.trim { it.isWhitespace() || it == '\\' }
                ?.ifBlank { ANDROID_UNKNOWN_SSID } ?: ANDROID_UNKNOWN_SSID

        val bssid =
            bssidMatch
                ?.groupValues
                ?.get(1)
                ?.trim { it.isWhitespace() || it == '\\' }
                ?.ifBlank { ANDROID_UNKNOWN_BSSID } ?: ANDROID_UNKNOWN_BSSID

        return WifiDetails(ssid, bssid.uppercase())
    }

    private val privateDnsFlow: Flow<PrivateDnsSettings> = callbackFlow {
        val contentResolver = appContext.contentResolver

        val modeUri = Settings.Global.getUriFor("private_dns_mode")
        val specifierUri = Settings.Global.getUriFor("private_dns_specifier")

        val observer =
            object : ContentObserver(null) {
                override fun onChange(selfChange: Boolean) {
                    trySend(getCurrentPrivateDnsSettings())
                }
            }

        contentResolver.registerContentObserver(modeUri, false, observer)
        contentResolver.registerContentObserver(specifierUri, false, observer)

        // initial value
        trySend(getCurrentPrivateDnsSettings())

        awaitClose { contentResolver.unregisterContentObserver(observer) }
    }

    private data class PrivateDnsSettings(val mode: PrivateDnsMode, val hostname: String?)

    private fun getCurrentPrivateDnsSettings(): PrivateDnsSettings {
        val mode = appContext.privateDnsMode()

        val hostname =
            Settings.Global.getString(appContext.contentResolver, "private_dns_specifier")

        return PrivateDnsSettings(mode, hostname)
    }

    private fun getDnsServers(network: Network?): List<String> {
        if (network == null) return emptyList()
        val linkProperties = connectivityManager?.getLinkProperties(network) ?: return emptyList()
        return linkProperties.dnsServers.mapNotNull { it.hostAddress }
    }

    // Null when there is nothing to read, which is not the same as a network without IPv6
    fun hasIpv6Support(network: Network?, activeNetwork: ActiveNetwork): Boolean? {
        if (network == null || activeNetwork is ActiveNetwork.Disconnected) return null

        val lp = connectivityManager?.getLinkProperties(network) ?: return null

        // A usable global address, ULA only networks cannot reach a public AAAA
        val hasGlobalIpv6 =
            lp.linkAddresses.any {
                val addr = it.address
                addr is Inet6Address &&
                    !addr.isLinkLocalAddress &&
                    !addr.isLoopbackAddress &&
                    !addr.isMulticastAddress &&
                    !addr.isSiteLocalAddress &&
                    !addr.isUniqueLocal() &&
                    it.flags and UNUSABLE_ADDRESS_FLAGS == 0
            }

        // A missing gateway is stored as "::", so check the destination family instead
        val hasIpv6DefaultRoute =
            lp.routes.any { route ->
                route.isDefaultRoute && route.destination.address is Inet6Address
            }

        // NAT64 networks always have both, the prefix alone adds nothing
        val hasIpv6 = hasGlobalIpv6 && hasIpv6DefaultRoute
        logIpv6Reading(lp, hasIpv6, hasIpv6DefaultRoute)
        return hasIpv6
    }

    @Volatile private var lastIpv6Reading: String? = null
    @Volatile private var lastIpv6LogAt = 0L
    @Volatile private var lastStateLog: String? = null
    // Set with each computed state, for logging the published one
    @Volatile private var stateSource = NetworkSource.NONE
    @Volatile private var stateDetection = DEFAULT
    // Location permission when the network callbacks last registered, see
    // checkPermissionsAndUpdateState
    @Volatile private var registeredLocationPermission: Boolean? = null
    // Wi-Fi association checks read WifiInfo, which Android counts as a location access
    private val associationChecks = AtomicLong()
    @Volatile private var associatedWifi: Network? = null
    @Volatile private var lastAssociationLogAt = 0L

    // Kinds and flags only, users share these logs
    private fun logIpv6Reading(lp: LinkProperties, hasIpv6: Boolean, hasDefaultRoute: Boolean) {
        val addresses =
            lp.linkAddresses
                .filter { it.address is Inet6Address }
                .joinToString { la ->
                    val addr = la.address as Inet6Address
                    val kind =
                        when {
                            addr.isLinkLocalAddress -> "link-local"
                            addr.isUniqueLocal() || addr.isSiteLocalAddress -> "local"
                            else -> "global"
                        }
                    "$kind flags=0x${la.flags.toString(16)}"
                }
        val v6Routes = lp.routes.count { it.destination.address is Inet6Address }
        val nat64 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && lp.nat64Prefix != null
        val reading =
            "${lp.interfaceName}: ipv6=$hasIpv6 defaultRoute=$hasDefaultRoute " +
                "v6Routes=$v6Routes nat64=$nat64 addresses=[$addresses]"
        val now = SystemClock.elapsedRealtime()
        if (reading == lastIpv6Reading && now - lastIpv6LogAt < IPV6_RELOG_MS) return
        lastIpv6Reading = reading
        lastIpv6LogAt = now
        log.i { "IPv6 reading $reading" }
    }

    private fun Inet6Address.isUniqueLocal(): Boolean = (address[0].toInt() and 0xfe) == 0xfc

    @OptIn(ExperimentalCoroutinesApi::class)
    private val defaultNetworkFlow: Flow<TransportEvent> =
        combine(configurationListener.detectionMethod, permissionsChangedFlow) { detectionMethod, _
                ->
                detectionMethod
            }
            .flatMapLatest { detectionMethod ->
                callbackFlow {
                    val defaultNetworkCallback =
                        if (
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                detectionMethod == DEFAULT &&
                                appContext.hasRequiredLocationPermissions()
                        ) {
                            object :
                                ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                                override fun onAvailable(network: Network) {
                                    log.i { "Default onAvailable: $network" }
                                }

                                override fun onLost(network: Network) {
                                    trySend(TransportEvent.Lost(network))
                                }

                                override fun onCapabilitiesChanged(
                                    network: Network,
                                    caps: NetworkCapabilities,
                                ) {
                                    trySend(TransportEvent.CapabilitiesChanged(network, caps))
                                }
                            }
                        } else {
                            object : ConnectivityManager.NetworkCallback() {
                                override fun onAvailable(network: Network) {
                                    log.i { "Default onAvailable: $network" }
                                }

                                override fun onLost(network: Network) {
                                    trySend(TransportEvent.Lost(network))
                                }

                                override fun onCapabilitiesChanged(
                                    network: Network,
                                    caps: NetworkCapabilities,
                                ) {
                                    trySend(TransportEvent.CapabilitiesChanged(network, caps))
                                }
                            }
                        }
                    connectivityManager?.registerDefaultNetworkCallback(defaultNetworkCallback)
                    registeredLocationPermission = appContext.hasRequiredLocationPermissions()

                    trySend(
                        TransportEvent.Permissions(
                            Permissions(
                                locationManager?.isLocationServicesEnabled() ?: false,
                                appContext.hasRequiredLocationPermissions(),
                            ),
                        ),
                    )

                    awaitClose {
                        connectivityManager?.unregisterNetworkCallback(defaultNetworkCallback)
                    }
                }
            }

    @OptIn(ExperimentalCoroutinesApi::class)
    // Keyed on airplaneModeState in addition to detectionMethod: an airplane-mode transition
    // tears down and re-registers the Wi-Fi network callback below, and Android evaluates all
    // currently-matching networks immediately on a fresh registerNetworkCallback
    private val wifiFlow: Flow<TransportEvent> =
        combine(configurationListener.detectionMethod, permissionsChangedFlow, airplaneModeState) {
                detectionMethod,
                _,
                _ ->
                detectionMethod
            }
            .flatMapLatest { detectionMethod -> createWifiNetworkCallbackFlow(detectionMethod) }
            // combine() emits nothing until every flow has. Associated to a local-only Wi-Fi
            // (like wireless Android Auto), the callback flow may never emit, so we seed once here.
            .onStart { emit(TransportEvent.Unknown) }

    private fun createWifiNetworkCallbackFlow(
        detectionMethod: WifiDetectionMethod,
    ): Flow<TransportEvent> = callbackFlow {
        // Caps are retained so a later link property update can re-emit them. Emitting
        // LinkPropertiesChanged on its own replaces the capabilities event, and the selector
        // then treats the client network as gone.
        val reportedClientWifi = mutableMapOf<Network, NetworkCapabilities>()

        val onAvailable: (Network) -> Unit = { network ->
            // ignore onAvailable has it doesn't contain detailed network information in
            // capabilities
            log.i { "WiFi onAvailable: $network" }
        }
        val onLost: (Network) -> Unit = { network ->
            if (associatedWifi == network) associatedWifi = null
            val wasClient = synchronized(reportedClientWifi) { reportedClientWifi.remove(network) }
            if (wasClient == null) {
                log.i { "Ignoring lost served/local Wi-Fi $network" }
            } else {
                log.i { "WiFi onLost: $network" }
                if (airplaneModeState.value) invalidateRadiosExceptEthernet()
                trySend(TransportEvent.Lost(network))
            }
        }
        val onCapabilitiesChanged: (Network, NetworkCapabilities) -> Unit = { network, caps ->
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                if (isServedOrLocalWifi(network, caps)) {
                    val wasClient =
                        synchronized(reportedClientWifi) { reportedClientWifi.remove(network) }
                    log.i {
                        "Ignoring served/local Wi-Fi $network internet=${caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)} wasClient=${wasClient != null} caps=${caps}"
                    }
                    if (wasClient != null) trySend(TransportEvent.Lost(network))
                } else {
                    val snapshot = NetworkCapabilities(caps)
                    synchronized(reportedClientWifi) { reportedClientWifi[network] = snapshot }
                    trySend(TransportEvent.CapabilitiesChanged(network, snapshot))
                }
            }
        }

        val onLinkPropertiesChanged: (Network, LinkProperties) -> Unit = { network, _ ->
            val caps = synchronized(reportedClientWifi) { reportedClientWifi[network] }
            if (caps != null) {
                // VPN on and airplane mode transitions update routes and DNS on the
                // underlay. Refresh link properties without dropping the capabilities event.
                trySend(TransportEvent.CapabilitiesChanged(network, caps))
            }
        }

        val wifiCallback =
            if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    detectionMethod == DEFAULT &&
                    appContext.hasRequiredLocationPermissions()
            ) {
                object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                    override fun onAvailable(network: Network) = onAvailable(network)

                    override fun onLost(network: Network) = onLost(network)

                    override fun onCapabilitiesChanged(
                        network: Network,
                        caps: NetworkCapabilities,
                    ) = onCapabilitiesChanged(network, caps)

                    override fun onLinkPropertiesChanged(
                        network: Network,
                        linkProperties: LinkProperties,
                    ) = onLinkPropertiesChanged(network, linkProperties)
                }
            } else {
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) = onAvailable(network)

                    override fun onLost(network: Network) = onLost(network)

                    override fun onCapabilitiesChanged(
                        network: Network,
                        caps: NetworkCapabilities,
                    ) = onCapabilitiesChanged(network, caps)

                    override fun onLinkPropertiesChanged(
                        network: Network,
                        linkProperties: LinkProperties,
                    ) = onLinkPropertiesChanged(network, linkProperties)
                }
            }

        val request =
            NetworkRequest.Builder()
                .apply { addTransportType(NetworkCapabilities.TRANSPORT_WIFI) }
                .build()

        connectivityManager?.registerNetworkCallback(request, wifiCallback)

        // Airplane-mode changes re-register this callback. We dp not emit Unknown first as that
        // replaces a live client network until Android fires the new callbacks, and the
        // selector publishes a disconnect so we seed from the current client network instead, and
        // emit Unknown only when there is nothing to keep.
        if (synchronized(reportedClientWifi) { reportedClientWifi.isEmpty() }) {
            val seeded = findUnderlyingWifi(detectionMethod)
            if (seeded != null) {
                val [network, caps] = seeded
                val snapshot = NetworkCapabilities(caps)
                synchronized(reportedClientWifi) { reportedClientWifi[network] = snapshot }
                trySend(TransportEvent.CapabilitiesChanged(network, snapshot))
            } else if (
                wifiManager?.isWifiEnabled != true ||
                    // The association check is a location access, and a callback corrects this
                    detectionMethod == DNS ||
                    !isWifiClientAssociated()
            ) {
                // Radio is down. Emit immediately so a re-register cannot keep a stale client.
                // If the client is still associated, wait for the callback instead of publishing
                // Unknown over a network that is still there.
                trySend(TransportEvent.Unknown)
            }
        }

        awaitClose {
            runCatching { connectivityManager?.unregisterNetworkCallback(wifiCallback) }
                .onFailure { log.e(it) { "Error unregistering WiFi network callback" } }
        }
    }

    private val cellularFlow: Flow<TransportEvent> = callbackFlow {
        val onAvailable: (Network) -> Unit = { network ->
            log.i { "Cellular onAvailable: $network" }
            val caps = connectivityManager?.getNetworkCapabilities(network)
            if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                activeCellularNetworks.update { it + (network to caps) }
                trySend(TransportEvent.CapabilitiesChanged(network, caps))
            }
        }

        val onLost: (Network) -> Unit = { network ->
            log.i { "Cellular onLost: $network" }
            activeCellularNetworks.update { it - network }
            trySend(TransportEvent.Lost(network))
        }

        val onCapabilitiesChanged: (Network, NetworkCapabilities) -> Unit = { network, caps ->
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                activeCellularNetworks.update { it + (network to caps) }
                trySend(TransportEvent.CapabilitiesChanged(network, caps))
            }
        }

        // IPv6 address and route usually land after the network is up (RA, NAT64 discovery), so
        // refresh link properties without a capabilities change.
        val onLinkPropertiesChanged: (Network) -> Unit = { network ->
            activeCellularNetworks.value[network]?.let { caps ->
                trySend(TransportEvent.CapabilitiesChanged(network, caps))
            }
        }

        val cellularCallback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = onAvailable(network)

                override fun onLost(network: Network) = onLost(network)

                override fun onCapabilitiesChanged(
                    network: Network,
                    caps: NetworkCapabilities,
                ) = onCapabilitiesChanged(network, caps)

                override fun onLinkPropertiesChanged(
                    network: Network,
                    linkProperties: LinkProperties,
                ) = onLinkPropertiesChanged(network)
            }

        val request =
            NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
                .build()

        connectivityManager?.registerNetworkCallback(request, cellularCallback)

        awaitClose {
            runCatching { connectivityManager?.unregisterNetworkCallback(cellularCallback) }
                .onFailure { log.e(it) { "Error unregistering cellular network callback" } }
        }
    }
        .onStart { emit(TransportEvent.Unknown) }

    private val ethernetFlow: Flow<TransportEvent> = callbackFlow {
        // Ethernet with internet that was published, so local-only networks never replace it
        val reportedEthernet = mutableMapOf<Network, NetworkCapabilities>()

        val onAvailable: (Network) -> Unit = { network ->
            log.i { "Ethernet onAvailable: $network" }
        }
        val onLost: (Network) -> Unit = { network ->
            val wasReported = synchronized(reportedEthernet) { reportedEthernet.remove(network) }
            if (wasReported == null) {
                log.i { "Ignoring lost served/local Ethernet $network" }
            } else {
                log.i { "Ethernet onLost: $network" }
                trySend(TransportEvent.Lost(network))
            }
        }
        val onCapabilitiesChanged: (Network, NetworkCapabilities) -> Unit = { network, caps ->
            if (isServedOrLocalEthernet(network, caps)) {
                val wasReported =
                    synchronized(reportedEthernet) { reportedEthernet.remove(network) }
                log.i {
                    "Ignoring served/local Ethernet $network internet=${caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)} wasReported=${wasReported != null} caps=${caps}"
                }
                if (wasReported != null) trySend(TransportEvent.Lost(network))
            } else {
                log.d { "Ethernet onCapabilitiesChanged: $network" }
                val snapshot = NetworkCapabilities(caps)
                synchronized(reportedEthernet) { reportedEthernet[network] = snapshot }
                trySend(TransportEvent.CapabilitiesChanged(network, snapshot))
            }
        }

        // Refresh link properties (IPv6 address and route) without a capabilities change
        val onLinkPropertiesChanged: (Network) -> Unit = { network ->
            synchronized(reportedEthernet) { reportedEthernet[network] }
                ?.let { caps -> trySend(TransportEvent.CapabilitiesChanged(network, caps)) }
        }

        val ethernetCallback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = onAvailable(network)

                override fun onLost(network: Network) = onLost(network)

                override fun onCapabilitiesChanged(
                    network: Network,
                    caps: NetworkCapabilities,
                ) = onCapabilitiesChanged(network, caps)

                override fun onLinkPropertiesChanged(
                    network: Network,
                    linkProperties: LinkProperties,
                ) = onLinkPropertiesChanged(network)
            }

        val request =
            NetworkRequest.Builder()
                .apply { addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET) }
                .build()

        connectivityManager?.registerNetworkCallback(request, ethernetCallback)

        awaitClose {
            runCatching { connectivityManager?.unregisterNetworkCallback(ethernetCallback) }
                .onFailure { log.e(it) { "Error unregistering ethernet network callback" } }
        }
    }
        .onStart { emit(TransportEvent.Unknown) }

    private suspend fun getWifiDetailsByDetectionMethod(
        detectionMethod: WifiDetectionMethod?,
        networkCapabilities: NetworkCapabilities?,
    ): WifiDetails {
        val method = detectionMethod ?: DEFAULT
        return try {
                when (method) {
                    DEFAULT -> {
                        // Capabilities carry no SSID without the location flag, which is
                        // omitted when location permission is missing. A redacted pair must not
                        // block a direct read once permission is granted.
                        val fromCaps = networkCapabilities?.getWifiSsidAndBssid()
                        val resolved =
                            if (
                                fromCaps != null &&
                                    fromCaps.first != ANDROID_UNKNOWN_SSID &&
                                    fromCaps.second != ANDROID_UNKNOWN_BSSID
                            ) {
                                fromCaps
                            } else if (appContext.hasRequiredLocationPermissions()) {
                                log.i { "Reading Wi-Fi details from WifiManager (location access)" }
                                wifiManager.readWifiInfo().let { (val ssid, val bssid) ->
                                    ssid to bssid
                                }
                            } else {
                                null
                            }
                        val [ssid, bssid] =
                            resolved ?: (ANDROID_UNKNOWN_SSID to ANDROID_UNKNOWN_BSSID)
                        WifiDetails(ssid, bssid.uppercase())
                    }
                    LEGACY -> {
                        // LEGACY mode intentionally does a fresh location-based query because cache
                        // is now handled in buildWifiNetwork
                        log.i { "Reading Wi-Fi details via LEGACY (location access)" }
                        (val ssid, val bssid, val securityType) = wifiManager.readWifiInfo()
                        WifiDetails(ssid, bssid, securityType)
                    }
                    ROOT,
                    SHIZUKU -> {
                        val raw =
                            withTimeoutOrNull(SHELL_COMMAND_TIMEOUT_MS.milliseconds) {
                                if (method == ROOT) {
                                    configurationListener.runRootShellCommand(
                                        WIFI_INFO_SHELL_COMMAND,
                                    )
                                } else {
                                    ShizukuShell(applicationScope)
                                        .singleResponseCommand(WIFI_INFO_SHELL_COMMAND)
                                }
                            } ?: ""
                        parseWifiStatusOutput(raw)
                    }
                    DNS -> WifiDetails(ANDROID_UNKNOWN_SSID, ANDROID_UNKNOWN_BSSID)
                }
            } catch (e: CancellationException) {
                // Only a cancellation from inside a lookup falls back, ours is rethrown
                currentCoroutineContext().ensureActive()
                log.e(e) { "Failed to get WiFi details with method: ${method.name}" }
                WifiDetails(ANDROID_UNKNOWN_SSID, ANDROID_UNKNOWN_BSSID)
            } catch (e: Exception) {
                log.e(e) { "Failed to get WiFi details with method: ${method.name}" }
                WifiDetails(ANDROID_UNKNOWN_SSID, ANDROID_UNKNOWN_BSSID)
            }
            .also { (val ssid, val bssid) ->
                log.i {
                    "Wi-Fi details via ${method.name}: ssidKnown=${ssid != ANDROID_UNKNOWN_SSID}, " +
                        "bssidKnown=${bssid != ANDROID_UNKNOWN_BSSID}"
                }
                log.d {
                    "Current WiFi details via ${method.name}: ssid=$ssid, bssid=$bssid"
                }
            }
    }

    /**
     * Whether Android sends traffic over mobile data while this Wi-Fi stays associated, as when the
     * Wi-Fi lost its internet validation or Android rates it low quality. Without a VPN the default
     * network shows it directly. With one the default is the VPN, so the network Android would pick
     * without it is used. Before Android 12, a Wi-Fi without validated internet next to a validated
     * mobile network stands in. Captive portals keep their own handling.
     */
    private fun isWifiBypassedForCellular(
        network: Network,
        caps: NetworkCapabilities,
        defaultNetwork: Network?,
        defaultCaps: NetworkCapabilities?,
        physicalDefault: PhysicalDefault?,
        isVpnActive: Boolean,
    ): Boolean {
        if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)) return false
        if (!isVpnActive && defaultNetwork != null && defaultCaps != null) {
            return defaultNetwork != network &&
                defaultCaps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        }
        if (physicalDefault != null) {
            return physicalDefault.network != network && physicalDefault.isCellular
        }
        return !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
            activeCellularNetworks.value.values.any { hasValidatedInternet(it) }
    }

    private fun hasValidatedInternet(caps: NetworkCapabilities?): Boolean {
        if (caps == null) return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
            hasNotSuspended(caps)
    }

    @Suppress("DEPRECATION")
    private fun isWifiClientAssociated(): Boolean {
        logAssociationCheck()
        val info = wifiManager?.connectionInfo ?: return false
        if (info.networkId != -1) return true
        return when (info.supplicantState) {
            SupplicantState.COMPLETED,
            SupplicantState.ASSOCIATED,
            SupplicantState.FOUR_WAY_HANDSHAKE,
            SupplicantState.GROUP_HANDSHAKE -> true
            else -> false
        }
    }

    // At most once a minute, so frequent checks show up without flooding the log
    private fun logAssociationCheck() {
        val total = associationChecks.incrementAndGet()
        val now = SystemClock.elapsedRealtime()
        if (now - lastAssociationLogAt < ASSOCIATION_LOG_MS) return
        lastAssociationLogAt = now
        log.i { "Wi-Fi association check (location access), $total since start" }
    }

    /** Active tethered iface names from the sticky tethering broadcast. */
    private fun tetheredInterfaceNames(): Set<String> {
        val filter = IntentFilter(TETHER_STATE_CHANGED_ACTION)
        val intent =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(null, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                appContext.registerReceiver(null, filter)
            } ?: return emptySet()
        return stringListExtra(intent, EXTRA_ACTIVE_TETHER_IFACES).toSet() +
            stringListExtra(intent, EXTRA_ACTIVE_LOCAL_ONLY_IFACES)
    }

    private fun stringListExtra(intent: Intent, key: String): List<String> {
        intent.getStringArrayListExtra(key)?.let {
            return it
        }
        return intent.getStringArrayExtra(key)?.toList().orEmpty()
    }

    private fun isServedOrLocalWifi(network: Network, caps: NetworkCapabilities): Boolean {
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return false
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return false

        val hasLocalNetwork =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_LOCAL_NETWORK)
        val hasHeadUnit =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_HEAD_UNIT)
        val hasWifiP2p =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_WIFI_P2P)

        return looksLikeServedOrLocalWifi(
            interfaceName = connectivityManager?.getLinkProperties(network)?.interfaceName,
            hasLocalNetwork = hasLocalNetwork,
            hasHeadUnit = hasHeadUnit,
            hasWifiP2p = hasWifiP2p,
            hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            tetheredIfaces = tetheredInterfaceNames(),
        )
    }

    private fun isServedOrLocalEthernet(network: Network, caps: NetworkCapabilities): Boolean {
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return false
        return looksLikeServedOrLocalEthernet(
            interfaceName = connectivityManager?.getLinkProperties(network)?.interfaceName,
            hasLocalNetwork =
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_LOCAL_NETWORK),
            tetheredIfaces = tetheredInterfaceNames(),
        )
    }

    @Suppress("DEPRECATION")
    private fun findUnderlyingWifi(
        detectionMethod: WifiDetectionMethod,
    ): Pair<Network, NetworkCapabilities>? {
        val cm = connectivityManager ?: return null
        val candidate =
            cm.allNetworks.firstNotNullOfOrNull { network ->
                val caps = cm.getNetworkCapabilities(network) ?: return@firstNotNullOfOrNull null
                if (
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                        !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                        !isServedOrLocalWifi(network, caps)
                ) {
                    network to caps
                } else null
            } ?: return null
        // If we're not connected to Wi-Fi as a client, a TRANSPORT_WIFI network can only be a
        // hotspot/AP interface the phone is serving
        return candidate.takeIf { [network, caps] ->
            if (detectionMethod == DNS) {
                // Without the association check, internet access is what sets a client apart
                wifiManager?.isWifiEnabled == true &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            } else isClientWifi(network)
        }
    }

    /**
     * The association check reads WifiInfo, which Android counts as a location access, so it runs
     * only once there's a Wi-Fi network and a positive answer is kept for that network. A client
     * network goes away when Wi-Fi disassociates. A negative answer is checked again next time.
     */
    private fun isClientWifi(network: Network): Boolean {
        // Wi-Fi state needs no location access, and a lost network clears the answer too, so a
        // kept answer never outlives the client connection
        if (wifiManager?.isWifiEnabled != true) {
            associatedWifi = null
            return false
        }
        if (associatedWifi == network) return true
        val associated = isWifiClientAssociated()
        associatedWifi = if (associated) network else null
        return associated
    }

    // default network events don't contain detailed capability information of underlying networks,
    // so we need to track separately
    private data class NetworkData(
        val defaultNetworkEvent: TransportEvent,
        val wifiNetworkEvent: TransportEvent,
        val cellularEvent: TransportEvent,
        val ethernetEvent: TransportEvent,
        val physicalDefault: PhysicalDefault?,
        val vpnNetworks: Map<Network, NetworkCapabilities>,
    )

    private data class PhysicalDefault(val network: Network, val isCellular: Boolean)

    /**
     * The network Android would make the default if no VPN were up. While our VPN is the default,
     * this is the only way to see that Android moved off a Wi-Fi it still validates, as it does for
     * a Wi-Fi it rates low quality. Null below Android 12 or when nothing matches.
     */
    private val physicalDefaultFlow: Flow<PhysicalDefault?> =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || connectivityManager == null) {
            flowOf(null)
        } else {
            callbackFlow {
                val callback =
                    object : ConnectivityManager.NetworkCallback() {
                        override fun onCapabilitiesChanged(
                            network: Network,
                            caps: NetworkCapabilities,
                        ) {
                            trySend(
                                PhysicalDefault(
                                    network,
                                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),
                                ),
                            )
                        }

                        override fun onLost(network: Network) {
                            trySend(null)
                        }
                    }
                val request =
                    NetworkRequest.Builder()
                        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                        .build()
                connectivityManager.registerBestMatchingNetworkCallback(
                    request,
                    callback,
                    Handler(Looper.getMainLooper()),
                )
                awaitClose {
                    runCatching { connectivityManager.unregisterNetworkCallback(callback) }
                        .onFailure { log.e(it) { "Error unregistering best network callback" } }
                }
            }
                .onStart { emit(null) }
                .distinctUntilChanged()
        }

    /**
     * Every VPN network this app can see. Older Android versions (seen on 8.0) never report a VPN
     * as the app's default network, so VPNs are tracked here instead of through the default
     * callback.
     */
    private val vpnNetworksFlow: Flow<Map<Network, NetworkCapabilities>> =
        if (connectivityManager == null) {
            flowOf(emptyMap())
        } else {
            callbackFlow {
                val vpns = mutableMapOf<Network, NetworkCapabilities>()
                fun publish() = trySend(synchronized(vpns) { vpns.toMap() })

                val callback =
                    object : ConnectivityManager.NetworkCallback() {
                        override fun onCapabilitiesChanged(
                            network: Network,
                            caps: NetworkCapabilities,
                        ) {
                            synchronized(vpns) { vpns[network] = caps }
                            publish()
                        }

                        override fun onLost(network: Network) {
                            log.i { "VPN onLost: $network" }
                            synchronized(vpns) { vpns.remove(network) }
                            publish()
                        }
                    }
                val request =
                    NetworkRequest.Builder()
                        .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
                        .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                        .build()
                connectivityManager.registerNetworkCallback(request, callback)
                awaitClose {
                    runCatching { connectivityManager.unregisterNetworkCallback(callback) }
                        .onFailure { log.e(it) { "Error unregistering VPN network callback" } }
                }
            }
                .onStart { emit(emptyMap()) }
        }

    // combine our network flows to keep sync
    private val networkFlows: Flow<NetworkData> =
        combine(
            defaultNetworkFlow,
            wifiFlow,
            cellularFlow,
            ethernetFlow,
            combine(physicalDefaultFlow, vpnNetworksFlow, ::Pair),
        ) { defaultEvent, wifiEvent, cellularEvent, ethernetEvent, [physicalDefault, vpnNetworks] ->
            NetworkData(
                defaultEvent,
                wifiEvent,
                cellularEvent,
                ethernetEvent,
                physicalDefault,
                vpnNetworks,
            )
        }

    /**
     * Newer Android versions only send callbacks for VPNs that apply to this app, so a VPN that
     * excludes it is missed by [vpnNetworksFlow]. A full scan still lists it. It runs on each
     * rebuild, so such a VPN is seen on the next network change, but its disconnect isn't.
     */
    private fun scanVpnNetworks(): Map<Network, NetworkCapabilities> {
        val manager = connectivityManager ?: return emptyMap()
        return runCatching {
                @Suppress("DEPRECATION")
                manager.allNetworks
                    .mapNotNull { network ->
                        manager.getNetworkCapabilities(network)?.let { network to it }
                    }
                    .filter { [_, caps] -> caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) }
                    .toMap()
            }
            .onFailure { log.e(it) { "Failed to scan for VPN networks" } }
            .getOrDefault(emptyMap())
    }

    private fun vpnStateOf(vpnNetworks: Map<Network, NetworkCapabilities>): VpnState {
        if (vpnNetworks.isEmpty()) return VpnState.Inactive
        return VpnState.Active(
            hasInternet =
                vpnNetworks.values.any {
                    it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                },
            // From Android 11, a VPN's owner is only shown to the owner itself. During a handover
            // both VPNs can be up for a moment, so any VPN not ours counts.
            isOtherApp =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    vpnNetworks.values.any { it.ownerUid != Process.myUid() }
                } else null,
            networks = vpnNetworks.keys,
        )
    }

    private fun hasNotSuspended(caps: NetworkCapabilities?): Boolean {
        if (caps == null) return false
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.P ||
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED)
    }

    private fun networkPresent(network: Network?): Boolean {
        if (network == null) return false
        return connectivityManager?.getNetworkCapabilities(network) != null
    }

    // For multi-sim selection, prefers foreground, then validated internet, then not suspended
    private fun pickBestCellularNetworkEntry(): Map.Entry<Network, NetworkCapabilities>? {
        val networksMap = activeCellularNetworks.value
        if (networksMap.isEmpty()) return null

        return networksMap.entries.maxByOrNull { [_, caps] ->
            // Network is an internal carrier MMS network
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)) {
                return@maxByOrNull -1000
            }

            var score = 0

            // OS prefers this network if Foreground
            if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_FOREGROUND)) score += 100

            if (hasValidatedInternet(caps)) score += 50

            if (hasNotSuspended(caps)) score += 20

            if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) score += 10

            if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_CONGESTED)
            ) {
                score += 5
            }

            // Prefer higher bandwidth network as tiebreaker
            val bandwidthPoints = (caps.linkDownstreamBandwidthKbps / 100_000).coerceIn(0, 4)
            score += bandwidthPoints

            score
        }
    }

    @OptIn(FlowPreview::class)
    override val connectivityStateFlow: StateFlow<ConnectivityState?> =
        combine(
                networkFlows,
                airplaneModeState,
                configurationListener.detectionMethod,
                privateDnsFlow,
                configurationListener.wifiWithoutInternetAsMobile,
            ) {
                (
                    val defaultEvent = defaultNetworkEvent,
                    val wifiEvent = wifiNetworkEvent,
                    val ethernetEvent,
                    val physicalDefault,
                    val vpnNetworks),
                isAirplaneOn,
                detectionMethod,
                (val mode, val hostname),
                wifiWithoutInternetAsMobile ->
                (val locationServicesEnabled, val locationPermissionGranted) =
                    when (defaultEvent) {
                        is TransportEvent.Permissions -> defaultEvent.permissions
                        else ->
                            Permissions(
                                locationManager?.isLocationServicesEnabled() ?: false,
                                appContext.hasRequiredLocationPermissions(),
                            )
                    }

                // determine default network capabilities and network
                val [defaultCaps, defaultNetwork] =
                    when (defaultEvent) {
                        is TransportEvent.CapabilitiesChanged ->
                            defaultEvent.networkCapabilities to defaultEvent.network
                        else ->
                            connectivityManager?.activeNetwork?.let { network ->
                                connectivityManager.getNetworkCapabilities(network) to network
                            } ?: (null to null)
                    }

                // A missing default network is not itself an underlay loss. VPN startup and
                // airplane mode toggles null it out while Wi-Fi is still associated, and
                // publishing Disconnected there will flap auto tunnel. Real offline still
                // resolves to Disconnected below once no client transport remains.
                val defaultMissing = defaultCaps == null || defaultNetwork == null
                val isVpnActive =
                    defaultCaps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true

                // isVpnActive only says whether the default network is a VPN, which older
                // Android never reports, so the VPN state comes from the VPN networks themselves
                val vpnState = vpnStateOf(scanVpnNetworks() + vpnNetworks)

                fun routedOverMobile(network: Network, caps: NetworkCapabilities): Boolean =
                    wifiWithoutInternetAsMobile &&
                        isWifiBypassedForCellular(
                            network,
                            caps,
                            defaultNetwork,
                            defaultCaps,
                            physicalDefault,
                            isVpnActive,
                        )

                // Which path picked the network, for the state log
                var source = NetworkSource.NONE
                val physicalNetwork: ActiveNetwork =
                    when {
                        ethernetEvent is TransportEvent.CapabilitiesChanged &&
                            ethernetEvent.networkCapabilities.hasTransport(
                                NetworkCapabilities.TRANSPORT_ETHERNET,
                            ) &&
                            (!defaultMissing || networkPresent(ethernetEvent.network)) -> {
                            source = NetworkSource.ETHERNET_CALLBACK
                            ActiveNetwork.Ethernet(
                                ethernetEvent.network,
                                ethernetEvent.networkCapabilities,
                            )
                        }

                        wifiEvent is TransportEvent.CapabilitiesChanged &&
                            wifiEvent.networkCapabilities.hasTransport(
                                NetworkCapabilities.TRANSPORT_WIFI,
                            ) &&
                            !isServedOrLocalWifi(
                                wifiEvent.network,
                                wifiEvent.networkCapabilities,
                            ) &&
                            (!defaultMissing || networkPresent(wifiEvent.network)) &&
                            !routedOverMobile(
                                wifiEvent.network,
                                wifiEvent.networkCapabilities,
                            ) -> {
                            source = NetworkSource.WIFI_CALLBACK
                            buildWifiNetwork(
                                network = wifiEvent.network,
                                caps = wifiEvent.networkCapabilities,
                                detectionMethod = detectionMethod,
                                lastActive = lastKnownActiveNetwork.value,
                            )
                        }

                        // Only use default as Wi‑Fi if it is not the VPN network
                        !isVpnActive &&
                            defaultCaps != null &&
                            defaultNetwork != null &&
                            defaultCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                            !isServedOrLocalWifi(defaultNetwork, defaultCaps) -> {
                            source = NetworkSource.DEFAULT_WIFI
                            buildWifiNetwork(
                                network = defaultNetwork,
                                caps = defaultCaps,
                                detectionMethod = detectionMethod,
                                lastActive = lastKnownActiveNetwork.value,
                            )
                        }

                        !isVpnActive &&
                            defaultCaps != null &&
                            defaultNetwork != null &&
                            defaultCaps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) &&
                            !isServedOrLocalEthernet(defaultNetwork, defaultCaps) -> {
                            source = NetworkSource.DEFAULT_ETHERNET
                            ActiveNetwork.Ethernet(defaultNetwork, defaultCaps)
                        }

                        else -> {
                            // certain OEMs fail to fire Wi-Fi callbacks while a VPN is active, to
                            // get around this, we
                            // use the all networks API to find the underlying Wi-Fi network and
                            // fallback to legacy detection for default mode
                            // as the capabilities won't have location restricted information
                            val oemFallbackWifiNetwork =
                                if (isVpnActive && needsUnderlyingWifiFallback) {
                                    findUnderlyingWifi(detectionMethod)
                                        ?.takeUnless { [network, caps] ->
                                            routedOverMobile(network, caps)
                                        }
                                        ?.let { [network, caps] ->
                                            val method =
                                                if (detectionMethod == DEFAULT) {
                                                    LEGACY
                                                } else detectionMethod
                                            source = NetworkSource.OEM_FALLBACK
                                            buildWifiNetwork(
                                                network,
                                                caps,
                                                method,
                                                lastKnownActiveNetwork.value,
                                            )
                                        }
                                } else null
                            if (oemFallbackWifiNetwork == null) {
                                val bestCellularEntry =
                                    if (isAirplaneOn) null
                                    else
                                        (pickBestCellularNetworkEntry()
                                                ?: activeCellularNetworks.value.entries
                                                    .firstOrNull())
                                            ?.takeUnless {
                                                defaultMissing && !networkPresent(it.key)
                                            }
                                if (bestCellularEntry != null) {
                                    source = NetworkSource.CELLULAR
                                    ActiveNetwork.Cellular(
                                        bestCellularEntry.key,
                                        bestCellularEntry.value,
                                    )
                                } else {
                                    val cached = lastKnownActiveNetwork.value
                                    // Known SSID/BSSID stays cached across VPN start. Without
                                    // location permission that cache is never filled, so a live
                                    // client Wi-Fi still wins over Disconnected.
                                    if (
                                        cached !is ActiveNetwork.Disconnected &&
                                            (!defaultMissing || networkPresent(cached.network))
                                    ) {
                                        source = NetworkSource.CACHED
                                        cached
                                    } else {
                                        findUnderlyingWifi(detectionMethod)?.let { [network, caps]
                                            ->
                                            source = NetworkSource.WIFI_SCAN
                                            buildWifiNetwork(
                                                network,
                                                caps,
                                                detectionMethod,
                                                cached,
                                            )
                                        } ?: ActiveNetwork.Disconnected()
                                    }
                                }
                            } else oemFallbackWifiNetwork
                        }
                    }

                // Only store a Wi-Fi network if it has both a real SSID and BSSID
                // This prevents lastKnownActiveNetwork from being updated with
                // android default ssid bssid values, especially on VPN starts. DNS detection never
                // has them, so there is nothing to lose.
                if (
                    physicalNetwork is ActiveNetwork.Wifi &&
                        (detectionMethod == DNS ||
                            (physicalNetwork.ssid != ANDROID_UNKNOWN_SSID &&
                                physicalNetwork.bssid != ANDROID_UNKNOWN_BSSID))
                ) {
                    lastKnownActiveNetwork.value = physicalNetwork
                } else if (physicalNetwork !is ActiveNetwork.Wifi) {
                    // Cellular, Ethernet, or Disconnected are always safe to store
                    lastKnownActiveNetwork.value = physicalNetwork
                }

                val underlyingNetwork: Network? =
                    when (physicalNetwork) {
                        is ActiveNetwork.Wifi -> physicalNetwork.network
                        is ActiveNetwork.Cellular -> physicalNetwork.network
                        is ActiveNetwork.Ethernet -> physicalNetwork.network
                        else -> null
                    }

                val effectiveDns =
                    DnsInfo(
                        servers = getDnsServers(defaultNetwork),
                        privateDnsMode = mode,
                        privateDnsHostname = hostname,
                    )
                val underlyingDns =
                    DnsInfo(
                        servers = getDnsServers(underlyingNetwork),
                        privateDnsMode = mode,
                        privateDnsHostname = hostname,
                    )

                ConnectivityState(
                        activeNetwork = physicalNetwork,
                        cellularNetworks = activeCellularNetworks.value,
                        locationPermissionsGranted = locationPermissionGranted,
                        locationServicesEnabled = locationServicesEnabled,
                        vpnState = vpnState,
                        airplaneModeOn = isAirplaneOn,
                        effectiveDnsInfo = effectiveDns,
                        underlyingDnsInfo = underlyingDns,
                        hasIpv6 = hasIpv6Support(underlyingNetwork, physicalNetwork),
                    )
                    .also {
                        stateSource = source
                        stateDetection = detectionMethod
                    }
            }
            .distinctUntilChanged()
            .debounce(300.milliseconds)
            // After the debounce, so the log shows only what consumers receive
            .onEach { logState(it, stateSource, stateDetection) }
            .stateIn(
                scope = applicationScope,
                started = SharingStarted.Eagerly,
                initialValue = null,
            )

    /**
     * Logs the published state when it changes. Never includes the SSID, BSSID, addresses, DNS
     * servers or the private DNS hostname, only whether the SSID and BSSID are known.
     */
    private fun logState(
        state: ConnectivityState,
        source: NetworkSource,
        detectionMethod: WifiDetectionMethod,
    ) {
        val network =
            when (val active = state.activeNetwork) {
                is ActiveNetwork.Wifi ->
                    "Wifi(${active.networkId}, ssidKnown=${active.ssid != ANDROID_UNKNOWN_SSID}, " +
                        "bssidKnown=${active.bssid != ANDROID_UNKNOWN_BSSID}, " +
                        "security=${active.securityType})"
                is ActiveNetwork.Cellular -> "Cellular(${active.network})"
                is ActiveNetwork.Ethernet -> "Ethernet(${active.network})"
                is ActiveNetwork.Disconnected -> "Disconnected"
            }
        val caps = state.activeNetwork.capabilities
        val vpn =
            when (val vpnState = state.vpnState) {
                VpnState.Inactive -> "none"
                is VpnState.Active ->
                    "active(internet=${vpnState.hasInternet}, otherApp=${vpnState.isOtherApp})"
            }
        val line =
            "network=$network via=$source " +
                "internet=${caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)} " +
                "validated=${caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)} " +
                "captivePortal=${caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)} " +
                "usable=${state.hasUsableNetwork()} cellular=${state.cellularNetworks.size} " +
                "vpn=$vpn airplane=${state.airplaneModeOn} ipv6=${state.hasIpv6} " +
                "privateDns=${state.effectiveDnsInfo.privateDnsMode} " +
                "detection=$detectionMethod locationPermission=${state.locationPermissionsGranted} " +
                "locationServices=${state.locationServicesEnabled}"
        if (line == lastStateLog) return
        lastStateLog = line
        log.i { "Network state $line" }
    }

    private suspend fun buildWifiNetwork(
        network: Network,
        caps: NetworkCapabilities,
        detectionMethod: WifiDetectionMethod,
        lastActive: ActiveNetwork?,
    ): ActiveNetwork.Wifi {
        val currentNetworkId = network.toString()

        // Generalized cache check for all detection mode
        // This prevents <unknown ssid> false positives during VPN starts
        if (
            detectionMethod != DNS &&
                lastActive is ActiveNetwork.Wifi &&
                lastActive.networkId == currentNetworkId &&
                lastActive.ssid != ANDROID_UNKNOWN_SSID &&
                lastActive.bssid != ANDROID_UNKNOWN_BSSID
        ) {
            log.d {
                "Reusing cached WiFi details (ssid=${lastActive.ssid}) " +
                    "for same networkId during VPN transition"
            }
            val linkPropsSnapshot =
                LinkPropertiesSnapshot.from(connectivityManager?.getLinkProperties(network))
            return ActiveNetwork.Wifi(
                ssid = lastActive.ssid,
                bssid = lastActive.bssid,
                securityType = lastActive.securityType,
                networkId = currentNetworkId,
                network = network,
                capabilities = caps,
                linkProperties = linkPropsSnapshot,
            )
        }

        // No good cached network, fetch fresh details
        (val ssid, val bssid, val securityType) =
            getWifiDetailsByDetectionMethod(detectionMethod, caps)
        val fetchedSecurity =
            when (detectionMethod) {
                DEFAULT if Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                    caps.getWifiSecurityType()
                // Already read with the SSID, a second WifiInfo read would be another location
                // access
                LEGACY -> securityType
                DNS -> null
                else -> wifiManager?.getLegacySecurityType()
            }

        val linkPropsSnapshot =
            LinkPropertiesSnapshot.from(connectivityManager?.getLinkProperties(network))

        return ActiveNetwork.Wifi(
            ssid = ssid,
            // normalize to uppercase
            bssid = bssid.uppercase(),
            securityType = fetchedSecurity,
            networkId = currentNetworkId,
            network = network,
            capabilities = caps,
            linkProperties = linkPropsSnapshot,
        )
    }

    // rechecks location permissions onResume, recreating the Wi-Fi flows if they changed so we can
    // read an SSID we didn't have permission for before. Flows that haven't registered yet read
    // the permission when they do, so there's nothing to restart.
    override fun checkPermissionsAndUpdateState() {
        val isGranted = appContext.hasRequiredLocationPermissions()
        val registered = registeredLocationPermission ?: return
        if (registered != isGranted) {
            log.i { "Location permissions changed, restarting flows" }
            permissionsChangedFlow.update { !permissionsChangedFlow.value }
        }
    }
}

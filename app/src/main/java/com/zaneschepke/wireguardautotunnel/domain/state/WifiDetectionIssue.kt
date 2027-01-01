package com.zaneschepke.wireguardautotunnel.domain.state

import com.zaneschepke.networkmonitor.PrivateDnsMode
import com.zaneschepke.wireguardautotunnel.domain.enums.WifiDetectionMethod

enum class WifiDetectionIssue {
    LOCATION_PERMISSION,
    LOCATION_SERVICES,
    SHIZUKU_NOT_RUNNING,
    SHIZUKU_PERMISSION,
    ROOT_DENIED,
    HOME_DNS_NOT_SET,
    PRIVATE_DNS;

    companion object {
        fun of(
            method: WifiDetectionMethod,
            locationPermissionGranted: Boolean?,
            locationServicesEnabled: Boolean?,
            shizuku: ShizukuStatus,
            rootGranted: Boolean?,
            homeDnsSet: Boolean,
            privateDnsMode: PrivateDnsMode?,
        ): WifiDetectionIssue? =
            when (method) {
                WifiDetectionMethod.DEFAULT,
                WifiDetectionMethod.LEGACY ->
                    when {
                        locationPermissionGranted == false -> LOCATION_PERMISSION
                        locationServicesEnabled == false -> LOCATION_SERVICES
                        else -> null
                    }
                WifiDetectionMethod.SHIZUKU ->
                    when (shizuku) {
                        ShizukuStatus.NOT_RUNNING -> SHIZUKU_NOT_RUNNING
                        ShizukuStatus.NO_PERMISSION -> SHIZUKU_PERMISSION
                        ShizukuStatus.READY -> null
                    }
                WifiDetectionMethod.ROOT -> if (rootGranted == false) ROOT_DENIED else null
                WifiDetectionMethod.DNS ->
                    when {
                        !homeDnsSet -> HOME_DNS_NOT_SET
                        // Lookups go to the chosen provider, never to the home DNS server
                        privateDnsMode == PrivateDnsMode.HOSTNAME -> PRIVATE_DNS
                        else -> null
                    }
            }
    }
}

enum class ShizukuStatus {
    NOT_RUNNING,
    NO_PERMISSION,
    READY,
}

sealed interface WifiDetectionStatus {
    data class NeedsSetUp(val issue: WifiDetectionIssue, val inUse: Boolean) : WifiDetectionStatus

    data object Working : WifiDetectionStatus

    data object Available : WifiDetectionStatus
}

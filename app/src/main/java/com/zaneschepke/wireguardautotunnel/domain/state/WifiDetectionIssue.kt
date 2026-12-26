package com.zaneschepke.wireguardautotunnel.domain.state

import com.zaneschepke.wireguardautotunnel.domain.enums.WifiDetectionMethod

enum class WifiDetectionIssue {
    LOCATION_PERMISSION,
    LOCATION_SERVICES,
    SHIZUKU_NOT_RUNNING,
    SHIZUKU_PERMISSION,
    ROOT_DENIED;

    companion object {
        fun of(
            method: WifiDetectionMethod,
            locationPermissionGranted: Boolean?,
            locationServicesEnabled: Boolean?,
            shizuku: ShizukuStatus,
            rootGranted: Boolean?,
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

package com.zaneschepke.wireguardautotunnel.data.entity

data class AppState(
    val isBatteryOptimizationDisableShown: Boolean = false,
    val isNotificationPermissionRequested: Boolean = false,
    val shouldShowDonationSnackbar: Boolean = false,
    val isDesktopPromptShown: Boolean = false,
)

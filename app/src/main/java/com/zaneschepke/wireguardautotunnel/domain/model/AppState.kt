package com.zaneschepke.wireguardautotunnel.domain.model

data class AppState(
    val isBatteryOptimizationDisableShown: Boolean = false,
    val isNotificationPermissionRequested: Boolean = false,
    val shouldShowDonationSnackbar: Boolean = false,
    val isDesktopPromptShown: Boolean = false,
)

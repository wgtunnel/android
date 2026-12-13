package com.zaneschepke.wireguardautotunnel.domain.model

data class NotificationSettings(
    val id: Int = 0,
    val isLiveUpdatesEnabled: Boolean = false,
    val showOrigin: Boolean = false,
    val showTransfer: Boolean = false,
    val showRecovery: Boolean = false,
    val failureTint: Boolean = false,
)

package com.zaneschepke.wireguardautotunnel.domain.enums

/** Details the main screen can show for an active tunnel. Sensitive ones reveal the server. */
enum class MainScreenItem(val sensitive: Boolean) {
    STATUS(false),
    UPTIME(false),
    RESTORE_COUNT(false),
    PEER_DETAILS(false),
    ENDPOINT(true),
    PROXY(false),
}

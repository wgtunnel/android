package com.zaneschepke.wireguardautotunnel.domain.enums

enum class AppLockMethod(val value: Int) {
    PIN(0),
    DEVICE(1);

    companion object {
        fun fromValue(value: Int): AppLockMethod = entries.find { it.value == value } ?: PIN
    }
}

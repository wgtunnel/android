package com.zaneschepke.wireguardautotunnel.domain.enums

import com.zaneschepke.wireguardautotunnel.util.extensions.localized
import kotlin.time.Duration.Companion.seconds

enum class WifiStopDelay(val seconds: Int) {
    NONE(0),
    FIVE(5),
    TEN(10),
    THIRTY(30),
    SIXTY(60),
    TWO_MINUTES(120),
    FIVE_MINUTES(300),
    TEN_MINUTES(600);

    fun asString(): String = seconds.seconds.localized()

    companion object {
        val DEFAULT = TEN

        fun fromSeconds(seconds: Int): WifiStopDelay =
            entries.find { it.seconds == seconds } ?: DEFAULT
    }
}

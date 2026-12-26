package com.zaneschepke.wireguardautotunnel.data

import androidx.room.TypeConverter
import com.zaneschepke.wireguardautotunnel.domain.enums.AppLockMethod
import com.zaneschepke.wireguardautotunnel.domain.enums.BootstrapDnsProtocol
import com.zaneschepke.wireguardautotunnel.domain.enums.SplitDnsSuffixTarget
import com.zaneschepke.wireguardautotunnel.domain.enums.TransitDnsPolicy
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelDnsMode
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelDnsProtocol
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelMode
import com.zaneschepke.wireguardautotunnel.domain.enums.WifiDetectionMethod
import kotlinx.serialization.json.Json

class DatabaseConverters {
    @TypeConverter
    fun listToString(value: List<String>): String {
        return Json.encodeToString(value)
    }

    @TypeConverter
    fun stringToList(value: String): List<String> {
        if (value.isBlank() || value == "[]") return emptyList()

        return try {
            Json.decodeFromString<List<String>>(value)
        } catch (e: Exception) {
            value.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        }
    }

    @TypeConverter
    fun mapToString(map: Map<String, String>): String {
        return Json.encodeToString(map)
    }

    @TypeConverter
    fun stringToMap(json: String): Map<String, String> {
        return if (json.isEmpty() || json == "{}") {
            emptyMap()
        } else {
            try {
                Json.decodeFromString<Map<String, String>>(json)
            } catch (_: Exception) {
                emptyMap()
            }
        }
    }

    @TypeConverter fun fromAppLockMethod(method: AppLockMethod): Int = method.value

    @TypeConverter fun toAppLockMethod(value: Int): AppLockMethod = AppLockMethod.fromValue(value)

    @TypeConverter fun fromStatus(status: WifiDetectionMethod): Int = status.value

    @TypeConverter
    fun toStatus(value: Int): WifiDetectionMethod = WifiDetectionMethod.fromValue(value)

    @TypeConverter fun toMode(value: Int): TunnelMode = TunnelMode.fromValue(value)

    @TypeConverter fun fromMode(mode: TunnelMode): Int = mode.value

    @TypeConverter
    fun toDnsProtocol(value: Int): BootstrapDnsProtocol = BootstrapDnsProtocol.fromValue(value)

    @TypeConverter fun fromDnsProtocol(mode: BootstrapDnsProtocol): Int = mode.value

    @TypeConverter fun toTunnelDnsMode(value: Int): TunnelDnsMode = TunnelDnsMode.fromValue(value)

    @TypeConverter fun fromTunnelDnsMode(mode: TunnelDnsMode): Int = mode.value

    @TypeConverter
    fun toTunnelDnsProtocol(value: Int): TunnelDnsProtocol = TunnelDnsProtocol.fromValue(value)

    @TypeConverter fun fromTunnelDnsProtocol(protocol: TunnelDnsProtocol): Int = protocol.value

    @TypeConverter
    fun toTransitDnsPolicy(value: Int): TransitDnsPolicy = TransitDnsPolicy.fromValue(value)

    @TypeConverter fun fromTransitDnsPolicy(policy: TransitDnsPolicy): Int = policy.value

    @TypeConverter
    fun toSplitDnsSuffixTarget(value: Int): SplitDnsSuffixTarget =
        SplitDnsSuffixTarget.fromValue(value)

    @TypeConverter fun fromSplitDnsSuffixTarget(target: SplitDnsSuffixTarget): Int = target.value
}

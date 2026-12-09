package com.zaneschepke.wireguardautotunnel.ui.state

import com.wgtunnel.parser.AmneziaPresets
import com.wgtunnel.parser.Config
import com.wgtunnel.parser.InterfaceSection
import com.zaneschepke.wireguardautotunnel.util.extensions.joinAndTrim

data class EditableInterface(
    val privateKey: String = "",
    val publicKey: String = "",
    val addresses: String = "",
    val dnsServers: String = "",
    val listenPort: String = "",
    val mtu: String = "",
    val includedApplications: Set<String> = emptySet(),
    val excludedApplications: Set<String> = emptySet(),
    val preUp: String = "",
    val postUp: String = "",
    val preDown: String = "",
    val postDown: String = "",
    val junkPacketCount: String = "",
    val junkPacketMinSize: String = "",
    val junkPacketMaxSize: String = "",
    val cookiePacketJunkSize: String = "",
    val transportPacketJunkSize: String = "",
    val initPacketJunkSize: String = "",
    val responsePacketJunkSize: String = "",
    val initPacketMagicHeader: String = "",
    val responsePacketMagicHeader: String = "",
    val underloadPacketMagicHeader: String = "",
    val transportPacketMagicHeader: String = "",
    val i1: String = "",
    val i2: String = "",
    val i3: String = "",
    val i4: String = "",
    val i5: String = "",
    // AmneziaWG 3.0+
    val headerProtectionKey: String = "",
    val contentPaddingAddition: String = "",
    val rekeyAfterTime: String = "",
    val rekeyTimeout: String = "",
    val rejectAfterTime: String = "",
    val keepaliveTimeout: String = "",
    val maxHandshakeAttempts: String = "",
    // AmneziaWG 3.1
    val randomTrailers: String = "",
    val disableCookies: String = "",
) {

    fun hasScripts(): Boolean = listOf(preUp, postUp, preDown, postDown).any { it.isNotBlank() }

    fun isAmneziaEnabled(): Boolean {
        return listOf(
                junkPacketCount,
                junkPacketMinSize,
                junkPacketMaxSize,
                initPacketJunkSize,
                transportPacketJunkSize,
                cookiePacketJunkSize,
                responsePacketJunkSize,
                initPacketMagicHeader,
                responsePacketMagicHeader,
                underloadPacketMagicHeader,
                transportPacketMagicHeader,
                i1,
                i2,
                i3,
                i4,
                i5,
                headerProtectionKey,
                contentPaddingAddition,
                rekeyAfterTime,
                rekeyTimeout,
                rejectAfterTime,
                keepaliveTimeout,
                maxHandshakeAttempts,
                randomTrailers,
                disableCookies,
            )
            .any { it.isNotBlank() }
    }

    fun applyAmneziaDefaults(): EditableInterface {
        return copy(
            junkPacketCount = AmneziaPresets.JC.toString(),
            junkPacketMinSize = AmneziaPresets.JMIN.toString(),
            junkPacketMaxSize = AmneziaPresets.JMAX.toString(),
            initPacketJunkSize = AmneziaPresets.S.toString(),
            responsePacketJunkSize = AmneziaPresets.S.toString(),
            transportPacketJunkSize = AmneziaPresets.S.toString(),
            cookiePacketJunkSize = AmneziaPresets.S.toString(),
            initPacketMagicHeader = AmneziaPresets.H1,
            responsePacketMagicHeader = AmneziaPresets.H2,
            underloadPacketMagicHeader = AmneziaPresets.H3,
            transportPacketMagicHeader = AmneziaPresets.H4,
        )
    }

    fun withAmneziaFrom(source: EditableInterface): EditableInterface =
        copy(
            junkPacketCount = source.junkPacketCount,
            junkPacketMinSize = source.junkPacketMinSize,
            junkPacketMaxSize = source.junkPacketMaxSize,
            cookiePacketJunkSize = source.cookiePacketJunkSize,
            transportPacketJunkSize = source.transportPacketJunkSize,
            initPacketJunkSize = source.initPacketJunkSize,
            responsePacketJunkSize = source.responsePacketJunkSize,
            initPacketMagicHeader = source.initPacketMagicHeader,
            responsePacketMagicHeader = source.responsePacketMagicHeader,
            underloadPacketMagicHeader = source.underloadPacketMagicHeader,
            transportPacketMagicHeader = source.transportPacketMagicHeader,
            i1 = source.i1,
            i2 = source.i2,
            i3 = source.i3,
            i4 = source.i4,
            i5 = source.i5,
            headerProtectionKey = source.headerProtectionKey,
            contentPaddingAddition = source.contentPaddingAddition,
            rekeyAfterTime = source.rekeyAfterTime,
            rekeyTimeout = source.rekeyTimeout,
            rejectAfterTime = source.rejectAfterTime,
            keepaliveTimeout = source.keepaliveTimeout,
            maxHandshakeAttempts = source.maxHandshakeAttempts,
            randomTrailers = source.randomTrailers,
            disableCookies = source.disableCookies,
        )

    fun resetAmneziaProperties(): EditableInterface {
        return copy(
            junkPacketCount = "",
            junkPacketMinSize = "",
            junkPacketMaxSize = "",
            initPacketJunkSize = "",
            responsePacketJunkSize = "",
            transportPacketJunkSize = "",
            cookiePacketJunkSize = "",
            initPacketMagicHeader = "",
            responsePacketMagicHeader = "",
            underloadPacketMagicHeader = "",
            transportPacketMagicHeader = "",
            i1 = "",
            i2 = "",
            i3 = "",
            i4 = "",
            i5 = "",
            headerProtectionKey = "",
            contentPaddingAddition = "",
            rekeyAfterTime = "",
            rekeyTimeout = "",
            rejectAfterTime = "",
            keepaliveTimeout = "",
            maxHandshakeAttempts = "",
            randomTrailers = "",
            disableCookies = "",
        )
    }

    fun isAmneziaCompatibilityModeSet(): Boolean {
        return (initPacketJunkSize.toIntOrNull() ?: 0) == 0 &&
            (responsePacketJunkSize.toIntOrNull() ?: 0) == 0 &&
            initPacketMagicHeader.toLongOrNull() == AmneziaPresets.H1.toLong() &&
            responsePacketMagicHeader.toLongOrNull() == AmneziaPresets.H2.toLong() &&
            underloadPacketMagicHeader.toLongOrNull() == AmneziaPresets.H3.toLong() &&
            transportPacketMagicHeader.toLongOrNull() == AmneziaPresets.H4.toLong()
    }

    fun ensureAmneziaBaseParameters(): EditableInterface {
        return copy(
            junkPacketCount = junkPacketCount.ifBlank { AmneziaPresets.JC.toString() },
            junkPacketMinSize = junkPacketMinSize.ifBlank { AmneziaPresets.JMIN.toString() },
            junkPacketMaxSize = junkPacketMaxSize.ifBlank { AmneziaPresets.JMAX.toString() },
            initPacketJunkSize = initPacketJunkSize.ifBlank { AmneziaPresets.S.toString() },
            responsePacketJunkSize = responsePacketJunkSize.ifBlank { AmneziaPresets.S.toString() },
            transportPacketJunkSize =
                transportPacketJunkSize.ifBlank { AmneziaPresets.S.toString() },
            cookiePacketJunkSize = cookiePacketJunkSize.ifBlank { AmneziaPresets.S.toString() },
            initPacketMagicHeader = initPacketMagicHeader.ifBlank { AmneziaPresets.H1 },
            responsePacketMagicHeader = responsePacketMagicHeader.ifBlank { AmneziaPresets.H2 },
            underloadPacketMagicHeader = underloadPacketMagicHeader.ifBlank { AmneziaPresets.H3 },
            transportPacketMagicHeader = transportPacketMagicHeader.ifBlank { AmneziaPresets.H4 },
        )
    }

    /** Sends packets that look like [mimic] before each handshake. */
    fun setMimic(mimic: AmneziaPresets.Mimic): EditableInterface =
        ensureAmneziaBaseParameters().copy(i1 = mimic.i1, i2 = mimic.i2.orEmpty())

    companion object {
        fun from(i: InterfaceSection): EditableInterface {
            val pubKey =
                if (i.privateKey.isNotBlank()) {
                    try {
                        Config.generatePublicKeyFromPrivateKey(i.privateKey)
                    } catch (e: Exception) {
                        ""
                    }
                } else ""

            return EditableInterface(
                privateKey = i.privateKey,
                publicKey = pubKey,
                addresses = i.address?.trim() ?: "",
                dnsServers = i.dns?.trim() ?: "",
                listenPort = i.listenPort?.toString() ?: "",
                mtu = i.mtu?.toString() ?: "",
                includedApplications = i.includedApplications.orEmpty().toSet(),
                excludedApplications = i.excludedApplications.orEmpty().toSet(),
                preUp = i.preUp?.joinAndTrim() ?: "",
                postUp = i.postUp?.joinAndTrim() ?: "",
                preDown = i.preDown?.joinAndTrim() ?: "",
                postDown = i.postDown?.joinAndTrim() ?: "",
                junkPacketCount = i.jC?.toString() ?: "",
                junkPacketMinSize = i.jMin?.toString() ?: "",
                junkPacketMaxSize = i.jMax?.toString() ?: "",
                initPacketJunkSize = i.s1?.toString() ?: "",
                responsePacketJunkSize = i.s2?.toString() ?: "",
                cookiePacketJunkSize = i.s3?.toString() ?: "",
                transportPacketJunkSize = i.s4?.toString() ?: "",
                initPacketMagicHeader = i.h1 ?: "",
                responsePacketMagicHeader = i.h2 ?: "",
                underloadPacketMagicHeader = i.h3 ?: "",
                transportPacketMagicHeader = i.h4 ?: "",
                i1 = i.i1 ?: "",
                i2 = i.i2 ?: "",
                i3 = i.i3 ?: "",
                i4 = i.i4 ?: "",
                i5 = i.i5 ?: "",
                headerProtectionKey = i.headerProtectionKey ?: "",
                contentPaddingAddition = i.contentPaddingAddition ?: "",
                rekeyAfterTime = i.rekeyAfterTime ?: "",
                rekeyTimeout = i.rekeyTimeout ?: "",
                rejectAfterTime = i.rejectAfterTime ?: "",
                keepaliveTimeout = i.keepaliveTimeout ?: "",
                maxHandshakeAttempts = i.maxHandshakeAttempts ?: "",
                randomTrailers = i.randomTrailers ?: "",
                disableCookies = i.disableCookies ?: "",
            )
        }
    }
}

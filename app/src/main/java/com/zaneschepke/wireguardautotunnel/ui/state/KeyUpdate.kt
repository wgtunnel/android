package com.zaneschepke.wireguardautotunnel.ui.state

import com.wgtunnel.parser.Config
import com.wgtunnel.parser.crypto.Key

data class KeyUpdate(
    val privateKey: Boolean = false,
    val peers: List<PeerKeyUpdate> = emptyList(),
) {
    val isEmpty: Boolean
        get() = !privateKey && peers.isEmpty()
}

data class PeerKeyUpdate(val index: Int, val publicKey: Boolean, val presharedKey: Boolean)

/**
 * Takes the keys from [scanned] and keeps everything else. Peers are matched by order and scanned
 * peers not included in the draft are ignored. Blank scanned keys leave the current ones in place.
 *
 * @throws IllegalArgumentException if a scanned key is not a valid key
 */
fun EditableConfig.withKeysFrom(scanned: Config): Pair<EditableConfig, KeyUpdate> {
    val privateKey = scanned.`interface`.privateKey.trim().checkedKey()
    val privateChanged = privateKey.isNotEmpty() && privateKey != `interface`.privateKey.trim()
    val updatedInterface =
        if (privateChanged) {
            `interface`.copy(
                privateKey = privateKey,
                publicKey = Config.generatePublicKeyFromPrivateKey(privateKey),
            )
        } else `interface`

    val peerUpdates = mutableListOf<PeerKeyUpdate>()
    val updatedPeers = peers.mapIndexed { index, peer ->
        val source = scanned.peers.getOrNull(index) ?: return@mapIndexed peer
        val publicKey = source.publicKey.trim().checkedKey()
        val presharedKey = source.presharedKey?.trim().orEmpty().checkedKey()
        val publicChanged = publicKey.isNotEmpty() && publicKey != peer.publicKey.trim()
        val presharedChanged = presharedKey.isNotEmpty() && presharedKey != peer.preSharedKey.trim()
        if (!publicChanged && !presharedChanged) return@mapIndexed peer
        peerUpdates += PeerKeyUpdate(index, publicChanged, presharedChanged)
        peer.copy(
            publicKey = if (publicChanged) publicKey else peer.publicKey,
            preSharedKey = if (presharedChanged) presharedKey else peer.preSharedKey,
        )
    }

    return copy(`interface` = updatedInterface, peers = updatedPeers) to
        KeyUpdate(privateChanged, peerUpdates)
}

/**
 * Whether [scanned] may belong to a different tunnel than this one (a different peer count, or
 * neither a peer public key nor an address in common). Endpoints aren't compared since users often
 * change them.
 */
fun EditableConfig.mayBeOtherTunnel(scanned: Config): Boolean {
    val addresses = `interface`.addresses.addressSet()
    if (addresses.isEmpty() && peers.all { it.publicKey.isBlank() }) return false
    if (scanned.peers.size != peers.size) return true

    val peerKeyMatches =
        peers.zip(scanned.peers).any { [peer, source] ->
            peer.publicKey.isNotBlank() && peer.publicKey.trim() == source.publicKey.trim()
        }
    val addressMatches =
        addresses.intersect(scanned.`interface`.address.orEmpty().addressSet()).isNotEmpty()
    return !peerKeyMatches && !addressMatches
}

private fun String.addressSet(): Set<String> =
    split(",").map { it.substringBefore("/").trim().lowercase() }.filter { it.isNotEmpty() }.toSet()

private fun String.checkedKey(): String {
    if (isNotEmpty()) {
        try {
            Key.fromBase64(this)
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid key", e)
        }
    }
    return this
}

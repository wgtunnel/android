package com.zaneschepke.wireguardautotunnel

import com.zaneschepke.wireguardautotunnel.data.entity.TunnelConfig as Entity
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig as Domain
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Canary: the WireGuard private key must never appear in an entity's toString — logcatter exports
 * logcat, and a single interpolated entity would leak it into a shareable bug report.
 */
class RedactionTest {

    private val canaryKey = "GAFakesyntheticprivatekeycanary00000000000000000=" // 44-char base64 shape

    @Test
    fun `domain TunnelConfig toString redacts quickConfig`() {
        val t = Domain(id = 7, name = "t", quickConfig = "[Interface]\nPrivateKey = $canaryKey\n")
        assertFalse(t.toString().contains(canaryKey))
        assertFalse(t.toString().contains("PrivateKey ="))
    }

    @Test
    fun `entity TunnelConfig toString redacts quickConfig`() {
        val t = Entity(id = 7, name = "t", quickConfig = "[Interface]\nPrivateKey = $canaryKey\n")
        assertFalse(t.toString().contains(canaryKey))
        assertFalse(t.toString().contains("PrivateKey ="))
    }
}

package com.zaneschepke.logcatter

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The logcat line filter must drop lines carrying key material in common encodings. */
class SecretFilterTest {

    private val reader = LogcatStreamReader(0, LogFileManager("build/tmp-test-logs", 1024, 4096, "test", "test"))

    // 44-char base64 WireGuard private key shape
    private val b64Key = "GAFakesyntheticprivatekeycanary00000000000000000="
    private val b64UrlKey = "GAFakesyntheticprivatekeycanary00000000000000000-" // base64url alphabet
    private val hexKey = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"

    @Test
    fun `labeled private key line dropped`() {
        assertFalse(reader.shouldLog("E/WireGuard: PrivateKey = $b64Key"))
        assertFalse(reader.shouldLog("D/parse: quick_config: [Interface] PrivateKey=$b64Key"))
        assertFalse(reader.shouldLog("psk: $b64Key"))
    }

    @Test
    fun `bare key at end of line dropped`() {
        assertFalse(reader.shouldLog("E/dump: $b64Key"))
        assertFalse(reader.shouldLog("E/dump: $b64Key,"))
        assertFalse(reader.shouldLog("E/dump: \"$b64Key\""))
    }

    @Test
    fun `key starting with slash or plus still dropped`() {
        // leading '/' or '+' has no word boundary — the old \b pattern missed these
        val slashKey = "/AFakesyntheticprivatekeycanary0000000000000000="
        assertFalse(reader.shouldLog("E/dump: $slashKey"))
    }

    @Test
    fun `base64url and hex encodings dropped`() {
        assertFalse(reader.shouldLog("E/dump: $b64UrlKey"))
        assertFalse(reader.shouldLog("E/dump: $hexKey"))
    }

    @Test
    fun `base64url key with hyphen in the middle dropped`() {
        // F22 regression: a mid-key '-' used to split the 44-char key into two sub-40 runs that
        // evaded the {40,} match because '-' was a range operator in the char class
        val midHyphen = "GAFakesyntheticprivatekeycanary00000000000-00000="
        assertFalse(reader.shouldLog("E/dump: $midHyphen"))
        assertFalse(SecretPatterns.containsSecret("E/dump: ordinary line"))
        assertTrue(SecretPatterns.containsSecret("E/dump: $midHyphen"))
    }

    @Test
    fun `key embedded in a longer base64 blob still dropped`() {
        val blob = "prefix${b64Key}suffix-more-base64-chars"
        assertFalse(reader.shouldLog("E/dump: $blob"))
    }

    @Test
    fun `compact PrivateKey=value form dropped`() {
        assertFalse(reader.shouldLog("E/parse: PrivateKey=$b64Key"))
    }

    @Test
    fun `ordinary log lines kept`() {
        assertTrue(reader.shouldLog("D/FailoverCoordinator: episode opened for tunnel 7"))
        assertTrue(reader.shouldLog("I/Activity: resumed"))
    }
}

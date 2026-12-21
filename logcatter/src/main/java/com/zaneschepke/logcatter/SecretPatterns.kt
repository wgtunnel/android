package com.zaneschepke.logcatter

/**
 * Defense-in-depth: never let WireGuard key material (or config blobs that embed it) into the
 * captured log stream or an exported zip. Base64 32-byte keys are 44 chars ending in '='. A line
 * matching any pattern is dropped/redacted as a whole.
 *
 * Shared by [LogcatStreamReader] (live stream) and [LogFileManager] (exported zips), so old
 * on-disk log files are filtered at export time too (F9).
 */
object SecretPatterns {
    val patterns =
        listOf(
            Regex("""(?i)private[-_ ]?key|privkey|psk|pre[-_ ]?shared[-_ ]?key"""),
            Regex("""(?i)quick[-_ ]?config"""),
            // base64 32-byte key (44 chars w/ padding); 40+ chars so keys EMBEDDED in longer
            // base64 blobs also match (lookbehind/lookahead only exclude a base64 char directly
            // adjacent, so 'PrivateKey=<key>' matches — '=' is not in the class)
            Regex("""(?<![A-Za-z0-9+/])[A-Za-z0-9+/]{40,}={0,2}"""),
            // base64url variant (may be unpadded). F22: the hyphen must be LAST in the class —
            // '[A-Za-z0-9\\-_]' parses '\\' to '_' as a RANGE and silently drops '-' from the
            // class, letting mid-key hyphens split a 44-char key into two sub-40 runs that evade
            // the {40,} match.
            Regex("""(?<![A-Za-z0-9_-])[A-Za-z0-9_-]{40,}={0,2}"""),
            // hex-encoded key (>= 28 bytes worth of hex)
            Regex("""(?<![0-9a-fA-F])[0-9a-fA-F]{56,}"""),
        )

    fun containsSecret(line: String): Boolean = patterns.any { it.containsMatchIn(line) }
}

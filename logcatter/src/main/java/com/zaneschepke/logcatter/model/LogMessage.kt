package com.zaneschepke.logcatter.model

import java.time.Instant

data class LogMessage(
    val time: Instant,
    val pid: String,
    val tid: String,
    val level: LogLevel,
    val tag: String,
    val message: String,
) {
    override fun toString(): String {
        return "$time $pid $tid $level $tag message= $message"
    }

    companion object {
        // lines that are not logcat entries, like buffer dividers or logcat errors, are kept whole
        fun from(logcatLine: String): LogMessage {
            val parts = logcatLine.trim().split(WHITESPACE, limit = 5)
            val time = parts[0].toInstantOrNull()
            if (time == null || parts.size < 5) {
                return LogMessage(Instant.now(), "0", "0", LogLevel.VERBOSE, "System", logcatLine)
            }
            // short tags are padded before the colon, as in "Tag     : message"
            val rest = parts[4]
            val separator = rest.indexOf(": ").takeIf { it >= 0 } ?: rest.length
            return LogMessage(
                time,
                parts[1],
                parts[2],
                LogLevel.fromSignifier(parts[3]),
                rest.substring(0, separator).trim().removeSuffix(":"),
                rest.substring(minOf(separator + 2, rest.length)),
            )
        }

        private val WHITESPACE = Regex("\\s+")

        private fun String.toInstantOrNull(): Instant? {
            val seconds = substringBefore('.').toLongOrNull() ?: return null
            val millis = substringAfter('.', "").take(3).padEnd(3, '0').toLongOrNull() ?: 0L
            return Instant.ofEpochSecond(seconds, millis * 1_000_000L)
        }
    }
}

package com.zaneschepke.logcatter

import com.zaneschepke.logcatter.model.LogMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class LogcatStreamReader(private val pid: Int, private val fileManager: LogFileManager) {
    @Volatile private var process: Process? = null

    // epoch time of the last line read, so a restarted logcat resumes where the last one stopped
    private var lastTime: String? = null
    private val linesAtLastTime = HashSet<String>()

    private val noisy =
        listOf(
            "SamsungIME",
            "SmartManager",
            "InputMethod",
            "SurfaceFlinger",
            "WindowManager",
            "ActivityManager",
            "SystemServer",
            "PackageManager",
            "Choreographer",
            "HWUI",
            "OpenGL",
            "RenderThread",
            "setRequestedFrameRate",
            "InsetsController",
            "InsetsSourceConsumer",
            "ImeTracker",
            "NativeCustomFrequencyManager",
            "BpCustomFrequencyManager",
            "WindowOnBackDispatcher",
            "InputTransport",
            "DecorView",
            "ViewRootImpl",
            "BBA2",
            "LOTTIE",
            "ProfileInstaller",
            "WM-",
            "WorkManager",
        )

    private val noisyIgnoreCase =
        listOf(
            "Samsung",
            "SPen",
            "SmartView",
            " Knox",
            "MDM",
            "qdgralloc",
            "AdrenoVK",
            "BLASTBufferQueue",
            "SurfaceComposerClient",
            "BufferQueueProducer",
            "VRI[",
        )

    // Defense-in-depth: never let WireGuard key material (or config blobs that embed it) into the
    // captured log stream. Base64 32-byte keys are 44 chars ending in '='. Drops the whole line.
    private val secretPatterns =
        listOf(
            Regex("""(?i)private[-_ ]?key|privkey|psk|pre[-_ ]?shared[-_ ]?key"""),
            Regex("""(?i)quick[-_ ]?config"""),
            // base64 32-byte key (44 chars w/ padding); 40+ chars so keys EMBEDDED in longer
            // base64 blobs also match (lookbehind/lookahead only exclude a base64 char directly
            // adjacent, so 'PrivateKey=<key>' matches — '=' is not in the class)
            Regex("""(?<![A-Za-z0-9+/])[A-Za-z0-9+/]{40,}={0,2}"""),
            // base64url variant (may be unpadded)
            Regex("""(?<![A-Za-z0-9\-_])[A-Za-z0-9\-_]{40,}={0,2}"""),
            // hex-encoded key (>= 28 bytes worth of hex)
            Regex("""(?<![0-9a-fA-F])[0-9a-fA-F]{56,}"""),
        )

    fun shouldLog(line: String): Boolean =
        noisy.none { line.contains(it) } &&
            noisyIgnoreCase.none { line.contains(it, true) } &&
            secretPatterns.none { it.containsMatchIn(line) }

    // skips everything logged before now on the next read
    fun resumeFromNow() {
        val now = System.currentTimeMillis()
        lastTime = "${now / 1000}.${(now % 1000).toString().padStart(3, '0')}"
        linesAtLastTime.clear()
    }

    // reads until logcat exits or stop is called and returns logcat's exit code
    suspend fun read(onMessage: suspend (LogMessage) -> Unit): Int =
        withContext(Dispatchers.IO) {
            val resumeTime = lastTime
            val process =
                ProcessBuilder(
                        "logcat",
                        "-v",
                        "epoch",
                        "--pid=$pid",
                        "-b",
                        "main",
                        "-b",
                        "crash",
                        "-T",
                        resumeTime ?: "300",
                    )
                    .redirectErrorStream(true)
                    .start()
            this@LogcatStreamReader.process = process
            try {
                ensureActive()
                val reader = process.inputStream.bufferedReader()
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isBlank() || !shouldLog(line)) continue
                    val time = line.trimStart().substringBefore(' ')
                    if (time.firstOrNull()?.isDigit() == true && '.' in time) {
                        if (time == resumeTime && line in linesAtLastTime) continue
                        if (time != lastTime) {
                            lastTime = time
                            linesAtLastTime.clear()
                        }
                        linesAtLastTime.add(line)
                    } else if (resumeTime != null && line.startsWith("---------")) {
                        continue
                    }
                    fileManager.writeLog(line, flush = !reader.ready())
                    onMessage(LogMessage.from(line))
                }
            } finally {
                process.destroy()
                this@LogcatStreamReader.process = null
                fileManager.flush()
            }
            process.waitFor()
        }

    fun stop() {
        process?.destroy()
    }
}

package com.zaneschepke.logcatter

import co.touchlab.kermit.Logger
import com.zaneschepke.logcatter.model.LogMessage
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val log = Logger.withTag("LogcatManager")

class LogcatManager(
    pid: Int,
    logDir: String,
    maxFileSize: Long,
    maxFolderSize: Long,
    appVersion: String,
    flavor: String,
) : LogReader {
    private val logScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val fileManager = LogFileManager(logDir, maxFileSize, maxFolderSize, appVersion, flavor)
    private val logcatReader = LogcatStreamReader(pid, fileManager)
    private var logJob: Job? = null
    private var hasStarted = false

    private val mutex = Mutex()

    private val _bufferedLogs =
        MutableSharedFlow<LogMessage>(
            replay = 10_000,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    override val bufferedLogs: SharedFlow<LogMessage> = _bufferedLogs.asSharedFlow()

    override suspend fun start() {
        mutex.withLock {
            if (logJob != null) return
            // the first start backfills recent lines, later ones skip what was logged while off
            if (hasStarted) logcatReader.resumeFromNow()
            hasStarted = true
            logJob = logScope.launch { readWithRestarts() }
        }
    }

    // logcat exits when it falls too far behind or the log daemon restarts, so keep it running
    private suspend fun readWithRestarts() {
        var backoff = MIN_BACKOFF
        while (true) {
            val startedAt = TimeSource.Monotonic.markNow()
            val reason =
                try {
                    "exit code ${logcatReader.read { _bufferedLogs.emit(it) }}"
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.toString()
                }
            backoff = if (startedAt.elapsedNow() > STABLE_RUN) MIN_BACKOFF else backoff * 2
            backoff = backoff.coerceAtMost(MAX_BACKOFF)
            log.w { "Logcat reader stopped ($reason), restarting in $backoff" }
            delay(backoff)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override suspend fun stop() {
        mutex.withLock {
            val job = logJob ?: return
            logJob = null
            job.cancel()
            logcatReader.stop()
            job.join()
            fileManager.close()
            _bufferedLogs.resetReplayCache()
        }
    }

    override suspend fun zipLogFiles(path: String) {
        fileManager.zipLogs(path)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override suspend fun clearBufferedLogs() {
        _bufferedLogs.resetReplayCache()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override suspend fun deleteAndClearLogs() {
        fileManager.deleteAllLogs()
        _bufferedLogs.resetReplayCache()
    }

    private companion object {
        val MIN_BACKOFF = 1.seconds
        val MAX_BACKOFF = 1.minutes
        val STABLE_RUN = 1.minutes
    }
}

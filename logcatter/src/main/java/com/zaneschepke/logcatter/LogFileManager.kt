package com.zaneschepke.logcatter

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class LogFileManager(
    private val logDir: String,
    private val maxFileSize: Long,
    private val maxFolderSize: Long,
    private val appVersion: String,
    private val flavor: String,
) {
    // serializes the reader's writes with zip, delete and close from other callers
    private val mutex = Mutex()
    private var outputStream: OutputStream? = null
    private var currentSize = 0L

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")
    private val lineSeparator = System.lineSeparator().toByteArray()

    suspend fun writeLog(line: String, flush: Boolean) = locked {
        val stream = outputStream ?: openFile()
        val bytes = line.toByteArray()
        stream.write(bytes)
        stream.write(lineSeparator)
        currentSize += bytes.size + lineSeparator.size
        if (currentSize >= maxFileSize) {
            closeFile()
        } else if (flush) {
            stream.flush()
        }
    }

    suspend fun flush() = locked { outputStream?.flush() }

    suspend fun close() = locked { closeFile() }

    suspend fun zipLogs(zipFilePath: String) = locked {
        closeFile()
        val sourceDir = File(logDir)
        if (!sourceDir.isDirectory) return@locked
        ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFilePath))).use { zos ->
            sourceDir.walkTopDown().forEach { file ->
                val relativePath =
                    file.absolutePath.removePrefix(sourceDir.absolutePath).removePrefix("/")
                zos.putNextEntry(ZipEntry("$relativePath${if (file.isDirectory) "/" else ""}"))
                if (file.isFile) {
                    // F9: pre-upgrade log files were written unfiltered — redact secret-bearing
                    // lines at export time too, not just on the live stream.
                    file.bufferedReader().use { r ->
                        r.lineSequence().forEach { line ->
                            if (!SecretPatterns.containsSecret(line)) {
                                zos.write(line.toByteArray())
                                zos.write('\n'.code)
                            }
                        }
                    }
                }
            }
        }
    }

    suspend fun deleteAllLogs() = locked {
        closeFile()
        File(logDir).listFiles()?.forEach { it.delete() }
    }

    private suspend fun <T> locked(block: () -> T): T =
        withContext(Dispatchers.IO) { mutex.withLock { block() } }

    private fun openFile(): OutputStream {
        val dir = File(logDir).apply { mkdirs() }
        val latest =
            dir.listFiles { f -> f.isFile && f.name.startsWith("logcat_") }
                ?.maxByOrNull { it.lastModified() }
        val stream =
            if (latest != null && latest.length() < maxFileSize) {
                currentSize = latest.length()
                FileOutputStream(latest, true).buffered(BUFFER_SIZE)
            } else {
                trimFolder(dir)
                val name =
                    "logcat_${LocalDateTime.now().format(dateFormatter)}_v${appVersion}_$flavor.txt"
                val header = buildString {
                    appendLine("=== WG Tunnel Logcat ===")
                    appendLine("Version : $appVersion ($flavor)")
                    appendLine("Started : ${LocalDateTime.now()}")
                    appendLine("=========================")
                    appendLine()
                }
                currentSize = header.length.toLong()
                FileOutputStream(File(dir, name)).buffered(BUFFER_SIZE).apply {
                    write(header.toByteArray())
                }
            }
        outputStream = stream
        return stream
    }

    // leaves room for one more full file within the folder limit
    private fun trimFolder(dir: File) {
        val files = dir.listFiles { f -> f.isFile }?.sortedBy { it.lastModified() } ?: return
        var size = files.sumOf { it.length() }
        for (file in files) {
            if (size + maxFileSize <= maxFolderSize) break
            size -= file.length()
            file.delete()
        }
    }

    private fun closeFile() {
        try {
            outputStream?.close()
        } catch (_: Exception) {}
        outputStream = null
        currentSize = 0L
    }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
    }
}

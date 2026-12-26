package com.zaneschepke.wireguardautotunnel.data.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import co.touchlab.kermit.Logger
import com.wgtunnel.backup.BackupArchive
import com.wgtunnel.backup.BackupManifest
import com.wgtunnel.backup.DecodedBackup
import com.zaneschepke.wireguardautotunnel.BuildConfig
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.core.orchestration.AutoTunnelCoordinator
import com.zaneschepke.wireguardautotunnel.core.orchestration.TunnelCoordinator
import com.zaneschepke.wireguardautotunnel.core.tunnel.TunnelProvider
import com.zaneschepke.wireguardautotunnel.data.AppDatabase
import com.zaneschepke.wireguardautotunnel.domain.repository.LockdownSettingsRepository
import com.zaneschepke.wireguardautotunnel.util.FileUtils
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private val log = Logger.withTag("DatabaseBackup")

sealed interface BackupWriteResult {
    data object Success : BackupWriteResult

    data class SavedToDownloads(val fileName: String) : BackupWriteResult

    data object Failed : BackupWriteResult
}

sealed interface RestoreResult {
    data object Success : RestoreResult

    data object WrongPassword : RestoreResult

    data object InvalidFile : RestoreResult

    data object NewerVersion : RestoreResult

    data object WrongPlatform : RestoreResult

    data object PasswordRequired : RestoreResult

    data object Failed : RestoreResult
}

class DatabaseBackup(
    private val context: Context,
    private val database: AppDatabase,
    private val tunnelCoordinator: TunnelCoordinator,
    private val autoTunnelCoordinator: AutoTunnelCoordinator,
    private val tunnelProvider: TunnelProvider,
    private val lockdownRepository: LockdownSettingsRepository,
    private val fileUtils: FileUtils,
    private val ioDispatcher: CoroutineDispatcher,
) {
    fun newBackupFileName(): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.US).format(Date())
        return "wgtunnel-backup-$stamp.zip"
    }

    suspend fun backupTo(uri: Uri?, password: String?): BackupWriteResult =
        withContext(ioDispatcher) {
            val snapshot =
                try {
                    snapshotDatabase()
                } catch (error: Exception) {
                    ensureActive()
                    log.e(error) { "Backup snapshot failed" }
                    return@withContext BackupWriteResult.Failed
                }
            try {
                val bytes = snapshot.readBytes()
                val version =
                    BackupArchive.sqliteUserVersion(bytes)
                        ?: return@withContext BackupWriteResult.Failed
                val manifest =
                    BackupManifest(
                        platform = BackupArchive.PLATFORM_ANDROID,
                        schemaVersion = version,
                        appVersionName = BuildConfig.VERSION_NAME,
                        encrypted = !password.isNullOrBlank(),
                    )
                if (uri != null) {
                    // Built before the file is opened, so a slow key derivation or a failure
                    // can't leave a partial backup behind
                    val archive =
                        ByteArrayOutputStream()
                            .also { BackupArchive.write(it, bytes, manifest, password) }
                            .toByteArray()
                    try {
                        val stream =
                            context.contentResolver.openOutputStream(uri, "wt")
                                ?: error("no output stream for the backup")
                        stream.use { it.write(archive) }
                    } catch (error: Exception) {
                        val _ = runCatching {
                            DocumentsContract.deleteDocument(context.contentResolver, uri)
                        }
                        throw error
                    }
                    BackupWriteResult.Success
                } else {
                    val name = newBackupFileName()
                    val file = File(context.cacheDir, name)
                    val exported =
                        try {
                            file.outputStream().use {
                                BackupArchive.write(it, bytes, manifest, password)
                            }
                            fileUtils.exportFile(file, uri = null, FileUtils.ZIP_FILE_MIME_TYPE)
                        } finally {
                            file.delete()
                        }
                    if (exported.isSuccess) BackupWriteResult.SavedToDownloads(name)
                    else BackupWriteResult.Failed
                }
            } catch (error: Exception) {
                ensureActive()
                log.e(error) { "Backup write failed" }
                BackupWriteResult.Failed
            } finally {
                snapshot.delete()
                File(snapshot.path + "-wal").delete()
                File(snapshot.path + "-shm").delete()
            }
        }

    suspend fun restore(uri: Uri, password: String?): RestoreResult =
        withContext(ioDispatcher) {
            val decoded =
                try {
                    val bytes = readLimited(uri) ?: return@withContext RestoreResult.InvalidFile
                    val name = displayName(uri)
                    val encrypted = BackupArchive.isEncrypted(bytes, name)
                    if (encrypted && password.isNullOrBlank()) {
                        return@withContext RestoreResult.PasswordRequired
                    }
                    val appSchema = database.openHelper.readableDatabase.version
                    BackupArchive.read(
                        bytes,
                        name,
                        // A password typed for an unencrypted backup isn't needed
                        password.takeIf { encrypted },
                        BackupArchive.PLATFORM_ANDROID,
                        appSchema,
                    )
                } catch (error: Exception) {
                    ensureActive()
                    log.e(error) { "Reading the backup failed" }
                    return@withContext RestoreResult.InvalidFile
                }
            when (decoded) {
                is DecodedBackup.Ok ->
                    try {
                        // Once started it finishes, so leaving the screen can't turn off the kill
                        // switch and auto tunnel without staging the restore
                        withContext(NonCancellable) { stopVpnAndStage(decoded.database) }
                        RestoreResult.Success
                    } catch (error: Exception) {
                        ensureActive()
                        log.e(error) { "Restore failed" }
                        RestoreResult.Failed
                    }
                DecodedBackup.WrongPassword -> RestoreResult.WrongPassword
                DecodedBackup.NewerVersion -> RestoreResult.NewerVersion
                DecodedBackup.WrongPlatform -> RestoreResult.WrongPlatform
                DecodedBackup.Invalid -> RestoreResult.InvalidFile
            }
        }

    /**
     * Copies the open database without closing it. A transaction on the live connection blocks
     * writers while the files are copied. `wal_checkpoint` inside that transaction is a no-op, so
     * the copy is checkpointed on its own connection.
     */
    private fun snapshotDatabase(): File {
        val dbFile = context.getDatabasePath(context.getString(R.string.db_name))
        val sqlite = database.openHelper.writableDatabase
        val snapshot = File.createTempFile("wgtunnel-backup-", ".sqlite3", context.cacheDir)
        val _ = runCatching { sqlite.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() } }
        sqlite.beginTransaction()
        try {
            dbFile.copyTo(snapshot, overwrite = true)
            copySidecar(dbFile, snapshot, "-wal")
            copySidecar(dbFile, snapshot, "-shm")
            sqlite.setTransactionSuccessful()
        } finally {
            sqlite.endTransaction()
        }
        foldWal(snapshot)
        return snapshot
    }

    /**
     * Stages the restored database for [applyPendingRestore] on the next start. The live database
     * stays open until the process restarts, so nothing reads a closed database and there is never
     * a moment without a database file.
     */
    private suspend fun stopVpnAndStage(databaseBytes: ByteArray) {
        val staged = stagedFile(context)
        val partial = File(staged.path + ".tmp")
        // Written under a temporary name so a partial write is never applied
        partial.writeBytes(databaseBytes)
        val killSwitch = lockdownRepository.getLockdownSettings()
        val autoTunnelEnabled = autoTunnelCoordinator.isEnabled()
        try {
            autoTunnelCoordinator.disable()
            tunnelProvider.disableKillSwitch().getOrThrow()
            tunnelCoordinator.stopActiveTunnels()
            if (!partial.renameTo(staged)) error("Could not stage restored database")
        } catch (error: Throwable) {
            partial.delete()
            staged.delete()
            // Nothing was staged, so put back what the restore turned off
            if (killSwitch.enabled) {
                tunnelProvider.applyKillSwitch(killSwitch).onFailure {
                    log.e(it) { "Failed to turn the kill switch back on after a failed restore" }
                }
            }
            if (autoTunnelEnabled) autoTunnelCoordinator.enable()
            throw error
        }
    }

    private fun displayName(uri: Uri): String? {
        val cursor =
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            ) ?: return null
        cursor.use {
            if (!it.moveToFirst()) return null
            val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index < 0) return null
            return it.getString(index)
        }
    }

    private fun readLimited(uri: Uri): ByteArray? {
        val input = context.contentResolver.openInputStream(uri) ?: return null
        return input.use { stream ->
            val out = ByteArrayOutputStream()
            val chunk = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0
            while (true) {
                val read = stream.read(chunk)
                if (read < 0) break
                total += read
                if (total > BackupArchive.MAX_BACKUP_BYTES) return null
                out.write(chunk, 0, read)
            }
            out.toByteArray()
        }
    }

    private fun foldWal(snapshot: File) {
        val wal = File(snapshot.path + "-wal")
        val shm = File(snapshot.path + "-shm")
        if (!wal.exists() || wal.length() == 0L) {
            wal.delete()
            shm.delete()
            return
        }
        SQLiteDatabase.openDatabase(snapshot.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
            .use { copy ->
                copy.rawQuery("PRAGMA wal_checkpoint(FULL)", null).use { it.moveToFirst() }
            }
        wal.delete()
        shm.delete()
    }

    private fun copySidecar(dbFile: File, snapshot: File, suffix: String) {
        val source = File(dbFile.path + suffix)
        if (source.exists()) source.copyTo(File(snapshot.path + suffix), overwrite = true)
    }

    companion object {
        private fun stagedFile(context: Context): File {
            val dbFile = context.getDatabasePath(context.getString(R.string.db_name))
            return File(dbFile.parentFile, "${dbFile.name}.restore")
        }

        /** Moves a staged restore into place. Must run before the database is first opened. */
        fun applyPendingRestore(context: Context) {
            val staged = stagedFile(context)
            if (!staged.exists()) return
            val dbFile = context.getDatabasePath(context.getString(R.string.db_name))
            runCatching {
                // The old database's WAL must go first, or SQLite would replay it onto the
                // restored file
                listOf("-wal", "-shm", "-journal").forEach { File(dbFile.path + it).delete() }
                if (!staged.renameTo(dbFile)) {
                    staged.copyTo(dbFile, overwrite = true)
                    staged.delete()
                }
            }
                .onFailure { Log.e("DatabaseBackup", "Failed to apply restored database", it) }
        }
    }
}

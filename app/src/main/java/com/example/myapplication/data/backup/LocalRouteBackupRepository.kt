package com.example.myapplication.data.backup

import android.annotation.TargetApi
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class LocalRouteBackupRepository(
    context: Context,
    private val snapshotStore: RouteSnapshotStore
) : RouteBackupRepository {

    private val appContext = context.applicationContext
    private val contentResolver = appContext.contentResolver
    private val filesDir = context.applicationContext.filesDir

    override suspend fun getLatestBackupInfo(userId: String): RouteBackupFileInfo? = withContext(Dispatchers.IO) {
        val file = latestBackupFile(userId)
        if (!file.exists()) return@withContext null

        val snapshot = runCatching {
            RouteBackupJsonCodec.decode(file.readText())
        }.getOrElse { error ->
            throw IllegalStateException("Файл резервной копии поврежден: ${error.message}", error)
        }
        RouteBackupFileInfo(
            filePath = file.absolutePath,
            exportedAt = snapshot.exportedAt,
            routeCount = snapshot.routes.size,
            waypointCount = snapshot.routes.sumOf { item -> item.waypoints.size },
            forecastCount = snapshot.routes.sumOf { item ->
                item.waypoints.sumOf { waypointItem -> waypointItem.forecasts.size }
            }
        )
    }

    override suspend fun exportBackup(userId: String): RouteBackupExportResult = withContext(Dispatchers.IO) {
        val snapshot = snapshotStore.buildSnapshot(userId)
        val file = latestBackupFile(userId)
        writeSnapshotToFile(file, snapshot)
        val downloadsPath = writeSnapshotToDownloads(snapshot)
        toExportResult(snapshot, downloadsPath)
    }

    override suspend fun exportBackupToUri(
        userId: String,
        destinationUri: Uri
    ): RouteBackupExportResult = withContext(Dispatchers.IO) {
        val snapshot = snapshotStore.buildSnapshot(userId)
        val file = latestBackupFile(userId)
        writeSnapshotToFile(file, snapshot)
        writeSnapshotToUri(destinationUri, snapshot)
        toExportResult(snapshot, file.absolutePath)
    }

    override suspend fun importLatestBackup(userId: String): RouteBackupImportResult = withContext(Dispatchers.IO) {
        val file = latestBackupFile(userId)
        check(file.exists()) { "Локальная резервная копия не найдена" }

        val snapshot = readSnapshotFromFile(file)
        snapshotStore.importSnapshot(userId, snapshot)
        toImportResult(snapshot, file.absolutePath)
    }

    override suspend fun importBackupFromUri(
        userId: String,
        sourceUri: Uri
    ): RouteBackupImportResult = withContext(Dispatchers.IO) {
        val snapshot = readSnapshotFromUri(sourceUri)
        snapshotStore.importSnapshot(userId, snapshot)
        val file = latestBackupFile(userId)
        writeSnapshotToFile(file, snapshot)
        toImportResult(snapshot, file.absolutePath)
    }

    private fun latestBackupFile(userId: String): File {
        return File(
            File(filesDir, "route-backups"),
            "${sanitizeForFileName(userId)}-routes-backup.json"
        )
    }

    private fun readSnapshotFromFile(file: File): RouteBackupSnapshot {
        return runCatching {
            RouteBackupJsonCodec.decode(file.readText())
        }.getOrElse { error ->
            throw IllegalStateException("Файл резервной копии поврежден: ${error.message}", error)
        }
    }

    private fun writeSnapshotToFile(
        file: File,
        snapshot: RouteBackupSnapshot
    ) {
        file.parentFile?.mkdirs()
        file.writeText(RouteBackupJsonCodec.encode(snapshot))
    }

    private fun readSnapshotFromUri(uri: Uri): RouteBackupSnapshot {
        val rawJson = contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
            reader.readText()
        } ?: throw IllegalStateException("Не удалось открыть выбранную резервную копию")

        return runCatching {
            RouteBackupJsonCodec.decode(rawJson)
        }.getOrElse { error ->
            throw IllegalStateException("Выбранная резервная копия повреждена: ${error.message}", error)
        }
    }

    private fun writeSnapshotToUri(
        uri: Uri,
        snapshot: RouteBackupSnapshot
    ) {
        val rawJson = RouteBackupJsonCodec.encode(snapshot)
        val stream = contentResolver.openOutputStream(uri)
            ?: throw IllegalStateException("Не удалось открыть выбранный документ для записи")
        stream.bufferedWriter().use { writer ->
            writer.write(rawJson)
        }
    }

    private fun writeSnapshotToDownloads(snapshot: RouteBackupSnapshot): String {
        val fileName = defaultBackupFileName(snapshot.exportedAt)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            writeSnapshotToDownloadsMediaStore(fileName, snapshot)
        } else {
            @Suppress("DEPRECATION")
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            downloadsDir.mkdirs()
            val file = File(downloadsDir, fileName)
            writeSnapshotToFile(file, snapshot)
            file.absolutePath
        }
    }

    @TargetApi(Build.VERSION_CODES.Q)
    private fun writeSnapshotToDownloadsMediaStore(
        fileName: String,
        snapshot: RouteBackupSnapshot
    ): String {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Не удалось создать файл в папке Загрузки")

        runCatching {
            writeSnapshotToUri(uri, snapshot)
            ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }.also { publishedValues ->
                contentResolver.update(uri, publishedValues, null, null)
            }
        }.onFailure { error ->
            contentResolver.delete(uri, null, null)
            throw error
        }

        return "${Environment.DIRECTORY_DOWNLOADS}/$fileName"
    }

    private fun toExportResult(
        snapshot: RouteBackupSnapshot,
        filePath: String
    ): RouteBackupExportResult {
        return RouteBackupExportResult(
            filePath = filePath,
            exportedAt = snapshot.exportedAt,
            routeCount = snapshot.routes.size,
            waypointCount = snapshot.routes.sumOf { item -> item.waypoints.size },
            forecastCount = snapshot.routes.sumOf { item ->
                item.waypoints.sumOf { waypointItem -> waypointItem.forecasts.size }
            }
        )
    }

    private fun toImportResult(
        snapshot: RouteBackupSnapshot,
        filePath: String
    ): RouteBackupImportResult {
        return RouteBackupImportResult(
            filePath = filePath,
            exportedAt = snapshot.exportedAt,
            routeCount = snapshot.routes.size,
            waypointCount = snapshot.routes.sumOf { item -> item.waypoints.size },
            forecastCount = snapshot.routes.sumOf { item ->
                item.waypoints.sumOf { waypointItem -> waypointItem.forecasts.size }
            }
        )
    }

    private fun sanitizeForFileName(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    }

    private fun defaultBackupFileName(exportedAt: Long): String {
        return "routes-backup-$exportedAt.json"
    }
}

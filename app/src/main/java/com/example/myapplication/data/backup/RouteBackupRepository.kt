package com.example.myapplication.data.backup

import android.net.Uri

interface RouteBackupRepository {
    suspend fun getLatestBackupInfo(userId: String): RouteBackupFileInfo?
    suspend fun exportBackup(userId: String): RouteBackupExportResult
    suspend fun exportBackupToUri(userId: String, destinationUri: Uri): RouteBackupExportResult
    suspend fun importLatestBackup(userId: String): RouteBackupImportResult
    suspend fun importBackupFromUri(userId: String, sourceUri: Uri): RouteBackupImportResult
}

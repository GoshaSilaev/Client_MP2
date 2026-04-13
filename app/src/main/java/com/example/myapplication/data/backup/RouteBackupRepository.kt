package com.example.myapplication.data.backup

interface RouteBackupRepository {
    suspend fun getLatestBackupInfo(userId: String): RouteBackupFileInfo?
    suspend fun exportBackup(userId: String): RouteBackupExportResult
    suspend fun importLatestBackup(userId: String): RouteBackupImportResult
}

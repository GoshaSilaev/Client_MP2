package com.example.myapplication.data.sync

interface SyncRepository {
    suspend fun syncAll(): Result<Unit>
}

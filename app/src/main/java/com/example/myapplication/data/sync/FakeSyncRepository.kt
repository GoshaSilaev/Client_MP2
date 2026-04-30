package com.example.myapplication.data.sync

import android.content.Context
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.auth.GuestSession
import com.example.myapplication.data.backup.RouteBackupJsonCodec
import com.example.myapplication.data.backup.RouteBackupSnapshot
import com.example.myapplication.data.backup.RouteSnapshotStore
import com.example.myapplication.data.userprofile.UserProfilesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

class FakeSyncRepository(
    context: Context,
    private val authRepository: AuthRepository,
    private val userProfilesRepository: UserProfilesRepository,
    private val routeSnapshotStore: RouteSnapshotStore
) : SyncRepository {
    private val filesDir = context.applicationContext.filesDir

    override suspend fun getSyncPreview(): Result<SyncPreview> = withContext(Dispatchers.IO) {
        runCatching {
            val currentUser = authRepository.currentUser.value
                ?: throw IllegalStateException("Активная сессия не найдена")
            val localSnapshot = routeSnapshotStore.buildSnapshot(currentUser.id)
            val localSummary = routeSnapshotStore.summarize(localSnapshot)

            if (GuestSession.isGuest(currentUser)) {
                return@runCatching SyncPreview(
                    localSummary = localSummary,
                    remoteSummary = null,
                    suggestedAction = SyncAction.NO_CHANGES,
                    remoteFilePath = ""
                )
            }

            val remoteFile = remoteSnapshotFile(currentUser.id)
            val remoteSnapshot = if (remoteFile.exists()) {
                readRemoteSnapshot(remoteFile)
            } else {
                null
            }

            val remoteSummary = remoteSnapshot?.let(routeSnapshotStore::summarize)
            val action = SyncPlanResolver.resolve(
                local = localSummary,
                remote = remoteSummary
            )

            SyncPreview(
                localSummary = localSummary,
                remoteSummary = remoteSummary,
                suggestedAction = action,
                remoteFilePath = remoteFile.absolutePath
            )
        }
    }

    override suspend fun syncAll(): Result<SyncResult> = withContext(Dispatchers.IO) {
        runCatching {
            // Simulate network delay
            delay(1500)

            val currentUser = requireAccountUser()
            val remoteFile = remoteSnapshotFile(currentUser.id)
            val localSnapshot = routeSnapshotStore.buildSnapshot(currentUser.id)
            val remoteSnapshot = if (remoteFile.exists()) {
                readRemoteSnapshot(remoteFile)
            } else {
                null
            }

            val localSummary = routeSnapshotStore.summarize(localSnapshot)
            val remoteSummary = remoteSnapshot?.let(routeSnapshotStore::summarize)
            val action = SyncPlanResolver.resolve(
                local = localSummary,
                remote = remoteSummary
            )

            val now = System.currentTimeMillis()
            val appliedSummary = when (action) {
                SyncAction.UPLOAD -> {
                    val uploadedSnapshot = localSnapshot.copy(
                        exportedAt = now,
                        sourceUserId = currentUser.id
                    )
                    writeRemoteSnapshot(remoteFile, uploadedSnapshot)
                    routeSnapshotStore.summarize(uploadedSnapshot)
                }

                SyncAction.DOWNLOAD -> {
                    val snapshot = remoteSnapshot
                        ?: throw IllegalStateException("Снимок синхронизации не найден")
                    routeSnapshotStore.importSnapshot(currentUser.id, snapshot)
                    routeSnapshotStore.summarize(snapshot)
                }

                SyncAction.NO_CHANGES -> remoteSummary ?: localSummary
            }

            val updatedUser = currentUser.copy(lastSyncTimestamp = now)

            userProfilesRepository.upsertProfile(updatedUser)
            authRepository.updateCurrentUserProfile(updatedUser)

            SyncResult(
                action = action,
                routeCount = appliedSummary.routeCount,
                waypointCount = appliedSummary.waypointCount,
                forecastCount = appliedSummary.forecastCount,
                completedAt = now,
                remoteFilePath = remoteFile.absolutePath
            )
        }
    }

    private fun requireAccountUser(): com.example.myapplication.model.UserProfile {
        val currentUser = authRepository.currentUser.value
            ?: throw IllegalStateException("Активная сессия не найдена")
        check(!GuestSession.isGuest(currentUser)) {
            "Гостевой режим не поддерживает синхронизацию"
        }
        return currentUser
    }

    private fun remoteSnapshotFile(userId: String): File {
        return File(
            File(filesDir, "mock-cloud-sync"),
            "${sanitizeForFileName(userId)}-sync.json"
        )
    }

    private fun readRemoteSnapshot(file: File): RouteBackupSnapshot {
        return runCatching {
            RouteBackupJsonCodec.decode(file.readText())
        }.getOrElse { error ->
            throw IllegalStateException("Снимок синхронизации поврежден: ${error.message}", error)
        }
    }

    private fun writeRemoteSnapshot(
        file: File,
        snapshot: RouteBackupSnapshot
    ) {
        file.parentFile?.mkdirs()
        file.writeText(RouteBackupJsonCodec.encode(snapshot))
    }

    private fun sanitizeForFileName(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    }
}

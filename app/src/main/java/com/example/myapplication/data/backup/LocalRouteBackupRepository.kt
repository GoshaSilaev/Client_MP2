package com.example.myapplication.data.backup

import android.content.Context
import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.dao.WeatherForecastDao
import com.example.myapplication.data.local.db.mapper.toDomain
import com.example.myapplication.data.local.db.mapper.toEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class LocalRouteBackupRepository(
    context: Context,
    private val routeDao: RouteDao,
    private val waypointDao: WaypointDao,
    private val weatherForecastDao: WeatherForecastDao
) : RouteBackupRepository {

    private val filesDir = context.applicationContext.filesDir

    override suspend fun getLatestBackupInfo(userId: String): RouteBackupFileInfo? = withContext(Dispatchers.IO) {
        val file = latestBackupFile(userId)
        if (!file.exists()) return@withContext null

        val snapshot = runCatching {
            RouteBackupJsonCodec.decode(file.readText())
        }.getOrElse { error ->
            throw IllegalStateException("Backup файл поврежден: ${error.message}", error)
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
        val routes = routeDao.getRoutesByUserId(userId).map { entity -> entity.toDomain() }
        val snapshot = RouteBackupSnapshot(
            exportedAt = System.currentTimeMillis(),
            sourceUserId = userId,
            routes = routes.map { route ->
                val waypoints = waypointDao.getWaypointsByRouteId(route.id)
                    .sortedBy { entity -> entity.orderIndex }
                    .map { entity -> entity.toDomain() }
                val forecastsByWaypointId = weatherForecastDao.getByRouteId(route.id)
                    .map { entity -> entity.toDomain() }
                    .groupBy { forecast -> forecast.waypointId }

                RouteBackupRoute(
                    route = route,
                    waypoints = waypoints.map { waypoint ->
                        RouteBackupWaypoint(
                            waypoint = waypoint,
                            forecasts = forecastsByWaypointId[waypoint.id]
                                .orEmpty()
                                .sortedBy { forecast -> forecast.forecastTime }
                        )
                    }
                )
            }
        )

        val file = latestBackupFile(userId)
        file.parentFile?.mkdirs()
        file.writeText(RouteBackupJsonCodec.encode(snapshot))

        RouteBackupExportResult(
            filePath = file.absolutePath,
            exportedAt = snapshot.exportedAt,
            routeCount = snapshot.routes.size,
            waypointCount = snapshot.routes.sumOf { item -> item.waypoints.size },
            forecastCount = snapshot.routes.sumOf { item ->
                item.waypoints.sumOf { waypointItem -> waypointItem.forecasts.size }
            }
        )
    }

    override suspend fun importLatestBackup(userId: String): RouteBackupImportResult = withContext(Dispatchers.IO) {
        val file = latestBackupFile(userId)
        check(file.exists()) { "Локальный backup не найден" }

        val snapshot = runCatching {
            RouteBackupJsonCodec.decode(file.readText())
        }.getOrElse { error ->
            throw IllegalStateException("Backup файл поврежден: ${error.message}", error)
        }
        snapshot.routes.forEach { routeItem ->
            val routeId = routeItem.route.id
            val existingWaypointIds = waypointDao.getWaypointIdsByRouteId(routeId)
            val importedWaypointIds = routeItem.waypoints.map { item -> item.waypoint.id }.toSet()

            existingWaypointIds
                .filterNot { waypointId -> importedWaypointIds.contains(waypointId) }
                .forEach { waypointId ->
                    waypointDao.deleteByRouteIdAndWaypointId(routeId, waypointId)
                }

            routeDao.upsert(routeItem.route.copy(userId = userId).toEntity())

            val normalizedWaypoints = routeItem.waypoints
                .sortedBy { item -> item.waypoint.orderIndex }
                .mapIndexed { index, item ->
                    item.waypoint.copy(
                        routeId = routeId,
                        orderIndex = index
                    )
                }
            waypointDao.upsertAll(normalizedWaypoints.map { waypoint -> waypoint.toEntity() })

            routeItem.waypoints.forEachIndexed { index, item ->
                val waypointId = item.waypoint.id
                weatherForecastDao.deleteByWaypointId(waypointId)
                val importedForecasts = item.forecasts.map { forecast ->
                    forecast.copy(waypointId = normalizedWaypoints[index].id)
                }
                if (importedForecasts.isNotEmpty()) {
                    weatherForecastDao.upsertAll(importedForecasts.map { forecast -> forecast.toEntity() })
                }
            }
        }

        RouteBackupImportResult(
            filePath = file.absolutePath,
            exportedAt = snapshot.exportedAt,
            routeCount = snapshot.routes.size,
            waypointCount = snapshot.routes.sumOf { item -> item.waypoints.size },
            forecastCount = snapshot.routes.sumOf { item ->
                item.waypoints.sumOf { waypointItem -> waypointItem.forecasts.size }
            }
        )
    }

    private fun latestBackupFile(userId: String): File {
        return File(
            File(filesDir, "mock-backups"),
            "${sanitizeForFileName(userId)}-routes-backup.json"
        )
    }

    private fun sanitizeForFileName(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    }
}

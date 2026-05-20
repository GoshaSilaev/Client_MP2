package com.example.myapplication.data.local.db

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {

    @Test
    fun migrate2To11_addsWeatherMetadataAndOfflineMapColumns_andKeepsExistingRow() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dbFile = context.getDatabasePath(TEST_DB_NAME)
        if (dbFile.exists()) {
            dbFile.delete()
        }
        dbFile.parentFile?.mkdirs()

        createVersion2Database(dbFile)

        val migratedDb = androidx.room.Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            TEST_DB_NAME
        ).addMigrations(
            AppDatabase.MIGRATION_1_2,
            AppDatabase.MIGRATION_2_3,
            AppDatabase.MIGRATION_3_4,
            AppDatabase.MIGRATION_4_5,
            AppDatabase.MIGRATION_5_6,
            AppDatabase.MIGRATION_6_7,
            AppDatabase.MIGRATION_7_8,
            AppDatabase.MIGRATION_8_9,
            AppDatabase.MIGRATION_9_10,
            AppDatabase.MIGRATION_10_11
        )
            .build()

        migratedDb.openHelper.writableDatabase.close()

        val checkDb = SQLiteDatabase.openDatabase(
            dbFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY
        )
        val columns = mutableSetOf<String>()
        checkDb.rawQuery("PRAGMA table_info(weather_forecasts)", null).use { cursor ->
            while (cursor.moveToNext()) {
                columns += cursor.getString(cursor.getColumnIndexOrThrow("name"))
            }
        }
        assertTrue(columns.contains("waveHeightM"))
        assertTrue(columns.contains("wavePeriodSeconds"))
        assertTrue(columns.contains("statusExplanation"))
        assertTrue(columns.contains("isPartialData"))
        assertTrue(columns.contains("partialDataExplanation"))
        assertTrue(columns.contains("forecastWindowStart"))
        assertTrue(columns.contains("forecastWindowEnd"))
        assertTrue(columns.contains("worstForecastTime"))
        assertTrue(columns.contains("temperatureMinC"))
        assertTrue(columns.contains("temperatureMaxC"))
        assertTrue(columns.contains("windSpeedMinMs"))
        assertTrue(columns.contains("windSpeedMaxMs"))
        assertTrue(columns.contains("precipitationProbabilityMaxPct"))
        assertTrue(columns.contains("precipitationIntensityMaxMmH"))
        assertTrue(columns.contains("coverageWarning"))
        assertTrue(columns.contains("requestedLatitude"))
        assertTrue(columns.contains("requestedLongitude"))
        assertTrue(columns.contains("requestedArrivalTime"))
        assertTrue(columns.contains("requestedDepartureTime"))
        assertTrue(columns.contains("requestedRouteType"))

        val waypointColumns = mutableSetOf<String>()
        checkDb.rawQuery("PRAGMA table_info(waypoints)", null).use { cursor ->
            while (cursor.moveToNext()) {
                waypointColumns += cursor.getString(cursor.getColumnIndexOrThrow("name"))
            }
        }
        assertTrue(waypointColumns.contains("estimatedDepartureTime"))

        val offlineRegionColumns = mutableSetOf<String>()
        checkDb.rawQuery("PRAGMA table_info(offline_map_regions)", null).use { cursor ->
            while (cursor.moveToNext()) {
                offlineRegionColumns += cursor.getString(cursor.getColumnIndexOrThrow("name"))
            }
        }
        assertTrue(offlineRegionColumns.contains("id"))
        assertTrue(offlineRegionColumns.contains("name"))
        assertTrue(offlineRegionColumns.contains("tileSource"))
        assertTrue(offlineRegionColumns.contains("north"))
        assertTrue(offlineRegionColumns.contains("east"))
        assertTrue(offlineRegionColumns.contains("south"))
        assertTrue(offlineRegionColumns.contains("west"))
        assertTrue(offlineRegionColumns.contains("minZoom"))
        assertTrue(offlineRegionColumns.contains("maxZoom"))
        assertTrue(offlineRegionColumns.contains("tileCount"))
        assertTrue(offlineRegionColumns.contains("downloadedTileCount"))
        assertTrue(offlineRegionColumns.contains("lastDownloadedAt"))

        checkDb.rawQuery(
            """
            SELECT id, pressureHpa, waveHeightM, wavePeriodSeconds,
                   statusExplanation, isPartialData, partialDataExplanation,
                   forecastWindowStart, forecastWindowEnd, coverageWarning,
                   requestedLatitude, requestedLongitude, requestedArrivalTime,
                   requestedDepartureTime, requestedRouteType
            FROM weather_forecasts
            WHERE id = ?
            """.trimIndent(),
            arrayOf("wf-1")
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("wf-1", cursor.getString(0))
            assertEquals(1012.0, cursor.getDouble(1), 0.0)
            assertTrue(cursor.isNull(2))
            assertTrue(cursor.isNull(3))
            assertTrue(cursor.isNull(4))
            assertEquals(0, cursor.getInt(5))
            assertTrue(cursor.isNull(6))
            assertTrue(cursor.isNull(7))
            assertTrue(cursor.isNull(8))
            assertTrue(cursor.isNull(9))
            assertTrue(cursor.isNull(10))
            assertTrue(cursor.isNull(11))
            assertTrue(cursor.isNull(12))
            assertTrue(cursor.isNull(13))
            assertTrue(cursor.isNull(14))
        }

        checkDb.close()
        migratedDb.close()
        dbFile.delete()
    }

    private fun createVersion2Database(dbFile: File) {
        val db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS user_profiles (
                id TEXT NOT NULL,
                email TEXT NOT NULL,
                lastSyncTimestamp INTEGER,
                PRIMARY KEY(id)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE UNIQUE INDEX IF NOT EXISTS index_user_profiles_email
            ON user_profiles(email)
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS routes (
                id TEXT NOT NULL,
                userId TEXT,
                routeName TEXT NOT NULL,
                geometry TEXT NOT NULL,
                totalDistance REAL NOT NULL,
                routeType TEXT NOT NULL,
                createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL,
                PRIMARY KEY(id)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS index_routes_userId
            ON routes(userId)
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS waypoints (
                id TEXT NOT NULL,
                routeId TEXT NOT NULL,
                latitude REAL NOT NULL,
                longitude REAL NOT NULL,
                pointName TEXT NOT NULL,
                estimatedArrivalTime INTEGER,
                orderIndex INTEGER NOT NULL,
                PRIMARY KEY(id),
                FOREIGN KEY(routeId) REFERENCES routes(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS index_waypoints_routeId
            ON waypoints(routeId)
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS weather_forecasts (
                id TEXT NOT NULL,
                waypointId TEXT NOT NULL,
                forecastTime INTEGER NOT NULL,
                temperatureC REAL NOT NULL,
                windSpeedMs REAL NOT NULL,
                windDirectionDeg INTEGER NOT NULL,
                precipitationProbabilityPct INTEGER NOT NULL,
                precipitationIntensityMmH REAL,
                pressureHpa REAL NOT NULL,
                sourceType TEXT NOT NULL,
                sourceName TEXT,
                lastUpdated INTEGER NOT NULL,
                conditionStatus TEXT NOT NULL,
                PRIMARY KEY(id),
                FOREIGN KEY(waypointId) REFERENCES waypoints(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS index_weather_forecasts_waypointId
            ON weather_forecasts(waypointId)
            """.trimIndent()
        )

        db.execSQL(
            """
            INSERT INTO routes(id, userId, routeName, geometry, totalDistance, routeType, createdAt, updatedAt)
            VALUES('route-1', 'user-1', 'Test route', '[]', 0.0, 'WATER', 1, 2)
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO waypoints(id, routeId, latitude, longitude, pointName, estimatedArrivalTime, orderIndex)
            VALUES('wp-1', 'route-1', 61.0, 30.0, 'Pier', NULL, 0)
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO weather_forecasts(
                id, waypointId, forecastTime, temperatureC, windSpeedMs, windDirectionDeg,
                precipitationProbabilityPct, precipitationIntensityMmH, pressureHpa, sourceType,
                sourceName, lastUpdated, conditionStatus
            ) VALUES(
                'wf-1', 'wp-1', 100, 8.0, 6.0, 120,
                25, NULL, 1012.0, 'AGGREGATED',
                'Mock Aggregator', 90, 'FAVORABLE'
            )
            """.trimIndent()
        )
        db.version = 2
        db.close()
    }

    private companion object {
        const val TEST_DB_NAME = "migration-test.db"
    }
}

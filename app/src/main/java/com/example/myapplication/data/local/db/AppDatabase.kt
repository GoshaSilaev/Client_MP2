package com.example.myapplication.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.myapplication.data.local.db.converter.GeoPointListConverter
import com.example.myapplication.data.local.db.dao.OfflineMapRegionDao
import com.example.myapplication.data.local.db.dao.RouteDeletionDao
import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.UserProfileDao
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.dao.WeatherForecastDao
import com.example.myapplication.data.local.db.entity.OfflineMapRegionEntity
import com.example.myapplication.data.local.db.entity.RouteDeletionEntity
import com.example.myapplication.data.local.db.entity.RouteEntity
import com.example.myapplication.data.local.db.entity.UserProfileEntity
import com.example.myapplication.data.local.db.entity.WaypointEntity
import com.example.myapplication.data.local.db.entity.WeatherForecastEntity

@Database(
    entities = [
        UserProfileEntity::class,
        RouteEntity::class,
        RouteDeletionEntity::class,
        WaypointEntity::class,
        WeatherForecastEntity::class,
        OfflineMapRegionEntity::class
    ],
    version = 12,
    exportSchema = false
)
@TypeConverters(GeoPointListConverter::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun userProfileDao(): UserProfileDao
    abstract fun routeDao(): RouteDao
    abstract fun routeDeletionDao(): RouteDeletionDao
    abstract fun waypointDao(): WaypointDao
    abstract fun weatherForecastDao(): WeatherForecastDao
    abstract fun offlineMapRegionDao(): OfflineMapRegionDao

    companion object {
        private const val DB_NAME = "route_planner.db"
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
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
            }
        }
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    ALTER TABLE weather_forecasts
                    ADD COLUMN waveHeightM REAL
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    ALTER TABLE weather_forecasts
                    ADD COLUMN wavePeriodSeconds REAL
                    """.trimIndent()
                )
            }
        }
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    ALTER TABLE weather_forecasts
                    ADD COLUMN statusExplanation TEXT
                    """.trimIndent()
                )
            }
        }
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    ALTER TABLE weather_forecasts
                    ADD COLUMN isPartialData INTEGER NOT NULL DEFAULT 0
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    ALTER TABLE weather_forecasts
                    ADD COLUMN partialDataExplanation TEXT
                    """.trimIndent()
                )
            }
        }
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS weather_forecasts_new (
                        id TEXT NOT NULL,
                        waypointId TEXT NOT NULL,
                        forecastTime INTEGER NOT NULL,
                        temperatureC REAL,
                        windSpeedMs REAL,
                        windDirectionDeg INTEGER,
                        precipitationProbabilityPct INTEGER,
                        precipitationIntensityMmH REAL,
                        pressureHpa REAL,
                        waveHeightM REAL,
                        wavePeriodSeconds REAL,
                        sourceType TEXT NOT NULL,
                        sourceName TEXT,
                        lastUpdated INTEGER NOT NULL,
                        conditionStatus TEXT NOT NULL,
                        statusExplanation TEXT,
                        isPartialData INTEGER NOT NULL DEFAULT 0,
                        partialDataExplanation TEXT,
                        PRIMARY KEY(id),
                        FOREIGN KEY(waypointId) REFERENCES waypoints(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO weather_forecasts_new (
                        id, waypointId, forecastTime, temperatureC, windSpeedMs, windDirectionDeg,
                        precipitationProbabilityPct, precipitationIntensityMmH, pressureHpa,
                        waveHeightM, wavePeriodSeconds, sourceType, sourceName, lastUpdated,
                        conditionStatus, statusExplanation, isPartialData, partialDataExplanation
                    )
                    SELECT
                        id, waypointId, forecastTime, temperatureC, windSpeedMs, windDirectionDeg,
                        precipitationProbabilityPct, precipitationIntensityMmH, pressureHpa,
                        waveHeightM, wavePeriodSeconds, sourceType, sourceName, lastUpdated,
                        conditionStatus, statusExplanation, isPartialData, partialDataExplanation
                    FROM weather_forecasts
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE weather_forecasts")
                db.execSQL("ALTER TABLE weather_forecasts_new RENAME TO weather_forecasts")
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS index_weather_forecasts_waypointId
                    ON weather_forecasts(waypointId)
                    """.trimIndent()
                )
            }
        }
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE routes ADD COLUMN remoteId TEXT")
                db.execSQL("ALTER TABLE routes ADD COLUMN remoteUpdatedAt INTEGER")
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS index_routes_remoteId
                    ON routes(remoteId)
                    """.trimIndent()
                )
            }
        }
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS route_deletions (
                        clientRouteId TEXT NOT NULL,
                        userId TEXT NOT NULL,
                        remoteRouteId TEXT NOT NULL,
                        baseUpdatedAt INTEGER NOT NULL,
                        deletedAt INTEGER NOT NULL,
                        PRIMARY KEY(clientRouteId)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS index_route_deletions_userId
                    ON route_deletions(userId)
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS index_route_deletions_remoteRouteId
                    ON route_deletions(remoteRouteId)
                    """.trimIndent()
                )
            }
        }
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE waypoints ADD COLUMN estimatedDepartureTime INTEGER")
                db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN forecastWindowStart INTEGER")
                db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN forecastWindowEnd INTEGER")
                db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN worstForecastTime INTEGER")
                db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN temperatureMinC REAL")
                db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN temperatureMaxC REAL")
                db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN windSpeedMinMs REAL")
                db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN windSpeedMaxMs REAL")
                db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN precipitationProbabilityMaxPct INTEGER")
                db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN precipitationIntensityMaxMmH REAL")
                db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN coverageWarning TEXT")
            }
        }
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS offline_map_regions (
                        id TEXT NOT NULL,
                        name TEXT NOT NULL,
                        tileSource TEXT NOT NULL,
                        north REAL NOT NULL,
                        east REAL NOT NULL,
                        south REAL NOT NULL,
                        west REAL NOT NULL,
                        minZoom INTEGER NOT NULL,
                        maxZoom INTEGER NOT NULL,
                        tileCount INTEGER NOT NULL,
                        downloadedTileCount INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        lastDownloadedAt INTEGER,
                        PRIMARY KEY(id)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS index_offline_map_regions_updatedAt
                    ON offline_map_regions(updatedAt)
                    """.trimIndent()
                )
            }
        }
        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN requestedLatitude REAL")
                db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN requestedLongitude REAL")
                db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN requestedArrivalTime INTEGER")
                db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN requestedDepartureTime INTEGER")
                db.execSQL("ALTER TABLE weather_forecasts ADD COLUMN requestedRouteType TEXT")
            }
        }
        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE routes ADD COLUMN syncClientId TEXT")
            }
        }

        fun create(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DB_NAME
            ).addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10,
                MIGRATION_10_11,
                MIGRATION_11_12
            )
                .build()
        }
    }
}

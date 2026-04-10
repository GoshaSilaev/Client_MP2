package com.example.myapplication.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.myapplication.data.local.db.converter.GeoPointListConverter
import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.dao.WeatherForecastDao
import com.example.myapplication.data.local.db.entity.RouteEntity
import com.example.myapplication.data.local.db.entity.WaypointEntity
import com.example.myapplication.data.local.db.entity.WeatherForecastEntity

@Database(
    entities = [
        RouteEntity::class,
        WaypointEntity::class,
        WeatherForecastEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(GeoPointListConverter::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun routeDao(): RouteDao
    abstract fun waypointDao(): WaypointDao
    abstract fun weatherForecastDao(): WeatherForecastDao

    companion object {
        private const val DB_NAME = "route_planner.db"

        fun create(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DB_NAME
            ).fallbackToDestructiveMigration(dropAllTables = true)
                .build()
        }
    }
}

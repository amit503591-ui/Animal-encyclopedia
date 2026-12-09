package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.CachedMapRegionEntity
import com.example.data.model.CachedWeatherForecastEntity
import com.example.data.model.ExpeditionGearItemEntity
import com.example.data.model.ExpeditionTrackEntity
import com.example.data.model.LocalExpeditionLogEntity
import com.example.data.model.WildlifeSpeciesEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WildlifeSpeciesDao {
    @Query("SELECT * FROM wildlife_species ORDER BY commonName ASC")
    fun observeAllSpecies(): Flow<List<WildlifeSpeciesEntity>>

    @Query("SELECT COUNT(*) FROM wildlife_species")
    suspend fun getCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(species: List<WildlifeSpeciesEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOne(species: WildlifeSpeciesEntity)
}

@Dao
interface LocalExpeditionDao {
    @Query("SELECT * FROM local_expedition_logs WHERE userId = :userId ORDER BY capturedAtMillis DESC")
    fun observeLogsForUser(userId: String): Flow<List<LocalExpeditionLogEntity>>

    @Query("SELECT * FROM local_expedition_logs WHERE userId = :userId AND syncStatus != 'SYNCED'")
    suspend fun getPendingLogs(userId: String): List<LocalExpeditionLogEntity>

    @Query("SELECT COUNT(*) FROM local_expedition_logs WHERE userId = :userId AND syncStatus != 'SYNCED'")
    fun observePendingCount(userId: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: LocalExpeditionLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(logs: List<LocalExpeditionLogEntity>)

    @Query("UPDATE local_expedition_logs SET syncStatus = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: String, status: String)

    @Query("DELETE FROM local_expedition_logs WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE local_expedition_logs SET userId = :newUserId, syncStatus = 'PENDING' WHERE userId = :guestUserId")
    suspend fun migrateGuestLogsToUser(guestUserId: String, newUserId: String)
}

@Dao
interface CachedMapDao {
    @Query("SELECT * FROM cached_map_regions ORDER BY cachedAtMillis DESC")
    fun observeCachedRegions(): Flow<List<CachedMapRegionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRegion(region: CachedMapRegionEntity)

    @Query("DELETE FROM cached_map_regions WHERE id = :id")
    suspend fun deleteRegion(id: String)
}

@Dao
interface CachedWeatherDao {
    @Query("SELECT * FROM cached_weather_forecasts ORDER BY fetchedAtMillis DESC")
    fun observeCachedWeather(): Flow<List<CachedWeatherForecastEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeather(forecast: CachedWeatherForecastEntity)

    @Query("DELETE FROM cached_weather_forecasts WHERE regionId = :regionId")
    suspend fun deleteWeather(regionId: String)
}

@Dao
interface GearChecklistDao {
    @Query("SELECT * FROM expedition_gear_items ORDER BY isPacked ASC, isEssential DESC, category ASC, name ASC")
    fun observeAllGear(): Flow<List<ExpeditionGearItemEntity>>

    @Query("SELECT COUNT(*) FROM expedition_gear_items")
    suspend fun getCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: ExpeditionGearItemEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnoreExisting(items: List<ExpeditionGearItemEntity>)

    @Query("UPDATE expedition_gear_items SET isPacked = :packed WHERE id = :id")
    suspend fun setPacked(id: String, packed: Boolean)

    @Query("UPDATE expedition_gear_items SET quantity = :quantity WHERE id = :id")
    suspend fun setQuantity(id: String, quantity: Int)

    @Query("UPDATE expedition_gear_items SET isPacked = 0")
    suspend fun resetAllPacked()

    @Query("DELETE FROM expedition_gear_items WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ExpeditionTrackDao {
    @Query("SELECT * FROM expedition_tracks ORDER BY startedAtMillis DESC")
    fun observeAllTracks(): Flow<List<ExpeditionTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrack(track: ExpeditionTrackEntity)

    @Query("DELETE FROM expedition_tracks WHERE id = :id")
    suspend fun deleteTrack(id: String)
}

@Database(
    entities = [
        WildlifeSpeciesEntity::class,
        LocalExpeditionLogEntity::class,
        CachedMapRegionEntity::class,
        CachedWeatherForecastEntity::class,
        ExpeditionGearItemEntity::class,
        ExpeditionTrackEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class FaunaDatabase : RoomDatabase() {
    abstract fun speciesDao(): WildlifeSpeciesDao
    abstract fun expeditionDao(): LocalExpeditionDao
    abstract fun cachedMapDao(): CachedMapDao
    abstract fun cachedWeatherDao(): CachedWeatherDao
    abstract fun gearChecklistDao(): GearChecklistDao
    abstract fun trackDao(): ExpeditionTrackDao

    companion object {
        @Volatile
        private var INSTANCE: FaunaDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_weather_forecasts` (
                        `regionId` TEXT NOT NULL,
                        `regionName` TEXT NOT NULL,
                        `country` TEXT NOT NULL,
                        `latitude` REAL NOT NULL,
                        `longitude` REAL NOT NULL,
                        `elevationMeters` REAL NOT NULL,
                        `fetchedAtMillis` INTEGER NOT NULL,
                        `currentTempC` REAL NOT NULL,
                        `apparentTempC` REAL NOT NULL,
                        `humidityPercent` INTEGER NOT NULL,
                        `windSpeedKmh` REAL NOT NULL,
                        `windGustsKmh` REAL NOT NULL,
                        `windDirectionDeg` INTEGER NOT NULL,
                        `surfacePressureHpa` REAL NOT NULL,
                        `pressureTrend` TEXT NOT NULL,
                        `cloudCoverPercent` INTEGER NOT NULL,
                        `visibilityMeters` REAL NOT NULL,
                        `uvIndexMax` REAL NOT NULL,
                        `weatherCode` INTEGER NOT NULL,
                        `fieldSafetyLevel` TEXT NOT NULL,
                        `fieldAdvisory` TEXT NOT NULL,
                        `wildlifeWindowNote` TEXT NOT NULL,
                        `sunriseTime` TEXT NOT NULL,
                        `sunsetTime` TEXT NOT NULL,
                        `hourlyJson` TEXT NOT NULL,
                        `dailyJson` TEXT NOT NULL,
                        `radarZoom` INTEGER NOT NULL,
                        `radarFrameTimestampsCsv` TEXT NOT NULL,
                        `radarFrameLabelsCsv` TEXT NOT NULL,
                        `radarTileCount` INTEGER NOT NULL,
                        `radarCacheSizeKb` INTEGER NOT NULL,
                        PRIMARY KEY(`regionId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `expedition_gear_items` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `quantity` INTEGER NOT NULL,
                        `weightGrams` INTEGER NOT NULL,
                        `isEssential` INTEGER NOT NULL,
                        `isPacked` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `biomeTag` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `cached_map_regions` ADD COLUMN `mapStyle` TEXT NOT NULL DEFAULT 'terrain'")
                db.execSQL("ALTER TABLE `cached_map_regions` ADD COLUMN `minElevationM` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `cached_map_regions` ADD COLUMN `maxElevationM` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `cached_map_regions` ADD COLUMN `terrainProfileCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `expedition_tracks` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `regionName` TEXT NOT NULL,
                        `startedAtMillis` INTEGER NOT NULL,
                        `endedAtMillis` INTEGER NOT NULL,
                        `distanceMeters` REAL NOT NULL,
                        `elevationGainMeters` REAL NOT NULL,
                        `pointCount` INTEGER NOT NULL,
                        `pointsJson` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): FaunaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FaunaDatabase::class.java,
                    "faunafield_offline.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}



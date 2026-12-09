package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.CachedMapRegionEntity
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

@Database(
    entities = [
        WildlifeSpeciesEntity::class,
        LocalExpeditionLogEntity::class,
        CachedMapRegionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class FaunaDatabase : RoomDatabase() {
    abstract fun speciesDao(): WildlifeSpeciesDao
    abstract fun expeditionDao(): LocalExpeditionDao
    abstract fun cachedMapDao(): CachedMapDao

    companion object {
        @Volatile
        private var INSTANCE: FaunaDatabase? = null

        fun getInstance(context: Context): FaunaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FaunaDatabase::class.java,
                    "faunafield_offline.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

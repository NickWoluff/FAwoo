package com.nickwoluff.fawoo.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert

@Entity(tableName = "page_cache")
data class CachedPageEntity(
    @PrimaryKey val cacheKey: String,
    val payload: String,
    val updatedAt: Long,
)

@Dao
interface PageCacheDao {
    @Query("SELECT * FROM page_cache WHERE cacheKey = :key LIMIT 1")
    suspend fun get(key: String): CachedPageEntity?

    @Upsert
    suspend fun put(entity: CachedPageEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun putIfAbsent(entity: CachedPageEntity)

    @Query("DELETE FROM page_cache")
    suspend fun clear()

    @Query("SELECT COALESCE(SUM(LENGTH(CAST(payload AS BLOB))), 0) FROM page_cache")
    suspend fun sizeBytes(): Long
}

@Database(
    entities = [CachedPageEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class FawDatabase : RoomDatabase() {
    abstract fun pageCacheDao(): PageCacheDao
}

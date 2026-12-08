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
import kotlinx.coroutines.flow.Flow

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

    @Query("SELECT * FROM page_cache WHERE cacheKey = :key LIMIT 1")
    fun observe(key: String): Flow<CachedPageEntity?>

    @Upsert
    suspend fun put(entity: CachedPageEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun putIfAbsent(entity: CachedPageEntity)

    @Query("DELETE FROM page_cache WHERE (cacheKey LIKE 'avatar:%') = :avatars")
    suspend fun clear(avatars: Boolean)

    @Query("SELECT COALESCE(SUM(LENGTH(CAST(payload AS BLOB))), 0) FROM page_cache WHERE (cacheKey LIKE 'avatar:%') = :avatars")
    suspend fun sizeBytes(avatars: Boolean): Long

    @Query("DELETE FROM page_cache WHERE (cacheKey LIKE 'avatar:%') = :avatars AND updatedAt <= :cutoff")
    suspend fun deleteExpired(avatars: Boolean, cutoff: Long)

    @Query("""
        DELETE FROM page_cache WHERE cacheKey IN (
            SELECT cacheKey FROM (
                SELECT cacheKey, SUM(LENGTH(CAST(payload AS BLOB))) OVER (
                    ORDER BY updatedAt DESC, cacheKey DESC ROWS UNBOUNDED PRECEDING
                ) AS total FROM page_cache WHERE (cacheKey LIKE 'avatar:%') = :avatars
            ) WHERE total > :maxBytes
        )
    """)
    suspend fun trimToSize(avatars: Boolean, maxBytes: Long)
}

@Database(
    entities = [CachedPageEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class FawDatabase : RoomDatabase() {
    abstract fun pageCacheDao(): PageCacheDao
}

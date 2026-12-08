package com.nickwoluff.fawoo

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil.annotation.ExperimentalCoilApi
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.nickwoluff.fawoo.data.local.CachePolicy
import com.nickwoluff.fawoo.data.local.CachedPageEntity
import com.nickwoluff.fawoo.data.local.FawDatabase
import com.nickwoluff.fawoo.data.local.ManagedImageCache
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CacheStorageTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun pageQuotaAndExpirationLeaveAvatarRecordsAlone() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, FawDatabase::class.java).build()
        try {
            val pages = database.pageCacheDao()
            pages.put(CachedPageEntity("older", "一二三", 10))
            pages.put(CachedPageEntity("newer", "abc", 20))
            pages.put(CachedPageEntity("avatar:author", "image-url", 10))

            pages.trimToSize(avatars = false, maxBytes = 9)
            assertNull(pages.get("older"))
            assertEquals(3L, pages.sizeBytes(avatars = false))
            assertEquals(9L, pages.sizeBytes(avatars = true))

            pages.deleteExpired(avatars = false, cutoff = 20)
            assertNull(pages.get("newer"))
            assertNotNull(pages.get("avatar:author"))
        } finally {
            database.close()
        }
    }

    @Test
    @OptIn(ExperimentalCoilApi::class)
    fun imageCacheEvictsOnlyOverQuotaAndExpiredEntries() {
        val root = java.nio.file.Files.createTempDirectory(context.cacheDir.toPath(), "cache-test").toFile()
        val index = root.resolve("index")
        val disk = ManagedImageCache(
            DiskCache.Builder().directory(root.resolve("data")).maxSizeBytes(8L * 1024 * 1024).build(),
            index,
            MemoryCache.Builder(context).build(),
        )
        try {
            val now = System.currentTimeMillis()
            fun store(key: String, ageDays: Long) {
                val editor = requireNotNull(disk.openEditor(key))
                editor.data.toFile().writeBytes(ByteArray(380 * 1024))
                editor.metadata.toFile().writeText("metadata")
                editor.commit()
                index.listFiles().orEmpty().single { it.useLines { lines -> lines.first() == key } }
                    .setLastModified(now - TimeUnit.DAYS.toMillis(ageDays))
            }
            store("expired", 4)
            store("older", 2)
            store("latest", 0)
            store("recent", 1)
            disk.policy = CachePolicy(sizeMiB = 1, days = 3)
            disk.trim(0)
            assertNull(disk.openSnapshot("expired"))
            assertNull(disk.openSnapshot("older"))
            requireNotNull(disk.openSnapshot("latest")).close()
            requireNotNull(disk.openSnapshot("recent")).close()
            disk.clear()
            assertEquals(0L, disk.size)
        } finally {
            disk.clear()
            root.deleteRecursively()
        }
    }
}

package com.nickwoluff.fawoo.data.local

import coil.annotation.ExperimentalCoilApi
import coil.disk.DiskCache
import coil.memory.MemoryCache
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong
import okio.ByteString.Companion.encodeUtf8

@OptIn(ExperimentalCoilApi::class)
@Suppress("OVERRIDE_DEPRECATION")
internal class ManagedImageCache(
    private val delegate: DiskCache,
    private val index: File,
    private val memory: MemoryCache,
) : DiskCache by delegate {
    @Volatile
    var policy = CachePolicy(0, 0)
    private val generation = AtomicLong()
    var onWrite: () -> Unit = {}

    fun isExpired(key: String): Boolean {
        val updatedAt = record(key).lastModified()
        return updatedAt > 0 && updatedAt <= policy.cutoff(System.currentTimeMillis())
    }

    @Synchronized
    override fun openSnapshot(key: String): DiskCache.Snapshot? {
        if (isExpired(key)) {
            remove(key)
            return null
        }
        return delegate.openSnapshot(key)?.let { wrapSnapshot(key, it, generation.get()) }
    }

    override fun get(key: String) = openSnapshot(key)
    override fun edit(key: String) = openEditor(key)
    @Synchronized
    override fun openEditor(key: String) = delegate.openEditor(key)?.let { wrap(key, it, generation.get()) }

    @Synchronized
    override fun remove(key: String): Boolean {
        memory.keys.filter { it.key == key }.forEach { memory.remove(it) }
        return delegate.remove(key).also { if (it) record(key).delete() }
    }

    @Synchronized
    override fun clear() {
        generation.incrementAndGet()
        memory.clear()
        delegate.clear()
        index.listFiles()?.forEach { it.delete() }
    }

    @Synchronized
    fun trim(additionalBytes: Long) {
        val entries = index.listFiles().orEmpty().mapNotNull { file ->
            val fields = try {
                file.readLines()
            } catch (_: IOException) {
                return@mapNotNull null
            }
            if (fields.size != 3 || fields.drop(1).any { File(it).name != it }) return@mapNotNull null
            val size = File(directory.toFile(), fields[1]).length() +
                File(directory.toFile(), fields[2]).length()
            if (size == 0L) {
                file.delete()
                null
            } else {
                CacheEntry(fields[0], size, file.lastModified())
            }
        }
        evictCacheEntries(entries, policy, System.currentTimeMillis(), additionalBytes) { remove(it.key) }
    }

    private fun record(key: String) = File(index, key.encodeUtf8().sha256().hex())

    private fun wrap(key: String, editor: DiskCache.Editor, started: Long): DiskCache.Editor =
        object : DiskCache.Editor by editor {
            override fun commit() {
                commitAndOpenSnapshot()?.close()
            }

            override fun commitAndOpenSnapshot(): DiskCache.Snapshot? = synchronized(this@ManagedImageCache) {
                if (generation.get() != started) {
                    editor.abort()
                    return@synchronized null
                }
                editor.commitAndOpenSnapshot()?.also { snapshot ->
                    try {
                        index.mkdirs()
                        record(key).writeText(listOf(key, snapshot.data.name, snapshot.metadata.name).joinToString("\n"))
                    } catch (_: IOException) {
                        // 缓存索引的写入失败时仍允许本次解码。Coil 会在快照关闭后移除此条目。
                        delegate.remove(key)
                    }
                    onWrite()
                }?.let { wrapSnapshot(key, it, started) }
            }
        }

    private fun wrapSnapshot(key: String, snapshot: DiskCache.Snapshot, started: Long): DiskCache.Snapshot =
        object : DiskCache.Snapshot by snapshot {
            override fun closeAndOpenEditor(): DiskCache.Editor? = synchronized(this@ManagedImageCache) {
                if (generation.get() != started) {
                    snapshot.close()
                    return@synchronized null
                }
                snapshot.closeAndOpenEditor()?.let { wrap(key, it, started) }
            }

            override fun closeAndEdit() = closeAndOpenEditor()

        }
}

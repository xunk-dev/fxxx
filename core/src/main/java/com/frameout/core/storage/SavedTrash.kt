package com.frameout.core.storage

import com.frameout.core.db.SavedImageDao
import com.frameout.core.db.SavedImageEntity
import kotlinx.coroutines.CancellationException

class SavedTrash(
    private val dao: SavedImageDao,
    private val backup: GalleryBackup
) {
    private class Entry(val entity: SavedImageEntity, val snapshot: GalleryBackup.Snapshot)

    private val lock = Any()
    private val pending = HashMap<Long, GalleryBackup.Snapshot>()
    private val removed = ArrayList<Entry>()

    val undoable: Int get() = synchronized(lock) { removed.size }

    suspend fun begin(entities: List<SavedImageEntity>) {
        commit()
        var budget = MAX_BYTES
        for (entity in entities.take(MAX_ITEMS)) {
            val snapshot = backup.capture(entity.uri, entity.displayName, entity.createdAt, budget) ?: continue
            val size = snapshot.file.length()
            if (size > budget) {
                backup.discard(snapshot)
                continue
            }
            budget -= size
            val stale = synchronized(lock) { pending.put(entity.id, snapshot) }
            if (stale != null) backup.discard(stale)
        }
    }

    fun markGone(entities: List<SavedImageEntity>) {
        synchronized(lock) {
            entities.forEach { entity ->
                val snapshot = pending.remove(entity.id) ?: return@forEach
                removed += Entry(entity, snapshot)
            }
        }
    }

    fun release() {
        val dropped = synchronized(lock) { pending.values.toList().also { pending.clear() } }
        dropped.forEach { backup.discard(it) }
    }

    suspend fun restoreAll(): Int {
        release()
        val entries = synchronized(lock) { ArrayList(removed).also { removed.clear() } }
        var restored = 0
        entries.forEach { entry ->
            val uri = backup.restore(entry.snapshot)
            if (uri != null) {
                try {
                    dao.insert(entry.entity.copy(uri = uri.toString()))
                    restored++
                } catch (e: CancellationException) {
                    backup.discard(entry.snapshot)
                    throw e
                } catch (e: Exception) {
                    com.frameout.core.util.logFailure("SavedTrash", e)
                }
            }
            backup.discard(entry.snapshot)
        }
        return restored
    }

    fun commit() {
        release()
        val gone = synchronized(lock) { ArrayList(removed).also { removed.clear() } }
        gone.forEach { backup.discard(it.snapshot) }
    }

    companion object {
        const val MAX_ITEMS = 40
        private const val MAX_BYTES = 96L * 1024L * 1024L
    }
}

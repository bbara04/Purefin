package hu.bbara.purefin.core.player.offline

import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.first
import java.util.UUID

class PendingPlaybackProgressRepository(
    private val dataStore: DataStore<PendingPlaybackProgresses>
) {

    suspend fun upsert(itemId: UUID, positionTicks: Long, runtimeTicks: Long) {
        val key = itemId.toString()
        dataStore.updateData { current ->
            current.copy(
                entries = current.entries + (key to PendingPlaybackProgress(
                    itemId = key,
                    positionTicks = positionTicks,
                    runtimeTicks = runtimeTicks,
                    updatedAt = System.currentTimeMillis(),
                ))
            )
        }
    }

    suspend fun getAll(): List<PendingPlaybackProgress> {
        return dataStore.data.first().entries.values.toList()
    }

    /**
     * Removes the entry only if it was not overwritten by a newer position since it was read.
     */
    suspend fun remove(entry: PendingPlaybackProgress) {
        dataStore.updateData { current ->
            if (current.entries[entry.itemId]?.updatedAt == entry.updatedAt) {
                current.copy(entries = current.entries - entry.itemId)
            } else {
                current
            }
        }
    }
}

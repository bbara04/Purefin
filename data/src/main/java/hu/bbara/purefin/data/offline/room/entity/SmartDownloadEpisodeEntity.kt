package hu.bbara.purefin.data.offline.room.entity

import androidx.room.Entity
import java.util.UUID

@Entity(tableName = "smart_download_episodes", primaryKeys = ["seriesId", "episodeId"])
data class SmartDownloadEpisodeEntity(
    val seriesId: UUID,
    val episodeId: UUID,
)

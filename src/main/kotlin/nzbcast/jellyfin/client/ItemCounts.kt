package nzbcast.jellyfin.client

import kotlinx.serialization.Serializable

/** Item counts returned by `/Items/Counts`. */
@Serializable
internal data class ItemCounts(
    val movieCount: Int = 0,
    val seriesCount: Int = 0,
    val episodeCount: Int = 0,
    val artistCount: Int = 0,
    val programCount: Int = 0,
    val trailerCount: Int = 0,
    val songCount: Int = 0,
    val albumCount: Int = 0,
    val musicVideoCount: Int = 0,
    val boxSetCount: Int = 0,
    val bookCount: Int = 0,
    val itemCount: Int = 0,
)

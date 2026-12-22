package nzbcast.jellyfin.items

import kotlinx.serialization.Serializable

/** The viewer's state for an item. [key] is required by the API; the item's id serves. */
@Serializable
internal data class UserItemDataDto(
    val key: String,
    val itemId: String = key,
    val played: Boolean = false,
    val playCount: Int = if (played) 1 else 0,
    val lastPlayedDate: String? = null,
    val playedPercentage: Double? = null,
    val playbackPositionTicks: Long = 0,
    val isFavorite: Boolean = false,
    val unplayedItemCount: Int? = null,
)

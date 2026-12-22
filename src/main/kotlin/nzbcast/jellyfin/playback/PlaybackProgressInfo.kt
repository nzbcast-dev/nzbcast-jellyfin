package nzbcast.jellyfin.playback

import kotlinx.serialization.Serializable

/** What a client reports as it starts, plays and stops an item. Only the item and its position are read. */
@Serializable
internal data class PlaybackProgressInfo(
    val itemId: String,
    val positionTicks: Long? = null,
)

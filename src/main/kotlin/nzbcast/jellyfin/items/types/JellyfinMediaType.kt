package nzbcast.jellyfin.items.types

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The media category Jellyfin assigns to playable items and folders. */
@Serializable
internal enum class JellyfinMediaType {
    @SerialName("Video")
    VIDEO,

    @SerialName("Unknown")
    UNKNOWN,
}

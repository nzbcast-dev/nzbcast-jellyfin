package nzbcast.jellyfin.items.types

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Where an item's media lives from a Jellyfin client's perspective. */
@Serializable
internal enum class LocationType {
    @SerialName("FileSystem")
    FILE_SYSTEM,

    @SerialName("Remote")
    REMOTE,
}

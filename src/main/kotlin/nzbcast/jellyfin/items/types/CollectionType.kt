package nzbcast.jellyfin.items.types

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The kind of library folder returned from `/Views`. */
@Serializable
internal enum class CollectionType {
    @SerialName("tvshows")
    TV_SHOWS,

    @SerialName("movies")
    MOVIES,
}

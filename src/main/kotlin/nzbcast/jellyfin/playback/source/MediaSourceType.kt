package nzbcast.jellyfin.playback.source

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Source classification declared on a Jellyfin `MediaSourceInfo`. */
@Serializable
internal enum class MediaSourceType {
    @SerialName("Default")
    DEFAULT,

    @SerialName("Grouping")
    GROUPING,

    @SerialName("Placeholder")
    PLACEHOLDER,
}

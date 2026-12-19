package nzbcast.jellyfin

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Transport protocol declared on a Jellyfin `MediaSourceInfo`. */
@Serializable
internal enum class MediaProtocol {
    @SerialName("File")
    FILE,

    @SerialName("Http")
    HTTP,
}

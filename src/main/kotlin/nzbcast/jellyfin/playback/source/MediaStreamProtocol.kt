package nzbcast.jellyfin.playback.source

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Streaming sub-protocol declared on a Jellyfin `MediaSourceInfo`. */
@Serializable
internal enum class MediaStreamProtocol {
    @SerialName("http")
    HTTP,

    @SerialName("hls")
    HLS,
}

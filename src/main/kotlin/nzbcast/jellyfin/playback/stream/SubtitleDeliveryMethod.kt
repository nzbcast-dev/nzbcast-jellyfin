package nzbcast.jellyfin.playback.stream

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How a Jellyfin player receives a subtitle track. */
@Serializable
internal enum class SubtitleDeliveryMethod {
    @SerialName("Embed")
    EMBED,

    @SerialName("External")
    EXTERNAL,

    @SerialName("Encode")
    ENCODE,

    @SerialName("Hls")
    HLS,

    @SerialName("Drop")
    DROP,
}

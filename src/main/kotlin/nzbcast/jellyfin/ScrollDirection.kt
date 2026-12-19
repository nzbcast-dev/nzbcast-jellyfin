package nzbcast.jellyfin

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Scroll axis declared on a Jellyfin `DisplayPreferences`. */
@Serializable
internal enum class ScrollDirection {
    @SerialName("Horizontal")
    HORIZONTAL,

    @SerialName("Vertical")
    VERTICAL,
}

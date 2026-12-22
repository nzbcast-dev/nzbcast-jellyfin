package nzbcast.jellyfin.system.user

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Automatic subtitle selection behavior configured on a Jellyfin user. */
@Serializable
internal enum class SubtitlePlaybackMode {
    @SerialName("Default")
    DEFAULT,

    @SerialName("Always")
    ALWAYS,

    @SerialName("OnlyForced")
    ONLY_FORCED,

    @SerialName("None")
    NONE,

    @SerialName("Smart")
    SMART,
}

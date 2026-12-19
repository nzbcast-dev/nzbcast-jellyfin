package nzbcast.jellyfin

import kotlinx.serialization.Serializable

@Serializable
internal data class PlaybackInfoResponse(
    val mediaSources: List<MediaSourceInfo>,
    val playSessionId: String,
)

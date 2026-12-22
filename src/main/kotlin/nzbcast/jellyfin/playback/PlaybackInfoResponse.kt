package nzbcast.jellyfin.playback

import kotlinx.serialization.Serializable
import nzbcast.jellyfin.playback.source.MediaSourceInfo

@Serializable
internal data class PlaybackInfoResponse(
    val mediaSources: List<MediaSourceInfo>,
    val playSessionId: String,
)

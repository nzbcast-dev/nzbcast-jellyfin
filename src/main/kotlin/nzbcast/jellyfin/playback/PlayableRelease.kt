package nzbcast.jellyfin.playback

import nzbcast.api.ProbedMedia
import nzbcast.api.TrackChoice

/** A release that was read and has the tracks the settings ask for, ready to describe to a client. */
internal data class PlayableRelease(
    val streamId: String,
    val name: String?,
    val media: ProbedMedia,
    val tracks: TrackChoice,
)

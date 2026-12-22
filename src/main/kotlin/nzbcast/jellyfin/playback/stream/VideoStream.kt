package nzbcast.jellyfin.playback.stream

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import nzbcast.api.MediaTrack

/** Video track inside a Jellyfin [nzbcast.jellyfin.playback.source.MediaSourceInfo]. */
@Serializable
@SerialName("Video")
internal data class VideoStream(
    override val index: Int,
    override val codec: String,
    override val language: String? = null,
    override val title: String? = null,
    override val displayTitle: String? = null,
    override val isDefault: Boolean = true,
    override val isExternal: Boolean = false,
    override val isInterlaced: Boolean = false,
    override val isForced: Boolean = false,
    override val isHearingImpaired: Boolean = false,
    override val isOriginal: Boolean = false,
    override val isTextSubtitleStream: Boolean = false,
    override val supportsExternalStream: Boolean = false,
    val width: Int? = null,
    val height: Int? = null,
    val profile: String? = null,
    val pixelFormat: String? = null,
    val averageFrameRate: Double? = null,
    val bitRate: Long? = null,
) : MediaStream

/** Maps a probed [MediaTrack.Video] to Jellyfin's video stream shape. */
internal fun MediaTrack.Video.toVideoStream(): VideoStream = VideoStream(
    index = index,
    codec = codec,
    language = language,
    title = title,
    width = width,
    height = height,
    profile = profile,
    pixelFormat = pixelFormat,
    averageFrameRate = frameRate,
    bitRate = bitRate,
)

package nzbcast.jellyfin.playback.stream

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import nzbcast.api.MediaTrack

/** Audio track inside a Jellyfin [nzbcast.jellyfin.playback.source.MediaSourceInfo]. */
@Serializable
@SerialName("Audio")
internal data class AudioStream(
    override val index: Int,
    override val codec: String,
    override val language: String? = null,
    override val title: String? = null,
    override val displayTitle: String? = null,
    override val isDefault: Boolean = false,
    override val isExternal: Boolean = false,
    override val isInterlaced: Boolean = false,
    override val isForced: Boolean = false,
    override val isHearingImpaired: Boolean = false,
    override val isOriginal: Boolean = false,
    override val isTextSubtitleStream: Boolean = false,
    override val supportsExternalStream: Boolean = false,
    val channels: Int? = null,
    val channelLayout: String? = null,
    val sampleRate: Int? = null,
    val bitRate: Long? = null,
) : MediaStream

/** Maps a probed [MediaTrack.Audio] to Jellyfin's audio stream shape. */
internal fun MediaTrack.Audio.toAudioStream(isDefault: Boolean): AudioStream = AudioStream(
    index = index,
    codec = codec,
    language = language,
    title = title,
    displayTitle = listOfNotNull(language, title, codec.uppercase()).joinToString(" "),
    isDefault = isDefault,
    channels = channels,
    channelLayout = channelLayout,
    sampleRate = sampleRate,
    bitRate = bitRate,
)

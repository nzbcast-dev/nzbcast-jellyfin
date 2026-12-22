package nzbcast.jellyfin.playback.stream

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import nzbcast.api.MediaTrack

private val TEXT_SUBTITLE_CODECS = setOf("subrip", "srt", "ass", "ssa", "webvtt", "mov_text", "text", "ttml")

/** Subtitle track inside a Jellyfin [nzbcast.jellyfin.playback.source.MediaSourceInfo]. */
@Serializable
@SerialName("Subtitle")
internal data class SubtitleStream(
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
    val deliveryMethod: SubtitleDeliveryMethod = SubtitleDeliveryMethod.EMBED,
    override val isTextSubtitleStream: Boolean = false,
    override val supportsExternalStream: Boolean = false,
) : MediaStream

/** Maps a probed [MediaTrack.Subtitle] to Jellyfin's subtitle stream shape. */
internal fun MediaTrack.Subtitle.toSubtitleStream(isDefault: Boolean): SubtitleStream = SubtitleStream(
    index = index,
    codec = codec,
    language = language,
    title = title,
    displayTitle = listOfNotNull(
        language,
        title ?: "Forced".takeIf { forced },
        codec.uppercase(),
    ).joinToString(" "),
    isDefault = isDefault,
    isForced = forced,
    isHearingImpaired = hearingImpaired,
    isTextSubtitleStream = codec.lowercase() in TEXT_SUBTITLE_CODECS,
)

package nzbcast.jellyfin.playback.stream

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator
import nzbcast.jellyfin.items.TYPE_DISCRIMINATOR

/**
 * One track of a media source. [index] is ffprobe's, which is how clients ask for a track. Swiftfin tells tracks of the
 * same language apart by [title] when it matches them to its player's.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@JsonClassDiscriminator(TYPE_DISCRIMINATOR)
internal sealed interface MediaStream {
    val index: Int
    val codec: String
    val language: String?
    val title: String?
    val displayTitle: String?
    val isDefault: Boolean
    val isExternal: Boolean
    val isInterlaced: Boolean
    val isForced: Boolean
    val isHearingImpaired: Boolean
    val isOriginal: Boolean
    val isTextSubtitleStream: Boolean
    val supportsExternalStream: Boolean
}

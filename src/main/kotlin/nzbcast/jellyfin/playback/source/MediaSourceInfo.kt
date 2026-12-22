package nzbcast.jellyfin.playback.source

import kotlinx.serialization.Serializable
import nzbcast.api.ProbedMedia
import nzbcast.api.TrackChoice
import nzbcast.jellyfin.items.TICKS_PER_SECOND
import nzbcast.jellyfin.http.JellyfinPath
import nzbcast.jellyfin.playback.stream.MediaStream
import nzbcast.jellyfin.playback.stream.toAudioStream
import nzbcast.jellyfin.playback.stream.toSubtitleStream
import nzbcast.jellyfin.playback.stream.toVideoStream

/** The release picked for an item, offered for direct play only: the server never transcodes for Jellyfin apps. */
@Serializable
internal data class MediaSourceInfo(
    val id: String,
    val name: String,
    val container: String,
    val runTimeTicks: Long?,
    val mediaStreams: List<MediaStream>,
    val defaultAudioStreamIndex: Int?,
    /** Left out until a release is probed: Swiftfin keeps the first default it sees, and -1 would mean off. */
    val defaultSubtitleStreamIndex: Int? = null,
    val directStreamUrl: String,
    val protocol: MediaProtocol = MediaProtocol.FILE,
    val type: MediaSourceType = MediaSourceType.DEFAULT,
    val isRemote: Boolean = false,
    val readAtNativeFramerate: Boolean = false,
    val ignoreDts: Boolean = false,
    val ignoreIndex: Boolean = false,
    val genPtsInput: Boolean = false,
    val supportsDirectPlay: Boolean = true,
    val supportsDirectStream: Boolean = true,
    val supportsTranscoding: Boolean = false,
    val isInfiniteStream: Boolean = false,
    val requiresOpening: Boolean = false,
    val requiresClosing: Boolean = false,
    val requiresLooping: Boolean = false,
    val path: String? = null,
    val size: Long? = null,
    val bitrate: Long? = null,
    val supportsProbing: Boolean = true,
    val transcodingSubProtocol: MediaStreamProtocol = MediaStreamProtocol.HTTP,
    val hasSegments: Boolean = false,
)

/** Maps probed release tracks and container metadata into a Jellyfin [MediaSourceInfo]. */
internal fun ProbedMedia.toMediaSource(
    itemId: String,
    sourceId: String = itemId,
    name: String = itemId,
    tracks: TrackChoice,
): MediaSourceInfo {
    val normalizedContainer = when {
        MediaContainer.MATROSKA in container -> MediaContainer.MKV
        MediaContainer.MP4 in container -> MediaContainer.MP4
        else -> container.substringBefore(',')
    }
    return MediaSourceInfo(
        id = sourceId,
        name = name,
        container = normalizedContainer,
        runTimeTicks = (durationSeconds * TICKS_PER_SECOND).toLong().takeIf { it > 0 },
        mediaStreams = listOf(video.toVideoStream()) +
            audio.map { it.toAudioStream(isDefault = it.index == tracks.audioIndex) } +
            subtitles.map { it.toSubtitleStream(isDefault = it.index == tracks.subtitleIndex) },
        defaultAudioStreamIndex = tracks.audioIndex,
        // Jellyfin's -1 starts with subtitles off.
        defaultSubtitleStreamIndex = tracks.subtitleIndex ?: -1,
        directStreamUrl = JellyfinPath.directStreamUrl(
            itemId = itemId,
            container = normalizedContainer,
        ),
        size = sizeBytes,
        bitrate = bitRate,
    )
}

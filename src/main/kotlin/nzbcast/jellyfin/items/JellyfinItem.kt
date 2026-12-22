package nzbcast.jellyfin.items

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator
import nzbcast.jellyfin.http.JellyfinPath
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.jellyfin.items.types.LocationType
import nzbcast.jellyfin.playback.source.MediaContainer
import nzbcast.jellyfin.playback.source.MediaSourceInfo
import nzbcast.shared.MediaType
import nzbcast.shared.Ratings
import nzbcast.shared.TitleDetail
import nzbcast.shared.TitleSummary

internal const val TICKS_PER_MINUTE = 600_000_000L
internal const val POSTER_ASPECT_RATIO = 2.0 / 3.0
internal const val TICKS_PER_SECOND = 10_000_000L
internal const val DEFAULT_CONTAINER = MediaContainer.MKV
internal const val TYPE_DISCRIMINATOR = "Type"
private const val FALLBACK_PATH_PART = "Item"

/** A library item as Jellyfin describes one: a view, movie, series, season or episode. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@JsonClassDiscriminator(TYPE_DISCRIMINATOR)
internal sealed interface JellyfinItem {
    val id: String
    val name: String
    val serverId: String
    val isFolder: Boolean
    val locationType: LocationType
    val userData: UserItemDataDto?
    val kind: BaseItemKind
}

/** Returns a copy marked favorite for items that can live in My List (movies and series). */
internal fun JellyfinItem.markFavorite(): JellyfinItem = when (this) {
    is MovieItem -> copy(
        userData = (userData ?: UserItemDataDto(key = id)).copy(isFavorite = true),
    )
    is SeriesItem -> copy(
        userData = (userData ?: UserItemDataDto(key = id)).copy(isFavorite = true),
    )
    is LibraryViewItem,
    is GenreItem,
    is SeasonItem,
    is EpisodeItem,
    -> this
}

/** Builds a Jellyfin item from a summary, remembering its pictures in [images]. */
internal fun TitleSummary.toJellyfinItem(images: ItemImages): JellyfinItem = when (type) {
    MediaType.MOVIE -> toMovieItem(images)
    MediaType.SHOW -> toSeriesItem(images)
}

/** Builds a Jellyfin item from title details, remembering its pictures in [images]. */
internal fun TitleDetail.toJellyfinItem(images: ItemImages): JellyfinItem = when (summary.type) {
    MediaType.MOVIE -> toMovieItem(images)
    MediaType.SHOW -> toSeriesItem(images)
}

internal fun Ratings.communityRating(): Double? = imdbRating ?: tmdbPercent?.let { it / 10.0 }

internal fun String.safePathPart(): String =
    replace(Regex("""[/\\:*?"<>|]"""), " ").trim().ifEmpty { FALLBACK_PATH_PART }

/** Set on playable items so clients offer playback; PlaybackInfo describes the real file once one is picked. */
internal fun placeholderSource(
    id: String,
    name: String,
    runTimeTicks: Long?,
    path: String? = null,
) = MediaSourceInfo(
    id = id,
    name = name,
    container = DEFAULT_CONTAINER,
    runTimeTicks = runTimeTicks,
    mediaStreams = emptyList(),
    defaultAudioStreamIndex = null,
    directStreamUrl = JellyfinPath.directStreamUrl(
        itemId = id,
        container = DEFAULT_CONTAINER,
    ),
    path = path,
)

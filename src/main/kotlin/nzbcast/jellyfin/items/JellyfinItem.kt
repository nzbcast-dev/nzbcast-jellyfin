package nzbcast.jellyfin.items

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator
import nzbcast.jellyfin.http.JellyfinPath
import nzbcast.jellyfin.http.TYPE_DISCRIMINATOR
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.jellyfin.items.types.LocationType
import nzbcast.jellyfin.playback.source.MediaContainer
import nzbcast.jellyfin.playback.source.MediaSourceInfo
import nzbcast.shared.MediaType
import nzbcast.shared.Ratings
import nzbcast.shared.TitleDetail
import nzbcast.shared.TitleSummary
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

internal const val POSTER_ASPECT_RATIO = 2.0 / 3.0
internal const val DEFAULT_CONTAINER = MediaContainer.MKV
private const val FALLBACK_PATH_PART = "Item"
private val DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSSSSS'Z'").withZone(ZoneOffset.UTC)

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
    is EpisodeItem -> this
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

/** [date], as yyyy-MM-dd, in Jellyfin's date and time format. */
internal fun premiereDate(date: String): String = "${date}T00:00:00.0000000Z"

/** [epochMillis] in Jellyfin's date and time format. */
internal fun jellyfinDateTime(epochMillis: Long): String =
    DATE_TIME_FORMAT.format(Instant.ofEpochMilli(epochMillis))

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

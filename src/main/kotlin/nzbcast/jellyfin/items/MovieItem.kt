package nzbcast.jellyfin.items

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.JellyfinServer
import nzbcast.jellyfin.TICKS_PER_MINUTE
import nzbcast.jellyfin.TICKS_PER_SECOND
import nzbcast.jellyfin.id
import nzbcast.jellyfin.items.images.ImageType
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.jellyfin.items.types.JellyfinMediaType
import nzbcast.jellyfin.items.types.LocationType
import nzbcast.jellyfin.items.types.ProviderId
import nzbcast.jellyfin.playback.source.MediaSourceInfo
import nzbcast.shared.PlayTarget
import nzbcast.shared.TitleDetail
import nzbcast.shared.TitleSummary

/** A movie item in Jellyfin browse, search and detail responses. */
@Serializable
@SerialName("Movie")
internal data class MovieItem(
    override val id: String,
    override val name: String,
    val parentId: String = ItemRef.MoviesView.id(),
    val productionYear: Int? = null,
    val premiereDate: String? = null,
    val overview: String? = null,
    val genres: List<String>? = null,
    val communityRating: Double? = null,
    val criticRating: Int? = null,
    val officialRating: String? = null,
    /** Only sorted by, not sent: a client would offer to list the studio's titles. */
    @Transient
    val studio: String? = null,
    val runTimeTicks: Long? = null,
    val mediaType: JellyfinMediaType = JellyfinMediaType.VIDEO,
    override val isFolder: Boolean = false,
    override val serverId: String = JellyfinServer.ID,
    override val locationType: LocationType = LocationType.FILE_SYSTEM,
    val container: String = DEFAULT_CONTAINER,
    val path: String? = null,
    val providerIds: Map<String, String> = emptyMap(),
    val canDelete: Boolean = false,
    val canDownload: Boolean = false,
    val imageTags: Map<ImageType, String> = emptyMap(),
    val backdropImageTags: List<String> = emptyList(),
    val primaryImageAspectRatio: Double? = null,
    override val userData: UserItemDataDto? = null,
    /** Placeholder until PlaybackInfo picks and probes a release. */
    val mediaSources: List<MediaSourceInfo>? = null,
) : JellyfinItem {
    override val kind: BaseItemKind get() = BaseItemKind.MOVIE
}

/** Builds a [MovieItem] from a summary, remembering its poster in [images]. */
internal fun TitleSummary.toMovieItem(images: ItemImages): MovieItem {
    val id = ItemRef.Movie(tmdbId).id()
    val safeName = name.safePathPart()
    val itemPath = "/Movies/$safeName/$safeName.mkv"

    return MovieItem(
        id = id,
        name = name,
        productionYear = year,
        premiereDate = releaseDate?.let(::premiereDate),
        path = itemPath,
        providerIds = mapOf(ProviderId.TMDB to tmdbId.toString()),
        imageTags = listOfNotNull(
            images.put(
                itemId = id,
                kind = ImageType.PRIMARY,
                url = posterUrl,
            )?.let { ImageType.PRIMARY to it },
        ).toMap(),
        primaryImageAspectRatio = POSTER_ASPECT_RATIO,
        userData = UserItemDataDto(key = id),
        mediaSources = listOf(
            placeholderSource(
                id = id,
                name = name,
                runTimeTicks = null,
                path = itemPath,
            ),
        ),
    )
}

/** Builds a [MovieItem] from full title details, remembering its artwork in [images]. */
internal fun TitleDetail.toMovieItem(images: ItemImages): MovieItem {
    val id = ItemRef.Movie(summary.tmdbId).id()
    val base = summary.toMovieItem(images)

    val runTimeTicks = runtimeMinutes?.let { it * TICKS_PER_MINUTE }
    val resumeSeconds = resume?.takeIf { it.target is PlayTarget.Movie }?.positionSeconds ?: 0.0

    return base.copy(
        overview = overview,
        genres = genres,
        communityRating = ratings.communityRating(),
        criticRating = ratings.rottenTomatoesPercent,
        officialRating = officialRating,
        studio = studio,
        runTimeTicks = runTimeTicks,
        backdropImageTags = listOfNotNull(
            images.put(
                itemId = id,
                kind = ImageType.BACKDROP,
                url = backdropUrl,
            ),
        ),
        imageTags = listOfNotNull(
            images.put(
                itemId = id,
                kind = ImageType.PRIMARY,
                url = summary.posterUrl,
            )?.let { ImageType.PRIMARY to it },
            images.put(
                itemId = id,
                kind = ImageType.LOGO,
                url = logoUrl,
            )?.let { ImageType.LOGO to it },
        ).toMap(),
        userData = UserItemDataDto(
            key = id,
            played = watched,
            lastPlayedDate = lastPlayedAt?.let(::jellyfinDateTime),
            isFavorite = inMyList,
            playbackPositionTicks = (resumeSeconds * TICKS_PER_SECOND).toLong(),
            playedPercentage = runTimeTicks?.takeIf { it > 0 }?.let { resumeSeconds * TICKS_PER_SECOND * 100 / it },
        ),
        mediaSources = listOf(
            placeholderSource(
                id = id,
                name = summary.name,
                runTimeTicks = runTimeTicks,
                path = base.path,
            ),
        ),
    )
}

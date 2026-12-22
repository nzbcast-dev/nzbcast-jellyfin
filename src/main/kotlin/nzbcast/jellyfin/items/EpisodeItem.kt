package nzbcast.jellyfin.items

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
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
import nzbcast.jellyfin.playback.source.MediaSourceInfo
import nzbcast.shared.EpisodeSummary
import nzbcast.shared.TitleDetail

/** An episode of a TV series in Jellyfin responses. */
@Serializable
@SerialName("Episode")
internal data class EpisodeItem(
    override val id: String,
    override val name: String,
    val indexNumber: Int,
    val parentIndexNumber: Int,
    val parentId: String,
    val seriesId: String,
    val seriesName: String,
    val seasonId: String,
    val seasonName: String? = null,
    val overview: String? = null,
    val premiereDate: String? = null,
    val runTimeTicks: Long? = null,
    val mediaType: JellyfinMediaType = JellyfinMediaType.VIDEO,
    override val isFolder: Boolean = false,
    override val serverId: String = JellyfinServer.ID,
    override val locationType: LocationType = LocationType.FILE_SYSTEM,
    val container: String = DEFAULT_CONTAINER,
    val path: String? = null,
    val canDelete: Boolean = false,
    val canDownload: Boolean = false,
    val imageTags: Map<ImageType, String> = emptyMap(),
    val seriesPrimaryImageTag: String? = null,
    val parentBackdropItemId: String? = null,
    val parentBackdropImageTags: List<String>? = null,
    val primaryImageAspectRatio: Double? = null,
    override val userData: UserItemDataDto? = null,
    /** Placeholder until PlaybackInfo picks and probes a release. */
    val mediaSources: List<MediaSourceInfo>? = null,
) : JellyfinItem {
    override val kind: BaseItemKind get() = BaseItemKind.EPISODE
}

/** Builds an [EpisodeItem] for [show], remembering its still and show images in [images]. */
internal fun EpisodeSummary.toJellyfinItem(
    show: TitleDetail,
    images: ItemImages,
): EpisodeItem {
    val tmdbId = show.summary.tmdbId
    val seriesId = ItemRef.Series(tmdbId).id()
    val seasonId = ItemRef.Season(
        tmdbId = tmdbId,
        season = season,
    ).id()
    val id = ItemRef.Episode(
        tmdbId = tmdbId,
        season = season,
        episode = number,
    ).id()

    val runTimeTicks = runtimeMinutes?.let { it * TICKS_PER_MINUTE }
    val showDir = show.summary.name.safePathPart()
    val itemPath = "/Shows/$showDir/Season $season/S%02dE%02d.mkv".format(season, number)

    return EpisodeItem(
        id = id,
        name = name,
        indexNumber = number,
        parentIndexNumber = season,
        parentId = seasonId,
        seriesId = seriesId,
        seriesName = show.summary.name,
        seasonId = seasonId,
        overview = overview,
        premiereDate = airDate?.let(::premiereDate),
        runTimeTicks = runTimeTicks,
        path = itemPath,
        imageTags = listOfNotNull(
            images.put(
                itemId = id,
                kind = ImageType.PRIMARY,
                url = stillUrl,
            )?.let { ImageType.PRIMARY to it },
        ).toMap(),
        seriesPrimaryImageTag = images.put(
            itemId = seriesId,
            kind = ImageType.PRIMARY,
            url = show.summary.posterUrl,
        ),
        parentBackdropItemId = seriesId,
        parentBackdropImageTags = listOfNotNull(
            images.put(
                itemId = seriesId,
                kind = ImageType.BACKDROP,
                url = show.backdropUrl,
            ),
        ),
        primaryImageAspectRatio = 16.0 / 9.0,
        userData = UserItemDataDto(
            key = id,
            played = watchedFraction >= 1.0,
            lastPlayedDate = lastPlayedAt?.let(::jellyfinDateTime),
            playedPercentage = watchedFraction * 100,
            // The saved position, not a fraction of TMDB's runtime: the release played can be longer or shorter.
            playbackPositionTicks = if (watchedFraction < 1.0) {
                (positionSeconds * TICKS_PER_SECOND).toLong()
            } else {
                0
            },
            // My List holds the show, so its episodes share its favorite.
            isFavorite = show.inMyList,
        ),
        mediaSources = listOf(
            placeholderSource(
                id = id,
                name = name,
                runTimeTicks = runTimeTicks,
                path = itemPath,
            ),
        ),
    )
}

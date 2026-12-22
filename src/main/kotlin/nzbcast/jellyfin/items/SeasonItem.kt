package nzbcast.jellyfin.items

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.JellyfinServer
import nzbcast.jellyfin.id
import nzbcast.jellyfin.items.images.ImageType
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.jellyfin.items.types.LocationType
import nzbcast.shared.SeasonSummary
import nzbcast.shared.TitleDetail

/** A season of a TV series in Jellyfin responses. */
@Serializable
@SerialName("Season")
internal data class SeasonItem(
    override val id: String,
    override val name: String,
    val indexNumber: Int,
    val parentId: String,
    val seriesId: String,
    val seriesName: String,
    val childCount: Int,
    override val isFolder: Boolean = true,
    override val serverId: String = JellyfinServer.ID,
    override val locationType: LocationType = LocationType.FILE_SYSTEM,
    val imageTags: Map<ImageType, String> = emptyMap(),
    val seriesPrimaryImageTag: String? = null,
    val primaryImageAspectRatio: Double? = null,
    override val userData: UserItemDataDto? = null,
) : JellyfinItem {
    override val kind: BaseItemKind get() = BaseItemKind.SEASON
}

/** Builds a [SeasonItem] for [show], remembering its poster in [images]. */
internal fun SeasonSummary.toJellyfinItem(
    show: TitleDetail,
    images: ItemImages,
): SeasonItem {
    val seriesId = ItemRef.Series(show.summary.tmdbId).id()
    val id = ItemRef.Season(
        tmdbId = show.summary.tmdbId,
        season = number,
    ).id()

    // A season shows the show's poster; TMDB's season posters are not fetched.
    val posterTag = images.put(
        itemId = id,
        kind = ImageType.PRIMARY,
        url = show.summary.posterUrl,
    )

    return SeasonItem(
        id = id,
        name = name,
        indexNumber = number,
        parentId = seriesId,
        seriesId = seriesId,
        seriesName = show.summary.name,
        childCount = episodeCount,
        imageTags = listOfNotNull(posterTag?.let { ImageType.PRIMARY to it }).toMap(),
        seriesPrimaryImageTag = posterTag,
        primaryImageAspectRatio = POSTER_ASPECT_RATIO,
        userData = UserItemDataDto(
            key = id,
            played = episodeCount > 0 && watchedEpisodeCount >= episodeCount,
            unplayedItemCount = (episodeCount - watchedEpisodeCount).coerceAtLeast(0),
            // My List holds the show, so its seasons share its favorite.
            isFavorite = show.inMyList,
        ),
    )
}

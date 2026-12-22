package nzbcast.jellyfin.items

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.JellyfinServer
import nzbcast.jellyfin.TICKS_PER_MINUTE
import nzbcast.jellyfin.id
import nzbcast.jellyfin.items.images.ImageType
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.jellyfin.items.types.LocationType
import nzbcast.jellyfin.items.types.ProviderId
import nzbcast.shared.TitleDetail
import nzbcast.shared.TitleSummary

/** A TV series item in Jellyfin browse, search and detail responses. */
@Serializable
@SerialName("Series")
internal data class SeriesItem(
    override val id: String,
    override val name: String,
    val parentId: String = ItemRef.ShowsView.id(),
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
    val dateLastMediaAdded: String? = null,
    val runTimeTicks: Long? = null,
    val childCount: Int? = null,
    override val isFolder: Boolean = true,
    override val serverId: String = JellyfinServer.ID,
    override val locationType: LocationType = LocationType.FILE_SYSTEM,
    val providerIds: Map<String, String> = emptyMap(),
    val canDelete: Boolean = false,
    val canDownload: Boolean = false,
    val imageTags: Map<ImageType, String> = emptyMap(),
    val backdropImageTags: List<String> = emptyList(),
    val primaryImageAspectRatio: Double? = null,
    override val userData: UserItemDataDto? = null,
) : JellyfinItem {
    override val kind: BaseItemKind get() = BaseItemKind.SERIES
}

/** Builds a [SeriesItem] from a summary, remembering its poster in [images]. */
internal fun TitleSummary.toSeriesItem(images: ItemImages): SeriesItem {
    val id = ItemRef.Series(tmdbId).id()
    return SeriesItem(
        id = id,
        name = name,
        productionYear = year,
        premiereDate = releaseDate?.let(::premiereDate),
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
    )
}

/** Builds a [SeriesItem] from full title details, remembering its artwork in [images]. */
internal fun TitleDetail.toSeriesItem(images: ItemImages): SeriesItem {
    val id = ItemRef.Series(summary.tmdbId).id()
    val base = summary.toSeriesItem(images)
    return base.copy(
        parentId = libraryView().id,
        overview = overview,
        genres = genres,
        communityRating = ratings.communityRating(),
        criticRating = ratings.rottenTomatoesPercent,
        officialRating = officialRating,
        studio = studio,
        dateLastMediaAdded = latestEpisodeDate?.let(::premiereDate),
        runTimeTicks = runtimeMinutes?.let { it * TICKS_PER_MINUTE },
        childCount = seasons.count { it.number > 0 },
        backdropImageTags = listOfNotNull(
            images.put(
                itemId = id,
                kind = ImageType.BACKDROP,
                url = backdropUrl,
            ),
        ),
        imageTags = base.imageTags +
            listOfNotNull(
                images.put(
                    itemId = id,
                    kind = ImageType.LOGO,
                    url = logoUrl,
                )?.let { ImageType.LOGO to it },
            ),
        userData = UserItemDataDto(
            key = id,
            played = watched,
            lastPlayedDate = lastPlayedAt?.let(::jellyfinDateTime),
            isFavorite = inMyList,
        ),
    )
}

package nzbcast.jellyfin.browse

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import nzbcast.api.NzbCore
import nzbcast.api.Outcome
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.browse.query.ItemFilter
import nzbcast.jellyfin.browse.query.ItemSortBy
import nzbcast.jellyfin.browse.query.SortOrder
import nzbcast.jellyfin.itemRef
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.jellyfin.items.EpisodeItem
import nzbcast.jellyfin.items.images.ImageType
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.JellyfinItem
import nzbcast.jellyfin.items.JellyfinItemPage
import nzbcast.jellyfin.items.MovieItem
import nzbcast.jellyfin.items.SeriesItem
import nzbcast.jellyfin.items.moviesView
import nzbcast.jellyfin.items.page
import nzbcast.jellyfin.items.showsView
import nzbcast.jellyfin.items.toGenreItem
import nzbcast.jellyfin.items.toJellyfinItem
import nzbcast.shared.MediaType
import nzbcast.shared.TitleDetail

/** Resolves each valid item id in [ids] in parallel, skipping unknown or unreachable ones. */
internal suspend fun NzbCore.itemsByIds(
    ids: List<String>,
    images: ItemImages,
): List<JellyfinItem> = coroutineScope {
    ids.mapNotNull(::itemRef)
        .map { ref ->
            async {
                resolveItem(
                    ref = ref,
                    images = images,
                )
            }
        }
        .awaitAll()
        .filterNotNull()
}

private suspend fun NzbCore.resolveItem(
    ref: ItemRef,
    images: ItemImages,
): JellyfinItem? = when (ref) {
    ItemRef.ShowsView -> showsView()
    ItemRef.MoviesView -> moviesView()
    is ItemRef.Genre -> genres().orEmpty()
        .firstOrNull { it.id == ref.tmdbId }
        ?.toGenreItem()
    is ItemRef.Movie -> (
        detail(
            type = MediaType.MOVIE,
            tmdbId = ref.tmdbId,
        ) as? Outcome.Ok
    )?.value?.toJellyfinItem(images)
    is ItemRef.Series -> (
        detail(
            type = MediaType.SHOW,
            tmdbId = ref.tmdbId,
        ) as? Outcome.Ok
    )?.value?.toJellyfinItem(images)
    is ItemRef.Season -> {
        val show = (
            detail(
                type = MediaType.SHOW,
                tmdbId = ref.tmdbId,
            ) as? Outcome.Ok
        )?.value ?: return null
        show.seasons
            .firstOrNull { it.number == ref.season }
            ?.toJellyfinItem(
                show = show,
                images = images,
            )
    }
    is ItemRef.Episode -> {
        val show = (
            detail(
                type = MediaType.SHOW,
                tmdbId = ref.tmdbId,
            ) as? Outcome.Ok
        )?.value ?: return null
        episodes(
            tmdbId = ref.tmdbId,
            season = ref.season,
        ).orEmpty()
            .firstOrNull { it.number == ref.episode }
            ?.toJellyfinItem(
                show = show,
                images = images,
            )
    }
}

/** Parent chain from immediate parent up to the library view; null when TMDB cannot be reached. */
internal suspend fun NzbCore.ancestors(
    ref: ItemRef,
    images: ItemImages,
): List<JellyfinItem>? = when (ref) {
    ItemRef.ShowsView,
    ItemRef.MoviesView,
    is ItemRef.Genre,
    -> emptyList()
    is ItemRef.Movie -> listOf(moviesView())
    is ItemRef.Series -> listOf(showsView())
    is ItemRef.Season -> {
        val show = (
            detail(
                type = MediaType.SHOW,
                tmdbId = ref.tmdbId,
            ) as? Outcome.Ok
        )?.value ?: return null
        listOf(show.toJellyfinItem(images), showsView())
    }
    is ItemRef.Episode -> {
        val show = (
            detail(
                type = MediaType.SHOW,
                tmdbId = ref.tmdbId,
            ) as? Outcome.Ok
        )?.value ?: return null
        val seasonItem = show.seasons
            .firstOrNull { it.number == ref.season }
            ?.toJellyfinItem(
                show = show,
                images = images,
            )
        listOfNotNull(seasonItem, show.toJellyfinItem(images), showsView())
    }
}

/** Applies type exclusion, played filters and sorting from `/Items`. */
internal fun List<JellyfinItem>.applyItemQuery(
    excludeTypes: Set<BaseItemKind> = emptySet(),
    isPlayed: Boolean? = null,
    filters: Set<ItemFilter> = emptySet(),
    sortBy: ItemSortBy? = null,
    sortOrder: SortOrder? = null,
): List<JellyfinItem> {
    val playedFilter = isPlayed ?: when {
        ItemFilter.IS_PLAYED in filters -> true
        ItemFilter.IS_UNPLAYED in filters -> false
        else -> null
    }
    val filtered = filter { item ->
        item.kind !in excludeTypes &&
            (playedFilter == null || (item.userData?.played == true) == playedFilter)
    }
    val sorted = when (sortBy) {
        ItemSortBy.SORT_NAME,
        ItemSortBy.NAME,
        -> filtered.sortedBy { it.name.lowercase() }
        ItemSortBy.PRODUCTION_YEAR -> filtered.sortedBy {
            when (it) {
                is MovieItem -> it.productionYear ?: 0
                is SeriesItem -> it.productionYear ?: 0
                else -> 0
            }
        }
        ItemSortBy.COMMUNITY_RATING -> filtered.sortedBy {
            when (it) {
                is MovieItem -> it.communityRating ?: 0.0
                is SeriesItem -> it.communityRating ?: 0.0
                else -> 0.0
            }
        }
        ItemSortBy.PREMIERE_DATE -> filtered.sortedBy { (it as? EpisodeItem)?.premiereDate.orEmpty() }
        ItemSortBy.DATE_PLAYED,
        ItemSortBy.RANDOM,
        null,
        -> return filtered
    }
    return if (sortOrder == SortOrder.DESCENDING) sorted.reversed() else sorted
}

/**
 * The address of an item's picture: remembered from a list, or for a signed-in client looked up on TMDB, as when it
 * opens a show or movie not listed since the server started. Pictures need no token, so made-up ids from anyone else
 * spend no TMDB calls.
 */
internal suspend fun NzbCore.imageUrl(
    itemId: String,
    kind: String,
    signedIn: Boolean,
    images: ItemImages,
): String? {
    val imageType = ImageType.parse(kind) ?: return null
    images.get(
        itemId = itemId,
        kind = imageType,
    )?.let { return it }
    if (!signedIn) return null
    // Building the item remembers its pictures.
    val ref = itemRef(itemId) ?: return null
    when (ref) {
        is ItemRef.Series,
        is ItemRef.Movie,
        is ItemRef.Season,
        is ItemRef.Episode,
        -> resolveItem(
            ref = ref,
            images = images,
        )
        ItemRef.ShowsView,
        ItemRef.MoviesView,
        is ItemRef.Genre,
        -> return null
    }
    return images.get(
        itemId = itemId,
        kind = imageType,
    )
}

/** The item matching [isCurrent] with the ones either side of it; empty when none matches. */
internal fun <T> List<T>.around(isCurrent: (T) -> Boolean): List<T> {
    val index = indexOfFirst(isCurrent)
    if (index < 0) return emptyList()
    return subList(maxOf(0, index - 1), minOf(size, index + 2))
}

/**
 * Every regular season's episodes of [show], the page asked for. A season is a call, so seasons load only until the
 * page is filled, and the total then comes from the seasons' episode counts.
 */
internal suspend fun NzbCore.episodePage(
    show: TitleDetail,
    images: ItemImages,
    startIndex: Int,
    limit: Int?,
): JellyfinItemPage {
    val seasons = show.seasons.filter { it.number > 0 }
    val enough = startIndex.toLong() + (limit ?: Int.MAX_VALUE)
    val found = mutableListOf<JellyfinItem>()
    var loadedSeasons = 0
    for (season in seasons) {
        if (found.size >= enough) break
        found += episodes(
            tmdbId = show.summary.tmdbId,
            season = season.number,
        ).orEmpty().map {
            it.toJellyfinItem(
                show = show,
                images = images,
            )
        }
        loadedSeasons++
    }
    val counted = seasons.sumOf { it.episodeCount }
    return found.page(
        startIndex = startIndex,
        limit = limit,
        totalRecordCount = if (loadedSeasons == seasons.size) found.size else maxOf(found.size, counted),
    )
}

internal fun <T> Outcome<List<T>>.orEmpty(): List<T> = (this as? Outcome.Ok)?.value.orEmpty()

internal fun genreScopeOf(
    parent: ItemRef?,
    types: List<BaseItemKind>,
): MediaType? = when {
    parent == ItemRef.MoviesView -> MediaType.MOVIE
    parent == ItemRef.ShowsView -> MediaType.SHOW
    types == listOf(BaseItemKind.MOVIE) -> MediaType.MOVIE
    types == listOf(BaseItemKind.SERIES) -> MediaType.SHOW
    else -> null
}

/** Resolves TMDB genre ids from a genre parent, `GenreIds` GUIDs/ints, and `Genres` names. */
internal suspend fun NzbCore.resolveGenreIds(
    parent: ItemRef?,
    rawGenreIds: List<String>,
    genreNames: List<String>,
    scope: MediaType?,
): List<Int> {
    val fromParent = (parent as? ItemRef.Genre)?.tmdbId
    val fromIds = rawGenreIds
        .flatMap { it.split('|') }
        .map { it.trim() }
        .mapNotNull { raw ->
            (itemRef(raw) as? ItemRef.Genre)?.tmdbId ?: raw.toIntOrNull()
        }
    val fromNames = if (genreNames.isEmpty()) {
        emptyList()
    } else {
        val known = genres(scope).orEmpty()
        genreNames.mapNotNull { requested ->
            known.firstOrNull { it.name.equals(requested, ignoreCase = true) }?.id
        }
    }
    return (listOfNotNull(fromParent) + fromIds + fromNames).distinct()
}

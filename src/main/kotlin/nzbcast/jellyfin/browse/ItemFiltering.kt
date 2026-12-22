package nzbcast.jellyfin.browse

import nzbcast.jellyfin.browse.query.ItemFilter
import nzbcast.jellyfin.browse.query.ItemSortBy
import nzbcast.jellyfin.browse.query.SortOrder
import nzbcast.jellyfin.items.EpisodeItem
import nzbcast.jellyfin.items.JellyfinItem
import nzbcast.jellyfin.items.MovieItem
import nzbcast.jellyfin.items.SeriesItem
import nzbcast.jellyfin.items.types.BaseItemKind

/** Applies type and item exclusion, played filters and sorting from `/Items`. */
internal fun List<JellyfinItem>.applyItemQuery(
    excludeTypes: Set<BaseItemKind> = emptySet(),
    excludeIds: Set<String> = emptySet(),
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
            item.id !in excludeIds &&
            (playedFilter == null || (item.userData?.played == true) == playedFilter)
    }

    val sorted = when (sortBy) {
        ItemSortBy.SORT_NAME -> filtered.sortedWith(sortNameOrder)
        ItemSortBy.NAME -> filtered.sortedBy { it.name.lowercase() }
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
        ItemSortBy.RANDOM -> return filtered.shuffled()
        ItemSortBy.DATE_PLAYED,
        null -> return filtered
    }

    return if (sortOrder == SortOrder.DESCENDING) sorted.reversed() else sorted
}

/** Jellyfin's sort name: an episode's starts with its season and number, so episodes sort in show order. */
private val sortNameOrder: Comparator<JellyfinItem> = compareBy(
    { (it as? EpisodeItem)?.parentIndexNumber ?: 0 },
    { (it as? EpisodeItem)?.indexNumber ?: 0 },
    { it.name.lowercase() },
)

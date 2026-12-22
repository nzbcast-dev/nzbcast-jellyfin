package nzbcast.jellyfin.browse

import nzbcast.jellyfin.browse.query.ItemFilter
import nzbcast.jellyfin.browse.query.ItemSortBy
import nzbcast.jellyfin.browse.query.SortOrder
import nzbcast.jellyfin.items.EpisodeItem
import nzbcast.jellyfin.items.JellyfinItem
import nzbcast.jellyfin.items.MovieItem
import nzbcast.jellyfin.items.SeriesItem
import nzbcast.jellyfin.items.types.BaseItemKind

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
        ItemSortBy.DATE_PLAYED,
        ItemSortBy.RANDOM,
        null -> return filtered
    }

    return if (sortOrder == SortOrder.DESCENDING) sorted.reversed() else sorted
}

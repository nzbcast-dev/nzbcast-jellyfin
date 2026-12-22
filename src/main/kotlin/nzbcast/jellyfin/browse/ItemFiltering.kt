package nzbcast.jellyfin.browse

import nzbcast.jellyfin.browse.query.ItemFilter
import nzbcast.jellyfin.browse.query.ItemSortBy
import nzbcast.jellyfin.browse.query.SortOrder
import nzbcast.jellyfin.items.JellyfinItem
import nzbcast.jellyfin.items.types.BaseItemKind

/** Applies type and item exclusion, played and name filters, and sorting from `/Items`. */
internal fun List<JellyfinItem>.applyItemQuery(
    excludeTypes: Set<BaseItemKind> = emptySet(),
    excludeIds: Set<String> = emptySet(),
    isPlayed: Boolean? = null,
    filters: Set<ItemFilter> = emptySet(),
    nameStartsWith: String? = null,
    nameLessThan: String? = null,
    sortBy: List<ItemSortBy> = emptyList(),
    sortOrder: SortOrder? = null,
): List<JellyfinItem> {
    val playedFilter = isPlayed ?: when {
        ItemFilter.IS_PLAYED in filters -> true
        ItemFilter.IS_UNPLAYED in filters -> false
        else -> null
    }

    return filter { item ->
        item.kind !in excludeTypes &&
            item.id !in excludeIds &&
            (playedFilter == null || (item.userData?.played == true) == playedFilter) &&
            (nameStartsWith == null || item.name.startsWith(nameStartsWith, ignoreCase = true)) &&
            (nameLessThan == null || item.name.lowercase() < nameLessThan.lowercase())
    }.sortedFor(
        sortBy = sortBy,
        sortOrder = sortOrder,
    )
}

package nzbcast.jellyfin.browse

import nzbcast.jellyfin.browse.query.ItemSortBy
import nzbcast.jellyfin.browse.query.SortOrder
import nzbcast.jellyfin.items.EpisodeItem
import nzbcast.jellyfin.items.JellyfinItem
import nzbcast.jellyfin.items.MovieItem
import nzbcast.jellyfin.items.SeasonItem
import nzbcast.jellyfin.items.SeriesItem
import nzbcast.jellyfin.items.types.OfficialRating

/**
 * Sorts by each of [sortBy] in turn, all in [sortOrder], then by name. Items without the value sorted by come last
 * either way. No sorts leave the order as it is.
 */
internal fun List<JellyfinItem>.sortedFor(
    sortBy: List<ItemSortBy>,
    sortOrder: SortOrder?,
): List<JellyfinItem> {
    if (sortBy.isEmpty()) return this

    val descending = sortOrder == SortOrder.DESCENDING
    val orders = sortBy.takeWhile { it != ItemSortBy.RANDOM }.map { it.order(descending) }
    if (ItemSortBy.RANDOM !in sortBy) return sortedWith((orders + sortNameOrder).reduce { all, next -> all.then(next) })

    // Sorting keeps ties in the order they came, so shuffling first makes ties random.
    return orders.reduceOrNull { all, next -> all.then(next) }?.let { shuffled().sortedWith(it) } ?: shuffled()
}

/** Jellyfin's sort name: an episode's starts with its season and number, so episodes sort in show order. */
private val sortNameOrder: Comparator<JellyfinItem> = compareBy(
    { (it as? EpisodeItem)?.parentIndexNumber ?: 0 },
    { (it as? EpisodeItem)?.indexNumber ?: 0 },
    { it.name.lowercase() },
)

private fun ItemSortBy.order(descending: Boolean): Comparator<JellyfinItem> = when (this) {
    // Titles have no value for the last five, which are for live TV, music and files.
    ItemSortBy.SORT_NAME,
    ItemSortBy.AIRED_EPISODE_ORDER,
    ItemSortBy.AIR_TIME,
    ItemSortBy.ALBUM,
    ItemSortBy.ALBUM_ARTIST,
    ItemSortBy.ARTIST,
    ItemSortBy.VIDEO_BIT_RATE -> if (descending) sortNameOrder.reversed() else sortNameOrder
    else -> {
        val byValue = Comparator<JellyfinItem> { first, second ->
            compareValues(
                a = first.sortValue(this),
                b = second.sortValue(this),
            )
        }

        compareBy<JellyfinItem> { it.sortValue(this) == null }.then(if (descending) byValue.reversed() else byValue)
    }
}

/** What [sortBy] compares; null when this item has none. */
private fun JellyfinItem.sortValue(sortBy: ItemSortBy): Comparable<*>? = when (sortBy) {
    ItemSortBy.NAME -> name.lowercase()
    ItemSortBy.SERIES_SORT_NAME -> ((this as? EpisodeItem)?.seriesName ?: name).lowercase()
    ItemSortBy.PRODUCTION_YEAR -> when (this) {
        is MovieItem -> productionYear
        is SeriesItem -> productionYear
        else -> null
    }
    // A title is not added to a library, so it counts as added when it came out.
    ItemSortBy.PREMIERE_DATE,
    ItemSortBy.START_DATE,
    ItemSortBy.DATE_CREATED -> releasedOn()
    ItemSortBy.DATE_LAST_CONTENT_ADDED -> (this as? SeriesItem)?.dateLastMediaAdded ?: releasedOn()
    ItemSortBy.DATE_PLAYED,
    ItemSortBy.SERIES_DATE_PLAYED -> userData?.lastPlayedDate
    ItemSortBy.COMMUNITY_RATING -> when (this) {
        is MovieItem -> communityRating
        is SeriesItem -> communityRating
        else -> null
    }
    ItemSortBy.CRITIC_RATING -> when (this) {
        is MovieItem -> criticRating
        is SeriesItem -> criticRating
        else -> null
    }
    ItemSortBy.OFFICIAL_RATING -> when (this) {
        is MovieItem -> officialRating
        is SeriesItem -> officialRating
        else -> null
    }?.let(OfficialRating::parse)?.age
    ItemSortBy.IS_FAVORITE_OR_LIKED -> userData?.isFavorite == true
    ItemSortBy.IS_FOLDER -> isFolder
    ItemSortBy.IS_PLAYED -> userData?.played == true
    ItemSortBy.IS_UNPLAYED -> userData?.played != true
    ItemSortBy.PLAY_COUNT -> userData?.playCount ?: 0
    ItemSortBy.RUNTIME -> when (this) {
        is MovieItem -> runTimeTicks
        is SeriesItem -> runTimeTicks
        is EpisodeItem -> runTimeTicks
        else -> null
    }
    ItemSortBy.STUDIO -> when (this) {
        is MovieItem -> studio
        is SeriesItem -> studio
        else -> null
    }?.lowercase()
    ItemSortBy.PARENT_INDEX_NUMBER -> (this as? EpisodeItem)?.parentIndexNumber
    ItemSortBy.INDEX_NUMBER -> when (this) {
        is EpisodeItem -> indexNumber
        is SeasonItem -> indexNumber
        else -> null
    }
    ItemSortBy.SORT_NAME,
    ItemSortBy.AIRED_EPISODE_ORDER,
    ItemSortBy.AIR_TIME,
    ItemSortBy.ALBUM,
    ItemSortBy.ALBUM_ARTIST,
    ItemSortBy.ARTIST,
    ItemSortBy.VIDEO_BIT_RATE,
    ItemSortBy.RANDOM -> null
}

private fun JellyfinItem.releasedOn(): String? = when (this) {
    is MovieItem -> premiereDate
    is SeriesItem -> premiereDate
    is EpisodeItem -> premiereDate
    else -> null
}

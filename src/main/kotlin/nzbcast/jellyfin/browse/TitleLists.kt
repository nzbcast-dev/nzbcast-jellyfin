package nzbcast.jellyfin.browse

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import nzbcast.api.NzbCore
import nzbcast.api.Outcome
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.browse.query.ItemsQuery
import nzbcast.jellyfin.id
import nzbcast.jellyfin.items.JellyfinItem
import nzbcast.jellyfin.items.JellyfinItemPage
import nzbcast.jellyfin.items.SeriesItem
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.toJellyfinItem
import nzbcast.shared.AnimeFilter
import nzbcast.shared.TitleList
import nzbcast.shared.TitleOrder
import nzbcast.shared.TitleSort
import nzbcast.shared.TitleSummary

/** The most titles sorted or filtered here, for what TMDB cannot do itself. */
private const val MAX_SORTED = 200

/** The same when each has to be loaded in full: OMDb, which has the ratings, allows 1,000 calls a day. */
private const val MAX_SORTED_IN_FULL = 100

private const val DEFAULT_PAGE_SIZE = 100

/** The titles a genre or a search matches, which are too many to load at once. Null when TMDB cannot be reached. */
internal class TitleLists(
    private val core: NzbCore,
    private val images: ItemImages,
) {
    /** The page [query] asks for of every title it matches, in TMDB's [order]; a search is in order of match. */
    suspend fun page(
        query: ItemsQuery,
        order: TitleOrder,
    ): JellyfinItemPage? {
        val limit = query.limit ?: DEFAULT_PAGE_SIZE
        val lists = load(
            query = query,
            order = order,
            count = (query.startIndex.toLong() + limit).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        ) ?: return null

        val titles = lists.map { it.titles }.inOneOrder(order).drop(query.startIndex).take(limit)
        return JellyfinItemPage(
            items = titles.map { it.toItem(query) },
            totalRecordCount = lists.sumOf { it.total },
            startIndex = query.startIndex,
        )
    }

    /** The most popular titles, or best matches, for sorts and filters TMDB does not have. */
    suspend fun top(query: ItemsQuery): List<JellyfinItem>? {
        val order = TitleOrder()
        val count = if (query.wantsDetails) MAX_SORTED_IN_FULL else MAX_SORTED
        val lists = load(
            query = query,
            order = order,
            count = count,
        ) ?: return null

        return lists.map { it.titles }.inOneOrder(order).take(count).map { it.toItem(query) }
    }

    /** One list for each kind of title wanted, with at least [count] titles where there are that many. */
    private suspend fun load(
        query: ItemsQuery,
        order: TitleOrder,
        count: Int,
    ): List<TitleList>? {
        val genreIds = core.resolveGenreIds(query)
        if (query.wantsGenre && genreIds.isEmpty()) return emptyList()

        val outcomes = coroutineScope {
            query.titleTypes.map { type ->
                async {
                    if (query.searchTerm != null) {
                        core.search(
                            query = query.searchTerm,
                            type = type,
                            genreIds = genreIds,
                            count = count,
                        )
                    } else {
                        core.byGenres(
                            type = type,
                            genreIds = genreIds,
                            anime = when (query.parent) {
                                ItemRef.ShowsView -> AnimeFilter.EXCLUDED
                                ItemRef.AnimeView -> AnimeFilter.ONLY
                                else -> AnimeFilter.INCLUDED
                            },
                            order = order,
                            count = count,
                        )
                    }
                }
            }.awaitAll()
        }

        return outcomes.map { (it as? Outcome.Ok ?: return null).value }
    }

    private fun TitleSummary.toItem(query: ItemsQuery): JellyfinItem {
        val item = toJellyfinItem(images)
        val inAnimeLibrary = query.parent == ItemRef.AnimeView && query.searchTerm == null

        return if (inAnimeLibrary && item is SeriesItem) item.copy(parentId = ItemRef.AnimeView.id()) else item
    }
}

/**
 * Shows and movies as one list. Each keeps its own order, so the start of the list stays the same as more is loaded:
 * a client's next page then neither repeats nor skips a title.
 */
private fun List<List<TitleSummary>>.inOneOrder(order: TitleOrder): List<TitleSummary> {
    if (size != 2 || order.sort != TitleSort.RELEASE_DATE) return interleave()

    val [shows, movies] = map { ArrayDeque(it) }
    return buildList {
        while (shows.isNotEmpty() && movies.isNotEmpty()) {
            val compared = compareValues(
                a = shows.first().releaseDate,
                b = movies.first().releaseDate,
            )
            val showFirst = if (order.ascending) compared <= 0 else compared >= 0
            add(if (showFirst) shows.removeFirst() else movies.removeFirst())
        }
        addAll(shows)
        addAll(movies)
    }
}

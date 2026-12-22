package nzbcast.jellyfin.browse.query

import io.ktor.server.application.ApplicationCall
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.http.JellyfinQuery
import nzbcast.jellyfin.http.limit
import nzbcast.jellyfin.http.query
import nzbcast.jellyfin.http.queryValues
import nzbcast.jellyfin.http.startIndex
import nzbcast.jellyfin.id
import nzbcast.jellyfin.itemRef
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.shared.MediaType
import nzbcast.shared.TitleOrder
import nzbcast.shared.TitleSort
import nzbcast.shared.TrendingList

/**
 * What a client asks `/Items` for. Values it sends that are not known are left out; [onlyUnknownTypes] is set when
 * that leaves none of the item types it named, such as music videos, so nothing matches.
 */
internal data class ItemsQuery(
    val parent: ItemRef? = null,
    val ids: List<String> = emptyList(),
    val types: List<BaseItemKind> = emptyList(),
    val onlyUnknownTypes: Boolean = false,
    val excludeTypes: Set<BaseItemKind> = emptySet(),
    val excludeIds: Set<String> = emptySet(),
    val searchTerm: String? = null,
    val filters: Set<ItemFilter> = emptySet(),
    val isPlayed: Boolean? = null,
    val isFavorite: Boolean? = null,
    val genreIds: List<String> = emptyList(),
    val genreNames: List<String> = emptyList(),
    /** The start of the names wanted, such as a letter. */
    val nameStartsWith: String? = null,
    /** Only names sorting before this; clients send `A` for the names that start with a digit or symbol. */
    val nameLessThan: String? = null,
    /** The sorts to apply, each settling the ties of the one before. */
    val sortBy: List<ItemSortBy> = emptyList(),
    val sortOrder: SortOrder? = null,
    val startIndex: Int = 0,
    val limit: Int? = null,
) {
    val wantsFavorites: Boolean
        get() = isFavorite == true || ItemFilter.IS_FAVORITE in filters

    val wantsGenre: Boolean
        get() = parent is ItemRef.Genre || genreIds.isNotEmpty() || genreNames.isNotEmpty()

    /** Whether the answer depends on what lists of titles leave out, so each title has to be loaded in full. */
    val wantsDetails: Boolean
        get() = isPlayed != null ||
            ItemFilter.IS_PLAYED in filters ||
            ItemFilter.IS_UNPLAYED in filters ||
            sortBy.any { it.needs == SortNeeds.DETAILS || (wantsFavorites && it.needs == SortNeeds.RELEASE_DATE) }

    /**
     * The order to page a genre or a search in, when TMDB can do all that is asked for; null when titles have to be
     * filtered or sorted here. The sort name is what clients send unless the viewer picks a sort, and thousands of
     * titles are of no use from A, so it gives the most popular first, or a search's best matches.
     */
    val titleOrder: TitleOrder?
        get() {
            val narrowed = isPlayed != null ||
                filters.isNotEmpty() ||
                excludeTypes.isNotEmpty() ||
                excludeIds.isNotEmpty() ||
                nameStartsWith != null ||
                nameLessThan != null
            if (narrowed) return null

            val ascending = sortOrder != SortOrder.DESCENDING
            return when (sortBy.firstOrNull()) {
                null -> TitleOrder()
                ItemSortBy.SORT_NAME -> TitleOrder().takeIf { ascending }
                ItemSortBy.PREMIERE_DATE,
                ItemSortBy.START_DATE,
                ItemSortBy.DATE_CREATED,
                ItemSortBy.PRODUCTION_YEAR -> TitleOrder(
                    sort = TitleSort.RELEASE_DATE,
                    ascending = ascending,
                ).takeIf { searchTerm == null }
                // Shows and movies would need the ratings themselves to go in one order.
                ItemSortBy.COMMUNITY_RATING -> TitleOrder(
                    sort = TitleSort.RATING,
                    ascending = ascending,
                ).takeIf { searchTerm == null && titleTypes.size == 1 }
                else -> null
            }
        }

    /** The kinds of title to list, shows first; a library lists only its own kind. */
    val titleTypes: List<MediaType>
        get() = buildList {
            if (parent != ItemRef.MoviesView && wants(BaseItemKind.SERIES)) add(MediaType.SHOW)
            if (
                parent != ItemRef.ShowsView &&
                parent != ItemRef.AnimeView &&
                wants(BaseItemKind.MOVIE)
            ) {
                add(MediaType.MOVIE)
            }
        }

    /** The trending titles to list: a library's own, or every kind wanted, anime last. */
    val trendingLists: List<TrendingList>
        get() = listOf(TrendingList.SHOWS, TrendingList.MOVIES, TrendingList.ANIME).filter { list ->
            list.type in titleTypes && when (parent) {
                ItemRef.ShowsView -> list == TrendingList.SHOWS
                ItemRef.AnimeView -> list == TrendingList.ANIME
                else -> true
            }
        }

    /** Whether a show's episodes are wanted all together and in show order, so a page needs only its own seasons. */
    val wantsPlainEpisodes: Boolean
        get() {
            val inShowOrder = sortBy.isEmpty() || (
                sortBy.first() in SHOW_ORDER_SORTS && sortOrder != SortOrder.DESCENDING
            )
            val unfiltered = isPlayed == null &&
                filters.isEmpty() &&
                excludeIds.isEmpty() &&
                nameStartsWith == null &&
                nameLessThan == null

            return inShowOrder && unfiltered && BaseItemKind.EPISODE !in excludeTypes
        }

    /** Whether items of [kind] are asked for; naming no types asks for all of them. */
    fun wants(kind: BaseItemKind): Boolean = !onlyUnknownTypes && (types.isEmpty() || kind in types)
}

internal fun ApplicationCall.itemsQuery(): ItemsQuery = ItemsQuery(
    parent = query(JellyfinQuery.PARENT_ID)?.let(::itemRef),
    ids = queryValues(JellyfinQuery.IDS),
    types = queryValues(JellyfinQuery.INCLUDE_ITEM_TYPES).mapNotNull(BaseItemKind::parse),
    onlyUnknownTypes = queryValues(JellyfinQuery.INCLUDE_ITEM_TYPES).let { names ->
        names.isNotEmpty() && names.all { BaseItemKind.parse(it) == null }
    },
    excludeTypes = queryValues(JellyfinQuery.EXCLUDE_ITEM_TYPES).mapNotNull(BaseItemKind::parse).toSet(),
    excludeIds = queryValues(JellyfinQuery.EXCLUDE_ITEM_IDS).mapNotNull { itemRef(it)?.id() }.toSet(),
    searchTerm = query(JellyfinQuery.SEARCH_TERM)?.takeIf { it.isNotBlank() },
    filters = queryValues(JellyfinQuery.FILTERS).mapNotNull(ItemFilter::parse).toSet(),
    isPlayed = query(JellyfinQuery.IS_PLAYED)?.toBooleanStrictOrNull(),
    isFavorite = query(JellyfinQuery.IS_FAVORITE)?.toBooleanStrictOrNull(),
    genreIds = genreValues(JellyfinQuery.GENRE_IDS),
    genreNames = genreValues(JellyfinQuery.GENRES),
    nameStartsWith = query(JellyfinQuery.NAME_STARTS_WITH)?.ifEmpty { null },
    nameLessThan = query(JellyfinQuery.NAME_LESS_THAN)?.ifEmpty { null },
    sortBy = queryValues(JellyfinQuery.SORT_BY).mapNotNull(ItemSortBy::parse),
    sortOrder = queryValues(JellyfinQuery.SORT_ORDER).firstNotNullOfOrNull(SortOrder::parse),
    startIndex = startIndex(),
    limit = limit(),
)

/** The sorts that put a show's episodes in show order. */
private val SHOW_ORDER_SORTS = setOf(ItemSortBy.SORT_NAME, ItemSortBy.AIRED_EPISODE_ORDER)

/** Genre lists may also be separated by `|`. */
private fun ApplicationCall.genreValues(name: String): List<String> = queryValues(name)
    .flatMap { it.split('|') }
    .map { it.trim() }
    .filter { it.isNotEmpty() }

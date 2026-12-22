package nzbcast.jellyfin.browse

import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import nzbcast.api.NzbCore
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.browse.query.ItemFilter
import nzbcast.jellyfin.browse.query.ItemsQuery
import nzbcast.jellyfin.browse.query.itemsQuery
import nzbcast.jellyfin.http.JellyfinPath
import nzbcast.jellyfin.http.JellyfinQuery
import nzbcast.jellyfin.http.jellyfinGet
import nzbcast.jellyfin.http.limit
import nzbcast.jellyfin.http.query
import nzbcast.jellyfin.http.queryValues
import nzbcast.jellyfin.http.respondJellyfin
import nzbcast.jellyfin.itemRef
import nzbcast.jellyfin.items.JellyfinItem
import nzbcast.jellyfin.items.JellyfinItemPage
import nzbcast.jellyfin.items.SeasonItem
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.page
import nzbcast.jellyfin.items.toJellyfinItem
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.shared.TrendingList

/**
 * Listing and opening items: libraries, filters, latest, one item and its ancestors. Paths come in two forms, with and
 * without `/Users/{userId}`, since clients use both.
 */
internal fun Route.libraryRoutes(
    core: NzbCore,
    images: ItemImages,
    catalog: BrowseCatalog,
) {
    for (prefix in listOf("", JellyfinPath.USERS_PREFIX)) {
        jellyfinGet("$prefix${BrowsePath.ITEMS}") {
            val page = itemsPage(
                query = call.itemsQuery(),
                core = core,
                images = images,
                catalog = catalog,
            ) ?: return@jellyfinGet call.respondUnavailable()

            call.respondJellyfin(page)
        }

        jellyfinGet("$prefix${BrowsePath.LATEST_ITEMS}") {
            val parent = call.query(JellyfinQuery.PARENT_ID)?.let(::itemRef)
            val types = call.queryValues(JellyfinQuery.INCLUDE_ITEM_TYPES).mapNotNull(BaseItemKind::parse)

            val latest = when (parent) {
                ItemRef.MoviesView -> catalog.trending(TrendingList.MOVIES)
                ItemRef.ShowsView -> catalog.trending(TrendingList.SHOWS)
                ItemRef.AnimeView -> catalog.trending(TrendingList.ANIME)
                null -> when (types) {
                    listOf(BaseItemKind.MOVIE) -> catalog.trending(TrendingList.MOVIES)
                    listOf(BaseItemKind.SERIES) ->
                        catalog.trending(TrendingList.SHOWS) + catalog.trending(TrendingList.ANIME)
                    else -> listOf(TrendingList.SHOWS, TrendingList.MOVIES, TrendingList.ANIME)
                        .flatMap { catalog.trending(it) }
                }
                else -> emptyList()
            }

            call.respondJellyfin(catalog.withFavorites(latest.take(call.limit() ?: 16)))
        }

        jellyfinGet("$prefix${BrowsePath.ITEM}") {
            val ref = itemRef(call.parameters[JellyfinPath.PARAM_ITEM_ID].orEmpty())
                ?: return@jellyfinGet call.respond(HttpStatusCode.NotFound)

            when (val lookup = catalog.item(ref)) {
                is ItemLookup.Found -> {
                    // A season with no episodes is not listed, so it does not open either.
                    if ((lookup.item as? SeasonItem)?.childCount == 0) {
                        return@jellyfinGet call.respond(HttpStatusCode.NotFound)
                    }
                    call.respondJellyfin<JellyfinItem>(lookup.item)
                }
                ItemLookup.Missing -> call.respond(HttpStatusCode.NotFound)
                ItemLookup.Unavailable -> call.respondUnavailable()
            }
        }

        jellyfinGet("$prefix${BrowsePath.ANCESTORS}") {
            val ref = itemRef(call.parameters[JellyfinPath.PARAM_ITEM_ID].orEmpty())
                ?: return@jellyfinGet call.respond(HttpStatusCode.NotFound)

            val chain = catalog.ancestors(ref) ?: return@jellyfinGet call.respondUnavailable()

            call.respondJellyfin(chain)
        }
    }
}

/** The page of items [query] asks for; null when TMDB cannot be reached. */
internal suspend fun itemsPage(
    query: ItemsQuery,
    core: NzbCore,
    images: ItemImages,
    catalog: BrowseCatalog,
): JellyfinItemPage? {
    val parent = query.parent

    val found = when {
        query.ids.isNotEmpty() -> catalog.items(query.ids).filter { query.wants(it.kind) }
        ItemFilter.IS_RESUMABLE in query.filters -> core.continueItems(
            images = images,
            only = parent,
            started = true,
        ).filter { query.wants(it.kind) }
        query.wantsFavorites -> core.myList().map { it.toJellyfinItem(images) }.filter { query.wants(it.kind) }
        query.searchTerm != null -> {
            val genreIds = core.resolveGenreIds(query)
            if (query.wantsGenre && genreIds.isEmpty()) {
                emptyList()
            } else {
                catalog.search(
                    query = query.searchTerm,
                    genreIds = genreIds,
                    shows = query.wants(BaseItemKind.SERIES),
                    movies = query.wants(BaseItemKind.MOVIE),
                )
            }
        }
        query.wantsGenre -> {
            val genreIds = core.resolveGenreIds(query)
            when {
                genreIds.isEmpty() -> emptyList()
                parent == ItemRef.AnimeView -> if (query.titleTypes.isEmpty()) {
                    emptyList()
                } else {
                    catalog.animeByGenres(genreIds)
                }
                else -> query.titleTypes.flatMap { type ->
                    catalog.byGenres(
                        type = type,
                        genreIds = genreIds,
                        anime = parent != ItemRef.ShowsView,
                    )
                }
            }
        }
        parent == null ||
            parent == ItemRef.ShowsView ||
            parent == ItemRef.MoviesView ||
            parent == ItemRef.AnimeView -> query.trendingLists.flatMap { catalog.trending(it) }
        parent is ItemRef.Series && BaseItemKind.EPISODE in query.types -> {
            if (query.wantsPlainEpisodes) {
                return catalog.episodePage(
                    tmdbId = parent.tmdbId,
                    startIndex = query.startIndex,
                    limit = query.limit,
                )
            }

            catalog.episodes(
                tmdbId = parent.tmdbId,
                seasons = null,
            ) ?: return null
        }
        parent is ItemRef.Series -> catalog.seasons(parent.tmdbId) ?: return null
        parent is ItemRef.Season -> catalog.episodes(
            tmdbId = parent.tmdbId,
            seasons = listOf(parent.season),
        ) ?: return null
        else -> emptyList()
    }

    val filtered = catalog.withFavorites(found).applyItemQuery(
        excludeTypes = query.excludeTypes,
        excludeIds = query.excludeIds,
        isPlayed = query.isPlayed,
        filters = query.filters,
        sortBy = query.sortBy,
        sortOrder = query.sortOrder,
    )

    return filtered.page(
        startIndex = query.startIndex,
        limit = query.limit,
    )
}

package nzbcast.jellyfin.browse

import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import nzbcast.api.NzbCore
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.browse.query.ItemFilter
import nzbcast.jellyfin.browse.query.ItemSortBy
import nzbcast.jellyfin.browse.query.SortOrder
import nzbcast.jellyfin.http.JellyfinPath
import nzbcast.jellyfin.http.JellyfinQuery
import nzbcast.jellyfin.http.jellyfinGet
import nzbcast.jellyfin.http.limit
import nzbcast.jellyfin.http.query
import nzbcast.jellyfin.http.queryValues
import nzbcast.jellyfin.http.respondJellyfin
import nzbcast.jellyfin.http.startIndex
import nzbcast.jellyfin.itemRef
import nzbcast.jellyfin.items.JellyfinItem
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.moviesView
import nzbcast.jellyfin.items.page
import nzbcast.jellyfin.items.showsView
import nzbcast.jellyfin.items.toGenreItem
import nzbcast.jellyfin.items.toJellyfinItem
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.shared.MediaType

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
        jellyfinGet("$prefix${JellyfinPath.ITEMS}") {
            val parent = call.query(JellyfinQuery.PARENT_ID)?.let(::itemRef)
            val types = call.queryValues(JellyfinQuery.INCLUDE_ITEM_TYPES).mapNotNull(BaseItemKind::parse)
            val excludeTypes = call.queryValues(JellyfinQuery.EXCLUDE_ITEM_TYPES)
                .mapNotNull(BaseItemKind::parse)
                .toSet()
            val wants = { type: BaseItemKind -> types.isEmpty() || type in types }
            val search = call.query(JellyfinQuery.SEARCH_TERM)
            val ids = call.queryValues(JellyfinQuery.IDS)
            val filters = call.queryValues(JellyfinQuery.FILTERS).mapNotNull(ItemFilter::parse).toSet()
            val isPlayed = call.query(JellyfinQuery.IS_PLAYED)?.toBooleanStrictOrNull()
            val favorites = call.query(JellyfinQuery.IS_FAVORITE)?.toBooleanStrictOrNull() == true ||
                ItemFilter.IS_FAVORITE in filters
            val sortBy = call.queryValues(JellyfinQuery.SORT_BY).firstNotNullOfOrNull(ItemSortBy::parse)
            val sortOrder = call.query(JellyfinQuery.SORT_ORDER)?.let(SortOrder::parse)
            val genreScope = genreScopeOf(
                parent = parent,
                types = types,
            )
            val requestedGenres = call.queryValues(JellyfinQuery.GENRES)
                .flatMap { it.split('|') }
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val requestedGenreIds = call.queryValues(JellyfinQuery.GENRE_IDS)
                .flatMap { it.split('|') }
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val genreIds = core.resolveGenreIds(
                parent = parent,
                rawGenreIds = requestedGenreIds,
                genreNames = requestedGenres,
                scope = genreScope,
            )
            val genreFiltered = parent is ItemRef.Genre ||
                requestedGenres.isNotEmpty() ||
                requestedGenreIds.isNotEmpty()
            // Shows first; a library lists only its own kind.
            val titleTypes = buildList {
                if (parent != ItemRef.MoviesView && wants(BaseItemKind.SERIES)) add(MediaType.SHOW)
                if (parent != ItemRef.ShowsView && wants(BaseItemKind.MOVIE)) add(MediaType.MOVIE)
            }

            val found = when {
                ids.isNotEmpty() -> core.itemsByIds(
                    ids = ids,
                    images = images,
                ).filter { wants(it.kind) }
                ItemFilter.IS_RESUMABLE in filters -> core.continueItems(
                    images = images,
                    only = parent,
                    started = true,
                ).filter { wants(it.kind) }
                favorites -> core.myList().mapNotNull { title ->
                    when (title.type) {
                        MediaType.SHOW -> title.toJellyfinItem(images).takeIf { wants(BaseItemKind.SERIES) }
                        MediaType.MOVIE -> title.toJellyfinItem(images).takeIf { wants(BaseItemKind.MOVIE) }
                    }
                }
                search != null -> catalog.search(
                    query = search,
                    shows = wants(BaseItemKind.SERIES),
                    movies = wants(BaseItemKind.MOVIE),
                )
                genreFiltered && genreIds.isEmpty() -> emptyList()
                genreFiltered -> titleTypes.flatMap { type ->
                    catalog.byGenres(
                        type = type,
                        genreIds = genreIds,
                    )
                }
                parent == null ||
                    parent == ItemRef.ShowsView ||
                    parent == ItemRef.MoviesView -> titleTypes.flatMap { catalog.trending(it) }
                parent is ItemRef.Series && BaseItemKind.EPISODE in types -> return@jellyfinGet call.respondJellyfin(
                    core.episodePage(
                        show = catalog.show(parent.tmdbId) ?: return@jellyfinGet call.respondUnavailable(),
                        images = images,
                        startIndex = call.startIndex(),
                        limit = call.limit(),
                    ),
                )
                parent is ItemRef.Series -> catalog.seasons(parent.tmdbId)
                    ?: return@jellyfinGet call.respondUnavailable()
                parent is ItemRef.Season -> catalog.episodes(
                    tmdbId = parent.tmdbId,
                    seasons = listOf(parent.season),
                ) ?: return@jellyfinGet call.respondUnavailable()
                else -> emptyList()
            }
            val filtered = catalog.withFavorites(found).applyItemQuery(
                excludeTypes = excludeTypes,
                isPlayed = isPlayed,
                filters = filters,
                sortBy = sortBy,
                sortOrder = sortOrder,
            )
            call.respondJellyfin(filtered.page(call))
        }
        jellyfinGet("$prefix${JellyfinPath.LATEST_ITEMS}") {
            val parent = call.query(JellyfinQuery.PARENT_ID)?.let(::itemRef)
            val types = call.queryValues(JellyfinQuery.INCLUDE_ITEM_TYPES).mapNotNull(BaseItemKind::parse)
            val latest = when (parent) {
                ItemRef.MoviesView -> catalog.trending(MediaType.MOVIE)
                ItemRef.ShowsView -> catalog.trending(MediaType.SHOW)
                null -> when {
                    types == listOf(BaseItemKind.MOVIE) -> catalog.trending(MediaType.MOVIE)
                    types == listOf(BaseItemKind.SERIES) -> catalog.trending(MediaType.SHOW)
                    else -> catalog.trending(MediaType.SHOW) + catalog.trending(MediaType.MOVIE)
                }
                else -> emptyList()
            }
            call.respondJellyfin(catalog.withFavorites(latest.take(call.limit() ?: 16)))
        }
        jellyfinGet("$prefix${JellyfinPath.ITEM}") {
            val item: JellyfinItem = when (val ref = itemRef(call.parameters[JellyfinPath.PARAM_ITEM_ID].orEmpty())) {
                null -> return@jellyfinGet call.respond(HttpStatusCode.NotFound)
                ItemRef.ShowsView -> showsView()
                ItemRef.MoviesView -> moviesView()
                is ItemRef.Genre -> core.genres().orEmpty()
                    .firstOrNull { it.id == ref.tmdbId }
                    ?.toGenreItem()
                is ItemRef.Movie -> (catalog.movie(ref.tmdbId) ?: return@jellyfinGet call.respondUnavailable())
                    .toJellyfinItem(images)
                is ItemRef.Series -> (catalog.show(ref.tmdbId) ?: return@jellyfinGet call.respondUnavailable())
                    .toJellyfinItem(images)
                is ItemRef.Season -> (catalog.seasons(ref.tmdbId) ?: return@jellyfinGet call.respondUnavailable())
                    .firstOrNull { it.indexNumber == ref.season }
                is ItemRef.Episode -> (
                    catalog.episodes(
                        tmdbId = ref.tmdbId,
                        seasons = listOf(ref.season),
                    ) ?: return@jellyfinGet call.respondUnavailable()
                ).firstOrNull { it.indexNumber == ref.episode }
            } ?: return@jellyfinGet call.respond(HttpStatusCode.NotFound)
            call.respondJellyfin<JellyfinItem>(item)
        }
        jellyfinGet("$prefix${JellyfinPath.ANCESTORS}") {
            val ref = itemRef(call.parameters[JellyfinPath.PARAM_ITEM_ID].orEmpty())
                ?: return@jellyfinGet call.respond(HttpStatusCode.NotFound)
            val chain = core.ancestors(
                ref = ref,
                images = images,
            ) ?: return@jellyfinGet call.respondUnavailable()
            call.respondJellyfin(chain)
        }
    }
}

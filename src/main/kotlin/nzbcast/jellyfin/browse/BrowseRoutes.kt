package nzbcast.jellyfin.browse

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond
import io.ktor.server.response.respondRedirect
import io.ktor.server.routing.Route
import nzbcast.api.NzbCore
import nzbcast.api.Outcome
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.browse.query.ItemFilter
import nzbcast.jellyfin.browse.query.ItemSortBy
import nzbcast.jellyfin.browse.query.SortOrder
import nzbcast.jellyfin.browse.search.SearchHintResult
import nzbcast.jellyfin.browse.search.toSearchHint
import nzbcast.jellyfin.http.JellyfinPath
import nzbcast.jellyfin.http.JellyfinQuery
import nzbcast.jellyfin.http.jellyfinGet
import nzbcast.jellyfin.http.jellyfinHead
import nzbcast.jellyfin.http.jellyfinToken
import nzbcast.jellyfin.http.limit
import nzbcast.jellyfin.http.query
import nzbcast.jellyfin.http.queryValues
import nzbcast.jellyfin.http.respondJellyfin
import nzbcast.jellyfin.http.startIndex
import nzbcast.jellyfin.id
import nzbcast.jellyfin.itemRef
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.jellyfin.items.EpisodeItem
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.JellyfinItem
import nzbcast.jellyfin.items.JellyfinItemPage
import nzbcast.jellyfin.items.SeasonItem
import nzbcast.jellyfin.items.markFavorite
import nzbcast.jellyfin.items.moviesView
import nzbcast.jellyfin.items.page
import nzbcast.jellyfin.items.showsView
import nzbcast.jellyfin.items.images.sizedFor
import nzbcast.jellyfin.items.toGenreItem
import nzbcast.jellyfin.items.toJellyfinItem
import nzbcast.shared.Genre
import nzbcast.shared.MediaType
import nzbcast.shared.TitleDetail

/**
 * Browsing shows and movies: libraries, search, seasons, episodes, ancestors, similar titles and pictures.
 * Paths come in two forms, with and without `/Users/{userId}`, since clients use both.
 */
internal fun Route.browseRoutes(
    core: NzbCore,
    images: ItemImages,
) {
    /** [this] with the shows and movies in My List marked favorites, which lists from TMDB do not know. */
    suspend fun List<JellyfinItem>.withFavorites(): List<JellyfinItem> {
        val favorites = core.myList().map { title ->
            when (title.type) {
                MediaType.SHOW -> ItemRef.Series(title.tmdbId).id()
                MediaType.MOVIE -> ItemRef.Movie(title.tmdbId).id()
            }
        }.toSet()
        return map { item -> if (item.id in favorites) item.markFavorite() else item }
    }

    // Empty when TMDB cannot be reached, as search is.
    suspend fun trendingShows() = core.trending(MediaType.SHOW).orEmpty().map { it.toJellyfinItem(images) }

    suspend fun trendingMovies() = core.trending(MediaType.MOVIE).orEmpty().map { it.toJellyfinItem(images) }

    suspend fun byGenresShows(genreIds: List<Int>) = core.byGenres(
        type = MediaType.SHOW,
        genreIds = genreIds,
    ).orEmpty().map { it.toJellyfinItem(images) }

    suspend fun byGenresMovies(genreIds: List<Int>) = core.byGenres(
        type = MediaType.MOVIE,
        genreIds = genreIds,
    ).orEmpty().map { it.toJellyfinItem(images) }

    suspend fun ApplicationCall.movie(tmdbId: Int): TitleDetail? {
        val outcome = core.detail(
            type = MediaType.MOVIE,
            tmdbId = tmdbId,
        )
        if (outcome is Outcome.Ok) return outcome.value
        respond(HttpStatusCode.ServiceUnavailable)
        return null
    }

    suspend fun ApplicationCall.show(tmdbId: Int): TitleDetail? {
        val outcome = core.detail(
            type = MediaType.SHOW,
            tmdbId = tmdbId,
        )
        if (outcome is Outcome.Ok) return outcome.value
        respond(HttpStatusCode.ServiceUnavailable)
        return null
    }

    suspend fun ApplicationCall.seasons(tmdbId: Int): List<SeasonItem>? {
        val show = show(tmdbId) ?: return null
        return show.seasons.filter { it.episodeCount > 0 }.map {
            it.toJellyfinItem(
                show = show,
                images = images,
            )
        }
    }

    /** Episodes of [seasons], or of every regular season. */
    suspend fun ApplicationCall.episodes(
        tmdbId: Int,
        seasons: List<Int>?,
    ): List<EpisodeItem>? {
        val show = show(tmdbId) ?: return null
        return (seasons ?: show.seasons.filter { it.number > 0 }.map { it.number }).flatMap { season ->
            core.episodes(
                tmdbId = tmdbId,
                season = season,
            ).orEmpty().map {
                it.toJellyfinItem(
                    show = show,
                    images = images,
                )
            }
        }
    }

    suspend fun search(
        query: String,
        shows: Boolean,
        movies: Boolean,
    ): List<JellyfinItem> = core.search(query).orEmpty().mapNotNull { title ->
        when (title.type) {
            MediaType.SHOW -> title.toJellyfinItem(images).takeIf { shows }
            MediaType.MOVIE -> title.toJellyfinItem(images).takeIf { movies }
        }
    }

    suspend fun ApplicationCall.respondImage() {
        val itemId = parameters[JellyfinPath.PARAM_ITEM_ID].orEmpty()
        val kind = parameters[JellyfinPath.PARAM_KIND].orEmpty()
        val token = jellyfinToken(
            headers = request.headers,
            query = request.queryParameters,
        )
        val url = core.imageUrl(
            itemId = itemId,
            kind = kind,
            signedIn = core.isSignedIn(token),
            images = images,
        ) ?: return respond(HttpStatusCode.NotFound)
        val width = (query(JellyfinQuery.MAX_WIDTH) ?: query(JellyfinQuery.FILL_WIDTH))?.toIntOrNull()
        respondRedirect(url.sizedFor(width))
    }

    for (prefix in listOf("", JellyfinPath.USERS_PREFIX)) {
        jellyfinGet("$prefix/Items") {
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
                search != null -> search(
                    query = search,
                    shows = wants(BaseItemKind.SERIES),
                    movies = wants(BaseItemKind.MOVIE),
                )
                genreFiltered -> when {
                    genreIds.isEmpty() -> emptyList()
                    parent == ItemRef.MoviesView ->
                        if (wants(BaseItemKind.MOVIE)) byGenresMovies(genreIds) else emptyList()
                    parent == ItemRef.ShowsView ->
                        if (wants(BaseItemKind.SERIES)) byGenresShows(genreIds) else emptyList()
                    else -> {
                        val shows = if (wants(BaseItemKind.SERIES)) byGenresShows(genreIds) else emptyList()
                        val movies = if (wants(BaseItemKind.MOVIE)) byGenresMovies(genreIds) else emptyList()
                        shows + movies
                    }
                }
                parent == ItemRef.MoviesView -> if (wants(BaseItemKind.MOVIE)) trendingMovies() else emptyList()
                parent == ItemRef.ShowsView -> if (wants(BaseItemKind.SERIES)) trendingShows() else emptyList()
                parent == null -> {
                    val shows = if (wants(BaseItemKind.SERIES)) trendingShows() else emptyList()
                    val movies = if (wants(BaseItemKind.MOVIE)) trendingMovies() else emptyList()
                    shows + movies
                }
                parent is ItemRef.Series && BaseItemKind.EPISODE in types -> return@jellyfinGet call.respondJellyfin(
                    core.episodePage(
                        show = call.show(parent.tmdbId) ?: return@jellyfinGet,
                        images = images,
                        startIndex = call.startIndex(),
                        limit = call.limit(),
                    ),
                )
                parent is ItemRef.Series -> call.seasons(parent.tmdbId) ?: return@jellyfinGet
                parent is ItemRef.Season -> call.episodes(
                    tmdbId = parent.tmdbId,
                    seasons = listOf(parent.season),
                ) ?: return@jellyfinGet
                else -> emptyList()
            }
            val filtered = found.withFavorites().applyItemQuery(
                excludeTypes = excludeTypes,
                isPlayed = isPlayed,
                filters = filters,
                sortBy = sortBy,
                sortOrder = sortOrder,
            )
            call.respondJellyfin(filtered.page(call))
        }
        jellyfinGet("$prefix/Items/Latest") {
            val parent = call.query(JellyfinQuery.PARENT_ID)?.let(::itemRef)
            val types = call.queryValues(JellyfinQuery.INCLUDE_ITEM_TYPES).mapNotNull(BaseItemKind::parse)
            val latest = when (parent) {
                ItemRef.MoviesView -> trendingMovies()
                ItemRef.ShowsView -> trendingShows()
                null -> when {
                    types == listOf(BaseItemKind.MOVIE) -> trendingMovies()
                    types == listOf(BaseItemKind.SERIES) -> trendingShows()
                    else -> trendingShows() + trendingMovies()
                }
                else -> emptyList()
            }
            call.respondJellyfin(latest.take(call.limit() ?: 16).withFavorites())
        }
        jellyfinGet("$prefix/Items/{itemId}") {
            val item: JellyfinItem = when (val ref = itemRef(call.parameters[JellyfinPath.PARAM_ITEM_ID].orEmpty())) {
                null -> return@jellyfinGet call.respond(HttpStatusCode.NotFound)
                ItemRef.ShowsView -> showsView()
                ItemRef.MoviesView -> moviesView()
                is ItemRef.Genre -> core.genres().orEmpty()
                    .firstOrNull { it.id == ref.tmdbId }
                    ?.toGenreItem()
                is ItemRef.Movie -> (call.movie(ref.tmdbId) ?: return@jellyfinGet).toJellyfinItem(images)
                is ItemRef.Series -> (call.show(ref.tmdbId) ?: return@jellyfinGet).toJellyfinItem(images)
                is ItemRef.Season -> call.seasons(ref.tmdbId)?.firstOrNull { it.indexNumber == ref.season }
                is ItemRef.Episode -> call.episodes(
                    tmdbId = ref.tmdbId,
                    seasons = listOf(ref.season),
                )?.firstOrNull { it.indexNumber == ref.episode }
            } ?: return@jellyfinGet call.respond(HttpStatusCode.NotFound)
            call.respondJellyfin<JellyfinItem>(item)
        }
        jellyfinGet("$prefix/Items/{itemId}/Ancestors") {
            val ref = itemRef(call.parameters[JellyfinPath.PARAM_ITEM_ID].orEmpty())
                ?: return@jellyfinGet call.respond(HttpStatusCode.NotFound)
            val chain = core.ancestors(
                ref = ref,
                images = images,
            ) ?: return@jellyfinGet call.respond(HttpStatusCode.ServiceUnavailable)
            call.respondJellyfin(chain)
        }
    }
    jellyfinGet("/Genres") {
        val parent = call.query(JellyfinQuery.PARENT_ID)?.let(::itemRef)
        val types = call.queryValues(JellyfinQuery.INCLUDE_ITEM_TYPES).mapNotNull(BaseItemKind::parse)
        val scope = genreScopeOf(
            parent = parent,
            types = types,
        )
        val sortBy = call.queryValues(JellyfinQuery.SORT_BY).firstNotNullOfOrNull(ItemSortBy::parse)
        val sortOrder = call.query(JellyfinQuery.SORT_ORDER)?.let(SortOrder::parse)
        val genres = core.genres(scope).orEmpty()
            .map(Genre::toGenreItem)
            .applyItemQuery(
                sortBy = sortBy,
                sortOrder = sortOrder,
            )
        call.respondJellyfin(genres.page(call))
    }
    jellyfinGet("/Genres/{name}") {
        val name = call.parameters[JellyfinPath.PARAM_NAME].orEmpty()
        val genre = core.genres().orEmpty()
            .firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: return@jellyfinGet call.respond(HttpStatusCode.NotFound)
        call.respondJellyfin<JellyfinItem>(genre.toGenreItem())
    }
    jellyfinGet("/Search/Hints") {
        val term = call.query(JellyfinQuery.SEARCH_TERM).orEmpty()
        if (term.isBlank()) return@jellyfinGet call.respondJellyfin(SearchHintResult(emptyList()))
        val includeTypes = call.queryValues(JellyfinQuery.INCLUDE_ITEM_TYPES).mapNotNull(BaseItemKind::parse).toSet()
        val excludeTypes = call.queryValues(JellyfinQuery.EXCLUDE_ITEM_TYPES).mapNotNull(BaseItemKind::parse).toSet()
        val hints = core.search(term).orEmpty()
            .map { it.toSearchHint(images) }
            .filter { includeTypes.isEmpty() || it.type in includeTypes }
            .filter { it.type !in excludeTypes }
        val limit = call.limit() ?: hints.size
        call.respondJellyfin(SearchHintResult(hints.take(limit)))
    }
    jellyfinGet("/Shows/{seriesId}/Seasons") {
        val series = itemRef(call.parameters[JellyfinPath.PARAM_SERIES_ID].orEmpty()) as? ItemRef.Series
            ?: return@jellyfinGet call.respond(HttpStatusCode.NotFound)
        call.respondJellyfin(JellyfinItemPage(call.seasons(series.tmdbId) ?: return@jellyfinGet))
    }
    // Swiftfin puts the season's id where the show's goes; either names the show.
    jellyfinGet("/Shows/{seriesId}/Episodes") {
        val tmdbId = when (val ref = itemRef(call.parameters[JellyfinPath.PARAM_SERIES_ID].orEmpty())) {
            is ItemRef.Series -> ref.tmdbId
            is ItemRef.Season -> ref.tmdbId
            else -> return@jellyfinGet call.respond(HttpStatusCode.NotFound)
        }
        // Swiftfin finds the episode to play next by asking for the ones either side of the one playing.
        val adjacentTo = call.query(JellyfinQuery.ADJACENT_TO)
        (adjacentTo?.let(::itemRef) as? ItemRef.Episode)?.let { current ->
            val nearby = call.episodes(
                tmdbId = tmdbId,
                seasons = (current.season - 1..current.season + 1).filter { it > 0 },
            ) ?: return@jellyfinGet
            val normalizedId = current.id()
            return@jellyfinGet call.respondJellyfin(JellyfinItemPage(nearby.around { it.id == normalizedId }))
        }
        val season = (call.query(JellyfinQuery.SEASON_ID)?.let(::itemRef) as? ItemRef.Season)?.season
            ?: call.query(JellyfinQuery.SEASON)?.toIntOrNull()
        val episodes = call.episodes(
            tmdbId = tmdbId,
            seasons = season?.let(::listOf),
        ) ?: return@jellyfinGet
        call.respondJellyfin(episodes.page(call))
    }
    // TMDB's recommendations, of the same kind as the title.
    for (path in listOf("/Items/{itemId}/Similar", "/Shows/{itemId}/Similar", "/Movies/{itemId}/Similar")) {
        jellyfinGet(path) {
            val similar = when (val ref = itemRef(call.parameters[JellyfinPath.PARAM_ITEM_ID].orEmpty())) {
                is ItemRef.Series -> (call.show(ref.tmdbId) ?: return@jellyfinGet).similar
                    .filter { it.type == MediaType.SHOW }
                    .map { it.toJellyfinItem(images) }
                is ItemRef.Movie -> (call.movie(ref.tmdbId) ?: return@jellyfinGet).similar
                    .filter { it.type == MediaType.MOVIE }
                    .map { it.toJellyfinItem(images) }
                else -> emptyList()
            }
            call.respondJellyfin(JellyfinItemPage(similar.take(call.limit() ?: similar.size).withFavorites()))
        }
    }
    for (path in listOf("/Items/{itemId}/Images/{kind}", "/Items/{itemId}/Images/{kind}/{index}")) {
        jellyfinGet(path) { call.respondImage() }
        jellyfinHead(path) { call.respondImage() }
    }
}

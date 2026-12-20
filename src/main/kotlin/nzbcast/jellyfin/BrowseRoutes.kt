package nzbcast.jellyfin

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond
import io.ktor.server.response.respondRedirect
import io.ktor.server.routing.Route
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import nzbcast.api.NzbCore
import nzbcast.api.Outcome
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
        val itemId = parameters["itemId"].orEmpty()
        val kind = parameters["kind"].orEmpty()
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

    for (prefix in listOf("", "/Users/{userId}")) {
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
            val favorites = call.query(JellyfinQuery.IS_FAVORITE) == "true" || ItemFilter.IS_FAVORITE in filters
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
            val genreIds = core.resolveGenreIds(
                parent = parent,
                rawGenreIds = call.queryValues(JellyfinQuery.GENRE_IDS),
                genreNames = requestedGenres,
                scope = genreScope,
            )
            val genreFiltered = parent is ItemRef.Genre ||
                requestedGenres.isNotEmpty() ||
                call.queryValues(JellyfinQuery.GENRE_IDS).isNotEmpty()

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
            val item: JellyfinItem = when (val ref = itemRef(call.parameters["itemId"].orEmpty())) {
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
            val ref = itemRef(call.parameters["itemId"].orEmpty())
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
        val name = call.parameters["name"].orEmpty()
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
        val series = itemRef(call.parameters["seriesId"].orEmpty()) as? ItemRef.Series
            ?: return@jellyfinGet call.respond(HttpStatusCode.NotFound)
        call.respondJellyfin(JellyfinItemPage(call.seasons(series.tmdbId) ?: return@jellyfinGet))
    }
    // Swiftfin puts the season's id where the show's goes; either names the show.
    jellyfinGet("/Shows/{seriesId}/Episodes") {
        val tmdbId = when (val ref = itemRef(call.parameters["seriesId"].orEmpty())) {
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
            val similar = when (val ref = itemRef(call.parameters["itemId"].orEmpty())) {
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
    when (val ref = itemRef(itemId)) {
        is ItemRef.Series -> (
            detail(
                type = MediaType.SHOW,
                tmdbId = ref.tmdbId,
            ) as? Outcome.Ok
        )?.value?.toJellyfinItem(images)
        is ItemRef.Movie -> (
            detail(
                type = MediaType.MOVIE,
                tmdbId = ref.tmdbId,
            ) as? Outcome.Ok
        )?.value?.toJellyfinItem(images)
        is ItemRef.Season -> (
            detail(
                type = MediaType.SHOW,
                tmdbId = ref.tmdbId,
            ) as? Outcome.Ok
        )?.value?.let { show ->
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
            val seasonEpisodes = (
                episodes(
                    tmdbId = ref.tmdbId,
                    season = ref.season,
                ) as? Outcome.Ok
            )?.value ?: return null
            seasonEpisodes
                .firstOrNull { it.number == ref.episode }
                ?.toJellyfinItem(
                    show = show,
                    images = images,
                )
        }
        else -> return null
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
    val fromIds = rawGenreIds.mapNotNull { raw ->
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

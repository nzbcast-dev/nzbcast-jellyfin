package nzbcast.jellyfin.browse

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import nzbcast.api.NzbCore
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.TitleKey
import nzbcast.jellyfin.browse.query.ItemsQuery
import nzbcast.jellyfin.id
import nzbcast.jellyfin.itemRef
import nzbcast.jellyfin.items.EpisodeItem
import nzbcast.jellyfin.items.JellyfinItem
import nzbcast.jellyfin.items.JellyfinItemPage
import nzbcast.jellyfin.items.MovieItem
import nzbcast.jellyfin.items.SeasonItem
import nzbcast.jellyfin.items.SeriesItem
import nzbcast.jellyfin.items.animeView
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.libraryView
import nzbcast.jellyfin.items.markFavorite
import nzbcast.jellyfin.items.moviesView
import nzbcast.jellyfin.items.page
import nzbcast.jellyfin.items.showsView
import nzbcast.jellyfin.items.toGenreItem
import nzbcast.jellyfin.items.toJellyfinItem
import nzbcast.jellyfin.items.toSeriesItem
import nzbcast.jellyfin.title
import nzbcast.jellyfin.titleKey
import nzbcast.shared.MediaType
import nzbcast.shared.SeasonSummary
import nzbcast.shared.TitleDetail
import nzbcast.shared.TrendingList

/**
 * The shows and movies the browse routes list, as Jellyfin items. Lists are empty when TMDB cannot be reached; a
 * title, and the seasons and episodes that need one, are null.
 */
internal class BrowseCatalog(
    private val core: NzbCore,
    private val images: ItemImages,
) {
    /** The one item [ref] names. */
    suspend fun item(ref: ItemRef): ItemLookup = when (ref) {
        ItemRef.ShowsView -> ItemLookup.Found(showsView())
        ItemRef.MoviesView -> ItemLookup.Found(moviesView())
        ItemRef.AnimeView -> ItemLookup.Found(animeView())
        is ItemRef.Genre -> {
            val genre = core.genres().orEmpty().firstOrNull { it.id == ref.tmdbId }
            ItemLookup.of(genre?.toGenreItem())
        }
        is ItemRef.Movie -> {
            val movie = movie(ref.tmdbId) ?: return ItemLookup.Unavailable
            ItemLookup.Found(movie.toJellyfinItem(images))
        }
        is ItemRef.Series -> {
            val show = show(ref.tmdbId) ?: return ItemLookup.Unavailable
            ItemLookup.Found(show.toJellyfinItem(images))
        }
        is ItemRef.Season -> {
            val show = show(ref.tmdbId) ?: return ItemLookup.Unavailable
            ItemLookup.of(show.seasonItems().firstOrNull { it.indexNumber == ref.season })
        }
        is ItemRef.Episode -> {
            val show = show(ref.tmdbId) ?: return ItemLookup.Unavailable
            ItemLookup.of(show.episodeItems(ref.season).firstOrNull { it.indexNumber == ref.episode })
        }
    }

    /** The items [ids] name, looked up in parallel, skipping unknown or unreachable ones. */
    suspend fun items(ids: List<String>): List<JellyfinItem> = coroutineScope {
        ids.mapNotNull(::itemRef)
            .map { ref -> async { item(ref) } }
            .awaitAll()
            .filterIsInstance<ItemLookup.Found>()
            .map { it.item }
    }

    /** Parent chain from immediate parent up to the library view; null when TMDB cannot be reached. */
    suspend fun ancestors(ref: ItemRef): List<JellyfinItem>? = when (ref) {
        ItemRef.ShowsView,
        ItemRef.MoviesView,
        ItemRef.AnimeView,
        is ItemRef.Genre -> emptyList()
        is ItemRef.Movie -> listOf(moviesView())
        is ItemRef.Series -> show(ref.tmdbId)?.let { listOf(it.libraryView()) }
        is ItemRef.Season -> show(ref.tmdbId)?.let { show ->
            listOf(show.toJellyfinItem(images), show.libraryView())
        }
        is ItemRef.Episode -> show(ref.tmdbId)?.let { show ->
            val season = show.seasonItems().firstOrNull { it.indexNumber == ref.season }
            listOfNotNull(season, show.toJellyfinItem(images), show.libraryView())
        }
    }

    suspend fun trending(list: TrendingList): List<JellyfinItem> = core.trending(list).orEmpty().map { title ->
        if (list == TrendingList.ANIME) {
            title.toSeriesItem(images).copy(parentId = ItemRef.AnimeView.id())
        } else {
            title.toJellyfinItem(images)
        }
    }

    /** The My List titles in the library and genres [query] asks for. */
    suspend fun favorites(query: ItemsQuery): List<JellyfinItem> {
        val saved = core.myList().filter { it.type in query.titleTypes }.map { it.toJellyfinItem(images) }
        val found = if (query.wantsGenre) {
            inGenres(
                items = saved,
                genreIds = core.resolveGenreIds(query),
            )
        } else {
            saved
        }

        val library = query.parent
        if (library != ItemRef.ShowsView && library != ItemRef.AnimeView) return found

        // My List does not say which shows are anime.
        return withDetails(found).filter { (it as? SeriesItem)?.parentId == library.id() }
    }

    /**
     * [items] with each show and movie loaded in full, in parallel, for what lists leave out: genres, ratings and
     * whether it was played. One TMDB cannot be reached for stays as it was.
     */
    suspend fun withDetails(items: List<JellyfinItem>): List<JellyfinItem> = coroutineScope {
        items.map { item ->
            async {
                // Only an item built from full details has genres, even if none.
                val listedOnly = when (item) {
                    is MovieItem -> item.genres == null
                    is SeriesItem -> item.genres == null
                    else -> false
                }
                val key = if (listedOnly) itemRef(item.id)?.titleKey() else null

                key?.let { core.title(it) }?.toJellyfinItem(images) ?: item
            }
        }.awaitAll()
    }

    /** The [items] in every one of [genreIds]. Lists do not say a title's genres, so each is loaded in full. */
    private suspend fun inGenres(
        items: List<JellyfinItem>,
        genreIds: List<Int>,
    ): List<JellyfinItem> {
        if (genreIds.isEmpty()) return emptyList()

        val movieGenres = genreNames(
            type = MediaType.MOVIE,
            genreIds = genreIds,
        )
        val showGenres = genreNames(
            type = MediaType.SHOW,
            genreIds = genreIds,
        )

        return withDetails(items).filter { item ->
            when (item) {
                is MovieItem -> movieGenres != null && item.genres.orEmpty().containsAll(movieGenres)
                is SeriesItem -> showGenres != null && item.genres.orEmpty().containsAll(showGenres)
                else -> false
            }
        }
    }

    /** The names of [genreIds]; null when [type] lacks one of them, so no title of that type is in them all. */
    private suspend fun genreNames(
        type: MediaType,
        genreIds: List<Int>,
    ): List<String>? = core.genres(type).orEmpty()
        .filter { it.id in genreIds }
        .map { it.name }
        .takeIf { it.size == genreIds.size }

    suspend fun movie(tmdbId: Int): TitleDetail? = core.title(
        TitleKey(
            type = MediaType.MOVIE,
            tmdbId = tmdbId,
        ),
    )

    suspend fun show(tmdbId: Int): TitleDetail? = core.title(
        TitleKey(
            type = MediaType.SHOW,
            tmdbId = tmdbId,
        ),
    )

    /** The show's seasons that have episodes. */
    suspend fun seasons(tmdbId: Int): List<SeasonItem>? =
        show(tmdbId)?.seasonItems()?.filter { it.childCount > 0 }

    /** Episodes of [seasons], or of every regular season. */
    suspend fun episodes(
        tmdbId: Int,
        seasons: List<Int>?,
    ): List<EpisodeItem>? {
        val show = show(tmdbId) ?: return null
        val wanted = seasons ?: show.regularSeasons().map { it.number }

        return wanted.flatMap { show.episodeItems(it) }
    }

    /**
     * Every regular season's episodes, the page asked for. A season is a call, so seasons load only until the page is
     * filled, and the total then comes from the seasons' episode counts.
     */
    suspend fun episodePage(
        tmdbId: Int,
        startIndex: Int,
        limit: Int?,
    ): JellyfinItemPage? {
        val show = show(tmdbId) ?: return null
        val seasons = show.regularSeasons()
        val enough = startIndex.toLong() + (limit ?: Int.MAX_VALUE)

        val found = mutableListOf<JellyfinItem>()
        var loadedSeasons = 0
        for (season in seasons) {
            if (found.size >= enough) break
            found += show.episodeItems(season.number)
            loadedSeasons++
        }

        val counted = seasons.sumOf { it.episodeCount }
        return found.page(
            startIndex = startIndex,
            limit = limit,
            totalRecordCount = if (loadedSeasons == seasons.size) found.size else maxOf(found.size, counted),
        )
    }

    /** [items] with the shows and movies in My List marked favorites, which lists from TMDB do not know. */
    suspend fun withFavorites(items: List<JellyfinItem>): List<JellyfinItem> {
        val favorites = core.myList().map { (val type, val tmdbId) ->
            when (type) {
                MediaType.SHOW -> ItemRef.Series(tmdbId).id()
                MediaType.MOVIE -> ItemRef.Movie(tmdbId).id()
            }
        }.toSet()

        return items.map { item -> if (item.id in favorites) item.markFavorite() else item }
    }

    /** The seasons in the show's own order, without the specials. */
    private fun TitleDetail.regularSeasons(): List<SeasonSummary> = seasons.filter { it.number > 0 }

    private fun TitleDetail.seasonItems(): List<SeasonItem> = seasons.map {
        it.toJellyfinItem(
            show = this,
            images = images,
        )
    }

    private suspend fun TitleDetail.episodeItems(season: Int): List<EpisodeItem> = core.episodes(
        tmdbId = summary.tmdbId,
        season = season,
    ).orEmpty().map {
        it.toJellyfinItem(
            show = this,
            images = images,
        )
    }
}

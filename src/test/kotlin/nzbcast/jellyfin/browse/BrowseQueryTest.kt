package nzbcast.jellyfin.browse

import kotlinx.coroutines.runBlocking
import nzbcast.jellyfin.FakeCore
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.browse.query.ItemFilter
import nzbcast.jellyfin.browse.query.ItemSortBy
import nzbcast.jellyfin.browse.query.ItemsQuery
import nzbcast.jellyfin.browse.query.SortOrder
import nzbcast.jellyfin.browse.search.SearchHintResult
import nzbcast.jellyfin.browse.search.toSearchHint
import nzbcast.jellyfin.http.JellyfinJson
import nzbcast.jellyfin.id
import nzbcast.jellyfin.itemRef
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.jellyfin.items.images.ImageType
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.MovieItem
import nzbcast.jellyfin.items.SeriesItem
import nzbcast.jellyfin.items.UserItemDataDto
import nzbcast.jellyfin.items.toMovieItem
import nzbcast.shared.EpisodeSummary
import nzbcast.shared.Genre
import nzbcast.shared.MediaType
import nzbcast.shared.Ratings
import nzbcast.shared.SeasonSummary
import nzbcast.shared.TitleDetail
import nzbcast.shared.TitleSummary
import nzbcast.shared.TrendingList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BrowseQueryTest {
    private val core = FakeCore()
    private val images = ItemImages()
    private val catalog = BrowseCatalog(
        core = core,
        images = images,
    )

    init {
        core.addTitle(
            type = MediaType.MOVIE,
            tmdbId = 10,
        )
        core.addTitle(
            type = MediaType.SHOW,
            tmdbId = 20,
            seasons = listOf(
                SeasonSummary(
                    number = 1,
                    name = "Season 1",
                    episodeCount = 1,
                ),
            ),
        )
        core.seasons[20 to 1] = listOf(
            EpisodeSummary(
                season = 1,
                number = 1,
                name = "Pilot",
                overview = "",
                stillUrl = null,
                airDate = "2024-01-01",
                runtimeMinutes = 45,
            ),
        )
    }

    @Test
    fun `items resolves views, movies, shows, seasons and episodes while skipping unknown ids`() = runBlocking {
        val movieId = ItemRef.Movie(10).id()
        val seriesId = ItemRef.Series(20).id()
        val seasonId = ItemRef.Season(
            tmdbId = 20,
            season = 1,
        ).id()
        val episodeId = ItemRef.Episode(
            tmdbId = 20,
            season = 1,
            episode = 1,
        ).id()
        val resolved = catalog.items(
            listOf(
                ItemRef.ShowsView.id(),
                movieId,
                seriesId,
                seasonId,
                episodeId,
                "not-an-id",
                ItemRef.Movie(999).id(),
            ),
        )

        assertEquals(
            expected = listOf(ItemRef.ShowsView.id(), movieId, seriesId, seasonId, episodeId),
            actual = resolved.map { it.id },
        )
    }

    @Test
    fun `item tells one that does not exist from one TMDB cannot be reached for`() = runBlocking {
        val missingSeason = ItemRef.Season(
            tmdbId = 20,
            season = 9,
        )
        val missingEpisode = ItemRef.Episode(
            tmdbId = 20,
            season = 1,
            episode = 9,
        )

        assertEquals(ItemLookup.Missing, catalog.item(missingSeason))
        assertEquals(ItemLookup.Missing, catalog.item(missingEpisode))
        assertEquals(ItemLookup.Missing, catalog.item(ItemRef.Genre(1)))

        assertEquals(ItemLookup.Unavailable, catalog.item(ItemRef.Movie(999)))
        assertEquals(ItemLookup.Unavailable, catalog.item(ItemRef.Series(999)))
    }

    @Test
    fun `ancestors returns parent chain up to library view and null when show is unavailable`() = runBlocking {
        val episodeAncestors = catalog.ancestors(
            ItemRef.Episode(
                tmdbId = 20,
                season = 1,
                episode = 1,
            ),
        )

        assertEquals(
            expected = listOf(
                ItemRef.Season(
                    tmdbId = 20,
                    season = 1,
                ).id(),
                ItemRef.Series(20).id(),
                ItemRef.ShowsView.id(),
            ),
            actual = episodeAncestors?.map { it.id },
        )
        assertEquals(
            expected = listOf(ItemRef.MoviesView.id()),
            actual = catalog.ancestors(ItemRef.Movie(10))?.map { it.id },
        )
        assertEquals(
            expected = listOf(ItemRef.ShowsView.id()),
            actual = catalog.ancestors(ItemRef.Series(20))?.map { it.id },
        )
        assertNull(
            catalog.ancestors(
                ItemRef.Season(
                    tmdbId = 999,
                    season = 1,
                ),
            ),
        )
    }

    @Test
    fun `applyItemQuery filters excluded types, played state and sorts`() {
        val oldWatchedMovie = MovieItem(
            id = "m1",
            name = "Zebra",
            productionYear = 2000,
            communityRating = 8.8,
            userData = UserItemDataDto(
                key = "m1",
                played = true,
            ),
        )
        val newUnwatchedMovie = MovieItem(
            id = "m2",
            name = "Alpha",
            productionYear = 2024,
            communityRating = 7.1,
            userData = UserItemDataDto(
                key = "m2",
                played = false,
            ),
        )
        val series = SeriesItem(
            id = "s1",
            name = "Beta",
            productionYear = 2020,
            communityRating = 8.0,
            userData = UserItemDataDto(
                key = "s1",
                played = false,
            ),
        )
        val items = listOf(oldWatchedMovie, newUnwatchedMovie, series)

        assertEquals(
            expected = listOf("m2"),
            actual = items.applyItemQuery(
                excludeTypes = setOf(BaseItemKind.SERIES),
                filters = setOf(ItemFilter.IS_UNPLAYED),
            ).map { it.id },
        )
        assertEquals(
            expected = listOf("m1"),
            actual = items.applyItemQuery(isPlayed = true).map { it.id },
        )
        assertEquals(
            expected = listOf("m2", "s1", "m1"),
            actual = items.applyItemQuery(
                sortBy = listOf(ItemSortBy.PRODUCTION_YEAR),
                sortOrder = SortOrder.DESCENDING,
            ).map { it.id },
        )
        assertEquals(
            expected = listOf("m2", "s1", "m1"),
            actual = items.applyItemQuery(sortBy = listOf(ItemSortBy.NAME)).map { it.id },
        )
        assertEquals(
            expected = listOf("m1", "s1", "m2"),
            actual = items.applyItemQuery(
                sortBy = listOf(ItemSortBy.COMMUNITY_RATING),
                sortOrder = SortOrder.DESCENDING,
            ).map { it.id },
        )
    }

    @Test
    fun `movie and series details map IMDb rating with TMDB fallback and critic rating`() {
        val movieWithImdb = TitleDetail(
            summary = TitleSummary(
                tmdbId = 10,
                type = MediaType.MOVIE,
                name = "Sample Movie",
                year = 2020,
                posterUrl = null,
            ),
            overview = "",
            runtimeMinutes = 117,
            genres = emptyList(),
            backdropUrl = null,
            imdbId = "tt0000100",
            ratings = Ratings(
                rottenTomatoesPercent = 93,
                imdbRating = 8.5,
                tmdbPercent = 82,
            ),
            similar = emptyList(),
            seasons = emptyList(),
        ).toMovieItem(images)

        assertEquals(8.5, movieWithImdb.communityRating)
        assertEquals(93, movieWithImdb.criticRating)

        val movieWithTmdbOnly = TitleDetail(
            summary = TitleSummary(
                tmdbId = 11,
                type = MediaType.MOVIE,
                name = "Fallback",
                year = 2024,
                posterUrl = null,
            ),
            overview = "",
            runtimeMinutes = 100,
            genres = emptyList(),
            backdropUrl = null,
            imdbId = null,
            ratings = Ratings(
                rottenTomatoesPercent = null,
                imdbRating = null,
                tmdbPercent = 76,
            ),
            similar = emptyList(),
            seasons = emptyList(),
        ).toMovieItem(images)

        assertEquals(7.6, movieWithTmdbOnly.communityRating)
        assertNull(movieWithTmdbOnly.criticRating)
    }

    @Test
    fun `toSearchHint builds movie and show hints and remembers their posters`() {
        val movieHint = TitleSummary(
            tmdbId = 10,
            type = MediaType.MOVIE,
            name = "Sample Movie",
            year = 2020,
            posterUrl = "https://image.example/movie.jpg",
        ).toSearchHint(images)
        val showHint = TitleSummary(
            tmdbId = 20,
            type = MediaType.SHOW,
            name = "Sample Show",
            year = 2022,
            posterUrl = "https://image.example/show.jpg",
        ).toSearchHint(images)

        assertEquals(BaseItemKind.MOVIE, movieHint.type)
        assertFalse(movieHint.isFolder)
        assertEquals(
            expected = "https://image.example/movie.jpg",
            actual = images.get(
                itemId = movieHint.id,
                kind = ImageType.PRIMARY,
            ),
        )

        assertEquals(BaseItemKind.SERIES, showHint.type)
        assertTrue(showHint.isFolder)

        val json = JellyfinJson.encodeToString(SearchHintResult(listOf(movieHint, showHint)))

        assertTrue(""""SearchHints":[""" in json, json)
        assertTrue(""""TotalRecordCount":2""" in json, json)
    }

    @Test
    fun `dashed uppercase episode GUID normalizes to match EpisodeItem id`() = runBlocking {
        val canonical = ItemRef.Episode(
            tmdbId = 20,
            season = 1,
            episode = 1,
        ).id()
        val dashedUpper = buildString {
            append(canonical.substring(0, 8).uppercase())
            append('-')
            append(canonical.substring(8, 12).uppercase())
            append('-')
            append(canonical.substring(12, 16).uppercase())
            append('-')
            append(canonical.substring(16, 20).uppercase())
            append('-')
            append(canonical.substring(20).uppercase())
        }
        val ref = itemRef(dashedUpper) as? ItemRef.Episode

        assertEquals(canonical, ref?.id())
    }

    @Test
    fun `resolveGenreIds combines genre parent, encoded GenreIds, and case-insensitive genre names`() = runBlocking {
        core.genresByType[MediaType.MOVIE] = listOf(
            Genre(id = 28, name = "Action"),
            Genre(id = 878, name = "Science Fiction"),
        )
        val resolved = core.resolveGenreIds(
            ItemsQuery(
                parent = ItemRef.Genre(16),
                types = listOf(BaseItemKind.MOVIE),
                genreIds = listOf(ItemRef.Genre(28).id(), "35"),
                genreNames = listOf("science fiction", "Unknown"),
            ),
        )

        assertEquals(
            expected = listOf(16, 28, 35, 878),
            actual = resolved,
        )
        assertEquals(
            expected = MediaType.MOVIE,
            actual = genreScopeOf(
                parent = ItemRef.MoviesView,
                types = emptyList(),
            ),
        )
        assertEquals(
            expected = MediaType.SHOW,
            actual = genreScopeOf(
                parent = null,
                types = listOf(BaseItemKind.SERIES),
            ),
        )
    }

    @Test
    fun `anime is filed under its own library`() = runBlocking {
        val anime = core.addTitle(
            type = MediaType.SHOW,
            tmdbId = 30,
            genres = listOf("Animation", "Comedy"),
            anime = true,
        )
        val other = core.addTitle(
            type = MediaType.SHOW,
            tmdbId = 31,
            genres = listOf("Animation"),
            anime = true,
        )
        core.trendingByList[TrendingList.ANIME] = listOf(anime.summary, other.summary)
        core.genresByType[MediaType.SHOW] = listOf(
            Genre(id = 16, name = "Animation"),
            Genre(id = 35, name = "Comedy"),
        )
        val library = ItemRef.AnimeView.id()

        assertEquals(
            expected = listOf(library),
            actual = catalog.ancestors(ItemRef.Series(30))?.map { it.id },
        )
        assertEquals(
            expected = listOf(library, library),
            actual = catalog.trending(TrendingList.ANIME).map { (it as SeriesItem).parentId },
        )

        core.byGenresResults[MediaType.SHOW to listOf(16, 35)] = listOf(anime.summary)
        val comedies = itemsPage(
            query = ItemsQuery(
                parent = ItemRef.AnimeView,
                genreNames = listOf("Animation", "Comedy"),
            ),
            core = core,
            images = images,
            catalog = catalog,
        )?.items.orEmpty().map { it as SeriesItem }
        assertEquals(
            expected = listOf(ItemRef.Series(30).id() to library),
            actual = comedies.map { it.id to it.parentId },
        )
    }

    @Test
    fun `a genre narrows a search, and leaves anime out of the shows library only`() = runBlocking {
        val show = core.addTitle(
            type = MediaType.SHOW,
            tmdbId = 40,
        ).summary
        val anime = core.addTitle(
            type = MediaType.SHOW,
            tmdbId = 41,
            anime = true,
        ).summary
        core.genresByType[MediaType.SHOW] = listOf(Genre(id = 16, name = "Animation"))
        core.byGenresResults[MediaType.SHOW to listOf(16)] = listOf(show, anime)
        core.searchResults["title" to emptyList()] = listOf(show, anime)
        core.searchResults["title" to listOf(16)] = listOf(show)
        val animation = ItemsQuery(genreNames = listOf("Animation"))

        assertEquals(listOf("Title 40", "Title 41"), names(animation))
        assertEquals(listOf("Title 40"), names(animation.copy(parent = ItemRef.ShowsView)))
        assertEquals(listOf("Title 40", "Title 41"), names(ItemsQuery(searchTerm = "title")))
        assertEquals(listOf("Title 40"), names(animation.copy(searchTerm = "title")))
        assertEquals(
            expected = emptyList(),
            actual = names(
                ItemsQuery(
                    searchTerm = "title",
                    genreNames = listOf("Unknown"),
                ),
            ),
        )
        assertEquals(emptyList(), names(animation.copy(onlyUnknownTypes = true)))
    }

    private suspend fun names(query: ItemsQuery): List<String>? = itemsPage(
        query = query,
        core = core,
        images = images,
        catalog = catalog,
    )?.items?.map { it.name }
}

package nzbcast.jellyfin

import kotlinx.coroutines.runBlocking
import nzbcast.shared.EpisodeSummary
import nzbcast.shared.MediaType
import nzbcast.shared.SeasonSummary
import nzbcast.shared.TitleSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BrowseQueryTest {
    private val core = FakeCore()
    private val images = ItemImages()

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
    fun `itemsByIds resolves views, movies, shows, seasons and episodes while skipping unknown ids`() = runBlocking {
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
        val resolved = core.itemsByIds(
            ids = listOf(
                ItemRef.ShowsView.id(),
                movieId,
                seriesId,
                seasonId,
                episodeId,
                "not-an-id",
                ItemRef.Movie(999).id(),
            ),
            images = images,
        )
        assertEquals(
            expected = listOf(ItemRef.ShowsView.id(), movieId, seriesId, seasonId, episodeId),
            actual = resolved.map { it.id },
        )
    }

    @Test
    fun `ancestors returns parent chain up to library view and null when show is unavailable`() = runBlocking {
        val episodeAncestors = core.ancestors(
            ref = ItemRef.Episode(
                tmdbId = 20,
                season = 1,
                episode = 1,
            ),
            images = images,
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
            actual = core.ancestors(
                ref = ItemRef.Movie(10),
                images = images,
            )?.map { it.id },
        )
        assertEquals(
            expected = listOf(ItemRef.ShowsView.id()),
            actual = core.ancestors(
                ref = ItemRef.Series(20),
                images = images,
            )?.map { it.id },
        )
        assertNull(
            core.ancestors(
                ref = ItemRef.Season(
                    tmdbId = 999,
                    season = 1,
                ),
                images = images,
            ),
        )
    }

    @Test
    fun `applyItemQuery filters excluded types, played state and sorts`() {
        val oldWatchedMovie = MovieItem(
            id = "m1",
            name = "Zebra",
            productionYear = 2000,
            userData = UserItemDataDto(
                key = "m1",
                played = true,
            ),
        )
        val newUnwatchedMovie = MovieItem(
            id = "m2",
            name = "Alpha",
            productionYear = 2024,
            userData = UserItemDataDto(
                key = "m2",
                played = false,
            ),
        )
        val series = SeriesItem(
            id = "s1",
            name = "Beta",
            productionYear = 2020,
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
                sortBy = ItemSortBy.PRODUCTION_YEAR,
                sortOrder = SortOrder.DESCENDING,
            ).map { it.id },
        )
        assertEquals(
            expected = listOf("m2", "s1", "m1"),
            actual = items.applyItemQuery(sortBy = ItemSortBy.NAME).map { it.id },
        )
    }

    @Test
    fun `toSearchHint builds movie and show hints and remembers their posters`() {
        val movieHint = TitleSummary(
            tmdbId = 10,
            type = MediaType.MOVIE,
            name = "Alien",
            year = 1979,
            posterUrl = "https://image.example/alien.jpg",
        ).toSearchHint(images)
        val showHint = TitleSummary(
            tmdbId = 20,
            type = MediaType.SHOW,
            name = "Severance",
            year = 2022,
            posterUrl = "https://image.example/severance.jpg",
        ).toSearchHint(images)

        assertEquals(BaseItemKind.MOVIE, movieHint.type)
        assertFalse(movieHint.isFolder)
        assertEquals(
            expected = "https://image.example/alien.jpg",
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
}

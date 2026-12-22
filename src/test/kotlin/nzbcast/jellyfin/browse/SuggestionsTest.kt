package nzbcast.jellyfin.browse

import kotlinx.coroutines.runBlocking
import nzbcast.jellyfin.FakeCore
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.jellyfin.items.images.ImageType
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.MovieItem
import nzbcast.jellyfin.items.SeriesItem
import nzbcast.shared.MediaType
import nzbcast.shared.TitleSummary
import nzbcast.shared.TrendingList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SuggestionsTest {
    private val core = FakeCore()
    private val images = ItemImages()

    private fun summary(
        type: MediaType,
        tmdbId: Int,
    ) = TitleSummary(
        tmdbId = tmdbId,
        type = type,
        name = "Title $tmdbId",
        year = 2020,
        posterUrl = "https://image.example/$tmdbId.jpg",
    )

    @Test
    fun `interleaves seed recommendations, dedupes, excludes watched and saved, and enriches backdrop and genres`() =
        runBlocking<Unit> {
            val firstMovieRecommendation = summary(
                type = MediaType.MOVIE,
                tmdbId = 10,
            )
            val showRecommendation = summary(
                type = MediaType.SHOW,
                tmdbId = 20,
            )
            val secondMovieRecommendation = summary(
                type = MediaType.MOVIE,
                tmdbId = 30,
            )
            val seedShow = core.addTitle(
                type = MediaType.SHOW,
                tmdbId = 1,
                similar = listOf(firstMovieRecommendation, secondMovieRecommendation),
            )
            val seedMovie = core.addTitle(
                type = MediaType.MOVIE,
                tmdbId = 2,
                similar = listOf(
                    // Already in continueWatching, so excluded.
                    summary(
                        type = MediaType.SHOW,
                        tmdbId = 1,
                    ),
                    // Duplicate across seeds, so deduped.
                    firstMovieRecommendation,
                    showRecommendation,
                ),
            )
            core.started = listOf(seedShow.summary)
            core.saved = listOf(seedMovie.summary)

            core.addTitle(
                type = MediaType.MOVIE,
                tmdbId = 10,
                genres = listOf("Sci-Fi"),
                backdropUrl = "https://image.example/10-backdrop.jpg",
            )
            core.addTitle(
                type = MediaType.SHOW,
                tmdbId = 20,
                genres = listOf("Drama"),
                backdropUrl = "https://image.example/20-backdrop.jpg",
            )
            core.addTitle(
                type = MediaType.MOVIE,
                tmdbId = 30,
                genres = listOf("Thriller"),
                backdropUrl = "https://image.example/30-backdrop.jpg",
            )

            val page = core.suggestions(
                images = images,
                limit = 3,
            )

            assertEquals(
                expected = listOf("Title 10", "Title 30", "Title 20"),
                actual = page.items.map { it.name },
            )
            assertEquals(
                expected = 3,
                actual = page.totalRecordCount,
            )

            val firstMovie = page.items[0] as MovieItem

            assertEquals(
                expected = listOf("Sci-Fi"),
                actual = firstMovie.genres,
            )
            assertEquals(
                expected = 1,
                actual = firstMovie.backdropImageTags.size,
            )
            assertNotNull(
                images.get(
                    itemId = firstMovie.id,
                    kind = ImageType.BACKDROP,
                ),
            )

            val thirdShow = page.items[2] as SeriesItem

            assertEquals(
                expected = listOf("Drama"),
                actual = thirdShow.genres,
            )
            assertNotNull(
                images.get(
                    itemId = thirdShow.id,
                    kind = ImageType.BACKDROP,
                ),
            )
        }

    @Test
    fun `falls back to interleaved trending movies and shows and respects startIndex and limit`() = runBlocking {
        core.trendingByList[TrendingList.MOVIES] = listOf(
            summary(
                type = MediaType.MOVIE,
                tmdbId = 100,
            ),
            summary(
                type = MediaType.MOVIE,
                tmdbId = 101,
            ),
            summary(
                type = MediaType.MOVIE,
                tmdbId = 102,
            ),
        )
        core.trendingByList[TrendingList.SHOWS] = listOf(
            summary(
                type = MediaType.SHOW,
                tmdbId = 200,
            ),
            summary(
                type = MediaType.SHOW,
                tmdbId = 201,
            ),
        )

        val page = core.suggestions(
            images = images,
            startIndex = 1,
            limit = 3,
        )

        assertEquals(
            expected = 5,
            actual = page.totalRecordCount,
        )
        assertEquals(
            expected = 1,
            actual = page.startIndex,
        )
        assertEquals(
            expected = listOf("Title 200", "Title 101", "Title 201"),
            actual = page.items.map { it.name },
        )
    }

    @Test
    fun `respects types filter and returns empty for unsupported types without fetching`() = runBlocking {
        core.trendingByList[TrendingList.MOVIES] = listOf(
            summary(
                type = MediaType.MOVIE,
                tmdbId = 100,
            ),
        )
        core.trendingByList[TrendingList.SHOWS] = listOf(
            summary(
                type = MediaType.SHOW,
                tmdbId = 200,
            ),
        )

        val moviesOnly = core.suggestions(
            images = images,
            types = setOf(BaseItemKind.MOVIE),
        )

        assertEquals(
            expected = listOf("Title 100"),
            actual = moviesOnly.items.map { it.name },
        )

        val showsOnly = core.suggestions(
            images = images,
            types = setOf(BaseItemKind.SERIES),
        )

        assertEquals(
            expected = listOf("Title 200"),
            actual = showsOnly.items.map { it.name },
        )

        core.detailCalls.clear()
        val unsupported = core.suggestions(
            images = images,
            types = setOf(BaseItemKind.SEASON),
        )

        assertTrue(unsupported.items.isEmpty())
        assertTrue(core.detailCalls.isEmpty())
    }

    @Test
    fun `falls back to summary item when detail is unavailable for a candidate`() = runBlocking {
        core.trendingByList[TrendingList.MOVIES] = listOf(
            summary(
                type = MediaType.MOVIE,
                tmdbId = 999,
            ),
        )

        val page = core.suggestions(
            images = images,
            limit = 1,
        )

        assertEquals(
            expected = listOf("Title 999"),
            actual = page.items.map { it.name },
        )
        assertTrue((page.items.single() as MovieItem).backdropImageTags.isEmpty())
    }
}

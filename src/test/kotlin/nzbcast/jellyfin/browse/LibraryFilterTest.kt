package nzbcast.jellyfin.browse

import kotlinx.coroutines.runBlocking
import nzbcast.jellyfin.FakeCore
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.browse.query.ItemFilter
import nzbcast.jellyfin.browse.query.ItemSortBy
import nzbcast.jellyfin.browse.query.ItemsQuery
import nzbcast.jellyfin.browse.query.SortOrder
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.shared.Genre
import nzbcast.shared.MediaType
import nzbcast.shared.TrendingList
import kotlin.test.Test
import kotlin.test.assertEquals

/** The filters and sorts a client offers in a library, alone and with a genre. */
class LibraryFilterTest {
    private val core = FakeCore()
    private val images = ItemImages()
    private val shows = ItemsQuery(parent = ItemRef.ShowsView)
    private val comedies = shows.copy(genreNames = listOf("Comedy"))

    init {
        val alpha = core.addTitle(
            type = MediaType.SHOW,
            tmdbId = 1,
            name = "Alpha",
            genres = listOf("Comedy"),
            watched = true,
            imdbRating = 7.0,
            releaseDate = "2020-03-01",
        ).summary
        val beta = core.addTitle(
            type = MediaType.SHOW,
            tmdbId = 2,
            name = "Beta",
            genres = listOf("Comedy"),
            imdbRating = 9.0,
            releaseDate = "2020-01-01",
        ).summary
        val number = core.addTitle(
            type = MediaType.SHOW,
            tmdbId = 3,
            name = "3 Samples",
            genres = listOf("Drama"),
            watched = true,
            imdbRating = 8.0,
            releaseDate = "2020-02-01",
        ).summary
        val anime = core.addTitle(
            type = MediaType.SHOW,
            tmdbId = 4,
            name = "Sample Anime",
            genres = listOf("Comedy"),
            anime = true,
        ).summary
        val movie = core.addTitle(
            type = MediaType.MOVIE,
            tmdbId = 5,
            name = "Sample Movie",
            genres = listOf("Comedy"),
        ).summary

        core.genresByType[MediaType.SHOW] = listOf(Genre(id = 35, name = "Comedy"))
        core.genresByType[MediaType.MOVIE] = listOf(Genre(id = 35, name = "Comedy"))
        core.trendingByList[TrendingList.SHOWS] = listOf(alpha, beta, number)
        core.byGenresResults[MediaType.SHOW to listOf(35)] = listOf(alpha, beta, anime)
        // My List keeps no release dates.
        core.saved = listOf(alpha, beta, number, anime, movie).map { it.copy(releaseDate = null) }
    }

    @Test
    fun `a letter keeps the names that start with it, and less than A the ones that start with no letter`() {
        assertEquals(listOf("Alpha"), names(shows.copy(nameStartsWith = "a")))
        assertEquals(listOf("3 Samples"), names(shows.copy(nameLessThan = "A")))
        assertEquals(listOf("Beta"), names(comedies.copy(nameStartsWith = "B")))
        assertEquals(emptyList(), core.detailCalls)
    }

    @Test
    fun `played and unplayed go by what the viewer watched`() {
        val played = setOf(ItemFilter.IS_PLAYED)
        val unplayed = setOf(ItemFilter.IS_UNPLAYED)

        assertEquals(listOf("Alpha", "3 Samples"), names(shows.copy(filters = played)))
        assertEquals(listOf("Beta"), names(shows.copy(filters = unplayed)))
        assertEquals(listOf("Alpha"), names(comedies.copy(filters = played)))
        assertEquals(listOf("Beta"), names(comedies.copy(isPlayed = false)))
    }

    @Test
    fun `favorites stay in their own library and genre`() {
        val favorites = setOf(ItemFilter.IS_FAVORITE)

        assertEquals(listOf("Alpha", "Beta", "3 Samples"), names(shows.copy(filters = favorites)))
        assertEquals(listOf("Alpha", "Beta"), names(comedies.copy(filters = favorites)))
        assertEquals(
            expected = listOf("Sample Anime"),
            actual = names(
                comedies.copy(
                    parent = ItemRef.AnimeView,
                    filters = favorites,
                ),
            ),
        )
        assertEquals(
            expected = listOf("Sample Movie"),
            actual = names(
                comedies.copy(
                    parent = ItemRef.MoviesView,
                    filters = favorites,
                ),
            ),
        )
        assertEquals(
            expected = emptyList(),
            actual = names(
                shows.copy(
                    genreNames = listOf("Unknown"),
                    filters = favorites,
                ),
            ),
        )
    }

    @Test
    fun `every favorite is listed without loading any when no library is named`() {
        assertEquals(5, names(ItemsQuery(isFavorite = true)).size)
        assertEquals(emptyList(), core.detailCalls)
    }

    @Test
    fun `rating and release date change the order`() {
        val byRating = shows.copy(
            sortBy = listOf(ItemSortBy.COMMUNITY_RATING),
            sortOrder = SortOrder.DESCENDING,
        )
        val byDate = shows.copy(sortBy = listOf(ItemSortBy.PREMIERE_DATE))

        assertEquals(listOf("Beta", "3 Samples", "Alpha"), names(byDate))
        assertEquals(emptyList(), core.detailCalls)
        assertEquals(listOf("Beta", "3 Samples", "Alpha"), names(byRating))
        assertEquals(listOf("Beta", "3 Samples", "Alpha"), names(byDate.copy(isFavorite = true)))
    }

    private fun names(query: ItemsQuery): List<String> = runBlocking {
        itemsPage(
            query = query,
            core = core,
            images = images,
            catalog = BrowseCatalog(
                core = core,
                images = images,
            ),
        )?.items.orEmpty().map { it.name }
    }
}

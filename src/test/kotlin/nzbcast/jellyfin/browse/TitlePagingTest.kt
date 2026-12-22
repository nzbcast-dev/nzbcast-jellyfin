package nzbcast.jellyfin.browse

import kotlinx.coroutines.runBlocking
import nzbcast.jellyfin.FakeCore
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.browse.query.ItemFilter
import nzbcast.jellyfin.browse.query.ItemSortBy
import nzbcast.jellyfin.browse.query.ItemsQuery
import nzbcast.jellyfin.browse.query.SortOrder
import nzbcast.jellyfin.items.JellyfinItemPage
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.shared.MediaType
import nzbcast.shared.TitleOrder
import nzbcast.shared.TitleSort
import nzbcast.shared.TitleSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val GENRE = 35
private const val PAGE = 50

/** Scrolling through a genre or a search, a page at a time. */
class TitlePagingTest {
    private val core = FakeCore()
    private val images = ItemImages()
    private val genre = ItemsQuery(
        parent = ItemRef.Genre(GENRE),
        limit = PAGE,
    )

    /** [count] titles, each released a day before the last. */
    private fun titles(
        type: MediaType,
        count: Int,
    ): List<TitleSummary> = List(count) { index ->
        TitleSummary(
            tmdbId = index + 1,
            type = type,
            name = "$type ${index + 1}",
            year = 2020,
            posterUrl = null,
            releaseDate = "2020-%03d".format(999 - index),
        )
    }

    private fun page(query: ItemsQuery): JellyfinItemPage = runBlocking {
        itemsPage(
            query = query,
            core = core,
            images = images,
            catalog = BrowseCatalog(
                core = core,
                images = images,
            ),
        ) ?: error("Nothing is unreachable")
    }

    /** What a client shows after scrolling to the end: it asks for more until it has the total. */
    private fun scroll(query: ItemsQuery): List<String> = buildList {
        do {
            val page = page(query.copy(startIndex = size))
            addAll(page.items.map { it.name })
        } while (page.items.isNotEmpty() && size < page.totalRecordCount)
    }

    @Test
    fun `scrolling a genre reaches every show and movie once`() {
        val shows = titles(
            type = MediaType.SHOW,
            count = 130,
        )
        val movies = titles(
            type = MediaType.MOVIE,
            count = 60,
        )
        core.byGenresResults[MediaType.SHOW to listOf(GENRE)] = shows
        core.byGenresResults[MediaType.MOVIE to listOf(GENRE)] = movies

        val scrolled = scroll(genre)
        assertEquals(190, scrolled.size)
        assertEquals((shows + movies).map { it.name }.toSet(), scrolled.toSet())

        val byDate = scroll(
            genre.copy(
                sortBy = listOf(ItemSortBy.PREMIERE_DATE),
                sortOrder = SortOrder.DESCENDING,
            ),
        )
        assertEquals((shows + movies).sortedByDescending { it.releaseDate }.map { it.name }, byDate)
    }

    @Test
    fun `a search pages in order of match`() {
        val movies = titles(
            type = MediaType.MOVIE,
            count = 120,
        )
        core.searchResults["title" to emptyList()] = movies
        val search = ItemsQuery(
            searchTerm = "title",
            types = listOf(BaseItemKind.MOVIE),
            sortBy = listOf(ItemSortBy.SORT_NAME),
            limit = PAGE,
        )

        assertEquals(movies.map { it.name }, scroll(search))
    }

    @Test
    fun `what TMDB cannot sort is sorted among the most popular titles`() {
        val shows = titles(
            type = MediaType.SHOW,
            count = 300,
        )
        core.byGenresResults[MediaType.SHOW to listOf(GENRE)] = shows

        val byName = scroll(genre.copy(sortBy = listOf(ItemSortBy.NAME)))
        assertEquals(shows.take(200).map { it.name }.sorted(), byName.sorted())
        assertEquals(byName.sortedBy { it.lowercase() }, byName)

        assertEquals(100, scroll(genre.copy(sortBy = listOf(ItemSortBy.RUNTIME))).size)
    }

    @Test
    fun `TMDB sorts only what it can`() {
        val shows = genre.copy(types = listOf(BaseItemKind.SERIES))
        val byRating = listOf(ItemSortBy.COMMUNITY_RATING)

        assertEquals(TitleOrder(), genre.titleOrder)
        assertEquals(TitleOrder(), genre.copy(sortBy = listOf(ItemSortBy.SORT_NAME)).titleOrder)
        assertEquals(
            expected = TitleOrder(
                sort = TitleSort.RATING,
                ascending = true,
            ),
            actual = shows.copy(sortBy = byRating).titleOrder,
        )
        assertNull(genre.copy(sortBy = byRating).titleOrder)
        assertNull(shows.copy(nameStartsWith = "A").titleOrder)
        assertNull(shows.copy(filters = setOf(ItemFilter.IS_UNPLAYED)).titleOrder)
        assertNull(shows.copy(sortBy = listOf(ItemSortBy.CRITIC_RATING)).titleOrder)
    }
}

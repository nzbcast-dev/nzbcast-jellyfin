package nzbcast.jellyfin.browse

import kotlinx.coroutines.runBlocking
import nzbcast.jellyfin.FakeCore
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.browse.query.ItemFilter
import nzbcast.jellyfin.browse.query.ItemSortBy
import nzbcast.jellyfin.browse.query.ItemsQuery
import nzbcast.jellyfin.browse.query.SortOrder
import nzbcast.jellyfin.id
import nzbcast.jellyfin.items.JellyfinItemPage
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.shared.EpisodeSummary
import nzbcast.shared.MediaType
import nzbcast.shared.SeasonSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A show's episodes from `/Items`: the first of each season is played, and no season is in order of title. */
class EpisodeListTest {
    private val core = FakeCore()
    private val images = ItemImages()
    private val catalog = BrowseCatalog(
        core = core,
        images = images,
    )

    private val episodes = ItemsQuery(
        parent = ItemRef.Series(1),
        types = listOf(BaseItemKind.EPISODE),
    )

    init {
        val namesBySeason = mapOf(
            1 to listOf("Delta", "Alpha"),
            2 to listOf("Charlie", "Bravo"),
        )

        core.addTitle(
            type = MediaType.SHOW,
            tmdbId = 1,
            seasons = namesBySeason.map { (season, names) ->
                SeasonSummary(
                    number = season,
                    name = "Season $season",
                    episodeCount = names.size,
                )
            },
        )

        for ((season, names) in namesBySeason) {
            core.seasons[1 to season] = names.mapIndexed { index, name ->
                EpisodeSummary(
                    season = season,
                    number = index + 1,
                    name = name,
                    overview = "",
                    stillUrl = null,
                    airDate = "202$season-01-0${index + 1}",
                    runtimeMinutes = null,
                    watchedFraction = if (index == 0) 1.0 else 0.0,
                )
            }
        }
    }

    private fun page(query: ItemsQuery): JellyfinItemPage = runBlocking {
        itemsPage(
            query = query,
            core = core,
            images = images,
            catalog = catalog,
        ) ?: error("The show is known")
    }

    private fun names(query: ItemsQuery): List<String> = page(query).items.map { it.name }

    @Test
    fun `played filters apply`() {
        assertEquals(listOf("Delta", "Charlie"), names(episodes.copy(isPlayed = true)))
        assertEquals(listOf("Alpha", "Bravo"), names(episodes.copy(filters = setOf(ItemFilter.IS_UNPLAYED))))
    }

    @Test
    fun `a filtered page counts only what matched`() {
        val page = page(
            episodes.copy(
                isPlayed = true,
                startIndex = 1,
                limit = 1,
            ),
        )

        assertEquals(listOf("Charlie"), page.items.map { it.name })
        assertEquals(2, page.totalRecordCount)
    }

    @Test
    fun `excluded types and items are left out`() {
        val first = ItemRef.Episode(
            tmdbId = 1,
            season = 1,
            episode = 1,
        ).id()

        assertEquals(emptyList(), names(episodes.copy(excludeTypes = setOf(BaseItemKind.EPISODE))))
        assertEquals(listOf("Alpha", "Charlie", "Bravo"), names(episodes.copy(excludeIds = setOf(first))))
    }

    @Test
    fun `the name sorts by title and the sort name by show order`() {
        val bySortName = episodes.copy(sortBy = listOf(ItemSortBy.SORT_NAME))

        assertEquals(
            expected = listOf("Alpha", "Bravo", "Charlie", "Delta"),
            actual = names(episodes.copy(sortBy = listOf(ItemSortBy.NAME))),
        )
        assertEquals(listOf("Delta", "Alpha", "Charlie", "Bravo"), names(bySortName))
        assertEquals(
            expected = listOf("Bravo", "Charlie", "Alpha", "Delta"),
            actual = names(bySortName.copy(sortOrder = SortOrder.DESCENDING)),
        )

        val season = ItemRef.Season(
            tmdbId = 1,
            season = 1,
        )
        assertEquals(listOf("Delta", "Alpha"), names(bySortName.copy(parent = season)))
    }

    @Test
    fun `random order shuffles every season's episodes`() {
        val shuffled = episodes.copy(sortBy = listOf(ItemSortBy.RANDOM))
        val orders = List(50) { names(shuffled) }

        assertEquals(setOf(setOf("Alpha", "Bravo", "Charlie", "Delta")), orders.map { it.toSet() }.toSet())
        assertTrue(orders.distinct().size > 1, "50 shuffles all came out the same")
    }

    @Test
    fun `show order loads only the seasons the page needs`() {
        val firstPage = episodes.copy(
            sortBy = listOf(ItemSortBy.SORT_NAME),
            sortOrder = SortOrder.ASCENDING,
            limit = 1,
        )

        assertEquals(listOf("Delta"), names(firstPage))
        assertEquals(listOf(1 to 1), core.seasonCalls)
    }
}

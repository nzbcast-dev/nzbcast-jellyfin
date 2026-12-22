package nzbcast.jellyfin.browse

import kotlinx.coroutines.runBlocking
import nzbcast.jellyfin.FakeCore
import nzbcast.jellyfin.items.EpisodeItem
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.shared.EpisodeSummary
import nzbcast.shared.MediaType
import nzbcast.shared.SeasonSummary
import kotlin.test.Test
import kotlin.test.assertEquals

class EpisodePageTest {
    private val core = FakeCore()
    private val catalog = BrowseCatalog(
        core = core,
        images = ItemImages(),
    )

    init {
        core.addTitle(
            type = MediaType.SHOW,
            tmdbId = 1,
            seasons = (1..3).map {
                SeasonSummary(
                    number = it,
                    name = "Season $it",
                    episodeCount = 10,
                )
            },
        )

        for (season in 1..3) {
            core.seasons[1 to season] = (1..10).map {
                EpisodeSummary(
                    season = season,
                    number = it,
                    name = "Episode $it",
                    overview = "",
                    stillUrl = null,
                    airDate = null,
                    runtimeMinutes = null,
                )
            }
        }
    }

    private fun page(
        startIndex: Int,
        limit: Int?,
    ) = runBlocking {
        catalog.episodePage(
            tmdbId = 1,
            startIndex = startIndex,
            limit = limit,
        ) ?: error("The show is known")
    }

    @Test
    fun `a first page loads only the seasons it needs but counts every episode`() {
        val page = page(
            startIndex = 0,
            limit = 5,
        )

        assertEquals(5, page.items.size)
        assertEquals(30, page.totalRecordCount)
        assertEquals(listOf(1 to 1), core.seasonCalls)
    }

    @Test
    fun `a later page starts in a later season`() {
        val page = page(
            startIndex = 12,
            limit = 5,
        )

        assertEquals(
            expected = listOf(2),
            actual = page.items.filterIsInstance<EpisodeItem>().map { it.parentIndexNumber }.distinct(),
        )
        assertEquals(30, page.totalRecordCount)
    }

    @Test
    fun `every season loaded counts what was found`() {
        assertEquals(
            expected = 30,
            actual = page(
                startIndex = 0,
                limit = null,
            ).totalRecordCount,
        )
    }
}

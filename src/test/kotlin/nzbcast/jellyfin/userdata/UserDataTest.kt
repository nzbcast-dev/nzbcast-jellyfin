package nzbcast.jellyfin.userdata

import kotlinx.coroutines.runBlocking
import nzbcast.jellyfin.FakeCore
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.shared.EpisodeSummary
import nzbcast.shared.MediaType
import nzbcast.shared.SeasonSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UserDataTest {
    private val core = FakeCore()
    private val images = ItemImages()

    @Test
    fun `a movie's marks are both as they are, not only the one changed`() = runBlocking {
        core.addTitle(
            type = MediaType.MOVIE,
            tmdbId = 3,
            watched = true,
            inMyList = true,
        )
        val marks = core.userData(
            ref = ItemRef.Movie(3),
            images = images,
        )

        assertEquals(true, marks?.played)
        assertEquals(true, marks?.isFavorite)
    }

    @Test
    fun `an episode's marks come from its progress`() = runBlocking {
        core.addTitle(
            type = MediaType.SHOW,
            tmdbId = 1,
        )
        core.seasons[1 to 1] = listOf(
            EpisodeSummary(
                season = 1,
                number = 2,
                name = "Episode 2",
                overview = "",
                stillUrl = null,
                airDate = null,
                runtimeMinutes = null,
                watchedFraction = 1.0,
            ),
        )
        val marks = core.userData(
            ref = ItemRef.Episode(
                tmdbId = 1,
                season = 1,
                episode = 2,
            ),
            images = images,
        )

        assertEquals(true, marks?.played)
    }

    @Test
    fun `a season and an episode are favorites while their show is in My List`() = runBlocking {
        core.addTitle(
            type = MediaType.SHOW,
            tmdbId = 1,
            seasons = listOf(
                SeasonSummary(
                    number = 1,
                    name = "Season 1",
                    episodeCount = 1,
                ),
            ),
            inMyList = true,
        )
        core.seasons[1 to 1] = listOf(
            EpisodeSummary(
                season = 1,
                number = 1,
                name = "Pilot",
                overview = "",
                stillUrl = null,
                airDate = null,
                runtimeMinutes = null,
            ),
        )
        val seasonMarks = core.userData(
            ref = ItemRef.Season(
                tmdbId = 1,
                season = 1,
            ),
            images = images,
        )
        val episodeMarks = core.userData(
            ref = ItemRef.Episode(
                tmdbId = 1,
                season = 1,
                episode = 1,
            ),
            images = images,
        )

        assertEquals(true, seasonMarks?.isFavorite)
        assertEquals(true, episodeMarks?.isFavorite)
    }

    @Test
    fun `no marks when TMDB cannot be reached`() = runBlocking {
        assertNull(
            core.userData(
                ref = ItemRef.Series(9),
                images = images,
            ),
        )
    }
}

package nzbcast.jellyfin.browse

import kotlinx.coroutines.runBlocking
import nzbcast.jellyfin.FakeCore
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.id
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.shared.EpisodeSummary
import nzbcast.shared.MediaType
import nzbcast.shared.PlayTarget
import nzbcast.shared.ResumePoint
import kotlin.test.Test
import kotlin.test.assertEquals

class ContinueItemsTest {
    private val core = FakeCore()
    private val images = ItemImages()

    init {
        // Show 1 stopped part way into episode 2; show 2 is on to episode 3, not started; movie 3 stopped part way.
        val partWay = core.addTitle(
            type = MediaType.SHOW,
            tmdbId = 1,
            resume = ResumePoint(
                target = PlayTarget.Episode(
                    tmdbId = 1,
                    season = 1,
                    episode = 2,
                ),
                positionSeconds = 300.0,
            ),
        )
        val notStarted = core.addTitle(
            type = MediaType.SHOW,
            tmdbId = 2,
            resume = ResumePoint(
                target = PlayTarget.Episode(
                    tmdbId = 2,
                    season = 1,
                    episode = 3,
                ),
                positionSeconds = 0.0,
            ),
        )
        val movie = core.addTitle(
            type = MediaType.MOVIE,
            tmdbId = 3,
            resume = ResumePoint(
                target = PlayTarget.Movie(3),
                positionSeconds = 600.0,
            ),
        )
        core.seasons[1 to 1] = listOf(
            episode(
                number = 2,
                positionSeconds = 300.0,
            ),
        )
        core.seasons[2 to 1] = listOf(
            episode(
                number = 3,
                positionSeconds = 0.0,
            ),
        )
        core.started = listOf(partWay.summary, notStarted.summary, movie.summary)
    }

    private fun episode(
        number: Int,
        positionSeconds: Double,
    ) = EpisodeSummary(
        season = 1,
        number = number,
        name = "Episode $number",
        overview = "",
        stillUrl = null,
        airDate = null,
        // TMDB has no runtime for it, so only the saved position says it was started.
        runtimeMinutes = null,
        watchedFraction = if (positionSeconds > 0) 0.1 else 0.0,
        positionSeconds = positionSeconds,
    )

    private fun continueItems(
        only: ItemRef?,
        started: Boolean,
    ) = runBlocking {
        core.continueItems(
            images = images,
            only = only,
            started = started,
        ).map { it.id }
    }

    @Test
    fun `Resume has what was stopped part way, shows and movies`() {
        assertEquals(
            expected = listOf(
                ItemRef.Episode(
                    tmdbId = 1,
                    season = 1,
                    episode = 2,
                ).id(),
                ItemRef.Movie(3).id(),
            ),
            actual = continueItems(
                only = null,
                started = true,
            ),
        )
    }

    @Test
    fun `Next Up has the shows' next episodes not yet started`() {
        assertEquals(
            expected = listOf(
                ItemRef.Episode(
                    tmdbId = 2,
                    season = 1,
                    episode = 3,
                ).id(),
            ),
            actual = continueItems(
                only = null,
                started = false,
            ),
        )
    }

    @Test
    fun `a show page asks for its own show only`() {
        assertEquals(
            expected = emptyList(),
            actual = continueItems(
                only = ItemRef.Series(2),
                started = true,
            ),
        )
    }

    @Test
    fun `a library continues only its own shows`() {
        core.details[MediaType.SHOW to 1] = core.details.getValue(MediaType.SHOW to 1).copy(anime = true)

        assertEquals(
            expected = 1,
            actual = continueItems(
                only = ItemRef.AnimeView,
                started = true,
            ).size,
        )
        assertEquals(
            expected = 0,
            actual = continueItems(
                only = ItemRef.ShowsView,
                started = true,
            ).size,
        )
    }
}

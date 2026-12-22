package nzbcast.jellyfin.userdata

import kotlinx.coroutines.runBlocking
import nzbcast.jellyfin.FakeCore
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.shared.EpisodeSummary
import nzbcast.shared.MediaType
import nzbcast.shared.PlayTarget
import nzbcast.shared.SeasonSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UserMarksTest {
    private val core = FakeCore()
    private val marks = UserMarks(
        core = core,
        images = ItemImages(),
    )

    @Test
    fun `a movie's marks are both as they are, not only the one changed`() = runBlocking {
        core.addTitle(
            type = MediaType.MOVIE,
            tmdbId = 3,
            watched = true,
            inMyList = true,
        )
        val movieMarks = marks.of(ItemRef.Movie(3))

        assertEquals(true, movieMarks?.played)
        assertEquals(true, movieMarks?.isFavorite)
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
        val episodeMarks = marks.of(
            ItemRef.Episode(
                tmdbId = 1,
                season = 1,
                episode = 2,
            ),
        )

        assertEquals(true, episodeMarks?.played)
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
        val seasonMarks = marks.of(
            ItemRef.Season(
                tmdbId = 1,
                season = 1,
            ),
        )
        val episodeMarks = marks.of(
            ItemRef.Episode(
                tmdbId = 1,
                season = 1,
                episode = 1,
            ),
        )

        assertEquals(true, seasonMarks?.isFavorite)
        assertEquals(true, episodeMarks?.isFavorite)
    }

    @Test
    fun `no marks when TMDB cannot be reached`() = runBlocking {
        assertNull(
            marks.of(ItemRef.Series(9)),
        )
    }

    @Test
    fun `a favorite season or episode puts its show in My List, and clearing it takes the show out`() = runBlocking {
        val show = core.addTitle(
            type = MediaType.SHOW,
            tmdbId = 1,
        ).summary
        val season = ItemRef.Season(
            tmdbId = 1,
            season = 1,
        )

        assertTrue(
            marks.setFavorite(
                ref = season,
                favorite = true,
            ),
        )
        assertEquals(listOf(show), core.saved)

        assertTrue(
            marks.setFavorite(
                ref = season,
                favorite = false,
            ),
        )
        assertEquals(emptyList(), core.saved)
    }

    @Test
    fun `played marks one movie or episode, a season, or the whole show`() = runBlocking {
        core.addTitle(
            type = MediaType.SHOW,
            tmdbId = 1,
        )
        val refs = listOf(
            ItemRef.Episode(
                tmdbId = 1,
                season = 1,
                episode = 2,
            ),
            ItemRef.Season(
                tmdbId = 1,
                season = 1,
            ),
            ItemRef.Series(1),
        )

        for (ref in refs) {
            assertTrue(
                marks.setPlayed(
                    ref = ref,
                    played = true,
                ),
            )
        }

        assertEquals(
            expected = PlayTarget.Episode(
                tmdbId = 1,
                season = 1,
                episode = 2,
            ),
            actual = core.watchedChanges.single().target,
        )
        assertEquals(listOf(1, null), core.seriesWatchedChanges.map { it.season })
    }

    @Test
    fun `only a position of zero with no other change hides a title from Continue watching`() = runBlocking {
        core.addTitle(
            type = MediaType.MOVIE,
            tmdbId = 3,
        )
        val notHiding = listOf(
            UpdateUserItemDataDto(),
            UpdateUserItemDataDto(playbackPositionTicks = 5),
            UpdateUserItemDataDto(
                played = true,
                playbackPositionTicks = 0,
            ),
        )

        for (update in notHiding) {
            marks.update(
                ref = ItemRef.Movie(3),
                update = update,
            )
        }
        assertEquals(emptyList(), core.hidden)

        marks.update(
            ref = ItemRef.Movie(3),
            update = UpdateUserItemDataDto(playbackPositionTicks = 0),
        )
        assertEquals(listOf(MediaType.MOVIE to 3), core.hidden)
    }

    @Test
    fun `a change fails when TMDB cannot be reached`() = runBlocking {
        assertFalse(
            marks.setFavorite(
                ref = ItemRef.Movie(9),
                favorite = true,
            ),
        )
        assertFalse(
            marks.setPlayed(
                ref = ItemRef.Movie(9),
                played = true,
            ),
        )
    }
}

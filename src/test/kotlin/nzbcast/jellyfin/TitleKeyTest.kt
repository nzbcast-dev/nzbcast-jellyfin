package nzbcast.jellyfin

import nzbcast.shared.MediaType
import nzbcast.shared.PlayTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TitleKeyTest {
    private val movie = TitleKey(
        type = MediaType.MOVIE,
        tmdbId = 7,
    )
    private val show = TitleKey(
        type = MediaType.SHOW,
        tmdbId = 7,
    )

    @Test
    fun `a season or episode belongs to its show`() {
        val season = ItemRef.Season(
            tmdbId = 7,
            season = 2,
        )
        val episode = ItemRef.Episode(
            tmdbId = 7,
            season = 2,
            episode = 3,
        )

        assertEquals(show, ItemRef.Series(7).titleKey())
        assertEquals(show, season.titleKey())
        assertEquals(show, episode.titleKey())
        assertEquals(movie, ItemRef.Movie(7).titleKey())
    }

    @Test
    fun `libraries and genres belong to no title`() {
        assertNull(ItemRef.ShowsView.titleKey())
        assertNull(ItemRef.MoviesView.titleKey())
        assertNull(ItemRef.Genre(7).titleKey())
    }

    @Test
    fun `playing an episode plays its show`() {
        val episode = PlayTarget.Episode(
            tmdbId = 7,
            season = 2,
            episode = 3,
        )

        assertEquals(show, episode.titleKey())
        assertEquals(movie, PlayTarget.Movie(7).titleKey())
    }
}

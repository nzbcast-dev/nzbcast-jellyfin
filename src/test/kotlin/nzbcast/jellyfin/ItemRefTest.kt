package nzbcast.jellyfin

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ItemRefTest {
    @Test
    fun `an episode survives the trip through its id, dashes and all`() {
        val episode = ItemRef.Episode(
            tmdbId = 250504,
            season = 1,
            episode = 4,
        )
        val dashed = episode.id().let { "${it.take(8)}-${it.drop(8).take(4)}-${it.drop(12)}" }

        assertEquals(32, episode.id().length)
        assertEquals(episode, itemRef(dashed))
    }

    @Test
    fun `movies, genres and the movies view survive the trip through their ids`() {
        for (ref in listOf(ItemRef.Movie(550), ItemRef.MoviesView, ItemRef.AnimeView, ItemRef.Genre(28))) {
            assertEquals(ref, itemRef(ref.id()))
        }
    }

    @Test
    fun `an id this server did not make reads as nothing`() {
        assertNull(itemRef("ffffffffffffffffffffffffffffffff"))
        assertNull(itemRef("not an id"))
    }
}

package nzbcast.jellyfin.items.images

import kotlin.test.Test
import kotlin.test.assertEquals

class TmdbImageSizeTest {
    private val poster = "https://image.tmdb.org/t/p/w342/abc.jpg"

    @Test
    fun `a picture wider than the stored size comes at the original size`() {
        assertEquals("https://image.tmdb.org/t/p/original/abc.jpg", poster.sizedFor(1000))
    }

    @Test
    fun `a picture no wider than the stored size, or of no stated width, keeps it`() {
        assertEquals(poster, poster.sizedFor(342))
        assertEquals(poster, poster.sizedFor(null))
        assertEquals(
            "https://image.tmdb.org/t/p/original/logo.png",
            "https://image.tmdb.org/t/p/original/logo.png".sizedFor(4000),
        )
    }
}

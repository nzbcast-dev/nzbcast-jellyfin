package nzbcast.jellyfin

import kotlinx.coroutines.runBlocking
import nzbcast.shared.MediaType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ImageUrlTest {
    private val core = FakeCore().apply {
        addTitle(
            type = MediaType.SHOW,
            tmdbId = 1,
        )
    }
    private val images = ItemImages()
    private val showId = ItemRef.Series(1).id()

    private fun imageUrl(
        signedIn: Boolean,
        kind: String = "Primary",
    ) = runBlocking {
        core.imageUrl(
            itemId = showId,
            kind = kind,
            signedIn = signedIn,
            images = images,
        )
    }

    @Test
    fun `a picture not yet listed is not looked up for a client that has not signed in`() {
        assertNull(imageUrl(signedIn = false))
        assertEquals(emptyList(), core.detailCalls)
    }

    @Test
    fun `a picture looked up once is remembered`() {
        assertEquals("https://image.example/1.jpg", imageUrl(signedIn = true))
        assertEquals("https://image.example/1.jpg", imageUrl(signedIn = false))
        assertEquals(1, core.detailCalls.size)
    }

    @Test
    fun `matches image kinds regardless of case and ignores unknown kinds without calling TMDB`() {
        assertNull(
            imageUrl(
                signedIn = true,
                kind = "Banner",
            ),
        )
        assertEquals(emptyList(), core.detailCalls)
        assertEquals(
            expected = "https://image.example/1.jpg",
            actual = imageUrl(
                signedIn = true,
                kind = "primary",
            ),
        )
    }
}

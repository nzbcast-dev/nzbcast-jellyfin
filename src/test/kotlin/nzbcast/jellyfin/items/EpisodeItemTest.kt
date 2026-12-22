package nzbcast.jellyfin.items

import nzbcast.jellyfin.FakeCore
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.shared.EpisodeSummary
import nzbcast.shared.MediaType
import kotlin.test.Test
import kotlin.test.assertEquals

class EpisodeItemTest {
    private val images = ItemImages()
    private val show = FakeCore().addTitle(
        type = MediaType.SHOW,
        tmdbId = 1,
    )

    private fun episode(
        watchedFraction: Double,
        positionSeconds: Double,
    ) = EpisodeSummary(
        season = 1,
        number = 1,
        name = "Pilot",
        overview = "",
        stillUrl = null,
        airDate = null,
        runtimeMinutes = 60,
        watchedFraction = watchedFraction,
        positionSeconds = positionSeconds,
    )

    @Test
    fun `an episode resumes at the saved position, not a share of TMDB's runtime`() {
        // Ten minutes into a release 50 minutes long; TMDB says 60.
        val item = episode(
            watchedFraction = 0.2,
            positionSeconds = 600.0,
        ).toJellyfinItem(
            show = show,
            images = images,
        )

        assertEquals(6_000_000_000L, item.userData?.playbackPositionTicks)
    }

    @Test
    fun `a watched episode starts from the beginning`() {
        val item = episode(
            watchedFraction = 1.0,
            positionSeconds = 3000.0,
        ).toJellyfinItem(
            show = show,
            images = images,
        )

        assertEquals(0L, item.userData?.playbackPositionTicks)
    }
}

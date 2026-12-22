package nzbcast.jellyfin.playback

import kotlinx.coroutines.runBlocking
import nzbcast.api.MediaTrack
import nzbcast.api.ProbedMedia
import nzbcast.api.TrackChoice
import nzbcast.jellyfin.FakeCore
import nzbcast.shared.MediaType
import nzbcast.shared.PlayTarget
import nzbcast.shared.ResumePoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PickedStreamsTest {
    private val core = FakeCore()
    private val picked = PickedStreams(core)
    private val movie = PlayTarget.Movie(3)
    private val tracks = TrackChoice(
        audioIndex = 1,
        subtitleIndex = null,
    )

    @Test
    fun `a title keeps its release until playback stops`() = runBlocking {
        val first = picked.streamId(movie)

        assertEquals(first, picked.streamId(movie))
        assertEquals(1, core.plays.size)

        picked.forget(movie)
        picked.streamId(movie)

        assertEquals(2, core.plays.size)
    }

    @Test
    fun `a resume asks first for the release its position was saved on`() = runBlocking {
        core.addTitle(
            type = MediaType.MOVIE,
            tmdbId = 3,
            resume = ResumePoint(
                target = movie,
                positionSeconds = 600.0,
                sourceId = "release-a",
            ),
        )
        picked.streamId(movie)

        assertEquals("release-a", core.plays.single().preferredSourceId)
    }

    @Test
    fun `an episode other than the one to resume asks for no release in particular`() = runBlocking {
        core.addTitle(
            type = MediaType.SHOW,
            tmdbId = 1,
            resume = ResumePoint(
                target = PlayTarget.Episode(
                    tmdbId = 1,
                    season = 1,
                    episode = 2,
                ),
                positionSeconds = 600.0,
                sourceId = "release-a",
            ),
        )
        picked.streamId(
            PlayTarget.Episode(
                tmdbId = 1,
                season = 1,
                episode = 1,
            ),
        )

        assertNull(core.plays.single().preferredSourceId)
    }

    @Test
    fun `held pick caches title summary across reads and replacements`() = runBlocking {
        val detail = core.addTitle(
            type = MediaType.MOVIE,
            tmdbId = 3,
        )
        picked.streamId(movie)

        assertEquals(1, core.detailCalls.size)

        assertEquals(detail.summary, picked.held(movie)?.title)
        assertEquals("Release 1", picked.held(movie)?.releaseName)
        assertEquals(1, core.detailCalls.size)

        picked.replace(movie)

        assertEquals(detail.summary, picked.held(movie)?.title)
        assertEquals("Release 2", picked.held(movie)?.releaseName)
        assertEquals(1, core.detailCalls.size)
    }

    @Test
    fun `replace keeps a newer stream when called with a stale failed stream id`() = runBlocking {
        val first = picked.streamId(movie)
        val replaced = picked.replace(
            target = movie,
            failedStreamId = "stale-id",
        )

        assertEquals(first, replaced)
        assertEquals(1, core.plays.size)
    }

    @Test
    fun `playable passes over releases it cannot read or that lack the tracks wanted`() = runBlocking {
        val lacking = media(durationSeconds = 100.0)
        val wanted = media(durationSeconds = 200.0)
        core.probes["stream2"] = lacking
        core.probes["stream3"] = wanted
        core.trackChoices[wanted] = tracks

        assertEquals(
            expected = PlayableRelease(
                streamId = "stream3",
                name = "Release 3",
                media = wanted,
                tracks = tracks,
            ),
            actual = picked.playable(movie),
        )
        assertEquals(listOf(null, "source1", "source2"), core.plays.map { it.failedSourceId })
    }

    @Test
    fun `playable gives up after five replacements`() = runBlocking {
        assertNull(picked.playable(movie))

        assertEquals(6, core.plays.size)
    }

    private fun media(durationSeconds: Double) = ProbedMedia(
        container = "matroska,webm",
        video = MediaTrack.Video(
            index = 0,
            codec = "h264",
        ),
        audio = emptyList(),
        durationSeconds = durationSeconds,
    )
}

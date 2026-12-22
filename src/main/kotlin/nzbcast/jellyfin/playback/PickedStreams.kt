package nzbcast.jellyfin.playback

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nzbcast.api.NzbCore
import nzbcast.jellyfin.title
import nzbcast.jellyfin.titleKey
import nzbcast.shared.PlayRequest
import nzbcast.shared.PlayResult
import nzbcast.shared.PlayTarget
import nzbcast.shared.TitleSummary
import java.util.concurrent.ConcurrentHashMap

private const val LOCK_STRIPES = 32
private const val MAX_REJECTED_RELEASES = 5

/**
 * One release per title for Jellyfin. Jellyfin probes a file before it plays it, and seeks reopen it: each of those
 * requests reuses the release picked first, until the client says it stopped playing. The server keeps a stream
 * registered for as long as it runs, so stopping is what lets go of a pick.
 */
internal class PickedStreams(private val core: NzbCore) {
    /** A release picked for a title: stream id, source id for resuming, release name, and cached summary. */
    data class Pick(
        val streamId: String,
        val sourceId: String,
        val releaseName: String? = null,
        val title: TitleSummary? = null,
    )

    private val locks = List(LOCK_STRIPES) { Mutex() }
    private val picked = ConcurrentHashMap<PlayTarget, Pick>()

    /**
     * A release of [target] that plays with the audio and subtitles the settings ask for; null when none does. One that
     * ffprobe cannot read, or that lacks those tracks, is marked failed and the next one tried, a few times at most.
     */
    suspend fun playable(target: PlayTarget): PlayableRelease? {
        var streamId = streamId(target) ?: return null

        for (rejected in 0..MAX_REJECTED_RELEASES) {
            val media = core.probe(streamId)
            val tracks = media?.let {
                core.chooseTracks(
                    target = target,
                    media = it,
                )
            }

            if (media != null && tracks != null) {
                return PlayableRelease(
                    streamId = streamId,
                    name = held(target)?.releaseName,
                    media = media,
                    tracks = tracks,
                )
            }

            if (rejected == MAX_REJECTED_RELEASES) break
            if (media != null) println("Stream $streamId lacks the audio or subtitle language wanted; trying another")

            streamId = replace(
                target = target,
                failedStreamId = streamId,
            ) ?: return null
        }

        return null
    }

    /** The stream id for [target], racing releases the way the TV does when none is held; null when none plays. */
    suspend fun streamId(target: PlayTarget): String? = withTargetLock(target) {
        heldPick(target)?.let { return@withTargetLock it.streamId }
        val detail = core.title(target.titleKey())
        pick(
            request = PlayRequest(
                target = target,
                preferredSourceId = detail?.resume?.takeIf { it.target == target }?.sourceId,
            ),
            title = detail?.summary,
        )
    }

    /**
     * Marks the release held for [target] failed and picks another when a stream cannot play (for example, a file that
     * streams every byte but holds no playable video or lacks wanted tracks). When [failedStreamId] is given and a
     * newer stream is already held, returns that stream instead of replacing it.
     */
    suspend fun replace(
        target: PlayTarget,
        failedStreamId: String? = null,
    ): String? = withTargetLock(target) {
        val current = heldPick(target)
        if (failedStreamId != null && current != null && current.streamId != failedStreamId) {
            return@withTargetLock current.streamId
        }

        val previous = picked.remove(target)
        val title = previous?.title ?: core.title(target.titleKey())?.summary

        pick(
            request = PlayRequest(
                target = target,
                failedSourceId = previous?.sourceId,
            ),
            title = title,
        )
    }

    /** Lets go of the release held for [target], once the client stops playing it, so the next play picks again. */
    suspend fun forget(target: PlayTarget) {
        withTargetLock(target) { picked.remove(target) }
    }

    /** The release already picked for [target] while its stream stays registered, without picking one. */
    suspend fun held(target: PlayTarget): Pick? = withTargetLock(target) { heldPick(target) }

    private suspend fun pick(
        request: PlayRequest,
        title: TitleSummary?,
    ): String? {
        val started = core.play(request) as? PlayResult.Started ?: return null

        val pick = Pick(
            streamId = started.streamUrl.substringAfterLast("/"),
            sourceId = started.source.id,
            releaseName = started.source.releaseName,
            title = title,
        )

        picked[request.target] = pick
        return pick.streamId
    }

    private fun heldPick(target: PlayTarget): Pick? = picked[target]?.takeIf { core.isStreaming(it.streamId) }

    private suspend inline fun <T> withTargetLock(
        target: PlayTarget,
        block: () -> T,
    ): T = locks[(target.hashCode() and Int.MAX_VALUE) % locks.size].withLock { block() }
}

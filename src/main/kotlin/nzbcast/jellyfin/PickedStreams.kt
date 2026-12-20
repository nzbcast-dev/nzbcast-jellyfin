package nzbcast.jellyfin

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nzbcast.api.NzbCore
import nzbcast.api.Outcome
import nzbcast.shared.MediaType
import nzbcast.shared.PlayRequest
import nzbcast.shared.PlayResult
import nzbcast.shared.PlayTarget
import nzbcast.shared.TitleDetail
import nzbcast.shared.TitleSummary
import java.util.concurrent.ConcurrentHashMap

private const val LOCK_STRIPES = 32

/**
 * One release per title for Jellyfin. Jellyfin probes a file before it plays it, and seeks reopen it: each of those
 * requests reuses the release picked first, until the client says it stopped playing. The server keeps a stream
 * registered for as long as it runs, so stopping is what lets go of a pick.
 */
class PickedStreams(private val core: NzbCore) {
    /** A release picked for a title: stream id, source id for resuming, release name, and cached summary. */
    data class Pick(
        val streamId: String,
        val sourceId: String,
        val releaseName: String? = null,
        val title: TitleSummary? = null,
    )

    private val locks = List(LOCK_STRIPES) { Mutex() }
    private val picked = ConcurrentHashMap<PlayTarget, Pick>()

    /** The stream id for [target], racing releases the way the TV does when none is held; null when none plays. */
    suspend fun streamId(target: PlayTarget): String? = withTargetLock(target) {
        heldPick(target)?.let { return@withTargetLock it.streamId }
        val detail = detailOf(target)
        pick(
            request = PlayRequest(
                target = target,
                preferredSourceId = detail?.resume?.takeIf { it.target == target }?.sourceId,
            ),
            title = detail?.summary,
        )
    }

    /**
     * Marks the release held for [target] failed and picks another, as the TV does when mpv cannot play one: a
     * release can stream every byte and still hold no playable video, such as an obfuscated file. When
     * [failedStreamId] is given and a newer stream is already held, returns that stream instead of replacing it.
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
        val title = previous?.title ?: detailOf(target)?.summary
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

    private suspend fun detailOf(target: PlayTarget): TitleDetail? {
        val [type, tmdbId] = when (target) {
            is PlayTarget.Movie -> MediaType.MOVIE to target.tmdbId
            is PlayTarget.Episode -> MediaType.SHOW to target.tmdbId
        }
        val outcome = core.detail(
            type = type,
            tmdbId = tmdbId,
        )
        return (outcome as? Outcome.Ok)?.value
    }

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

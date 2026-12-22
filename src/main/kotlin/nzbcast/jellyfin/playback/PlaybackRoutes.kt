package nzbcast.jellyfin.playback

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondRedirect
import io.ktor.server.routing.Route
import nzbcast.api.NzbCore
import nzbcast.api.Outcome
import nzbcast.api.ProbedMedia
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.items.JellyfinItemPage
import nzbcast.jellyfin.items.TICKS_PER_SECOND
import nzbcast.jellyfin.http.JellyfinPath
import nzbcast.jellyfin.http.JellyfinQuery
import nzbcast.jellyfin.http.jellyfinDelete
import nzbcast.jellyfin.http.jellyfinGet
import nzbcast.jellyfin.http.jellyfinHead
import nzbcast.jellyfin.http.jellyfinPost
import nzbcast.jellyfin.http.jellyfinToken
import nzbcast.jellyfin.http.query
import nzbcast.jellyfin.http.receiveJellyfin
import nzbcast.jellyfin.http.respondJellyfin
import nzbcast.jellyfin.itemRef
import nzbcast.jellyfin.playback.source.toMediaSource
import nzbcast.shared.MediaType
import nzbcast.shared.PlayTarget
import nzbcast.shared.ProgressReport

private const val MAX_BITRATE_TEST_BYTES = 20_000_000
private const val MAX_REJECTED_RELEASES = 5

/**
 * Playing an episode or a movie. PlaybackInfo picks a release and describes its tracks; the client then asks for
 * /Videos/{id}/stream, which redirects to the release's stream with its HTTP ranges.
 */
internal fun Route.playbackRoutes(
    core: NzbCore,
    picked: PickedStreams,
) {
    suspend fun ApplicationCall.playbackInfo() {
        val itemId = parameters[JellyfinPath.PARAM_ITEM_ID].orEmpty()
        val target = itemRef(itemId)?.playTarget() ?: return respond(HttpStatusCode.NotFound)
        suspend fun tracks(media: ProbedMedia?) = media?.let {
            core.chooseTracks(
                target = target,
                media = it,
            )
        }

        var streamId = picked.streamId(target) ?: return respond(HttpStatusCode.NotFound)
        var media = core.probe(streamId)
        var tracks = tracks(media)
        // A release ffprobe cannot read, or without the audio and subtitles the settings ask for, is marked failed and
        // the next one tried, a few times at most.
        repeat(MAX_REJECTED_RELEASES) {
            if (tracks != null) return@repeat
            if (media != null) println("Stream $streamId lacks the audio or subtitle language wanted; trying another")
            streamId = picked.replace(
                target = target,
                failedStreamId = streamId,
            ) ?: return respond(HttpStatusCode.NotFound)
            media = core.probe(streamId)
            tracks = tracks(media)
        }
        val probed = media ?: return respond(HttpStatusCode.NotFound)
        val choice = tracks ?: return respond(HttpStatusCode.NotFound)
        val releaseName = picked.held(target)?.releaseName?.takeIf { it.isNotBlank() } ?: itemId
        respondJellyfin(
            PlaybackInfoResponse(
                mediaSources = listOf(
                    probed.toMediaSource(
                        itemId = itemId,
                        sourceId = streamId,
                        name = releaseName,
                        tracks = choice,
                    ),
                ),
                playSessionId = streamId,
            ),
        )
    }

    suspend fun ApplicationCall.stream() {
        // The path's last part is "stream", "stream.mkv", or "original.mkv": clients vary with container/download mode.
        val file = parameters[JellyfinPath.PARAM_FILE].orEmpty().lowercase()
        if (
            !file.startsWith(JellyfinPath.STREAM_FILE_PREFIX) &&
            !file.startsWith(JellyfinPath.ORIGINAL_FILE_PREFIX)
        ) {
            return respond(HttpStatusCode.NotFound)
        }
        val target = itemRef(parameters[JellyfinPath.PARAM_ITEM_ID].orEmpty())?.playTarget()
            ?: return respond(HttpStatusCode.NotFound)
        val requestedSourceId = query(JellyfinQuery.MEDIA_SOURCE_ID)
        val heldStreamId = picked.held(target)?.streamId
        if (requestedSourceId != null && requestedSourceId == heldStreamId) {
            return respondRedirect(core.streamPath(requestedSourceId))
        }
        val token = jellyfinToken(
            headers = request.headers,
            query = request.queryParameters,
        )
        if (!core.isSignedIn(token)) return respond(HttpStatusCode.Unauthorized)
        val streamId = picked.streamId(target) ?: return respond(HttpStatusCode.NotFound)
        respondRedirect(core.streamPath(streamId))
    }

    suspend fun recordProgress(report: PlaybackProgressInfo) {
        val target = itemRef(report.itemId)?.playTarget() ?: return
        val positionTicks = report.positionTicks ?: return
        val pick = picked.held(target) ?: return
        val durationSeconds = core.probe(pick.streamId)?.durationSeconds ?: return
        val [type, tmdbId] = when (target) {
            is PlayTarget.Movie -> MediaType.MOVIE to target.tmdbId
            is PlayTarget.Episode -> MediaType.SHOW to target.tmdbId
        }
        val title = pick.title ?: (
            core.detail(
                type = type,
                tmdbId = tmdbId,
            ) as? Outcome.Ok
        )?.value?.summary ?: return
        core.recordProgress(
            ProgressReport(
                title = title,
                target = target,
                positionSeconds = positionTicks.toDouble() / TICKS_PER_SECOND,
                durationSeconds = durationSeconds,
                sourceId = pick.sourceId,
            ),
        )
    }

    // Clients time this download to choose a bitrate; capped so one request cannot ask for gigabytes.
    jellyfinGet("/Playback/BitrateTest") {
        val size = (call.query(JellyfinQuery.SIZE)?.toIntOrNull() ?: 0).coerceIn(0, MAX_BITRATE_TEST_BYTES)
        call.respondBytes(
            bytes = ByteArray(size),
            contentType = ContentType.Application.OctetStream,
        )
    }
    for (path in listOf("/Sessions/Playing", "/Sessions/Playing/Progress")) {
        jellyfinPost(path) {
            recordProgress(call.receiveJellyfin())
            call.respond(HttpStatusCode.NoContent)
        }
    }
    jellyfinPost("/Sessions/Playing/Stopped") {
        val report = call.receiveJellyfin<PlaybackProgressInfo>()
        recordProgress(report)
        itemRef(report.itemId)?.playTarget()?.let { picked.forget(it) }
        call.respond(HttpStatusCode.NoContent)
    }
    jellyfinGet("/MediaSegments/{itemId}") { call.respondJellyfin(JellyfinItemPage.EMPTY) }
    jellyfinDelete("/Videos/ActiveEncodings") { call.respond(HttpStatusCode.NoContent) }
    jellyfinGet(JellyfinPath.PLAYBACK_INFO) { call.playbackInfo() }
    jellyfinPost(JellyfinPath.PLAYBACK_INFO) { call.playbackInfo() }
    jellyfinGet(JellyfinPath.VIDEO_STREAM) { call.stream() }
    jellyfinHead(JellyfinPath.VIDEO_STREAM) { call.stream() }
}

private fun ItemRef.playTarget(): PlayTarget? = when (this) {
    is ItemRef.Movie -> PlayTarget.Movie(tmdbId)
    is ItemRef.Episode -> PlayTarget.Episode(
        tmdbId = tmdbId,
        season = season,
        episode = episode,
    )
    else -> null
}

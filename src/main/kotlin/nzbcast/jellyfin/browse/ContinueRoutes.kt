package nzbcast.jellyfin.browse

import nzbcast.api.NzbCore
import io.ktor.server.application.ApplicationCall
import io.ktor.server.routing.Route
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import nzbcast.api.Outcome
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.http.JellyfinQuery
import nzbcast.jellyfin.http.jellyfinGet
import nzbcast.jellyfin.http.limit
import nzbcast.jellyfin.http.query
import nzbcast.jellyfin.http.respondJellyfin
import nzbcast.jellyfin.itemRef
import nzbcast.jellyfin.items.EpisodeItem
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.JellyfinItem
import nzbcast.jellyfin.items.JellyfinItemPage
import nzbcast.jellyfin.items.toJellyfinItem
import nzbcast.shared.MediaType
import nzbcast.shared.PlayTarget

/**
 * Resume and Next Up, backed by Continue watching progress. Each show there has one episode to play next: one stopped
 * part way goes to Resume, one not yet started to Next Up. Movies stopped part way go to Resume. A show page asks for
 * its own show only.
 */
internal fun Route.continueRoutes(
    core: NzbCore,
    images: ItemImages,
) {
    suspend fun ApplicationCall.nextUp(started: Boolean): JellyfinItemPage {
        val found = core.continueItems(
            images = images,
            only = (query(JellyfinQuery.SERIES_ID) ?: query(JellyfinQuery.PARENT_ID))?.let(::itemRef),
            started = started,
        )
        return JellyfinItemPage(found.take(limit() ?: found.size))
    }

    jellyfinGet("/UserItems/Resume") { call.respondJellyfin(call.nextUp(started = true)) }
    jellyfinGet("/Users/{userId}/Items/Resume") { call.respondJellyfin(call.nextUp(started = true)) }
    jellyfinGet("/Shows/NextUp") { call.respondJellyfin(call.nextUp(started = false)) }
}

/**
 * What each title in Continue watching plays next, for [only] a show or a view when given: those started when
 * [started] (Resume), the rest otherwise (Next Up, which is for shows only).
 */
internal suspend fun NzbCore.continueItems(
    images: ItemImages,
    only: ItemRef?,
    started: Boolean,
): List<JellyfinItem> = coroutineScope {
    continueWatching()
        .filter { title ->
            when (only) {
                null -> title.type == MediaType.SHOW || started
                is ItemRef.Series -> title.type == MediaType.SHOW && title.tmdbId == only.tmdbId
                ItemRef.ShowsView -> title.type == MediaType.SHOW
                ItemRef.MoviesView -> title.type == MediaType.MOVIE && started
                else -> false
            }
        }
        .map { title ->
            async {
                when (title.type) {
                    MediaType.SHOW -> nextEpisode(
                        tmdbId = title.tmdbId,
                        images = images,
                    )
                    MediaType.MOVIE -> (
                        detail(
                            type = MediaType.MOVIE,
                            tmdbId = title.tmdbId,
                        ) as? Outcome.Ok
                    )?.value?.toJellyfinItem(images)
                }
            }
        }
        .awaitAll()
        .filterNotNull()
        .filter { ((it.userData?.playbackPositionTicks ?: 0) > 0) == started }
}

private suspend fun NzbCore.nextEpisode(
    tmdbId: Int,
    images: ItemImages,
): EpisodeItem? {
    val show = (
        detail(
            type = MediaType.SHOW,
            tmdbId = tmdbId,
        ) as? Outcome.Ok
    )?.value ?: return null
    val target = show.resume?.target as? PlayTarget.Episode ?: return null
    val episodes = episodes(
        tmdbId = tmdbId,
        season = target.season,
    )
    val episode = (episodes as? Outcome.Ok)?.value?.firstOrNull { it.number == target.episode } ?: return null
    return episode.toJellyfinItem(
        show = show,
        images = images,
    )
}

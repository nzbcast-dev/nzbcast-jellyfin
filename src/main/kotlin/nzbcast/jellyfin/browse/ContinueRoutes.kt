package nzbcast.jellyfin.browse

import io.ktor.server.application.ApplicationCall
import io.ktor.server.routing.Route
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import nzbcast.api.NzbCore
import nzbcast.api.Outcome
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.http.JellyfinQuery
import nzbcast.jellyfin.http.jellyfinGet
import nzbcast.jellyfin.http.limit
import nzbcast.jellyfin.http.query
import nzbcast.jellyfin.http.respondJellyfin
import nzbcast.jellyfin.id
import nzbcast.jellyfin.itemRef
import nzbcast.jellyfin.items.EpisodeItem
import nzbcast.jellyfin.items.JellyfinItem
import nzbcast.jellyfin.items.JellyfinItemPage
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.libraryView
import nzbcast.jellyfin.items.toJellyfinItem
import nzbcast.jellyfin.title
import nzbcast.jellyfin.titleKey
import nzbcast.shared.MediaType
import nzbcast.shared.PlayTarget
import nzbcast.shared.TitleDetail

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

    for (path in BrowsePath.RESUME_PATHS) {
        jellyfinGet(path) { call.respondJellyfin(call.nextUp(started = true)) }
    }
    jellyfinGet(BrowsePath.NEXT_UP) { call.respondJellyfin(call.nextUp(started = false)) }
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
        .filter { (val type, val tmdbId) ->
            when (only) {
                null -> type == MediaType.SHOW || started
                is ItemRef.Series -> type == MediaType.SHOW && tmdbId == only.tmdbId
                ItemRef.ShowsView,
                ItemRef.AnimeView -> type == MediaType.SHOW
                ItemRef.MoviesView -> type == MediaType.MOVIE && started
                else -> false
            }
        }
        .map { it.titleKey() }
        .map { key ->
            async {
                val title = title(key) ?: return@async null
                val inLibrary = when (only) {
                    ItemRef.ShowsView,
                    ItemRef.AnimeView -> title.libraryView().id == only.id()
                    else -> true
                }

                when {
                    !inLibrary -> null
                    key.type == MediaType.SHOW -> nextEpisode(
                        show = title,
                        images = images,
                    )
                    else -> title.toJellyfinItem(images)
                }
            }
        }
        .awaitAll()
        .filterNotNull()
        .filter { ((it.userData?.playbackPositionTicks ?: 0) > 0) == started }
}

private suspend fun NzbCore.nextEpisode(
    show: TitleDetail,
    images: ItemImages,
): EpisodeItem? {
    (val season, val number = episode) = show.resume?.target as? PlayTarget.Episode ?: return null

    val episodes = episodes(
        tmdbId = show.summary.tmdbId,
        season = season,
    )
    val episode = (episodes as? Outcome.Ok)?.value?.firstOrNull { it.number == number } ?: return null

    return episode.toJellyfinItem(
        show = show,
        images = images,
    )
}

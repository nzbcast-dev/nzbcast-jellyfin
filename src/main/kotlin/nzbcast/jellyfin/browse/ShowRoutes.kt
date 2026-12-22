package nzbcast.jellyfin.browse

import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.http.JellyfinPath
import nzbcast.jellyfin.http.JellyfinQuery
import nzbcast.jellyfin.http.jellyfinGet
import nzbcast.jellyfin.http.query
import nzbcast.jellyfin.http.respondJellyfin
import nzbcast.jellyfin.id
import nzbcast.jellyfin.itemRef
import nzbcast.jellyfin.items.JellyfinItemPage
import nzbcast.jellyfin.items.page

/** A show's seasons and episodes. */
internal fun Route.showRoutes(catalog: BrowseCatalog) {
    jellyfinGet(JellyfinPath.SEASONS) {
        val series = itemRef(call.parameters[JellyfinPath.PARAM_SERIES_ID].orEmpty()) as? ItemRef.Series
            ?: return@jellyfinGet call.respond(HttpStatusCode.NotFound)
        val seasons = catalog.seasons(series.tmdbId) ?: return@jellyfinGet call.respondUnavailable()
        call.respondJellyfin(JellyfinItemPage(seasons))
    }

    // Swiftfin puts the season's id where the show's goes; either names the show.
    jellyfinGet(JellyfinPath.EPISODES) {
        val tmdbId = when (val ref = itemRef(call.parameters[JellyfinPath.PARAM_SERIES_ID].orEmpty())) {
            is ItemRef.Series -> ref.tmdbId
            is ItemRef.Season -> ref.tmdbId
            else -> return@jellyfinGet call.respond(HttpStatusCode.NotFound)
        }

        // Swiftfin finds the episode to play next by asking for the ones either side of the one playing.
        val adjacentTo = call.query(JellyfinQuery.ADJACENT_TO)
        (adjacentTo?.let(::itemRef) as? ItemRef.Episode)?.let { current ->
            val nearby = catalog.episodes(
                tmdbId = tmdbId,
                seasons = (current.season - 1..current.season + 1).filter { it > 0 },
            ) ?: return@jellyfinGet call.respondUnavailable()

            val normalizedId = current.id()
            return@jellyfinGet call.respondJellyfin(JellyfinItemPage(nearby.around { it.id == normalizedId }))
        }

        val season = (call.query(JellyfinQuery.SEASON_ID)?.let(::itemRef) as? ItemRef.Season)?.season
            ?: call.query(JellyfinQuery.SEASON)?.toIntOrNull()
        val episodes = catalog.episodes(
            tmdbId = tmdbId,
            seasons = season?.let(::listOf),
        ) ?: return@jellyfinGet call.respondUnavailable()
        call.respondJellyfin(episodes.page(call))
    }
}

/** The item matching [isCurrent] with the ones either side of it; empty when none matches. */
internal fun <T> List<T>.around(isCurrent: (T) -> Boolean): List<T> {
    val index = indexOfFirst(isCurrent)
    if (index < 0) return emptyList()

    return subList(maxOf(0, index - 1), minOf(size, index + 2))
}

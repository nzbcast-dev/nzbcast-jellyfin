package nzbcast.jellyfin.browse

import io.ktor.server.routing.Route
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.http.JellyfinPath
import nzbcast.jellyfin.http.jellyfinGet
import nzbcast.jellyfin.http.limit
import nzbcast.jellyfin.http.respondJellyfin
import nzbcast.jellyfin.itemRef
import nzbcast.jellyfin.items.JellyfinItemPage
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.toJellyfinItem
import nzbcast.shared.MediaType

/** TMDB's recommendations, of the same kind as the title. */
internal fun Route.similarRoutes(
    images: ItemImages,
    catalog: BrowseCatalog,
) {
    for (path in BrowsePath.SIMILAR_PATHS) {
        jellyfinGet(path) {
            val similar = when (val ref = itemRef(call.parameters[JellyfinPath.PARAM_ITEM_ID].orEmpty())) {
                is ItemRef.Series -> (catalog.show(ref.tmdbId) ?: return@jellyfinGet call.respondUnavailable())
                    .similar
                    .filter { it.type == MediaType.SHOW }
                    .map { it.toJellyfinItem(images) }
                is ItemRef.Movie -> (catalog.movie(ref.tmdbId) ?: return@jellyfinGet call.respondUnavailable())
                    .similar
                    .filter { it.type == MediaType.MOVIE }
                    .map { it.toJellyfinItem(images) }
                else -> emptyList()
            }
            call.respondJellyfin(JellyfinItemPage(catalog.withFavorites(similar.take(call.limit() ?: similar.size))))
        }
    }
}

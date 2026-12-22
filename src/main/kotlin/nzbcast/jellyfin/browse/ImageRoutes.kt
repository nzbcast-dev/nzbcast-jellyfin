package nzbcast.jellyfin.browse

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond
import io.ktor.server.response.respondRedirect
import io.ktor.server.routing.Route
import nzbcast.api.NzbCore
import nzbcast.jellyfin.http.JellyfinPath
import nzbcast.jellyfin.http.JellyfinQuery
import nzbcast.jellyfin.http.jellyfinGet
import nzbcast.jellyfin.http.jellyfinHead
import nzbcast.jellyfin.http.jellyfinToken
import nzbcast.jellyfin.http.query
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.images.sizedFor

/** Pictures of items, as redirects to TMDB in the size asked for. */
internal fun Route.imageRoutes(
    core: NzbCore,
    catalog: BrowseCatalog,
    images: ItemImages,
) {
    suspend fun ApplicationCall.respondImage() {
        val itemId = parameters[JellyfinPath.PARAM_ITEM_ID].orEmpty()
        val kind = parameters[JellyfinPath.PARAM_KIND].orEmpty()

        val token = jellyfinToken(
            headers = request.headers,
            query = request.queryParameters,
        )

        val url = catalog.imageUrl(
            itemId = itemId,
            kind = kind,
            signedIn = core.isSignedIn(token),
            images = images,
        ) ?: return respond(HttpStatusCode.NotFound)

        val width = (query(JellyfinQuery.MAX_WIDTH) ?: query(JellyfinQuery.FILL_WIDTH))?.toIntOrNull()
        respondRedirect(url.sizedFor(width))
    }

    for (path in BrowsePath.IMAGE_PATHS) {
        jellyfinGet(path) { call.respondImage() }
        jellyfinHead(path) { call.respondImage() }
    }
}

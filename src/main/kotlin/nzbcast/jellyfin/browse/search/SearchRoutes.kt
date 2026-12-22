package nzbcast.jellyfin.browse.search

import io.ktor.server.routing.Route
import nzbcast.api.NzbCore
import nzbcast.api.Outcome
import nzbcast.jellyfin.browse.BrowsePath
import nzbcast.jellyfin.http.JellyfinQuery
import nzbcast.jellyfin.http.jellyfinGet
import nzbcast.jellyfin.http.limit
import nzbcast.jellyfin.http.query
import nzbcast.jellyfin.http.queryValues
import nzbcast.jellyfin.http.respondJellyfin
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.types.BaseItemKind

/** Search hints, which clients show while the viewer types. */
internal fun Route.searchRoutes(
    core: NzbCore,
    images: ItemImages,
) {
    jellyfinGet(BrowsePath.SEARCH_HINTS) {
        val term = call.query(JellyfinQuery.SEARCH_TERM).orEmpty()
        if (term.isBlank()) return@jellyfinGet call.respondJellyfin(SearchHintResult(emptyList()))

        val includeTypes = call.queryValues(JellyfinQuery.INCLUDE_ITEM_TYPES).mapNotNull(BaseItemKind::parse).toSet()
        val excludeTypes = call.queryValues(JellyfinQuery.EXCLUDE_ITEM_TYPES).mapNotNull(BaseItemKind::parse).toSet()

        val hints = (core.search(term) as? Outcome.Ok)?.value?.titles.orEmpty()
            .map { it.toSearchHint(images) }
            .filter { includeTypes.isEmpty() || it.type in includeTypes }
            .filter { it.type !in excludeTypes }

        val limit = call.limit() ?: hints.size
        call.respondJellyfin(SearchHintResult(hints.take(limit)))
    }
}

package nzbcast.jellyfin.browse

import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import nzbcast.api.NzbCore
import nzbcast.jellyfin.browse.query.ItemSortBy
import nzbcast.jellyfin.browse.query.SortOrder
import nzbcast.jellyfin.http.JellyfinPath
import nzbcast.jellyfin.http.JellyfinQuery
import nzbcast.jellyfin.http.jellyfinGet
import nzbcast.jellyfin.http.query
import nzbcast.jellyfin.http.queryValues
import nzbcast.jellyfin.http.respondJellyfin
import nzbcast.jellyfin.itemRef
import nzbcast.jellyfin.items.JellyfinItem
import nzbcast.jellyfin.items.page
import nzbcast.jellyfin.items.toGenreItem
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.shared.Genre

/** TMDB's genres, as a list and by name. */
internal fun Route.genreRoutes(core: NzbCore) {
    jellyfinGet(JellyfinPath.GENRES) {
        val parent = call.query(JellyfinQuery.PARENT_ID)?.let(::itemRef)
        val types = call.queryValues(JellyfinQuery.INCLUDE_ITEM_TYPES).mapNotNull(BaseItemKind::parse)
        val scope = genreScopeOf(
            parent = parent,
            types = types,
        )

        val sortBy = call.queryValues(JellyfinQuery.SORT_BY).firstNotNullOfOrNull(ItemSortBy::parse)
        val sortOrder = call.query(JellyfinQuery.SORT_ORDER)?.let(SortOrder::parse)

        val genres = core.genres(scope).orEmpty()
            .map(Genre::toGenreItem)
            .applyItemQuery(
                sortBy = sortBy,
                sortOrder = sortOrder,
            )

        call.respondJellyfin(genres.page(call))
    }
    jellyfinGet(JellyfinPath.GENRE) {
        val name = call.parameters[JellyfinPath.PARAM_NAME].orEmpty()
        val genre = core.genres().orEmpty()
            .firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: return@jellyfinGet call.respond(HttpStatusCode.NotFound)
        call.respondJellyfin<JellyfinItem>(genre.toGenreItem())
    }
}

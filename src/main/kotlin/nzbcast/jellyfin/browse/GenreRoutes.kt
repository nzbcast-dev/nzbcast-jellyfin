package nzbcast.jellyfin.browse

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import nzbcast.api.NzbCore
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.browse.query.ItemSortBy
import nzbcast.jellyfin.browse.query.SortOrder
import nzbcast.jellyfin.http.JellyfinPath
import nzbcast.jellyfin.http.JellyfinQuery
import nzbcast.jellyfin.http.jellyfinGet
import nzbcast.jellyfin.http.query
import nzbcast.jellyfin.http.queryValues
import nzbcast.jellyfin.http.respondJellyfin
import nzbcast.jellyfin.id
import nzbcast.jellyfin.itemRef
import nzbcast.jellyfin.items.JellyfinItem
import nzbcast.jellyfin.items.page
import nzbcast.jellyfin.items.toGenreItem
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.shared.Genre

/** TMDB's genres: as a list, by name, and as what a library can be filtered by. */
internal fun Route.genreRoutes(core: NzbCore) {
    jellyfinGet(BrowsePath.GENRES) {
        val sortBy = call.queryValues(JellyfinQuery.SORT_BY).mapNotNull(ItemSortBy::parse)
        val sortOrder = call.queryValues(JellyfinQuery.SORT_ORDER).firstNotNullOfOrNull(SortOrder::parse)

        val genres = core.genresFor(call)
            .map(Genre::toGenreItem)
            .applyItemQuery(
                sortBy = sortBy,
                sortOrder = sortOrder,
            )

        call.respondJellyfin(genres.page(call))
    }
    jellyfinGet(BrowsePath.GENRE) {
        val name = call.parameters[JellyfinPath.PARAM_NAME].orEmpty()
        val genre = core.genres().orEmpty()
            .firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: return@jellyfinGet call.respond(HttpStatusCode.NotFound)
        call.respondJellyfin<JellyfinItem>(genre.toGenreItem())
    }
    jellyfinGet(BrowsePath.ITEM_FILTERS) {
        val genres = core.genresFor(call).map { (val id, val name) ->
            NamedId(
                name = name,
                id = ItemRef.Genre(id).id(),
            )
        }
        call.respondJellyfin(ItemFilters(genres = genres))
    }
    jellyfinGet(BrowsePath.LEGACY_ITEM_FILTERS) {
        call.respondJellyfin(LegacyItemFilters(genres = core.genresFor(call).map { it.name }))
    }
}

/** The genres of the library or item types [call] names, or all of them. */
private suspend fun NzbCore.genresFor(call: ApplicationCall): List<Genre> {
    val scope = genreScopeOf(
        parent = call.query(JellyfinQuery.PARENT_ID)?.let(::itemRef),
        types = call.queryValues(JellyfinQuery.INCLUDE_ITEM_TYPES).mapNotNull(BaseItemKind::parse),
    )

    return genres(scope).orEmpty()
}

package nzbcast.jellyfin.browse

import nzbcast.api.NzbCore
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.browse.query.ItemsQuery
import nzbcast.jellyfin.itemRef
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.shared.MediaType

/** The one kind of title whose genres are wanted, from the library or item types asked for; null for both kinds. */
internal fun genreScopeOf(
    parent: ItemRef?,
    types: List<BaseItemKind>,
): MediaType? = when {
    parent == ItemRef.MoviesView -> MediaType.MOVIE
    parent == ItemRef.ShowsView || parent == ItemRef.AnimeView -> MediaType.SHOW
    types == listOf(BaseItemKind.MOVIE) -> MediaType.MOVIE
    types == listOf(BaseItemKind.SERIES) -> MediaType.SHOW
    else -> null
}

/** The TMDB ids of the genres [query] names: a genre as its parent, `GenreIds` GUIDs or numbers, and `Genres` names. */
internal suspend fun NzbCore.resolveGenreIds(query: ItemsQuery): List<Int> {
    val fromParent = (query.parent as? ItemRef.Genre)?.tmdbId

    val fromIds = query.genreIds.mapNotNull { raw ->
        (itemRef(raw) as? ItemRef.Genre)?.tmdbId ?: raw.toIntOrNull()
    }

    val fromNames = if (query.genreNames.isEmpty()) {
        emptyList()
    } else {
        val scope = genreScopeOf(
            parent = query.parent,
            types = query.types,
        )
        val known = genres(scope).orEmpty()
        query.genreNames.mapNotNull { requested ->
            known.firstOrNull { it.name.equals(requested, ignoreCase = true) }?.id
        }
    }

    return (listOfNotNull(fromParent) + fromIds + fromNames).distinct()
}

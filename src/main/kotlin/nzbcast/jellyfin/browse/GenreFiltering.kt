package nzbcast.jellyfin.browse

import nzbcast.api.NzbCore
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.itemRef
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.shared.MediaType

/** The one kind of title whose genres are wanted, from the library or item types asked for; null for both kinds. */
internal fun genreScopeOf(
    parent: ItemRef?,
    types: List<BaseItemKind>,
): MediaType? = when {
    parent == ItemRef.MoviesView -> MediaType.MOVIE
    parent == ItemRef.ShowsView -> MediaType.SHOW
    types == listOf(BaseItemKind.MOVIE) -> MediaType.MOVIE
    types == listOf(BaseItemKind.SERIES) -> MediaType.SHOW
    else -> null
}

/** Resolves TMDB genre ids from a genre parent, `GenreIds` GUIDs/ints, and `Genres` names. */
internal suspend fun NzbCore.resolveGenreIds(
    parent: ItemRef?,
    rawGenreIds: List<String>,
    genreNames: List<String>,
    scope: MediaType?,
): List<Int> {
    val fromParent = (parent as? ItemRef.Genre)?.tmdbId

    val fromIds = rawGenreIds
        .flatMap { it.split('|') }
        .map { it.trim() }
        .mapNotNull { raw ->
            (itemRef(raw) as? ItemRef.Genre)?.tmdbId ?: raw.toIntOrNull()
        }

    val fromNames = if (genreNames.isEmpty()) {
        emptyList()
    } else {
        val known = genres(scope).orEmpty()
        genreNames.mapNotNull { requested ->
            known.firstOrNull { it.name.equals(requested, ignoreCase = true) }?.id
        }
    }

    return (listOfNotNull(fromParent) + fromIds + fromNames).distinct()
}

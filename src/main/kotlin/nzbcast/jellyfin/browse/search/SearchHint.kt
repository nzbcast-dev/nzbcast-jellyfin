package nzbcast.jellyfin.browse.search

import kotlinx.serialization.Serializable
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.id
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.jellyfin.items.images.ImageType
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.types.JellyfinMediaType
import nzbcast.shared.MediaType
import nzbcast.shared.TitleSummary

/** One entry returned by `/Search/Hints`. */
@Serializable
internal data class SearchHint(
    val id: String,
    val itemId: String = id,
    val name: String,
    val type: BaseItemKind,
    val mediaType: JellyfinMediaType = JellyfinMediaType.VIDEO,
    val productionYear: Int? = null,
    val primaryImageTag: String? = null,
    val isFolder: Boolean = false,
    val artists: List<String> = emptyList(),
)

/** Builds a [SearchHint] from a title summary, remembering its poster in [images]. */
internal fun TitleSummary.toSearchHint(images: ItemImages): SearchHint = when (type) {
    MediaType.MOVIE -> {
        val id = ItemRef.Movie(tmdbId).id()
        SearchHint(
            id = id,
            name = name,
            type = BaseItemKind.MOVIE,
            mediaType = JellyfinMediaType.VIDEO,
            productionYear = year,
            primaryImageTag = images.put(
                itemId = id,
                kind = ImageType.PRIMARY,
                url = posterUrl,
            ),
            isFolder = false,
        )
    }
    MediaType.SHOW -> {
        val id = ItemRef.Series(tmdbId).id()
        SearchHint(
            id = id,
            name = name,
            type = BaseItemKind.SERIES,
            mediaType = JellyfinMediaType.UNKNOWN,
            productionYear = year,
            primaryImageTag = images.put(
                itemId = id,
                kind = ImageType.PRIMARY,
                url = posterUrl,
            ),
            isFolder = true,
        )
    }
}

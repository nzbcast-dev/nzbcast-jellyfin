package nzbcast.jellyfin.items

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.JellyfinServer
import nzbcast.jellyfin.id
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.jellyfin.items.types.LocationType
import nzbcast.shared.Genre

/** A genre item in Jellyfin `/Genres` and item lookup responses. */
@Serializable
@SerialName("Genre")
internal data class GenreItem(
    override val id: String,
    override val name: String,
    override val isFolder: Boolean = true,
    override val serverId: String = JellyfinServer.ID,
    override val locationType: LocationType = LocationType.FILE_SYSTEM,
    override val userData: UserItemDataDto? = null,
) : JellyfinItem {
    override val kind: BaseItemKind get() = BaseItemKind.GENRE
}

/** Builds a [GenreItem] with an encoded [ItemRef.Genre] id. */
internal fun Genre.toGenreItem(): GenreItem = GenreItem(
    id = ItemRef.Genre(id).id(),
    name = name,
)

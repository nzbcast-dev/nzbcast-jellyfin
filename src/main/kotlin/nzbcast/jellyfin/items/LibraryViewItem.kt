package nzbcast.jellyfin.items

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.JellyfinServer
import nzbcast.jellyfin.id
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.jellyfin.items.types.CollectionType
import nzbcast.jellyfin.items.types.LocationType
import nzbcast.shared.MediaType
import nzbcast.shared.TitleDetail

/** A top-level library folder returned by `/Views` and `/Items/{id}`. */
@Serializable
@SerialName("CollectionFolder")
internal data class LibraryViewItem(
    override val id: String,
    override val name: String,
    val collectionType: CollectionType,
    override val serverId: String = JellyfinServer.ID,
    override val isFolder: Boolean = true,
    override val locationType: LocationType = LocationType.FILE_SYSTEM,
) : JellyfinItem {
    override val userData: UserItemDataDto? get() = null
    override val kind: BaseItemKind get() = BaseItemKind.COLLECTION_FOLDER
}

internal fun libraryViews(): List<JellyfinItem> = listOf(showsView(), moviesView(), animeView())

internal fun showsView(): LibraryViewItem = LibraryViewItem(
    id = ItemRef.ShowsView.id(),
    name = "Shows",
    collectionType = CollectionType.TV_SHOWS,
)

internal fun moviesView(): LibraryViewItem = LibraryViewItem(
    id = ItemRef.MoviesView.id(),
    name = "Movies",
    collectionType = CollectionType.MOVIES,
)

internal fun animeView(): LibraryViewItem = LibraryViewItem(
    id = ItemRef.AnimeView.id(),
    name = "Anime",
    collectionType = CollectionType.TV_SHOWS,
)

/** The library this title is in. Anime movies are with the other movies. */
internal fun TitleDetail.libraryView(): LibraryViewItem = when {
    summary.type == MediaType.MOVIE -> moviesView()
    anime -> animeView()
    else -> showsView()
}

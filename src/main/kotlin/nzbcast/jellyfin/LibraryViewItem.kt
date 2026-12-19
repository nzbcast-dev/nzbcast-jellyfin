package nzbcast.jellyfin

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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

internal fun libraryViews(): List<JellyfinItem> = listOf(showsView(), moviesView())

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

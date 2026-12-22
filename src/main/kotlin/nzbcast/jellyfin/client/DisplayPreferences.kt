package nzbcast.jellyfin.client

import kotlinx.serialization.Serializable
import nzbcast.jellyfin.browse.query.ItemSortBy
import nzbcast.jellyfin.browse.query.SortOrder

/** Client UI display preferences returned by `/DisplayPreferences/{id}`. */
@Serializable
internal data class DisplayPreferences(
    val id: String,
    val rememberIndexing: Boolean = false,
    val primaryImageHeight: Int = 250,
    val primaryImageWidth: Int = 250,
    val sortBy: String = ItemSortBy.SORT_NAME.apiName,
    val customPrefs: Map<String, String> = emptyMap(),
    val scrollDirection: ScrollDirection = ScrollDirection.HORIZONTAL,
    val showBackdrop: Boolean = true,
    val rememberSorting: Boolean = false,
    val sortOrder: SortOrder = SortOrder.ASCENDING,
    val showSidebar: Boolean = false,
)

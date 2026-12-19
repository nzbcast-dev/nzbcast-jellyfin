package nzbcast.jellyfin

import kotlinx.serialization.Serializable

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

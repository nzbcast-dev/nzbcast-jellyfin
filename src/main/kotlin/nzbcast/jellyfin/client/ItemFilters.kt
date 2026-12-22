package nzbcast.jellyfin.client

import kotlinx.serialization.Serializable

/** Filter options returned by `/Items/Filters` and `/Items/Filters2`. */
@Serializable
internal data class ItemFilters(
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
)

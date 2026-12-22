package nzbcast.jellyfin.browse

import kotlinx.serialization.Serializable

/** What a list can be filtered by, returned by `/Items/Filters`, where genres are only names. */
@Serializable
internal data class LegacyItemFilters(
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
)

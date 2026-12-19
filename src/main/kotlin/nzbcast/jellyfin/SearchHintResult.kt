package nzbcast.jellyfin

import kotlinx.serialization.Serializable

/** Response envelope for `/Search/Hints`. */
@Serializable
internal data class SearchHintResult(
    val searchHints: List<SearchHint>,
    val totalRecordCount: Int = searchHints.size,
)

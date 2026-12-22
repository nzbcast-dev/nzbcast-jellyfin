package nzbcast.jellyfin.browse.query

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Sort directions clients pass in `/Items?SortOrder=...`. */
@Serializable
internal enum class SortOrder(val apiName: String) {
    @SerialName("Ascending")
    ASCENDING("Ascending"),

    @SerialName("Descending")
    DESCENDING("Descending"),
    ;

    companion object {
        fun parse(value: String): SortOrder? =
            entries.firstOrNull { it.apiName.equals(value, ignoreCase = true) }
    }
}

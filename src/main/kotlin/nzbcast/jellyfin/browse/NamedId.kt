package nzbcast.jellyfin.browse

import kotlinx.serialization.Serializable

/** An item's name and id, which Jellyfin calls a `NameGuidPair`. */
@Serializable
internal data class NamedId(
    val name: String,
    val id: String,
)

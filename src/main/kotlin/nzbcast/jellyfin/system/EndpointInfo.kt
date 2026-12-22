package nzbcast.jellyfin.system

import kotlinx.serialization.Serializable

/** Network locality reported by `/System/Endpoint`. */
@Serializable
internal data class EndpointInfo(
    val isLocal: Boolean = true,
    val isInNetwork: Boolean = true,
)

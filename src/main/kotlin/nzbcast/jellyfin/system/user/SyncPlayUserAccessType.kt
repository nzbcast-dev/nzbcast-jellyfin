package nzbcast.jellyfin.system.user

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** SyncPlay permissions declared on a Jellyfin `UserPolicy`. */
@Serializable
internal enum class SyncPlayUserAccessType {
    @SerialName("CreateAndJoinGroups")
    CREATE_AND_JOIN_GROUPS,

    @SerialName("JoinGroups")
    JOIN_GROUPS,

    @SerialName("None")
    NONE,
}

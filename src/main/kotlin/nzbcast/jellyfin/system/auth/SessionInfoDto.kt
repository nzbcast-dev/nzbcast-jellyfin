package nzbcast.jellyfin.system.auth

import kotlinx.serialization.Serializable
import nzbcast.jellyfin.JellyfinServer
import nzbcast.jellyfin.items.types.JellyfinMediaType

private const val EPOCH_TIMESTAMP = "1970-01-01T00:00:00Z"

@Serializable
internal data class SessionInfoDto(
    val id: String,
    val userId: String = JellyfinServer.USER_ID,
    val userName: String = JellyfinServer.USER_NAME,
    val serverId: String = JellyfinServer.ID,
    val isActive: Boolean = true,
    val playableMediaTypes: List<JellyfinMediaType> = listOf(JellyfinMediaType.VIDEO),
    val lastActivityDate: String = EPOCH_TIMESTAMP,
    val lastPlaybackCheckIn: String = EPOCH_TIMESTAMP,
    val supportsMediaControl: Boolean = false,
    val supportsRemoteControl: Boolean = false,
    val hasCustomDeviceName: Boolean = false,
    val supportedCommands: List<String> = emptyList(),
)

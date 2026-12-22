package nzbcast.jellyfin.system.auth

import kotlinx.serialization.Serializable
import nzbcast.jellyfin.JellyfinServer
import nzbcast.jellyfin.system.user.UserDto

@Serializable
internal data class AuthenticationResult(
    val user: UserDto = UserDto(),
    val sessionInfo: SessionInfoDto,
    val accessToken: String,
    val serverId: String = JellyfinServer.ID,
)

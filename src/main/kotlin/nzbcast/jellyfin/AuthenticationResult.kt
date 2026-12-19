package nzbcast.jellyfin

import kotlinx.serialization.Serializable

@Serializable
internal data class AuthenticationResult(
    val user: UserDto = UserDto(),
    val sessionInfo: SessionInfoDto,
    val accessToken: String,
    val serverId: String = JellyfinServer.ID,
)

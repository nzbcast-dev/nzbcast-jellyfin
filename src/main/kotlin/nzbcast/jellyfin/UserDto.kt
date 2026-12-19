package nzbcast.jellyfin

import kotlinx.serialization.Serializable

@Serializable
internal data class UserDto(
    val name: String = JellyfinServer.USER_NAME,
    val serverId: String = JellyfinServer.ID,
    val serverName: String = JellyfinServer.NAME,
    val id: String = JellyfinServer.USER_ID,
    val hasPassword: Boolean = false,
    val hasConfiguredPassword: Boolean = false,
    val enableAutoLogin: Boolean = true,
    val policy: UserPolicy = UserPolicy(),
    val configuration: UserConfiguration = UserConfiguration(),
)

package nzbcast.jellyfin.system.auth

import kotlinx.serialization.Serializable

/** A client's sign-in: [username] is ignored, since there is one user, and [pw] is the server's password. */
@Serializable
internal data class AuthenticateUserByName(
    val username: String? = null,
    val pw: String? = null,
)

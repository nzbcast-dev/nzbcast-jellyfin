package nzbcast.jellyfin.system

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import nzbcast.api.NzbCore
import nzbcast.jellyfin.JellyfinServer
import nzbcast.jellyfin.system.user.UserDto
import nzbcast.jellyfin.http.JellyfinHeader
import nzbcast.jellyfin.http.jellyfinGet
import nzbcast.jellyfin.http.jellyfinPost
import nzbcast.jellyfin.http.mediaBrowserField
import nzbcast.jellyfin.http.receiveJellyfin
import nzbcast.jellyfin.http.respondJellyfin
import nzbcast.jellyfin.system.auth.AuthenticateUserByName
import nzbcast.jellyfin.system.auth.AuthenticationResult
import nzbcast.jellyfin.system.auth.SessionInfoDto

private const val DEFAULT_DEVICE_ID = "nzbcast"

/**
 * Finding the server, inspecting sessions and signing in. Any name signs in as the one user, with the server's
 * password. Until the password is set on the server's settings page, signing in is refused.
 */
internal fun Route.systemRoutes(
    core: NzbCore,
    basePath: String = "",
) {
    fun user() = UserDto(
        hasPassword = true,
        hasConfiguredPassword = true,
    )

    jellyfinGet("/System/Info/Public") {
        call.respondJellyfin(PublicSystemInfo(localAddress = call.jellyfinAddress(basePath)))
    }
    jellyfinGet("/System/Info") { call.respondJellyfin(SystemInfo(localAddress = call.jellyfinAddress(basePath))) }
    jellyfinGet("/System/Endpoint") { call.respondJellyfin(EndpointInfo()) }
    jellyfinGet("/System/Ping") { call.respondText("\"${JellyfinServer.PRODUCT_NAME}\"") }

    jellyfinGet("/Sessions") { call.respondJellyfin(listOf(SessionInfoDto(id = call.deviceId()))) }
    jellyfinPost("/Sessions/Logout") { call.respond(HttpStatusCode.NoContent) }

    jellyfinGet("/Users/Public") { call.respondJellyfin(listOf(user())) }
    jellyfinPost("/Users/AuthenticateByName") {
        val password = call.receiveJellyfin<AuthenticateUserByName>().pw.orEmpty()
        val token = core.signIn(password)

        if (token == null) {
            // The length only, never the password, so a client sending something else shows in the log.
            println("Jellyfin sign-in refused: wrong password, ${password.length} characters")
            return@jellyfinPost call.respond(HttpStatusCode.Unauthorized)
        }

        call.respondJellyfin(
            AuthenticationResult(
                user = user(),
                sessionInfo = SessionInfoDto(id = call.deviceId()),
                accessToken = token,
            ),
        )
    }

    jellyfinGet("/Users/Me") { call.respondJellyfin(user()) }
    jellyfinGet("/Users/{userId}") { call.respondJellyfin(user()) }
}

/** The address clients reach this API at, as they asked for it. */
internal fun ApplicationCall.jellyfinAddress(basePath: String = ""): String =
    "http://${request.headers[HttpHeaders.Host].orEmpty()}$basePath"

/** The DeviceId in the client's `Authorization: MediaBrowser ...` header, which names its session. */
private fun ApplicationCall.deviceId(): String =
    request.headers[HttpHeaders.Authorization]
        ?.let {
            mediaBrowserField(
                header = it,
                name = JellyfinHeader.DEVICE_ID_FIELD,
            )
        }
        ?.ifEmpty { null }
        ?: DEFAULT_DEVICE_ID

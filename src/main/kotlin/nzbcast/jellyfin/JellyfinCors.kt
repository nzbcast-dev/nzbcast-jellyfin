package nzbcast.jellyfin

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.createRouteScopedPlugin
import io.ktor.server.application.install
import io.ktor.server.request.path
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.RouteSelector
import io.ktor.server.routing.RouteSelectorEvaluation
import io.ktor.server.routing.RoutingResolveContext
import io.ktor.server.routing.options

private const val PLUGIN_NAME = "JellyfinCors"
private const val ALLOW_ALL_ORIGINS = "*"
private const val ALLOWED_METHODS = "GET, POST, DELETE, HEAD, OPTIONS"

private val ALLOWED_HEADERS = listOf(
    JellyfinHeader.AUTHORIZATION,
    JellyfinHeader.EMBY_AUTHORIZATION,
    JellyfinHeader.EMBY_TOKEN,
    JellyfinHeader.MEDIA_BROWSER_TOKEN,
    HttpHeaders.ContentType,
).joinToString(", ")

private val SERVER_PATHS = setOf("/", "/health", "/settings", "/signin", "/logs", "/logs.txt", "/stream")

internal fun isServerPath(path: String): Boolean {
    val normalized = path.lowercase()
    return normalized in SERVER_PATHS || normalized.startsWith(JellyfinPath.STREAM_PREFIX)
}

/**
 * Adds CORS headers and OPTIONS preflight handling to Jellyfin routes only, leaving the server's own routes untouched.
 */
internal fun Route.jellyfinCors(build: Route.() -> Unit): Route {
    val cors = createChild(JellyfinCorsSelector)
    cors.install(
        createRouteScopedPlugin(PLUGIN_NAME) {
            onCall { call ->
                if (isServerPath(call.request.path())) return@onCall
                call.response.header(
                    name = HttpHeaders.AccessControlAllowOrigin,
                    value = ALLOW_ALL_ORIGINS,
                )
                call.response.header(
                    name = HttpHeaders.AccessControlAllowMethods,
                    value = ALLOWED_METHODS,
                )
                call.response.header(
                    name = HttpHeaders.AccessControlAllowHeaders,
                    value = ALLOWED_HEADERS,
                )
            }
        },
    )
    cors.options(JellyfinPath.CATCH_ALL) {
        if (isServerPath(call.request.path())) return@options call.respond(HttpStatusCode.MethodNotAllowed)
        call.respond(HttpStatusCode.NoContent)
    }
    cors.build()
    return cors
}

private object JellyfinCorsSelector : RouteSelector() {
    override suspend fun evaluate(
        context: RoutingResolveContext,
        segmentIndex: Int,
    ): RouteSelectorEvaluation = RouteSelectorEvaluation.Transparent

    override fun toString() = "(jellyfin cors)"
}

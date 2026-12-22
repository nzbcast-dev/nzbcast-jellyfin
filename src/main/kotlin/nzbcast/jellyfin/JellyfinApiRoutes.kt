package nzbcast.jellyfin

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.request.uri
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.route
import nzbcast.api.NzbCore
import nzbcast.jellyfin.browse.browseRoutes
import nzbcast.jellyfin.browse.continueRoutes
import nzbcast.jellyfin.browse.suggestionsRoutes
import nzbcast.jellyfin.client.clientRoutes
import nzbcast.jellyfin.http.JellyfinPath
import nzbcast.jellyfin.http.isServerPath
import nzbcast.jellyfin.http.jellyfinCors
import nzbcast.jellyfin.http.jellyfinRoute
import nzbcast.jellyfin.http.signInRequired
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.playback.PickedStreams
import nzbcast.jellyfin.playback.playbackRoutes
import nzbcast.jellyfin.system.socketRoutes
import nzbcast.jellyfin.system.systemRoutes
import nzbcast.jellyfin.userdata.UserMarks
import nzbcast.jellyfin.userdata.userDataRoutes

private val IGNORED_UNANSWERED_PATHS = setOf("/favicon.ico", "/robots.txt")

internal fun shouldLogUnanswered(path: String): Boolean =
    !isServerPath(path) && path.lowercase() !in IGNORED_UNANSWERED_PATHS

/**
 * The part of Jellyfin's API that Jellyfin apps such as Swiftfin need, served at both http://<server>:8700 and
 * http://<server>:8700/jellyfin. Requests it does not answer yet are logged, which is how the next piece is chosen.
 */
internal fun Route.jellyfinApiRoutes(core: NzbCore) {
    val images = ItemImages()
    val picked = PickedStreams(core)
    val marks = UserMarks(
        core = core,
        images = images,
    )

    fun Route.unansweredFallback() {
        route(JellyfinPath.CATCH_ALL) {
            handle {
                if (shouldLogUnanswered(call.request.path())) {
                    println("Jellyfin API not answered: ${call.request.httpMethod.value} ${call.request.uri}")
                }
                call.respond(HttpStatusCode.NotFound)
            }
        }
    }

    fun Route.mountJellyfin(basePath: String) {
        jellyfinCors {
            signInRequired(core) {
                systemRoutes(
                    core = core,
                    basePath = basePath,
                )
                clientRoutes()
                continueRoutes(
                    core = core,
                    images = images,
                )
                suggestionsRoutes(
                    core = core,
                    images = images,
                )
                userDataRoutes(marks)
                browseRoutes(
                    core = core,
                    images = images,
                )
                playbackRoutes(
                    core = core,
                    picked = picked,
                )
                socketRoutes()

                if (basePath.isNotEmpty()) unansweredFallback()
            }
            if (basePath.isEmpty()) unansweredFallback()
        }
    }

    mountJellyfin(basePath = "")
    jellyfinRoute(JellyfinPath.JELLYFIN_PREFIX) { mountJellyfin(basePath = JellyfinPath.JELLYFIN_PREFIX) }
}

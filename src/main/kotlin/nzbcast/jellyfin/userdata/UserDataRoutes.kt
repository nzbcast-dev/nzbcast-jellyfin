package nzbcast.jellyfin.userdata

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.http.JellyfinPath
import nzbcast.jellyfin.http.jellyfinDelete
import nzbcast.jellyfin.http.jellyfinGet
import nzbcast.jellyfin.http.jellyfinPost
import nzbcast.jellyfin.http.receiveJellyfin
import nzbcast.jellyfin.http.respondJellyfin
import nzbcast.jellyfin.itemRef

/** Reading and changing the viewer's marks: favorites, played, and removing from Resume. */
internal fun Route.userDataRoutes(marks: UserMarks) {
    /** Makes [change] to the item, then answers with all its marks, the ones the change left alone included. */
    suspend fun ApplicationCall.respondMarks(change: suspend (ItemRef) -> Boolean = { true }) {
        val ref = itemRef(parameters[JellyfinPath.PARAM_ITEM_ID].orEmpty()) ?: return respond(HttpStatusCode.NotFound)
        if (!change(ref)) return respond(HttpStatusCode.ServiceUnavailable)

        val current = marks.of(ref) ?: return respond(HttpStatusCode.ServiceUnavailable)
        respondJellyfin(current)
    }

    for (path in listOf("/UserFavoriteItems/{itemId}", "/Users/{userId}/FavoriteItems/{itemId}")) {
        jellyfinPost(path) {
            call.respondMarks { ref ->
                marks.setFavorite(
                    ref = ref,
                    favorite = true,
                )
            }
        }
        jellyfinDelete(path) {
            call.respondMarks { ref ->
                marks.setFavorite(
                    ref = ref,
                    favorite = false,
                )
            }
        }
    }

    for (path in listOf("/UserPlayedItems/{itemId}", "/Users/{userId}/PlayedItems/{itemId}")) {
        jellyfinPost(path) {
            call.respondMarks { ref ->
                marks.setPlayed(
                    ref = ref,
                    played = true,
                )
            }
        }
        jellyfinDelete(path) {
            call.respondMarks { ref ->
                marks.setPlayed(
                    ref = ref,
                    played = false,
                )
            }
        }
    }

    for (path in listOf("/UserItems/{itemId}/UserData", "/Users/{userId}/Items/{itemId}/UserData")) {
        jellyfinGet(path) { call.respondMarks() }
        jellyfinPost(path) {
            val update = call.receiveJellyfin<UpdateUserItemDataDto>()
            call.respondMarks { ref ->
                marks.update(
                    ref = ref,
                    update = update,
                )
            }
        }
    }
}

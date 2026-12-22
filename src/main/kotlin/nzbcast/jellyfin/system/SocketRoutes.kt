package nzbcast.jellyfin.system

import io.ktor.server.routing.Route
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import nzbcast.jellyfin.http.JellyfinPath
import nzbcast.jellyfin.http.jellyfinRoute
import java.util.UUID

private const val MESSAGE_FORCE_KEEP_ALIVE = "ForceKeepAlive"
private const val MESSAGE_KEEP_ALIVE = "KeepAlive"
private const val KEEP_ALIVE_INTERVAL_SECONDS = "60"

/**
 * Jellyfin's live connection, which clients keep open for remote control. Only keep-alives are answered: the server
 * tells the client to ping every 60 seconds and answers each ping.
 */
internal fun Route.socketRoutes() {
    jellyfinRoute(JellyfinPath.SOCKET) {
        webSocket {
            send(
                Frame.Text(
                    message(
                        type = MESSAGE_FORCE_KEEP_ALIVE,
                        data = KEEP_ALIVE_INTERVAL_SECONDS,
                    ),
                ),
            )
            for (frame in incoming) {
                if (frame is Frame.Text && "\"$MESSAGE_KEEP_ALIVE\"" in frame.readText()) {
                    send(Frame.Text(message(type = MESSAGE_KEEP_ALIVE)))
                }
            }
        }
    }
}

private fun message(
    type: String,
    data: String? = null,
): String {
    val dataField = data?.let { ""","Data":$it""" }.orEmpty()
    return """{"MessageType":"$type"$dataField,"MessageId":"${UUID.randomUUID().toString().replace("-", "")}"}"""
}

package nzbcast.jellyfin

import io.ktor.server.routing.Route
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import java.util.UUID

/**
 * Jellyfin's live connection, which clients keep open for remote control. Only keep-alives are answered: the server
 * tells the client to ping every 60 seconds and answers each ping.
 */
internal fun Route.socketRoutes() {
    jellyfinRoute("/socket") {
        webSocket {
            send(
                Frame.Text(
                    message(
                        type = "ForceKeepAlive",
                        data = "60",
                    ),
                ),
            )
            for (frame in incoming) {
                if (frame is Frame.Text && "\"KeepAlive\"" in frame.readText()) {
                    send(Frame.Text(message(type = "KeepAlive")))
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

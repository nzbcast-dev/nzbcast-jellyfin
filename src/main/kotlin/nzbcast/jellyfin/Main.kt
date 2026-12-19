package nzbcast.jellyfin

import nzbcast.server.runNzbcast

/** The NzbCast server with Jellyfin's API at / (and /jellyfin), for Jellyfin apps. */
fun main() = runNzbcast { core -> jellyfinApiRoutes(core) }

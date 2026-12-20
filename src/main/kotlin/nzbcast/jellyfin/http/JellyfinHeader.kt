package nzbcast.jellyfin.http

/** Authentication header and field names used by Jellyfin clients. */
internal object JellyfinHeader {
    const val AUTHORIZATION = "Authorization"
    const val EMBY_AUTHORIZATION = "X-Emby-Authorization"
    const val EMBY_TOKEN = "X-Emby-Token"
    const val MEDIA_BROWSER_TOKEN = "X-MediaBrowser-Token"
    const val TOKEN_FIELD = "Token"
    const val DEVICE_ID_FIELD = "DeviceId"
}

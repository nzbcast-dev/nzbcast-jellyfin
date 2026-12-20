package nzbcast.jellyfin.http

/** Shared route prefixes, path parameter names, and repeated URL templates for Jellyfin routes. */
internal object JellyfinPath {
    const val JELLYFIN_PREFIX = "/jellyfin"
    const val USERS_PREFIX = "/Users/{userId}"
    const val CATCH_ALL = "{...}"
    const val STREAM_PREFIX = "/stream/"

    const val PARAM_ITEM_ID = "itemId"
    const val PARAM_SERIES_ID = "seriesId"
    const val PARAM_KIND = "kind"
    const val PARAM_NAME = "name"
    const val PARAM_ID = "id"
    const val PARAM_FILE = "file"

    const val STREAM_FILE_PREFIX = "stream"
    const val ORIGINAL_FILE_PREFIX = "original"

    const val DISPLAY_PREFERENCES = "/DisplayPreferences/{id}"
    const val PLAYBACK_INFO = "/Items/{itemId}/PlaybackInfo"
    const val VIDEO_STREAM = "/Videos/{itemId}/{file}"
    const val SOCKET = "/socket"

    fun directStreamUrl(
        itemId: String,
        container: String,
    ): String = "/Videos/$itemId/$STREAM_FILE_PREFIX.$container?static=true"
}

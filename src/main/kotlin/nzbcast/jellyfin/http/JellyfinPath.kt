package nzbcast.jellyfin.http

/** What the paths of several features share: prefixes and parameter names. Each feature holds its own paths. */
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

    fun directStreamUrl(
        itemId: String,
        container: String,
    ): String = "/Videos/$itemId/$STREAM_FILE_PREFIX.$container?static=true"
}

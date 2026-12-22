package nzbcast.jellyfin.items.images

private val TMDB_WIDTH = Regex("/t/p/w(\\d+)/")

/**
 * [this] TMDB picture address at TMDB's original size when the client asks for more pixels than the stored size
 * gives, such as a 3840-wide backdrop for a hero banner. Other addresses are returned unchanged.
 */
internal fun String.sizedFor(requestedWidth: Int?): String {
    val size = TMDB_WIDTH.find(this) ?: return this
    if (requestedWidth == null || requestedWidth <= size.groupValues[1].toInt()) return this
    return replaceRange(
        range = size.range,
        replacement = "/t/p/original/",
    )
}

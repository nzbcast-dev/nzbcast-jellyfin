package nzbcast.jellyfin.items.images

import java.util.concurrent.ConcurrentHashMap

/**
 * TMDB picture addresses for items already sent to a client. Clients ask for an item's pictures by id and kind
 * (Primary, Backdrop, Logo) after listing it, so remembering them here saves a TMDB call per picture.
 */
// ponytail: grows with every item listed and never forgets; bound it if the server runs for weeks between restarts.
internal class ItemImages {
    private val urls = ConcurrentHashMap<Pair<String, ImageType>, String>()

    /** Remembers [url] as [itemId]'s [kind] picture and returns the tag clients send back for it. */
    fun put(
        itemId: String,
        kind: ImageType,
        url: String?,
    ): String? {
        url ?: return null
        urls[itemId to kind] = url
        return url.hashCode().toUInt().toString(16)
    }

    fun get(
        itemId: String,
        kind: ImageType,
    ): String? = urls[itemId.replace("-", "").lowercase() to kind]
}

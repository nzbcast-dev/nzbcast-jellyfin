package nzbcast.jellyfin.browse

import nzbcast.jellyfin.itemRef
import nzbcast.jellyfin.items.images.ImageType
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.titleKey

/**
 * The address of an item's picture: remembered from a list, or for a signed-in client looked up on TMDB, as when it
 * opens a show or movie not listed since the server started. Pictures need no token, so made-up ids from anyone else
 * spend no TMDB calls.
 */
internal suspend fun BrowseCatalog.imageUrl(
    itemId: String,
    kind: String,
    signedIn: Boolean,
    images: ItemImages,
): String? {
    val imageType = ImageType.parse(kind) ?: return null
    val remembered = images.get(
        itemId = itemId,
        kind = imageType,
    )
    if (remembered != null || !signedIn) return remembered

    // Libraries and genres have no pictures.
    val ref = itemRef(itemId) ?: return null
    if (ref.titleKey() == null) return null

    // Building the item remembers its pictures.
    item(ref)
    return images.get(
        itemId = itemId,
        kind = imageType,
    )
}

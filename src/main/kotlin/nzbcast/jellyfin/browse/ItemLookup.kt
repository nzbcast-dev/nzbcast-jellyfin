package nzbcast.jellyfin.browse

import nzbcast.jellyfin.items.JellyfinItem

/** What looking up one item came to. */
internal sealed interface ItemLookup {
    data class Found(val item: JellyfinItem) : ItemLookup

    /** There is no such item. */
    data object Missing : ItemLookup

    /** TMDB cannot be reached for the title the item belongs to. */
    data object Unavailable : ItemLookup

    companion object {
        fun of(item: JellyfinItem?): ItemLookup = if (item == null) Missing else Found(item)
    }
}

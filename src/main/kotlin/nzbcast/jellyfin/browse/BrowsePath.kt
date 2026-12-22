package nzbcast.jellyfin.browse

/** Paths for browsing, searching and continuing shows and movies. */
internal object BrowsePath {
    const val ITEMS = "/Items"
    const val LATEST_ITEMS = "/Items/Latest"
    const val ITEM = "/Items/{itemId}"
    const val ANCESTORS = "/Items/{itemId}/Ancestors"
    const val GENRES = "/Genres"
    const val GENRE = "/Genres/{name}"
    const val LEGACY_ITEM_FILTERS = "/Items/Filters"
    const val ITEM_FILTERS = "/Items/Filters2"
    const val SEARCH_HINTS = "/Search/Hints"
    const val SEASONS = "/Shows/{seriesId}/Seasons"
    const val EPISODES = "/Shows/{seriesId}/Episodes"
    const val NEXT_UP = "/Shows/NextUp"
    val RESUME_PATHS = listOf("/UserItems/Resume", "/Users/{userId}/Items/Resume")
    val SUGGESTION_PATHS = listOf("/Items/Suggestions", "/Users/{userId}/Suggestions")
    val SIMILAR_PATHS = listOf("/Items/{itemId}/Similar", "/Shows/{itemId}/Similar", "/Movies/{itemId}/Similar")
    val IMAGE_PATHS = listOf("/Items/{itemId}/Images/{kind}", "/Items/{itemId}/Images/{kind}/{index}")
}

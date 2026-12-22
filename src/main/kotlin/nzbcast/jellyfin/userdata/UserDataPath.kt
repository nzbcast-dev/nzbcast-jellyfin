package nzbcast.jellyfin.userdata

/** Paths for the viewer's marks. */
internal object UserDataPath {
    val FAVORITE_ITEM_PATHS = listOf("/UserFavoriteItems/{itemId}", "/Users/{userId}/FavoriteItems/{itemId}")
    val PLAYED_ITEM_PATHS = listOf("/UserPlayedItems/{itemId}", "/Users/{userId}/PlayedItems/{itemId}")
    val USER_DATA_PATHS = listOf("/UserItems/{itemId}/UserData", "/Users/{userId}/Items/{itemId}/UserData")
}

package nzbcast.jellyfin.client

import kotlinx.serialization.Serializable
import nzbcast.jellyfin.items.JellyfinItemPage

/** Theme media groups returned by `/Items/{itemId}/ThemeMedia`. */
@Serializable
internal data class ThemeMediaResult(
    val themeVideosResult: JellyfinItemPage = JellyfinItemPage.EMPTY,
    val themeSongsResult: JellyfinItemPage = JellyfinItemPage.EMPTY,
    val soundtrackSongsResult: JellyfinItemPage = JellyfinItemPage.EMPTY,
)

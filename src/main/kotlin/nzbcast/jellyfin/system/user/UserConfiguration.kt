package nzbcast.jellyfin.system.user

import kotlinx.serialization.Serializable

/**
 * The viewer's playback preferences, with Jellyfin's defaults. Swiftfin reads these to pick tracks. Track choices are
 * not remembered: the server picks each title's audio and subtitles from its language settings, and a remembered
 * choice from one episode (subtitles off, say) would override that on the next.
 */
@Serializable
internal data class UserConfiguration(
    val playDefaultAudioTrack: Boolean = true,
    val subtitleLanguagePreference: String = "",
    val subtitleMode: SubtitlePlaybackMode = SubtitlePlaybackMode.DEFAULT,
    val displayMissingEpisodes: Boolean = false,
    val hidePlayedInLatest: Boolean = true,
    val rememberAudioSelections: Boolean = false,
    val rememberSubtitleSelections: Boolean = false,
    val enableNextEpisodeAutoPlay: Boolean = true,
    val enableLocalPassword: Boolean = false,
    val displayCollectionsView: Boolean = false,
    val groupedFolders: List<String> = emptyList(),
    val orderedViews: List<String> = emptyList(),
    val latestItemsExcludes: List<String> = emptyList(),
    val myMediaExcludes: List<String> = emptyList(),
)

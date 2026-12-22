package nzbcast.jellyfin

/**
 * What a Jellyfin item id stands for. Ids are 32 hex digits, as Jellyfin's GUIDs are, and encode the item itself
 * (kind, TMDB id, season, episode), so nothing has to be stored to look one up.
 */
internal sealed interface ItemRef {
    data object ShowsView : ItemRef

    data object MoviesView : ItemRef

    data object AnimeView : ItemRef

    data class Genre(val tmdbId: Int) : ItemRef

    data class Movie(val tmdbId: Int) : ItemRef

    data class Series(val tmdbId: Int) : ItemRef

    data class Season(
        val tmdbId: Int,
        val season: Int,
    ) : ItemRef

    data class Episode(
        val tmdbId: Int,
        val season: Int,
        val episode: Int,
    ) : ItemRef
}

private const val SHOWS_VIEW = 0x10
private const val MOVIES_VIEW = 0x11
private const val GENRE = 0x12
private const val ANIME_VIEW = 0x13
private const val MOVIE = 0x31
private const val SERIES = 0x21
private const val SEASON = 0x22
private const val EPISODE = 0x23

/** kind (2 digits), TMDB id (8), season (4), episode (4), then zeros to 32. */
internal fun ItemRef.id(): String {
    val [kind, tmdbId, season, episode] = when (this) {
        ItemRef.ShowsView -> listOf(SHOWS_VIEW, 0, 0, 0)
        ItemRef.MoviesView -> listOf(MOVIES_VIEW, 0, 0, 0)
        ItemRef.AnimeView -> listOf(ANIME_VIEW, 0, 0, 0)
        is ItemRef.Genre -> listOf(GENRE, tmdbId, 0, 0)
        is ItemRef.Movie -> listOf(MOVIE, tmdbId, 0, 0)
        is ItemRef.Series -> listOf(SERIES, tmdbId, 0, 0)
        is ItemRef.Season -> listOf(SEASON, tmdbId, season, 0)
        is ItemRef.Episode -> listOf(EPISODE, tmdbId, season, episode)
    }
    return "%02x%08x%04x%04x".format(kind, tmdbId, season, episode).padEnd(32, '0')
}

/** Null for an id this server did not make. Clients may send the id with a GUID's dashes. */
internal fun itemRef(id: String): ItemRef? {
    val hex = id.replace("-", "").lowercase()
    if (hex.length != 32) return null

    val kind = hex.substring(0, 2).toIntOrNull(16) ?: return null
    val tmdbId = hex.substring(2, 10).toIntOrNull(16) ?: return null
    val season = hex.substring(10, 14).toIntOrNull(16) ?: return null
    val episode = hex.substring(14, 18).toIntOrNull(16) ?: return null

    return when (kind) {
        SHOWS_VIEW -> ItemRef.ShowsView
        MOVIES_VIEW -> ItemRef.MoviesView
        ANIME_VIEW -> ItemRef.AnimeView
        GENRE -> ItemRef.Genre(tmdbId)
        MOVIE -> ItemRef.Movie(tmdbId)
        SERIES -> ItemRef.Series(tmdbId)
        SEASON -> ItemRef.Season(
            tmdbId = tmdbId,
            season = season,
        )
        EPISODE -> ItemRef.Episode(
            tmdbId = tmdbId,
            season = season,
            episode = episode,
        )
        else -> null
    }
}

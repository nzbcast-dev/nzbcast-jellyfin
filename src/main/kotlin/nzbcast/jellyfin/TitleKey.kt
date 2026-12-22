package nzbcast.jellyfin

import nzbcast.api.NzbCore
import nzbcast.api.Outcome
import nzbcast.shared.MediaType
import nzbcast.shared.PlayTarget
import nzbcast.shared.TitleDetail
import nzbcast.shared.TitleSummary

/** Names one show or movie. TMDB numbers the two separately, so an id means nothing without its type. */
internal data class TitleKey(
    val type: MediaType,
    val tmdbId: Int,
)

internal fun TitleSummary.titleKey(): TitleKey = TitleKey(
    type = type,
    tmdbId = tmdbId,
)

/** The show or movie this item belongs to; null for a library or genre. */
internal fun ItemRef.titleKey(): TitleKey? = when (this) {
    ItemRef.ShowsView,
    ItemRef.MoviesView,
    ItemRef.AnimeView,
    is ItemRef.Genre -> null
    is ItemRef.Movie -> TitleKey(
        type = MediaType.MOVIE,
        tmdbId = tmdbId,
    )
    is ItemRef.Series -> showKey(tmdbId)
    is ItemRef.Season -> showKey(tmdbId)
    is ItemRef.Episode -> showKey(tmdbId)
}

/** The movie played, or the show the episode belongs to. */
internal fun PlayTarget.titleKey(): TitleKey = when (this) {
    is PlayTarget.Movie -> TitleKey(
        type = MediaType.MOVIE,
        tmdbId = tmdbId,
    )
    is PlayTarget.Episode -> showKey(tmdbId)
}

/** The show or movie in full; null when TMDB cannot be reached for it. */
internal suspend fun NzbCore.title(key: TitleKey): TitleDetail? {
    val outcome = detail(
        type = key.type,
        tmdbId = key.tmdbId,
    )
    return (outcome as? Outcome.Ok)?.value
}

private fun showKey(tmdbId: Int): TitleKey = TitleKey(
    type = MediaType.SHOW,
    tmdbId = tmdbId,
)

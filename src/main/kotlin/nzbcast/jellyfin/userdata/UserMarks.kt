package nzbcast.jellyfin.userdata

import nzbcast.api.NzbCore
import nzbcast.api.Outcome
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.id
import nzbcast.jellyfin.items.UserItemDataDto
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.toJellyfinItem
import nzbcast.jellyfin.title
import nzbcast.jellyfin.titleKey
import nzbcast.shared.PlayTarget
import nzbcast.shared.SeriesWatchedChange
import nzbcast.shared.WatchedChange

/**
 * The viewer's marks on items. A library or genre has none, and changing its marks does nothing. Each change answers
 * false when TMDB cannot be reached for the title.
 */
internal class UserMarks(
    private val core: NzbCore,
    private val images: ItemImages,
) {
    /** The marks on [ref] as they are now; null when TMDB cannot be reached. */
    suspend fun of(ref: ItemRef): UserItemDataDto? {
        val unmarked = UserItemDataDto(key = ref.id())
        val key = ref.titleKey() ?: return unmarked
        val title = core.title(key) ?: return null

        return when (ref) {
            is ItemRef.Movie -> title.toJellyfinItem(images).userData
            is ItemRef.Series -> title.toJellyfinItem(images).userData
            is ItemRef.Season -> title.seasons.firstOrNull { it.number == ref.season }
                ?.toJellyfinItem(
                    show = title,
                    images = images,
                )?.userData
            is ItemRef.Episode -> {
                val episodes = core.episodes(
                    tmdbId = ref.tmdbId,
                    season = ref.season,
                ) as? Outcome.Ok ?: return null

                episodes.value.firstOrNull { it.number == ref.episode }
                    ?.toJellyfinItem(
                        show = title,
                        images = images,
                    )?.userData
            }
            else -> null
        } ?: unmarked
    }

    /** Adds to My List or removes from it. My List holds shows and movies, so a season or episode marks its show. */
    suspend fun setFavorite(
        ref: ItemRef,
        favorite: Boolean,
    ): Boolean {
        val key = ref.titleKey() ?: return true

        if (!favorite) {
            core.removeFromMyList(
                type = key.type,
                tmdbId = key.tmdbId,
            )
            return true
        }

        val title = core.title(key) ?: return false
        core.addToMyList(title.summary)
        return true
    }

    /** Marks a movie, episode, season or whole show watched, or clears it. */
    suspend fun setPlayed(
        ref: ItemRef,
        played: Boolean,
    ): Boolean {
        val key = ref.titleKey() ?: return true
        val title = core.title(key)?.summary ?: return false

        if (ref is ItemRef.Series || ref is ItemRef.Season) {
            val change = SeriesWatchedChange(
                title = title,
                season = (ref as? ItemRef.Season)?.season,
                watched = played,
            )
            return core.setSeriesWatched(change) is Outcome.Ok
        }

        val target = when (ref) {
            is ItemRef.Episode -> PlayTarget.Episode(
                tmdbId = ref.tmdbId,
                season = ref.season,
                episode = ref.episode,
            )
            else -> PlayTarget.Movie(key.tmdbId)
        }

        core.setWatched(
            WatchedChange(
                title = title,
                target = target,
                watched = played,
            ),
        )
        return true
    }

    /**
     * Jellyfin's general change. A position of zero with no other change is how clients drop an item from Resume: here
     * it hides the title from Continue watching until it is played again.
     */
    suspend fun update(
        ref: ItemRef,
        update: UpdateUserItemDataDto,
    ): Boolean {
        val key = ref.titleKey() ?: return true

        if (update.played == null && update.isFavorite == null && update.playbackPositionTicks == 0L) {
            core.hideFromContinueWatching(
                type = key.type,
                tmdbId = key.tmdbId,
            )
        }

        val favoriteUpdated = update.isFavorite?.let { favorite ->
            setFavorite(
                ref = ref,
                favorite = favorite,
            )
        } ?: true
        val playedUpdated = update.played?.let { played ->
            setPlayed(
                ref = ref,
                played = played,
            )
        } ?: true

        return favoriteUpdated && playedUpdated
    }
}

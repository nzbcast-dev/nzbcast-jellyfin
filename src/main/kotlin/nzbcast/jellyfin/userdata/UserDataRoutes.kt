package nzbcast.jellyfin.userdata

import nzbcast.api.NzbCore
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import nzbcast.api.Outcome
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.http.JellyfinPath
import nzbcast.jellyfin.http.jellyfinDelete
import nzbcast.jellyfin.http.jellyfinGet
import nzbcast.jellyfin.http.jellyfinPost
import nzbcast.jellyfin.http.receiveJellyfin
import nzbcast.jellyfin.http.respondJellyfin
import nzbcast.jellyfin.id
import nzbcast.jellyfin.itemRef
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.UserItemDataDto
import nzbcast.jellyfin.items.toJellyfinItem
import nzbcast.shared.MediaType
import nzbcast.shared.PlayTarget
import nzbcast.shared.SeriesWatchedChange
import nzbcast.shared.WatchedChange

/**
 * The viewer's marks. A favorite is My List; a season or episode stands for its show. Played marks a movie, episode,
 * season, or whole show watched, and unmarking clears it. Removing from Resume hides from Continue watching.
 */
internal fun Route.userDataRoutes(
    core: NzbCore,
    images: ItemImages,
) {
    /**
     * False when TMDB cannot be reached for the title. My List holds shows and movies, so a season or episode marks
     * its show.
     */
    suspend fun setFavorite(
        ref: ItemRef,
        favorite: Boolean,
    ): Boolean {
        val [type, tmdbId] = titleOf(ref) ?: return true
        if (!favorite) {
            core.removeFromMyList(
                type = type,
                tmdbId = tmdbId,
            )
            return true
        }
        val title = (
            core.detail(
                type = type,
                tmdbId = tmdbId,
            ) as? Outcome.Ok
        )?.value ?: return false
        core.addToMyList(title.summary)
        return true
    }

    /** False when TMDB cannot be reached for the title. */
    suspend fun setPlayed(
        ref: ItemRef,
        played: Boolean,
    ): Boolean {
        val [type, tmdbId] = titleOf(ref) ?: return true
        val title = (
            core.detail(
                type = type,
                tmdbId = tmdbId,
            ) as? Outcome.Ok
        )?.value?.summary ?: return false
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
            else -> PlayTarget.Movie(tmdbId)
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

    /** Makes [change] to the item, then answers with all its marks, the ones the change left alone included. */
    suspend fun ApplicationCall.respondMarks(change: suspend (ItemRef) -> Boolean) {
        val ref = itemRef(parameters[JellyfinPath.PARAM_ITEM_ID].orEmpty()) ?: return respond(HttpStatusCode.NotFound)
        if (!change(ref)) return respond(HttpStatusCode.ServiceUnavailable)
        val marks = core.userData(
            ref = ref,
            images = images,
        ) ?: return respond(HttpStatusCode.ServiceUnavailable)
        respondJellyfin(marks)
    }

    for (path in listOf("/UserFavoriteItems/{itemId}", "/Users/{userId}/FavoriteItems/{itemId}")) {
        jellyfinPost(path) {
            call.respondMarks { ref ->
                setFavorite(
                    ref = ref,
                    favorite = true,
                )
            }
        }
        jellyfinDelete(path) {
            call.respondMarks { ref ->
                setFavorite(
                    ref = ref,
                    favorite = false,
                )
            }
        }
    }
    for (path in listOf("/UserPlayedItems/{itemId}", "/Users/{userId}/PlayedItems/{itemId}")) {
        jellyfinPost(path) {
            call.respondMarks { ref ->
                setPlayed(
                    ref = ref,
                    played = true,
                )
            }
        }
        jellyfinDelete(path) {
            call.respondMarks { ref ->
                setPlayed(
                    ref = ref,
                    played = false,
                )
            }
        }
    }
    for (path in listOf("/UserItems/{itemId}/UserData", "/Users/{userId}/Items/{itemId}/UserData")) {
        jellyfinGet(path) {
            val ref = itemRef(call.parameters[JellyfinPath.PARAM_ITEM_ID].orEmpty())
                ?: return@jellyfinGet call.respond(HttpStatusCode.NotFound)
            val marks = core.userData(
                ref = ref,
                images = images,
            ) ?: return@jellyfinGet call.respond(HttpStatusCode.ServiceUnavailable)
            call.respondJellyfin(marks)
        }
        // Jellyfin's general change. A position of zero with no other change is how clients drop an item from Resume:
        // here it hides the title from Continue watching until it is played again.
        jellyfinPost(path) {
            val update = call.receiveJellyfin<UpdateUserItemDataDto>()
            call.respondMarks { ref ->
                val [type, tmdbId] = titleOf(ref) ?: return@respondMarks true
                if (update.played == null && update.isFavorite == null && update.playbackPositionTicks == 0L) {
                    core.hideFromContinueWatching(
                        type = type,
                        tmdbId = tmdbId,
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
                favoriteUpdated && playedUpdated
            }
        }
    }
}

/** The viewer's marks on [ref] as they are now; null when TMDB cannot be reached. */
internal suspend fun NzbCore.userData(
    ref: ItemRef,
    images: ItemImages,
): UserItemDataDto? {
    val unmarked = UserItemDataDto(key = ref.id())
    val [type, tmdbId] = titleOf(ref) ?: return unmarked
    val title = (
        detail(
            type = type,
            tmdbId = tmdbId,
        ) as? Outcome.Ok
    )?.value ?: return null
    return when (ref) {
        is ItemRef.Movie -> title.toJellyfinItem(images).userData
        is ItemRef.Series -> title.toJellyfinItem(images).userData
        is ItemRef.Season -> title.seasons.firstOrNull { it.number == ref.season }
            ?.let {
                it.toJellyfinItem(
                    show = title,
                    images = images,
                ).userData
            }
        is ItemRef.Episode -> {
            val episodes = episodes(
                tmdbId = ref.tmdbId,
                season = ref.season,
            ) as? Outcome.Ok ?: return null
            episodes.value.firstOrNull { it.number == ref.episode }?.let {
                it.toJellyfinItem(
                    show = title,
                    images = images,
                ).userData
            }
        }
        else -> null
    } ?: unmarked
}

/** The show or movie [ref] belongs to; null for a view. */
private fun titleOf(ref: ItemRef): Pair<MediaType, Int>? = when (ref) {
    is ItemRef.Movie -> MediaType.MOVIE to ref.tmdbId
    is ItemRef.Series -> MediaType.SHOW to ref.tmdbId
    is ItemRef.Season -> MediaType.SHOW to ref.tmdbId
    is ItemRef.Episode -> MediaType.SHOW to ref.tmdbId
    else -> null
}

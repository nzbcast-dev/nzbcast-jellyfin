package nzbcast.jellyfin.browse

import nzbcast.api.NzbCore
import nzbcast.api.Outcome
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.id
import nzbcast.jellyfin.items.EpisodeItem
import nzbcast.jellyfin.items.JellyfinItem
import nzbcast.jellyfin.items.SeasonItem
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.markFavorite
import nzbcast.jellyfin.items.toJellyfinItem
import nzbcast.shared.MediaType
import nzbcast.shared.TitleDetail

/**
 * The shows and movies the browse routes list, as Jellyfin items. Lists are empty when TMDB cannot be reached; a
 * title, and the seasons and episodes that need one, are null.
 */
internal class BrowseCatalog(
    private val core: NzbCore,
    private val images: ItemImages,
) {
    suspend fun trending(type: MediaType): List<JellyfinItem> =
        core.trending(type).orEmpty().map { it.toJellyfinItem(images) }

    suspend fun byGenres(
        type: MediaType,
        genreIds: List<Int>,
    ): List<JellyfinItem> = core.byGenres(
        type = type,
        genreIds = genreIds,
    ).orEmpty().map { it.toJellyfinItem(images) }

    suspend fun search(
        query: String,
        shows: Boolean,
        movies: Boolean,
    ): List<JellyfinItem> = core.search(query).orEmpty().mapNotNull { title ->
        when (title.type) {
            MediaType.SHOW -> title.toJellyfinItem(images).takeIf { shows }
            MediaType.MOVIE -> title.toJellyfinItem(images).takeIf { movies }
        }
    }

    suspend fun movie(tmdbId: Int): TitleDetail? = detail(
        type = MediaType.MOVIE,
        tmdbId = tmdbId,
    )

    suspend fun show(tmdbId: Int): TitleDetail? = detail(
        type = MediaType.SHOW,
        tmdbId = tmdbId,
    )

    suspend fun seasons(tmdbId: Int): List<SeasonItem>? {
        val show = show(tmdbId) ?: return null
        return show.seasons.filter { it.episodeCount > 0 }.map {
            it.toJellyfinItem(
                show = show,
                images = images,
            )
        }
    }

    /** Episodes of [seasons], or of every regular season. */
    suspend fun episodes(
        tmdbId: Int,
        seasons: List<Int>?,
    ): List<EpisodeItem>? {
        val show = show(tmdbId) ?: return null
        return (seasons ?: show.seasons.filter { it.number > 0 }.map { it.number }).flatMap { season ->
            core.episodes(
                tmdbId = tmdbId,
                season = season,
            ).orEmpty().map {
                it.toJellyfinItem(
                    show = show,
                    images = images,
                )
            }
        }
    }

    /** [items] with the shows and movies in My List marked favorites, which lists from TMDB do not know. */
    suspend fun withFavorites(items: List<JellyfinItem>): List<JellyfinItem> {
        val favorites = core.myList().map { title ->
            when (title.type) {
                MediaType.SHOW -> ItemRef.Series(title.tmdbId).id()
                MediaType.MOVIE -> ItemRef.Movie(title.tmdbId).id()
            }
        }.toSet()
        return items.map { item -> if (item.id in favorites) item.markFavorite() else item }
    }

    private suspend fun detail(
        type: MediaType,
        tmdbId: Int,
    ): TitleDetail? {
        val outcome = core.detail(
            type = type,
            tmdbId = tmdbId,
        )
        return (outcome as? Outcome.Ok)?.value
    }
}

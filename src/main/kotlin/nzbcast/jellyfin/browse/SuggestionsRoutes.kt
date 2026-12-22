package nzbcast.jellyfin.browse

import io.ktor.server.routing.Route
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import nzbcast.api.NzbCore
import nzbcast.api.Outcome
import nzbcast.jellyfin.http.JellyfinQuery
import nzbcast.jellyfin.http.jellyfinGet
import nzbcast.jellyfin.http.limit
import nzbcast.jellyfin.http.queryValues
import nzbcast.jellyfin.http.respondJellyfin
import nzbcast.jellyfin.http.startIndex
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.jellyfin.items.images.ItemImages
import nzbcast.jellyfin.items.JellyfinItemPage
import nzbcast.jellyfin.items.toJellyfinItem
import nzbcast.shared.MediaType
import nzbcast.shared.TitleSummary

private const val DEFAULT_SUGGESTIONS_LIMIT = 6
private const val MAX_SUGGESTIONS_LIMIT = 20
private const val MAX_SUGGESTION_SEEDS = 4

/**
 * Suggestions for the client's home carousel: TMDB recommendations from the viewer's recent Continue watching and My
 * List titles, filled in with interleaved trending movies and shows. Each returned item is loaded in full so clients
 * get backdrop art and genres.
 */
internal fun Route.suggestionsRoutes(
    core: NzbCore,
    images: ItemImages,
) {
    for (path in listOf("/Items/Suggestions", "/Users/{userId}/Suggestions")) {
        jellyfinGet(path) {
            val types = call.queryValues(JellyfinQuery.TYPE).mapNotNull(BaseItemKind::parse).toSet()
            val startIndex = call.startIndex()
            val limit = (call.limit() ?: DEFAULT_SUGGESTIONS_LIMIT).coerceAtMost(MAX_SUGGESTIONS_LIMIT)
            call.respondJellyfin(
                core.suggestions(
                    images = images,
                    types = types,
                    startIndex = startIndex,
                    limit = limit,
                ),
            )
        }
    }
}

/** Round-robins elements across this list of lists, taking index 0 from each, then index 1, and so on. */
internal fun <T> List<List<T>>.interleave(): List<T> {
    val maxSize = maxOfOrNull { it.size } ?: return emptyList()
    return buildList {
        for (index in 0 until maxSize) {
            for (list in this@interleave) {
                if (index < list.size) add(list[index])
            }
        }
    }
}

/** Builds a paged set of personalized suggestions enriched with full detail for backdrops and genres. */
internal suspend fun NzbCore.suggestions(
    images: ItemImages,
    types: Set<BaseItemKind> = emptySet(),
    startIndex: Int = 0,
    limit: Int = DEFAULT_SUGGESTIONS_LIMIT,
): JellyfinItemPage {
    if (limit <= 0) return JellyfinItemPage.EMPTY
    val wantsMovies = types.isEmpty() || BaseItemKind.MOVIE in types
    val wantsShows = types.isEmpty() || BaseItemKind.SERIES in types
    if (!wantsMovies && !wantsShows) return JellyfinItemPage.EMPTY

    val candidates = suggestionCandidates(
        wantsMovies = wantsMovies,
        wantsShows = wantsShows,
        needed = startIndex + limit,
    )
    val pageSummaries = candidates.drop(startIndex).take(limit)
    val items = coroutineScope {
        pageSummaries.map { summary ->
            async {
                val outcome = detail(
                    type = summary.type,
                    tmdbId = summary.tmdbId,
                )
                when (outcome) {
                    is Outcome.Ok -> outcome.value.toJellyfinItem(images)
                    else -> summary.toJellyfinItem(images)
                }
            }
        }.awaitAll()
    }

    return JellyfinItemPage(
        items = items,
        totalRecordCount = candidates.size,
        startIndex = startIndex,
    )
}

private suspend fun NzbCore.suggestionCandidates(
    wantsMovies: Boolean,
    wantsShows: Boolean,
    needed: Int,
): List<TitleSummary> {
    fun TitleSummary.matchesType(): Boolean = when (type) {
        MediaType.MOVIE -> wantsMovies
        MediaType.SHOW -> wantsShows
    }

    val watching = continueWatching()
    val favorites = myList()
    val excluded = (watching + favorites).map { it.type to it.tmdbId }.toSet()
    val seeds = (watching + favorites).distinctBy { it.type to it.tmdbId }.take(MAX_SUGGESTION_SEEDS)

    val seedSimilarLists = coroutineScope {
        seeds.map { seed ->
            async {
                val outcome = detail(
                    type = seed.type,
                    tmdbId = seed.tmdbId,
                )
                (outcome as? Outcome.Ok)?.value?.similar.orEmpty()
            }
        }.awaitAll()
    }

    val fromSeeds = seedSimilarLists.interleave()
        .filter { it.matchesType() && (it.type to it.tmdbId) !in excluded }
        .distinctBy { it.type to it.tmdbId }
    if (fromSeeds.size >= needed) return fromSeeds

    val pickedKeys = excluded + fromSeeds.map { it.type to it.tmdbId }
    val trendingTypes = buildList {
        if (wantsMovies) add(MediaType.MOVIE)
        if (wantsShows) add(MediaType.SHOW)
    }
    val trendingLists = coroutineScope {
        trendingTypes.map { mediaType ->
            async { trending(mediaType).orEmpty() }
        }.awaitAll()
    }
    val fromTrending = trendingLists.interleave()
        .filter { (it.type to it.tmdbId) !in pickedKeys }
        .distinctBy { it.type to it.tmdbId }
    return fromSeeds + fromTrending
}

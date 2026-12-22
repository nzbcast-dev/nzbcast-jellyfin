package nzbcast.jellyfin

import nzbcast.api.NzbCore
import nzbcast.api.Outcome
import nzbcast.api.ProbedMedia
import nzbcast.api.TrackChoice
import nzbcast.shared.EpisodeSummary
import nzbcast.shared.Genre
import nzbcast.shared.MediaType
import nzbcast.shared.PlayRequest
import nzbcast.shared.PlayResult
import nzbcast.shared.PlayTarget
import nzbcast.shared.ProgressReport
import nzbcast.shared.Ratings
import nzbcast.shared.ResumePoint
import nzbcast.shared.SeasonSummary
import nzbcast.shared.SeriesWatchedChange
import nzbcast.shared.Source
import nzbcast.shared.TitleDetail
import nzbcast.shared.TitleSummary
import nzbcast.shared.TrendingList
import nzbcast.shared.WatchedChange

/** A server with the titles, episodes and progress a test gives it, which records what it was asked. */
internal class FakeCore : NzbCore {
    val details = mutableMapOf<Pair<MediaType, Int>, TitleDetail>()
    val seasons = mutableMapOf<Pair<Int, Int>, List<EpisodeSummary>>()
    val trendingByList = mutableMapOf<TrendingList, List<TitleSummary>>()
    val genresByType = mutableMapOf<MediaType, List<Genre>>()
    val byGenresResults = mutableMapOf<Pair<MediaType, List<Int>>, List<TitleSummary>>()
    val searchResults = mutableMapOf<Pair<String, List<Int>>, List<TitleSummary>>()
    var started = listOf<TitleSummary>()
    var saved = listOf<TitleSummary>()
    var streaming = true

    val detailCalls = mutableListOf<Pair<MediaType, Int>>()
    val seasonCalls = mutableListOf<Pair<Int, Int>>()
    val plays = mutableListOf<PlayRequest>()
    val watchedChanges = mutableListOf<WatchedChange>()
    val seriesWatchedChanges = mutableListOf<SeriesWatchedChange>()
    val hidden = mutableListOf<Pair<MediaType, Int>>()

    /** What ffprobe reads from a stream, by its id; a stream not here cannot be read. */
    val probes = mutableMapOf<String, ProbedMedia>()

    /** The tracks chosen for a stream's media; media not here lacks the ones wanted. */
    val trackChoices = mutableMapOf<ProbedMedia, TrackChoice>()

    fun addTitle(
        type: MediaType,
        tmdbId: Int,
        seasons: List<SeasonSummary> = emptyList(),
        watched: Boolean = false,
        inMyList: Boolean = false,
        resume: ResumePoint? = null,
        genres: List<String> = emptyList(),
        anime: Boolean = false,
        backdropUrl: String? = null,
        similar: List<TitleSummary> = emptyList(),
    ): TitleDetail {
        val detail = TitleDetail(
            summary = TitleSummary(
                tmdbId = tmdbId,
                type = type,
                name = "Title $tmdbId",
                year = 2020,
                posterUrl = "https://image.example/$tmdbId.jpg",
            ),
            overview = "",
            runtimeMinutes = 60,
            genres = genres,
            anime = anime,
            backdropUrl = backdropUrl,
            imdbId = null,
            ratings = Ratings(
                rottenTomatoesPercent = null,
                imdbRating = null,
            ),
            similar = similar,
            seasons = seasons,
            watched = watched,
            inMyList = inMyList,
            resume = resume,
        )
        details[type to tmdbId] = detail
        return detail
    }

    override suspend fun detail(
        type: MediaType,
        tmdbId: Int,
    ): Outcome<TitleDetail> {
        detailCalls += type to tmdbId
        return details[type to tmdbId]?.let { Outcome.Ok(it) } ?: Outcome.Unavailable(
            service = "TMDB",
            reason = "not in the test",
        )
    }

    override suspend fun episodes(
        tmdbId: Int,
        season: Int,
    ): Outcome<List<EpisodeSummary>> {
        seasonCalls += tmdbId to season
        return Outcome.Ok(seasons[tmdbId to season].orEmpty())
    }

    override suspend fun continueWatching(): List<TitleSummary> = started

    override suspend fun play(request: PlayRequest): PlayResult {
        plays += request
        val id = "stream${plays.size}"
        return PlayResult.Started(
            streamUrl = "/stream/$id",
            source = Source(
                id = "source${plays.size}",
                releaseName = "Release ${plays.size}",
                sizeBytes = 1,
                ageDays = null,
                resolution = null,
                previouslyFailed = false,
            ),
        )
    }

    override fun isStreaming(streamId: String): Boolean = streaming

    override suspend fun trending(list: TrendingList): Outcome<List<TitleSummary>> =
        Outcome.Ok(trendingByList[list].orEmpty())

    override suspend fun genres(type: MediaType?): Outcome<List<Genre>> = Outcome.Ok(
        if (type != null) {
            genresByType[type].orEmpty()
        } else {
            (genresByType[MediaType.MOVIE].orEmpty() + genresByType[MediaType.SHOW].orEmpty())
                .distinctBy { it.id }
                .sortedBy { it.name.lowercase() }
        },
    )

    override suspend fun byGenres(
        type: MediaType,
        genreIds: List<Int>,
        anime: Boolean,
    ): Outcome<List<TitleSummary>> = Outcome.Ok(
        byGenresResults[type to genreIds].orEmpty().filter { anime || details[it.type to it.tmdbId]?.anime != true },
    )

    override suspend fun search(
        query: String,
        genreIds: List<Int>,
    ): Outcome<List<TitleSummary>> = Outcome.Ok(searchResults[query to genreIds].orEmpty())

    override suspend fun recordProgress(report: ProgressReport) = Unit

    override suspend fun setWatched(change: WatchedChange) {
        watchedChanges += change
    }

    override suspend fun setSeriesWatched(change: SeriesWatchedChange): Outcome<Unit> {
        seriesWatchedChanges += change
        return Outcome.Ok(Unit)
    }

    override suspend fun hideFromContinueWatching(
        type: MediaType,
        tmdbId: Int,
    ) {
        hidden += type to tmdbId
    }

    override suspend fun myList(): List<TitleSummary> = saved

    override suspend fun addToMyList(title: TitleSummary) {
        saved += title
    }

    override suspend fun removeFromMyList(
        type: MediaType,
        tmdbId: Int,
    ) {
        saved = saved.filterNot { it.type == type && it.tmdbId == tmdbId }
    }

    override suspend fun probe(streamId: String): ProbedMedia? = probes[streamId]

    override suspend fun chooseTracks(
        target: PlayTarget,
        media: ProbedMedia,
    ): TrackChoice? = trackChoices[media]

    override fun streamPath(streamId: String): String = "/stream/$streamId"

    override suspend fun signIn(password: String): String? = null

    override fun isSignedIn(token: String?): Boolean = token != null
}

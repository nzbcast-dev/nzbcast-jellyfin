package nzbcast.jellyfin.items

import nzbcast.api.MediaTrack
import nzbcast.api.ProbedMedia
import nzbcast.api.TrackChoice
import nzbcast.jellyfin.browse.query.ItemFilter
import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.browse.query.ItemSortBy
import nzbcast.jellyfin.browse.query.SortOrder
import nzbcast.jellyfin.http.JellyfinJson
import nzbcast.jellyfin.id
import nzbcast.jellyfin.items.images.ImageType
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.jellyfin.items.types.CollectionType
import nzbcast.jellyfin.items.types.ProviderId
import nzbcast.jellyfin.playback.source.toMediaSource
import nzbcast.jellyfin.playback.stream.toSubtitleStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JellyfinEnumsTest {
    @Test
    fun `every JellyfinItem subtype serializes with its Jellyfin Type discriminator`() {
        val viewJson = JellyfinJson.encodeToString<JellyfinItem>(
            LibraryViewItem(
                id = "view-1",
                name = "Shows",
                collectionType = CollectionType.TV_SHOWS,
            ),
        )

        assertTrue(""""Type":"CollectionFolder"""" in viewJson, viewJson)
        assertTrue(""""CollectionType":"tvshows"""" in viewJson, viewJson)
        assertTrue(""""LocationType":"FileSystem"""" in viewJson, viewJson)
        assertFalse(""""UserData"""" in viewJson, viewJson)
        assertFalse(""""MediaSources"""" in viewJson, viewJson)

        val pageJson = JellyfinJson.encodeToString(
            JellyfinItemPage(
                items = listOf(
                    MovieItem(
                        id = "movie-1",
                        name = "Movie",
                        providerIds = mapOf(ProviderId.TMDB to "42"),
                        imageTags = mapOf(ImageType.PRIMARY to "tag1"),
                    ),
                    SeriesItem(
                        id = "series-1",
                        name = "Series",
                        providerIds = mapOf(ProviderId.TMDB to "99"),
                    ),
                    SeasonItem(
                        id = "season-1",
                        name = "Season 1",
                        indexNumber = 1,
                        parentId = "series-1",
                        seriesId = "series-1",
                        seriesName = "Series",
                        childCount = 10,
                    ),
                    EpisodeItem(
                        id = "episode-1",
                        name = "Pilot",
                        indexNumber = 1,
                        parentIndexNumber = 1,
                        parentId = "season-1",
                        seriesId = "series-1",
                        seriesName = "Series",
                        seasonId = "season-1",
                    ),
                    GenreItem(
                        id = ItemRef.Genre(28).id(),
                        name = "Action",
                    ),
                ),
            ),
        )

        assertTrue(""""Type":"Movie"""" in pageJson, pageJson)
        assertTrue(""""ProviderIds":{"Tmdb":"42"}""" in pageJson, pageJson)
        assertTrue(""""Container":"mkv"""" in pageJson, pageJson)
        assertTrue(""""ImageTags":{"Primary":"tag1"}""" in pageJson, pageJson)
        assertTrue(""""Type":"Series"""" in pageJson, pageJson)
        assertTrue(""""ProviderIds":{"Tmdb":"99"}""" in pageJson, pageJson)
        assertTrue(""""Type":"Season"""" in pageJson, pageJson)
        assertTrue(""""Type":"Episode"""" in pageJson, pageJson)
        assertTrue(""""Type":"Genre"""" in pageJson, pageJson)
    }

    @Test
    fun `probed media maps and serializes sealed streams and source metadata`() {
        val probed = ProbedMedia(
            container = "matroska,webm",
            video = MediaTrack.Video(
                index = 0,
                codec = "hevc",
                width = 3840,
                height = 2160,
                profile = "Main 10",
                pixelFormat = "yuv420p10le",
                frameRate = 24.0,
                bitRate = 7_000_000L,
            ),
            audio = listOf(
                MediaTrack.Audio(
                    index = 1,
                    codec = "eac3",
                    language = "eng",
                    channels = 6,
                    channelLayout = "5.1",
                    sampleRate = 48000,
                    bitRate = 640_000L,
                ),
            ),
            durationSeconds = 100.0,
            subtitles = listOf(
                MediaTrack.Subtitle(
                    index = 2,
                    codec = "subrip",
                    language = "eng",
                    forced = false,
                ),
            ),
            sizeBytes = 12345L,
            bitRate = 8_000_000L,
        )
        val sourceJson = JellyfinJson.encodeToString(
            probed.toMediaSource(
                itemId = "item-1",
                sourceId = "stream-1",
                name = "Show.S01E01.1080p.WEB-TeamAlpha",
                tracks = TrackChoice(
                    audioIndex = 1,
                    subtitleIndex = 2,
                ),
            ),
        )

        assertTrue(""""Name":"Show.S01E01.1080p.WEB-TeamAlpha"""" in sourceJson, sourceJson)
        assertTrue(
            actual = """"Id":"stream-1"""" in sourceJson,
            message = sourceJson,
        )
        assertTrue(
            actual = """"DirectStreamUrl":"/Videos/item-1/stream.mkv?static=true"""" in sourceJson,
            message = sourceJson,
        )
        assertTrue(""""Protocol":"File"""" in sourceJson, sourceJson)
        assertTrue(""""Type":"Default"""" in sourceJson, sourceJson)
        assertTrue(""""Size":12345""" in sourceJson, sourceJson)
        assertTrue(""""Bitrate":8000000""" in sourceJson, sourceJson)
        assertTrue(""""Type":"Video"""" in sourceJson, sourceJson)
        assertTrue(""""Width":3840""" in sourceJson, sourceJson)
        assertTrue(""""Height":2160""" in sourceJson, sourceJson)
        assertTrue(""""Profile":"Main 10"""" in sourceJson, sourceJson)
        assertTrue(""""PixelFormat":"yuv420p10le"""" in sourceJson, sourceJson)
        assertTrue(""""Type":"Audio"""" in sourceJson, sourceJson)
        assertTrue(""""Channels":6""" in sourceJson, sourceJson)
        assertTrue(""""SampleRate":48000""" in sourceJson, sourceJson)
        assertTrue(""""Type":"Subtitle"""" in sourceJson, sourceJson)
        assertTrue(""""DeliveryMethod":"Embed"""" in sourceJson, sourceJson)
        assertTrue(""""IsTextSubtitleStream":true""" in sourceJson, sourceJson)
        assertTrue(
            actual = """"TranscodingSubProtocol":"http"""" in sourceJson,
            message = sourceJson,
        )
        assertTrue(
            actual = """"HasSegments":false""" in sourceJson,
            message = sourceJson,
        )
        assertTrue(
            actual = """"ReadAtNativeFramerate":false""" in sourceJson,
            message = sourceJson,
        )
        assertTrue(
            actual = """"IsInterlaced":false""" in sourceJson,
            message = sourceJson,
        )
        assertTrue(
            actual = """"IsHearingImpaired":false""" in sourceJson,
            message = sourceJson,
        )
        assertTrue(
            actual = """"IsOriginal":false""" in sourceJson,
            message = sourceJson,
        )
        assertTrue(
            actual = """"SupportsExternalStream":false""" in sourceJson,
            message = sourceJson,
        )
    }

    @Test
    fun `forwards forced and hearing-impaired flags onto SubtitleStream`() {
        val track = MediaTrack.Subtitle(
            index = 3,
            codec = "ass",
            language = "eng",
            title = "English (SDH)",
            forced = false,
            hearingImpaired = true,
        )
        val stream = track.toSubtitleStream(isDefault = true)

        assertEquals(true, stream.isDefault)
        assertEquals(false, stream.isForced)
        assertEquals(true, stream.isHearingImpaired)
    }

    @Test
    fun `parses Jellyfin query enums ignoring case`() {
        assertEquals(BaseItemKind.SERIES, BaseItemKind.parse("series"))
        assertNull(BaseItemKind.parse("BoxSet"))

        assertEquals(ImageType.BACKDROP, ImageType.parse("backdrop"))
        assertNull(ImageType.parse("Banner"))

        assertEquals(ItemFilter.IS_RESUMABLE, ItemFilter.parse("isresumable"))
        assertNull(ItemFilter.parse("Unknown"))

        assertEquals(ItemSortBy.COMMUNITY_RATING, ItemSortBy.parse("communityrating"))
        assertNull(ItemSortBy.parse("Unknown"))

        assertEquals(SortOrder.DESCENDING, SortOrder.parse("descending"))
        assertNull(SortOrder.parse("Sideways"))
    }
}

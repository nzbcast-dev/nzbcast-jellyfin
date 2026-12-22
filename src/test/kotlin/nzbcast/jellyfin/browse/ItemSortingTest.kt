package nzbcast.jellyfin.browse

import nzbcast.jellyfin.browse.query.ItemSortBy
import nzbcast.jellyfin.browse.query.SortOrder
import nzbcast.jellyfin.items.MovieItem
import nzbcast.jellyfin.items.SeriesItem
import nzbcast.jellyfin.items.UserItemDataDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ItemSortingTest {
    private val bravo = SeriesItem(
        id = "b",
        name = "Bravo",
        productionYear = 2001,
        premiereDate = "2001",
        dateLastMediaAdded = "2009",
        communityRating = 9.0,
        criticRating = 10,
        officialRating = "TV-14",
        studio = "Zeta",
        runTimeTicks = 1,
        userData = UserItemDataDto(
            key = "b",
            played = true,
            lastPlayedDate = "2024",
            isFavorite = true,
        ),
    )
    private val alpha = MovieItem(
        id = "a",
        name = "Alpha",
        productionYear = 2002,
        premiereDate = "2002",
        communityRating = 5.0,
        criticRating = 90,
        officialRating = "R",
        studio = "eta",
        runTimeTicks = 2,
        userData = UserItemDataDto(
            key = "a",
            lastPlayedDate = "2025",
        ),
    )

    /** Nothing known but its name. */
    private val charlie = MovieItem(
        id = "c",
        name = "Charlie",
    )
    private val items = listOf(charlie, bravo, alpha)

    @Test
    fun `every sort Swiftfin offers is known`() {
        val offered = listOf(
            "Name", "Random", "SortName", "AirTime", "DateCreated", "DateLastContentAdded", "DatePlayed",
            "PremiereDate", "StartDate", "CommunityRating", "CriticRating", "OfficialRating", "ProductionYear",
            "AiredEpisodeOrder", "IndexNumber", "ParentIndexNumber", "SeriesSortName", "Album", "AlbumArtist",
            "Artist", "IsFavoriteOrLiked", "IsFolder", "IsPlayed", "IsUnplayed", "PlayCount", "Runtime",
            "VideoBitRate", "Studio",
        )

        for (name in offered) assertNotNull(ItemSortBy.parse(name), name)
    }

    @Test
    fun `a sort goes by its value, and items without one come last either way`() {
        val bravoFirst = listOf(
            ItemSortBy.PRODUCTION_YEAR,
            ItemSortBy.PREMIERE_DATE,
            ItemSortBy.START_DATE,
            ItemSortBy.DATE_CREATED,
            ItemSortBy.DATE_PLAYED,
            ItemSortBy.CRITIC_RATING,
            ItemSortBy.OFFICIAL_RATING,
            ItemSortBy.RUNTIME,
        )
        val alphaFirst = listOf(
            ItemSortBy.DATE_LAST_CONTENT_ADDED,
            ItemSortBy.COMMUNITY_RATING,
            ItemSortBy.STUDIO,
        )

        for (sort in bravoFirst) {
            assertEquals("bac", order(sort), sort.name)
            assertEquals("abc", order(sort, SortOrder.DESCENDING), sort.name)
        }
        for (sort in alphaFirst) {
            assertEquals("abc", order(sort), sort.name)
            assertEquals("bac", order(sort, SortOrder.DESCENDING), sort.name)
        }
    }

    @Test
    fun `a yes or no sort puts yes last, or first when descending`() {
        val yesOrNo = listOf(
            ItemSortBy.IS_FAVORITE_OR_LIKED,
            ItemSortBy.IS_FOLDER,
            ItemSortBy.IS_PLAYED,
            ItemSortBy.PLAY_COUNT,
        )

        for (sort in yesOrNo) {
            assertEquals("acb", order(sort), sort.name)
            assertEquals("bac", order(sort, SortOrder.DESCENDING), sort.name)
        }
        assertEquals("bac", order(ItemSortBy.IS_UNPLAYED))
    }

    @Test
    fun `sorts that mean nothing for a title go by name`() {
        for (sort in listOf(ItemSortBy.ALBUM, ItemSortBy.ARTIST, ItemSortBy.VIDEO_BIT_RATE, ItemSortBy.AIR_TIME)) {
            assertEquals("abc", order(sort), sort.name)
            assertEquals("cba", order(sort, SortOrder.DESCENDING), sort.name)
        }
        assertEquals("abc", order(ItemSortBy.INDEX_NUMBER))
    }

    @Test
    fun `a later sort settles ties, and random only shuffles them`() {
        val favoritesThenName = items.sortedFor(
            sortBy = listOf(ItemSortBy.IS_FAVORITE_OR_LIKED, ItemSortBy.NAME),
            sortOrder = SortOrder.DESCENDING,
        )
        assertEquals("bca", favoritesThenName.joinToString("") { it.id })

        val shuffles = List(50) {
            items.sortedFor(
                sortBy = listOf(ItemSortBy.IS_FAVORITE_OR_LIKED, ItemSortBy.RANDOM),
                sortOrder = SortOrder.DESCENDING,
            ).joinToString("") { it.id }
        }
        assertEquals(setOf("bac", "bca"), shuffles.toSet())
    }

    private fun order(
        sort: ItemSortBy,
        sortOrder: SortOrder = SortOrder.ASCENDING,
    ): String = items.sortedFor(
        sortBy = listOf(sort),
        sortOrder = sortOrder,
    ).joinToString("") { it.id }
}

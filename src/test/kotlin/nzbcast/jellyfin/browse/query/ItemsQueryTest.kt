package nzbcast.jellyfin.browse.query

import nzbcast.jellyfin.ItemRef
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.shared.MediaType
import nzbcast.shared.TrendingList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ItemsQueryTest {
    @Test
    fun `each library lists only its own trending titles, and no library lists all of them`() {
        assertEquals(listOf(TrendingList.SHOWS), ItemsQuery(parent = ItemRef.ShowsView).trendingLists)
        assertEquals(listOf(TrendingList.MOVIES), ItemsQuery(parent = ItemRef.MoviesView).trendingLists)
        assertEquals(listOf(TrendingList.ANIME), ItemsQuery(parent = ItemRef.AnimeView).trendingLists)
        assertEquals(
            expected = listOf(TrendingList.SHOWS, TrendingList.MOVIES, TrendingList.ANIME),
            actual = ItemsQuery().trendingLists,
        )
    }

    @Test
    fun `titles are shows first, and a library or the types asked for narrow them`() {
        assertEquals(listOf(MediaType.SHOW, MediaType.MOVIE), ItemsQuery().titleTypes)
        assertEquals(listOf(MediaType.SHOW), ItemsQuery(parent = ItemRef.ShowsView).titleTypes)
        assertEquals(listOf(MediaType.MOVIE), ItemsQuery(parent = ItemRef.MoviesView).titleTypes)
        assertEquals(listOf(MediaType.MOVIE), ItemsQuery(types = listOf(BaseItemKind.MOVIE)).titleTypes)
        assertEquals(emptyList(), ItemsQuery(types = listOf(BaseItemKind.EPISODE)).titleTypes)
    }

    @Test
    fun `favorites are asked for by parameter or by filter`() {
        assertTrue(ItemsQuery(isFavorite = true).wantsFavorites)
        assertTrue(ItemsQuery(filters = setOf(ItemFilter.IS_FAVORITE)).wantsFavorites)
        assertFalse(ItemsQuery(isFavorite = false).wantsFavorites)
    }

    @Test
    fun `a genre is asked for by parent, id or name`() {
        assertTrue(ItemsQuery(parent = ItemRef.Genre(35)).wantsGenre)
        assertTrue(ItemsQuery(genreIds = listOf("35")).wantsGenre)
        assertTrue(ItemsQuery(genreNames = listOf("Comedy")).wantsGenre)
        assertFalse(ItemsQuery(parent = ItemRef.ShowsView).wantsGenre)
    }
}

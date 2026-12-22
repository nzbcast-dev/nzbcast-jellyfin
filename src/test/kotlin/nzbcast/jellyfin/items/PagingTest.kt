package nzbcast.jellyfin.items

import nzbcast.jellyfin.http.toCountOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PagingTest {
    private val items = listOf("a", "b", "c").map {
        MovieItem(
            id = it,
            name = it,
        )
    }

    @Test
    fun `a negative count reads as zero`() {
        assertEquals(0, "-1".toCountOrNull())
        assertEquals(5, "5".toCountOrNull())
    }

    @Test
    fun `a count that is not a number is left out`() {
        assertNull("ten".toCountOrNull())
        assertNull(null.toCountOrNull())
    }

    @Test
    fun `a page past the end is empty`() {
        val page = items.page(
            startIndex = 5,
            limit = 2,
        )

        assertEquals(emptyList(), page.items)
        assertEquals(3, page.totalRecordCount)
    }

    @Test
    fun `a page takes the limit from the start index`() {
        val page = items.page(
            startIndex = 1,
            limit = 1,
        )

        assertEquals(listOf("b"), page.items.map { it.name })
    }
}

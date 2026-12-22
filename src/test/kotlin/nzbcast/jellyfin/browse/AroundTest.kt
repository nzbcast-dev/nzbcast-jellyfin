package nzbcast.jellyfin.browse

import kotlin.test.Test
import kotlin.test.assertEquals

class AroundTest {
    private val episodes = listOf(1, 2, 3, 4)

    @Test
    fun `an episode comes with the ones either side of it`() {
        assertEquals(listOf(1, 2, 3), episodes.around { it == 2 })
    }

    @Test
    fun `the first and last episodes have one neighbour`() {
        assertEquals(listOf(1, 2), episodes.around { it == 1 })
        assertEquals(listOf(3, 4), episodes.around { it == 4 })
    }

    @Test
    fun `an unknown episode has none`() {
        assertEquals(emptyList(), episodes.around { it == 9 })
    }
}

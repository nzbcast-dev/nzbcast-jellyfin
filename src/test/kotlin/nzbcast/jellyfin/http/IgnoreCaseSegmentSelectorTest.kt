package nzbcast.jellyfin.http

import io.ktor.server.routing.PathSegmentParameterRouteSelector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IgnoreCaseSegmentSelectorTest {
    @Test
    fun `parses mixed-case paths into identical selectors while preserving parameter names`() {
        val mixed = "/Items/{itemId}/Images/{kind}".toCaseInsensitiveSelectors()
        val lower = "/items/{itemId}/images/{kind}".toCaseInsensitiveSelectors()

        assertEquals(
            expected = lower,
            actual = mixed,
        )
        assertEquals(
            expected = listOf(
                IgnoreCaseSegmentSelector("items"),
                PathSegmentParameterRouteSelector("itemId"),
                IgnoreCaseSegmentSelector("images"),
                PathSegmentParameterRouteSelector("kind"),
            ),
            actual = mixed,
        )
    }

    @Test
    fun `matches constant segments ignoring case and rejects mismatches or out-of-bounds`() {
        assertTrue(
            listOf("Items").matchesSegmentIgnoreCase(
                segmentIndex = 0,
                expected = "items",
            ),
        )
        assertTrue(
            listOf("items").matchesSegmentIgnoreCase(
                segmentIndex = 0,
                expected = "items",
            ),
        )
        assertTrue(
            listOf("ITEMS").matchesSegmentIgnoreCase(
                segmentIndex = 0,
                expected = "items",
            ),
        )
        assertFalse(
            listOf("shows").matchesSegmentIgnoreCase(
                segmentIndex = 0,
                expected = "items",
            ),
        )
        assertFalse(
            listOf("items").matchesSegmentIgnoreCase(
                segmentIndex = 1,
                expected = "items",
            ),
        )
        assertFalse(
            listOf("items").matchesSegmentIgnoreCase(
                segmentIndex = -1,
                expected = "items",
            ),
        )
    }
}

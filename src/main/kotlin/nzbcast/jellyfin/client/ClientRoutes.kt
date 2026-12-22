package nzbcast.jellyfin.client

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import nzbcast.jellyfin.http.JellyfinPath
import nzbcast.jellyfin.http.jellyfinGet
import nzbcast.jellyfin.http.jellyfinPost
import nzbcast.jellyfin.http.respondJellyfin
import nzbcast.jellyfin.items.JellyfinItem
import nzbcast.jellyfin.items.JellyfinItemPage
import nzbcast.jellyfin.items.libraryViews

private const val QUICK_CONNECT_DISABLED = "false"

/**
 * Calls clients make on start or while browsing that NzbCast has nothing behind: answered empty so clients carry on.
 */
internal fun Route.clientRoutes() {
    for (prefix in listOf("", JellyfinPath.USERS_PREFIX)) {
        jellyfinGet("$prefix/Views") { call.respondJellyfin(JellyfinItemPage(libraryViews())) }
        jellyfinGet("$prefix/Items/{itemId}/LocalTrailers") { call.respondJellyfin(emptyList<JellyfinItem>()) }
        jellyfinGet("$prefix/Items/{itemId}/SpecialFeatures") { call.respondJellyfin(emptyList<JellyfinItem>()) }
        jellyfinGet("$prefix/Items/{itemId}/Intros") { call.respondJellyfin(JellyfinItemPage.EMPTY) }
        jellyfinGet("$prefix/Items/{itemId}/AdditionalParts") { call.respondJellyfin(JellyfinItemPage.EMPTY) }
    }

    jellyfinGet("/UserViews") { call.respondJellyfin(JellyfinItemPage(libraryViews())) }
    jellyfinGet("/Users/{userId}/GroupingOptions") { call.respondJellyfin(emptyList<String>()) }

    jellyfinGet("/Items/Counts") { call.respondJellyfin(ItemCounts()) }
    jellyfinGet("/Items/{itemId}/ThemeMedia") { call.respondJellyfin(ThemeMediaResult()) }
    jellyfinGet("/Items/{itemId}/ThemeSongs") { call.respondJellyfin(JellyfinItemPage.EMPTY) }
    jellyfinGet("/Items/{itemId}/ThemeVideos") { call.respondJellyfin(JellyfinItemPage.EMPTY) }

    jellyfinGet("/Persons") { call.respondJellyfin(JellyfinItemPage.EMPTY) }
    jellyfinGet("/Studios") { call.respondJellyfin(JellyfinItemPage.EMPTY) }
    jellyfinGet("/Years") { call.respondJellyfin(JellyfinItemPage.EMPTY) }
    jellyfinGet("/LiveTv/Programs/Recommended") { call.respondJellyfin(JellyfinItemPage.EMPTY) }

    jellyfinGet("/Localization/Cultures") { call.respondJellyfin(emptyList<String>()) }
    jellyfinGet("/Localization/Options") { call.respondJellyfin(emptyList<String>()) }
    jellyfinGet("/Localization/Countries") { call.respondJellyfin(emptyList<String>()) }
    jellyfinGet("/Localization/ParentalRatings") { call.respondJellyfin(emptyList<String>()) }

    jellyfinGet("/Items/Filters") { call.respondJellyfin(ItemFilters()) }
    jellyfinGet("/Items/Filters2") { call.respondJellyfin(ItemFilters()) }

    jellyfinGet("/Branding/Configuration") { call.respondJellyfin(BrandingConfiguration()) }
    jellyfinGet("/Branding/Css") {
        call.respondText(
            text = "",
            contentType = ContentType.Text.CSS,
        )
    }
    jellyfinGet("/Branding/Css.css") {
        call.respondText(
            text = "",
            contentType = ContentType.Text.CSS,
        )
    }

    jellyfinGet("/QuickConnect/Enabled") { call.respondText(QUICK_CONNECT_DISABLED) }

    jellyfinPost("/Sessions/Capabilities") { call.respond(HttpStatusCode.NoContent) }
    jellyfinPost("/Sessions/Capabilities/Full") { call.respond(HttpStatusCode.NoContent) }
    jellyfinPost("/ClientLog/Document") { call.respond(HttpStatusCode.NoContent) }

    jellyfinGet(JellyfinPath.DISPLAY_PREFERENCES) {
        call.respondJellyfin(DisplayPreferences(id = call.parameters[JellyfinPath.PARAM_ID].orEmpty()))
    }
    jellyfinPost(JellyfinPath.DISPLAY_PREFERENCES) { call.respond(HttpStatusCode.NoContent) }
}

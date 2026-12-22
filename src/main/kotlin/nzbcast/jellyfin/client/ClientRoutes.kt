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
        jellyfinGet("$prefix${ClientPath.VIEWS}") { call.respondJellyfin(JellyfinItemPage(libraryViews())) }
        jellyfinGet("$prefix${ClientPath.LOCAL_TRAILERS}") { call.respondJellyfin(emptyList<JellyfinItem>()) }
        jellyfinGet("$prefix${ClientPath.SPECIAL_FEATURES}") { call.respondJellyfin(emptyList<JellyfinItem>()) }
        jellyfinGet("$prefix${ClientPath.INTROS}") { call.respondJellyfin(JellyfinItemPage.EMPTY) }
        jellyfinGet("$prefix${ClientPath.ADDITIONAL_PARTS}") { call.respondJellyfin(JellyfinItemPage.EMPTY) }
    }

    jellyfinGet(ClientPath.USER_VIEWS) { call.respondJellyfin(JellyfinItemPage(libraryViews())) }
    jellyfinGet(ClientPath.GROUPING_OPTIONS) { call.respondJellyfin(emptyList<String>()) }

    jellyfinGet(ClientPath.ITEM_COUNTS) { call.respondJellyfin(ItemCounts()) }
    jellyfinGet(ClientPath.THEME_MEDIA) { call.respondJellyfin(ThemeMediaResult()) }
    jellyfinGet(ClientPath.THEME_SONGS) { call.respondJellyfin(JellyfinItemPage.EMPTY) }
    jellyfinGet(ClientPath.THEME_VIDEOS) { call.respondJellyfin(JellyfinItemPage.EMPTY) }

    jellyfinGet(ClientPath.PERSONS) { call.respondJellyfin(JellyfinItemPage.EMPTY) }
    jellyfinGet(ClientPath.STUDIOS) { call.respondJellyfin(JellyfinItemPage.EMPTY) }
    jellyfinGet(ClientPath.YEARS) { call.respondJellyfin(JellyfinItemPage.EMPTY) }
    jellyfinGet(ClientPath.RECOMMENDED_PROGRAMS) { call.respondJellyfin(JellyfinItemPage.EMPTY) }

    jellyfinGet(ClientPath.CULTURES) { call.respondJellyfin(emptyList<String>()) }
    jellyfinGet(ClientPath.LOCALIZATION_OPTIONS) { call.respondJellyfin(emptyList<String>()) }
    jellyfinGet(ClientPath.COUNTRIES) { call.respondJellyfin(emptyList<String>()) }
    jellyfinGet(ClientPath.PARENTAL_RATINGS) { call.respondJellyfin(emptyList<String>()) }

    jellyfinGet(ClientPath.ITEM_FILTERS) { call.respondJellyfin(ItemFilters()) }
    jellyfinGet(ClientPath.ITEM_FILTERS_2) { call.respondJellyfin(ItemFilters()) }

    jellyfinGet(ClientPath.BRANDING_CONFIGURATION) { call.respondJellyfin(BrandingConfiguration()) }
    jellyfinGet(ClientPath.BRANDING_CSS) {
        call.respondText(
            text = "",
            contentType = ContentType.Text.CSS,
        )
    }
    jellyfinGet(ClientPath.BRANDING_CSS_FILE) {
        call.respondText(
            text = "",
            contentType = ContentType.Text.CSS,
        )
    }

    jellyfinGet(ClientPath.QUICK_CONNECT_ENABLED) { call.respondText(QUICK_CONNECT_DISABLED) }

    jellyfinPost(ClientPath.CAPABILITIES) { call.respond(HttpStatusCode.NoContent) }
    jellyfinPost(ClientPath.FULL_CAPABILITIES) { call.respond(HttpStatusCode.NoContent) }
    jellyfinPost(ClientPath.CLIENT_LOG) { call.respond(HttpStatusCode.NoContent) }

    jellyfinGet(ClientPath.DISPLAY_PREFERENCES) {
        call.respondJellyfin(DisplayPreferences(id = call.parameters[JellyfinPath.PARAM_ID].orEmpty()))
    }
    jellyfinPost(ClientPath.DISPLAY_PREFERENCES) { call.respond(HttpStatusCode.NoContent) }
}

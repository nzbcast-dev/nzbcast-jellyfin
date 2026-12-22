package nzbcast.jellyfin.system

import nzbcast.jellyfin.browse.ItemFilters
import nzbcast.jellyfin.browse.LegacyItemFilters
import nzbcast.jellyfin.browse.NamedId
import nzbcast.jellyfin.browse.search.SearchHint
import nzbcast.jellyfin.client.BrandingConfiguration
import nzbcast.jellyfin.client.DisplayPreferences
import nzbcast.jellyfin.client.ItemCounts
import nzbcast.jellyfin.client.ThemeMediaResult
import nzbcast.jellyfin.http.JellyfinJson
import nzbcast.jellyfin.items.types.BaseItemKind
import nzbcast.jellyfin.items.UserItemDataDto
import nzbcast.jellyfin.system.auth.AuthenticationResult
import nzbcast.jellyfin.system.auth.SessionInfoDto
import nzbcast.jellyfin.system.user.UserConfiguration
import kotlin.test.Test
import kotlin.test.assertTrue

class SystemAndClientModelsTest {
    @Test
    fun `system and client models serialize to expected Jellyfin JSON`() {
        val systemJson = JellyfinJson.encodeToString(SystemInfo(localAddress = "http://nzbcast.local"))

        assertTrue(""""LocalAddress":"http://nzbcast.local"""" in systemJson, systemJson)
        assertTrue(""""Version":"12.0.0"""" in systemJson, systemJson)
        assertTrue(""""WebSocketPortNumber":8700""" in systemJson, systemJson)
        assertTrue(""""HasPendingRestart":false""" in systemJson, systemJson)
        assertTrue(
            actual = """"IsShuttingDown":false""" in systemJson,
            message = systemJson,
        )

        val endpointJson = JellyfinJson.encodeToString(EndpointInfo())

        assertTrue(""""IsLocal":true""" in endpointJson, endpointJson)
        assertTrue(""""IsInNetwork":true""" in endpointJson, endpointJson)

        val countsJson = JellyfinJson.encodeToString(ItemCounts())

        assertTrue(""""MovieCount":0""" in countsJson, countsJson)
        assertTrue(""""ItemCount":0""" in countsJson, countsJson)

        val themeJson = JellyfinJson.encodeToString(ThemeMediaResult())

        assertTrue(""""ThemeVideosResult":{"Items":[],"TotalRecordCount":0,"StartIndex":0}""" in themeJson, themeJson)
        assertTrue(""""ThemeSongsResult":{"Items":[],"TotalRecordCount":0,"StartIndex":0}""" in themeJson, themeJson)

        val filtersJson = JellyfinJson.encodeToString(
            ItemFilters(
                genres = listOf(
                    NamedId(
                        name = "Comedy",
                        id = "genre-1",
                    ),
                ),
            ),
        )

        assertTrue(""""Genres":[{"Name":"Comedy","Id":"genre-1"}]""" in filtersJson, filtersJson)
        assertTrue(""""Tags":[]""" in filtersJson, filtersJson)

        val legacyFiltersJson = JellyfinJson.encodeToString(LegacyItemFilters(genres = listOf("Comedy")))

        assertTrue(""""Genres":["Comedy"]""" in legacyFiltersJson, legacyFiltersJson)

        val brandingJson = JellyfinJson.encodeToString(BrandingConfiguration())

        assertTrue(""""SplashscreenEnabled":false""" in brandingJson, brandingJson)

        val prefsJson = JellyfinJson.encodeToString(DisplayPreferences(id = "usersettings"))

        assertTrue(""""Id":"usersettings"""" in prefsJson, prefsJson)
        assertTrue(""""SortBy":"SortName"""" in prefsJson, prefsJson)
        assertTrue(""""CustomPrefs":{}""" in prefsJson, prefsJson)
        assertTrue(
            actual = """"ScrollDirection":"Horizontal"""" in prefsJson,
            message = prefsJson,
        )
        assertTrue(
            actual = """"SortOrder":"Ascending"""" in prefsJson,
            message = prefsJson,
        )

        val configJson = JellyfinJson.encodeToString(UserConfiguration())

        assertTrue(""""SubtitleMode":"Default"""" in configJson, configJson)

        val authenticationJson = JellyfinJson.encodeToString(
            AuthenticationResult(
                sessionInfo = SessionInfoDto(id = "session-1"),
                accessToken = "token-1",
            ),
        )

        assertTrue(
            actual = """"SyncPlayAccess":"None"""" in authenticationJson,
            message = authenticationJson,
        )
        assertTrue(
            actual = """"EnableAllDevices":true""" in authenticationJson,
            message = authenticationJson,
        )
        assertTrue(
            actual = """"InvalidLoginAttemptCount":0""" in authenticationJson,
            message = authenticationJson,
        )
        assertTrue(
            actual = """"SupportsMediaControl":false""" in authenticationJson,
            message = authenticationJson,
        )
        assertTrue(
            actual = """"PlayableMediaTypes":["Video"]""" in authenticationJson,
            message = authenticationJson,
        )
        assertTrue(
            actual = """"LastActivityDate":"1970-01-01T00:00:00Z"""" in authenticationJson,
            message = authenticationJson,
        )
        assertTrue(
            actual = """"SupportedCommands":[]""" in authenticationJson,
            message = authenticationJson,
        )

        val userDataJson = JellyfinJson.encodeToString(
            UserItemDataDto(
                key = "abc",
                played = true,
            ),
        )

        assertTrue(
            actual = """"ItemId":"abc"""" in userDataJson,
            message = userDataJson,
        )
        assertTrue(
            actual = """"PlayCount":1""" in userDataJson,
            message = userDataJson,
        )

        val searchHintJson = JellyfinJson.encodeToString(
            SearchHint(
                id = "movie-1",
                name = "Movie",
                type = BaseItemKind.MOVIE,
            ),
        )

        assertTrue(
            actual = """"Artists":[]""" in searchHintJson,
            message = searchHintJson,
        )
    }
}

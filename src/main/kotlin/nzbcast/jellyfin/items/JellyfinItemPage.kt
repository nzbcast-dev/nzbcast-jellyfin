package nzbcast.jellyfin.items

import io.ktor.server.application.ApplicationCall
import kotlinx.serialization.Serializable
import nzbcast.jellyfin.http.limit
import nzbcast.jellyfin.http.startIndex

@Serializable
internal data class JellyfinItemPage(
    val items: List<JellyfinItem>,
    val totalRecordCount: Int = items.size,
    val startIndex: Int = 0,
) {
    companion object {
        val EMPTY = JellyfinItemPage(emptyList())
    }
}

/** The part of [this] the client asked for with StartIndex and Limit. */
internal fun List<JellyfinItem>.page(call: ApplicationCall): JellyfinItemPage = page(
    startIndex = call.startIndex(),
    limit = call.limit(),
)

internal fun List<JellyfinItem>.page(
    startIndex: Int,
    limit: Int?,
    totalRecordCount: Int = size,
): JellyfinItemPage = JellyfinItemPage(
    items = drop(startIndex).take(limit ?: size),
    totalRecordCount = totalRecordCount,
    startIndex = startIndex,
)

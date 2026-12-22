package nzbcast.jellyfin.items.types

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The item types Jellyfin exposes for library views, shows and movies. */
@Serializable
internal enum class BaseItemKind(val apiName: String) {
    @SerialName("CollectionFolder")
    COLLECTION_FOLDER("CollectionFolder"),

    @SerialName("Movie")
    MOVIE("Movie"),

    @SerialName("Series")
    SERIES("Series"),

    @SerialName("Season")
    SEASON("Season"),

    @SerialName("Episode")
    EPISODE("Episode"),

    @SerialName("Genre")
    GENRE("Genre"),
    ;

    companion object {
        fun parse(value: String): BaseItemKind? =
            entries.firstOrNull { it.apiName.equals(value, ignoreCase = true) }
    }
}

package nzbcast.jellyfin.items.images

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Picture slots on Jellyfin items and image endpoints. */
@Serializable
internal enum class ImageType(val apiName: String) {
    @SerialName("Primary")
    PRIMARY("Primary"),

    @SerialName("Backdrop")
    BACKDROP("Backdrop"),

    @SerialName("Logo")
    LOGO("Logo"),
    ;

    companion object {
        fun parse(value: String): ImageType? =
            entries.firstOrNull { it.apiName.equals(value, ignoreCase = true) }
    }
}

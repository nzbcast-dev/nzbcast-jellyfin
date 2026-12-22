package nzbcast.jellyfin.userdata

import kotlinx.serialization.Serializable

/** A client's change to its marks on an item. Fields left out stay as they are. */
@Serializable
internal data class UpdateUserItemDataDto(
    val played: Boolean? = null,
    val isFavorite: Boolean? = null,
    val playbackPositionTicks: Long? = null,
)

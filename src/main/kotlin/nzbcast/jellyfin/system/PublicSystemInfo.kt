package nzbcast.jellyfin.system

import kotlinx.serialization.Serializable
import nzbcast.jellyfin.JellyfinServer

@Serializable
internal data class PublicSystemInfo(
    val localAddress: String,
    val serverName: String = JellyfinServer.NAME,
    val version: String = JellyfinServer.VERSION,
    val productName: String = JellyfinServer.PRODUCT_NAME,
    val operatingSystem: String = "",
    val id: String = JellyfinServer.ID,
    val startupWizardCompleted: Boolean = true,
)

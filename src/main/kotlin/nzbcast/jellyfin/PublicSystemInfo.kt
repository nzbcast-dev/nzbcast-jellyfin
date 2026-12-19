package nzbcast.jellyfin

import kotlinx.serialization.Serializable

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

package nzbcast.jellyfin.system

import kotlinx.serialization.Serializable
import nzbcast.jellyfin.JellyfinServer

/** Full server details returned by `/System/Info`. */
@Serializable
internal data class SystemInfo(
    val localAddress: String,
    val serverName: String = JellyfinServer.NAME,
    val version: String = JellyfinServer.VERSION,
    val productName: String = JellyfinServer.PRODUCT_NAME,
    val operatingSystem: String = "",
    val id: String = JellyfinServer.ID,
    val startupWizardCompleted: Boolean = true,
    val canSelfRestart: Boolean = false,
    val canLaunchWebBrowser: Boolean = false,
    val hasPendingRestart: Boolean = false,
    val isShuttingDown: Boolean = false,
    val hasUpdateAvailable: Boolean = false,
    val supportsLibraryMonitor: Boolean = false,
    val webSocketPortNumber: Int = 8700,
)

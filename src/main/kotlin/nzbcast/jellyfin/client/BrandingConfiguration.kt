package nzbcast.jellyfin.client

import kotlinx.serialization.Serializable

/** Branding settings returned by `/Branding/Configuration`. */
@Serializable
internal data class BrandingConfiguration(
    val splashscreenEnabled: Boolean = false,
)

package nzbcast.jellyfin.system.user

import kotlinx.serialization.Serializable

/** What the one user may do: play everything, change nothing on the server. */
@Serializable
internal data class UserPolicy(
    val isAdministrator: Boolean = false,
    val isHidden: Boolean = false,
    val isDisabled: Boolean = false,
    val enableAllFolders: Boolean = true,
    val enableMediaPlayback: Boolean = true,
    val enableAudioPlaybackTranscoding: Boolean = true,
    val enableVideoPlaybackTranscoding: Boolean = true,
    val enablePlaybackRemuxing: Boolean = true,
    val enableContentDeletion: Boolean = false,
    val enableContentDownloading: Boolean = false,
    val enableRemoteAccess: Boolean = true,
    val enableUserPreferenceAccess: Boolean = true,
    val enableRemoteControlOfOtherUsers: Boolean = false,
    val enableSharedDeviceControl: Boolean = false,
    val enableLiveTvManagement: Boolean = false,
    val enableLiveTvAccess: Boolean = false,
    val forceRemoteSourceTranscoding: Boolean = false,
    val enableSyncTranscoding: Boolean = false,
    val enableMediaConversion: Boolean = false,
    val enableAllDevices: Boolean = true,
    val enableAllChannels: Boolean = false,
    val invalidLoginAttemptCount: Int = 0,
    val loginAttemptsBeforeLockout: Int = -1,
    val maxActiveSessions: Int = 0,
    val enablePublicSharing: Boolean = false,
    val remoteClientBitrateLimit: Int = 0,
    val authenticationProviderId: String = "Jellyfin.Server.Implementations.Users.DefaultAuthenticationProvider",
    val passwordResetProviderId: String = "Jellyfin.Server.Implementations.Users.DefaultPasswordResetProvider",
    val syncPlayAccess: SyncPlayUserAccessType = SyncPlayUserAccessType.NONE,
)

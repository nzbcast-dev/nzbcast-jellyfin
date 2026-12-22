package nzbcast.jellyfin.playback

/** Paths for choosing, streaming and reporting playback. */
internal object PlaybackPath {
    const val PLAYBACK_INFO = "/Items/{itemId}/PlaybackInfo"
    const val VIDEO_STREAM = "/Videos/{itemId}/{file}"
    const val BITRATE_TEST = "/Playback/BitrateTest"
    const val PLAYING_STOPPED = "/Sessions/Playing/Stopped"
    const val MEDIA_SEGMENTS = "/MediaSegments/{itemId}"
    const val ACTIVE_ENCODINGS = "/Videos/ActiveEncodings"
    val PLAYING_PATHS = listOf("/Sessions/Playing", "/Sessions/Playing/Progress")

    const val ORIGINAL_FILE_PREFIX = "original"
}

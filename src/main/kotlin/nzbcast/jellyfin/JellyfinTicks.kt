package nzbcast.jellyfin

/** Jellyfin counts time in ticks of 100 nanoseconds. */
internal const val TICKS_PER_SECOND = 10_000_000L
internal const val TICKS_PER_MINUTE = 60 * TICKS_PER_SECOND

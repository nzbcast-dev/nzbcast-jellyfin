package nzbcast.jellyfin.browse.query

/** What a sort reads that a listed title may lack. */
internal enum class SortNeeds {
    NOTHING,

    /** TMDB's lists have it, but My List does not keep it. */
    RELEASE_DATE,

    /** Only a title loaded in full has it. */
    DETAILS,
}

package nzbcast.jellyfin.browse.query

/** Sort keys clients pass in `/Items?SortBy=...`, and what a listed title must be loaded in full for. */
internal enum class ItemSortBy(
    val apiName: String,
    val needs: SortNeeds = SortNeeds.NOTHING,
) {
    SORT_NAME("SortName"),
    NAME("Name"),
    SERIES_SORT_NAME("SeriesSortName"),
    RANDOM("Random"),
    PRODUCTION_YEAR("ProductionYear"),
    PREMIERE_DATE("PremiereDate", SortNeeds.RELEASE_DATE),
    START_DATE("StartDate", SortNeeds.RELEASE_DATE),
    DATE_CREATED("DateCreated", SortNeeds.RELEASE_DATE),
    DATE_LAST_CONTENT_ADDED("DateLastContentAdded", SortNeeds.DETAILS),
    DATE_PLAYED("DatePlayed", SortNeeds.DETAILS),
    SERIES_DATE_PLAYED("SeriesDatePlayed", SortNeeds.DETAILS),
    COMMUNITY_RATING("CommunityRating", SortNeeds.DETAILS),
    CRITIC_RATING("CriticRating", SortNeeds.DETAILS),
    OFFICIAL_RATING("OfficialRating", SortNeeds.DETAILS),
    IS_FAVORITE_OR_LIKED("IsFavoriteOrLiked"),
    IS_FOLDER("IsFolder"),
    IS_PLAYED("IsPlayed", SortNeeds.DETAILS),
    IS_UNPLAYED("IsUnplayed", SortNeeds.DETAILS),
    PLAY_COUNT("PlayCount", SortNeeds.DETAILS),
    RUNTIME("Runtime", SortNeeds.DETAILS),
    STUDIO("Studio", SortNeeds.DETAILS),
    AIRED_EPISODE_ORDER("AiredEpisodeOrder"),
    PARENT_INDEX_NUMBER("ParentIndexNumber"),
    INDEX_NUMBER("IndexNumber"),
    AIR_TIME("AirTime"),
    ALBUM("Album"),
    ALBUM_ARTIST("AlbumArtist"),
    ARTIST("Artist"),
    VIDEO_BIT_RATE("VideoBitRate"),
    ;

    companion object {
        fun parse(value: String): ItemSortBy? =
            entries.firstOrNull { it.apiName.equals(value, ignoreCase = true) }
    }
}

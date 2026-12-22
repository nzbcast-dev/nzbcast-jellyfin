package nzbcast.jellyfin.browse.query

/** Sort keys clients pass in `/Items?SortBy=...`. */
internal enum class ItemSortBy(val apiName: String) {
    SORT_NAME("SortName"),
    NAME("Name"),
    PRODUCTION_YEAR("ProductionYear"),
    COMMUNITY_RATING("CommunityRating"),
    PREMIERE_DATE("PremiereDate"),
    DATE_PLAYED("DatePlayed"),
    RANDOM("Random"),
    ;

    companion object {
        fun parse(value: String): ItemSortBy? =
            entries.firstOrNull { it.apiName.equals(value, ignoreCase = true) }
    }
}

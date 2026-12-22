package nzbcast.jellyfin.browse.query

/** Filter tokens clients pass in `/Items?Filters=...`. */
internal enum class ItemFilter(val apiName: String) {
    IS_FAVORITE("IsFavorite"),
    IS_RESUMABLE("IsResumable"),
    IS_PLAYED("IsPlayed"),
    IS_UNPLAYED("IsUnplayed"),
    ;

    companion object {
        fun parse(value: String): ItemFilter? =
            entries.firstOrNull { it.apiName.equals(value, ignoreCase = true) }
    }
}

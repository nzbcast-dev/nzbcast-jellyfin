package nzbcast.jellyfin

/** Query parameter names used by Jellyfin endpoints. */
internal object JellyfinQuery {
    const val PARENT_ID = "ParentId"
    const val INCLUDE_ITEM_TYPES = "IncludeItemTypes"
    const val EXCLUDE_ITEM_TYPES = "ExcludeItemTypes"
    const val TYPE = "Type"
    const val SEARCH_TERM = "SearchTerm"
    const val IS_FAVORITE = "IsFavorite"
    const val IS_PLAYED = "IsPlayed"
    const val FILTERS = "Filters"
    const val IDS = "Ids"
    const val SORT_BY = "SortBy"
    const val SORT_ORDER = "SortOrder"
    const val START_INDEX = "StartIndex"
    const val LIMIT = "Limit"
    const val RECURSIVE = "Recursive"
    const val SERIES_ID = "SeriesId"
    const val SEASON_ID = "SeasonId"
    const val SEASON = "Season"
    const val ADJACENT_TO = "AdjacentTo"
    const val MAX_WIDTH = "MaxWidth"
    const val FILL_WIDTH = "FillWidth"
    const val SIZE = "Size"
    const val MEDIA_SOURCE_ID = "MediaSourceId"
    const val API_KEY = "api_key"
    const val API_KEY_ALT = "apikey"
}

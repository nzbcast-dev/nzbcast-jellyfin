package nzbcast.jellyfin.client

/** Paths clients call that are answered with fixed or empty results. */
internal object ClientPath {
    const val VIEWS = "/Views"
    const val LOCAL_TRAILERS = "/Items/{itemId}/LocalTrailers"
    const val SPECIAL_FEATURES = "/Items/{itemId}/SpecialFeatures"
    const val INTROS = "/Items/{itemId}/Intros"
    const val ADDITIONAL_PARTS = "/Items/{itemId}/AdditionalParts"
    const val USER_VIEWS = "/UserViews"
    const val GROUPING_OPTIONS = "/Users/{userId}/GroupingOptions"
    const val ITEM_COUNTS = "/Items/Counts"
    const val THEME_MEDIA = "/Items/{itemId}/ThemeMedia"
    const val THEME_SONGS = "/Items/{itemId}/ThemeSongs"
    const val THEME_VIDEOS = "/Items/{itemId}/ThemeVideos"
    const val ITEM_FILTERS = "/Items/Filters"
    const val ITEM_FILTERS_2 = "/Items/Filters2"
    const val PERSONS = "/Persons"
    const val STUDIOS = "/Studios"
    const val YEARS = "/Years"
    const val RECOMMENDED_PROGRAMS = "/LiveTv/Programs/Recommended"

    const val CULTURES = "/Localization/Cultures"
    const val LOCALIZATION_OPTIONS = "/Localization/Options"
    const val COUNTRIES = "/Localization/Countries"
    const val PARENTAL_RATINGS = "/Localization/ParentalRatings"

    const val BRANDING_CONFIGURATION = "/Branding/Configuration"
    const val BRANDING_CSS = "/Branding/Css"
    const val BRANDING_CSS_FILE = "/Branding/Css.css"
    const val QUICK_CONNECT_ENABLED = "/QuickConnect/Enabled"
    const val CAPABILITIES = "/Sessions/Capabilities"
    const val FULL_CAPABILITIES = "/Sessions/Capabilities/Full"
    const val CLIENT_LOG = "/ClientLog/Document"
    const val DISPLAY_PREFERENCES = "/DisplayPreferences/{id}"
}

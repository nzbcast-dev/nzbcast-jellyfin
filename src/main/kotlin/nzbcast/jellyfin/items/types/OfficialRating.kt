package nzbcast.jellyfin.items.types

/** The US age ratings for movies and TV, and the youngest age each suits, which puts the two in one order. */
internal enum class OfficialRating(
    val apiName: String,
    val age: Int,
) {
    G("G", 0),
    TV_Y("TV-Y", 0),
    TV_G("TV-G", 0),
    TV_Y7("TV-Y7", 7),
    PG("PG", 10),
    TV_PG("TV-PG", 10),
    PG_13("PG-13", 13),
    TV_14("TV-14", 14),
    R("R", 17),
    TV_MA("TV-MA", 17),
    NC_17("NC-17", 18),
    ;

    companion object {
        /** Null for a title without a rating, "NR" included. */
        fun parse(value: String): OfficialRating? = entries.firstOrNull { it.apiName.equals(value, ignoreCase = true) }
    }
}

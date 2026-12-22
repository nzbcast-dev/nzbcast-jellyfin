package nzbcast.jellyfin.browse

import nzbcast.api.Outcome

/** The list, or an empty one when TMDB cannot be reached. */
internal fun <T> Outcome<List<T>>.orEmpty(): List<T> = (this as? Outcome.Ok)?.value.orEmpty()

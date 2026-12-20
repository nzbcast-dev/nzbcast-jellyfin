package nzbcast.jellyfin.http

import io.ktor.http.HttpMethod
import io.ktor.server.routing.HttpMethodRouteSelector
import io.ktor.server.routing.PathSegmentSelectorBuilder
import io.ktor.server.routing.PathSegmentWildcardRouteSelector
import io.ktor.server.routing.Route
import io.ktor.server.routing.RouteSelector
import io.ktor.server.routing.RouteSelectorEvaluation
import io.ktor.server.routing.RoutingHandler
import io.ktor.server.routing.RoutingPath
import io.ktor.server.routing.RoutingPathSegmentKind
import io.ktor.server.routing.RoutingResolveContext
import io.ktor.server.routing.TrailingSlashRouteSelector

/** Constant path segment selector that ignores ASCII/Unicode case and normalizes for Ktor tree deduplication. */
internal data class IgnoreCaseSegmentSelector(val normalized: String) : RouteSelector() {
    override suspend fun evaluate(
        context: RoutingResolveContext,
        segmentIndex: Int,
    ): RouteSelectorEvaluation = when {
        context.segments.matchesSegmentIgnoreCase(
            segmentIndex = segmentIndex,
            expected = normalized,
        ) -> RouteSelectorEvaluation.ConstantPath
        else -> RouteSelectorEvaluation.FailedPath
    }

    override fun toString(): String = normalized
}

internal fun List<String>.matchesSegmentIgnoreCase(
    segmentIndex: Int,
    expected: String,
): Boolean = segmentIndex in indices && this[segmentIndex].equals(
    other = expected,
    ignoreCase = true,
)

internal fun String.toCaseInsensitiveSelectors(): List<RouteSelector> = buildList {
    for (part in RoutingPath.parse(this@toCaseInsensitiveSelectors).parts) {
        val selector = when (part.kind) {
            RoutingPathSegmentKind.Parameter -> PathSegmentSelectorBuilder.parseParameter(part.value)
            RoutingPathSegmentKind.Constant -> when (part.value) {
                "*" -> PathSegmentWildcardRouteSelector
                else -> IgnoreCaseSegmentSelector(part.value.lowercase())
            }
        }
        add(selector)
    }
    if (this@toCaseInsensitiveSelectors.endsWith("/")) {
        add(TrailingSlashRouteSelector)
    }
}

/** Mounts a sub-route matching [path] case-insensitively on constant segments. */
internal fun Route.jellyfinRoute(
    path: String,
    build: Route.() -> Unit,
): Route = createCaseInsensitiveRoute(path).apply(build)

internal fun Route.jellyfinGet(
    path: String,
    body: RoutingHandler,
): Route = jellyfinMethod(
    path = path,
    method = HttpMethod.Get,
    body = body,
)

internal fun Route.jellyfinPost(
    path: String,
    body: RoutingHandler,
): Route = jellyfinMethod(
    path = path,
    method = HttpMethod.Post,
    body = body,
)

internal fun Route.jellyfinHead(
    path: String,
    body: RoutingHandler,
): Route = jellyfinMethod(
    path = path,
    method = HttpMethod.Head,
    body = body,
)

internal fun Route.jellyfinDelete(
    path: String,
    body: RoutingHandler,
): Route = jellyfinMethod(
    path = path,
    method = HttpMethod.Delete,
    body = body,
)

private fun Route.jellyfinMethod(
    path: String,
    method: HttpMethod,
    body: RoutingHandler,
): Route = createCaseInsensitiveRoute(path)
    .createChild(HttpMethodRouteSelector(method))
    .apply { handle(body) }

private fun Route.createCaseInsensitiveRoute(path: String): Route =
    path.toCaseInsensitiveSelectors().fold(this) { current, selector -> current.createChild(selector) }

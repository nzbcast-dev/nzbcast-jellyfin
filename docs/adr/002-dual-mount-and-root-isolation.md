# 002: Mount Jellyfin API at root and /jellyfin with route isolation

Status: Accepted
Date: 2026-12-18

## Context

The Jellyfin API was originally mounted only under `/jellyfin` alongside the server's own routes, but most Jellyfin
clients default to or require the server root (for example `http://nzbcast.local`).

## Decision

- Mount the Jellyfin route tree at both `/` and `/jellyfin` in `JellyfinApiRoutes.kt`, sharing one `ItemImages` and
  one `PickedStreams` instance across both mounts.
- Scope `SignInRequired` (`SignInRequired.kt`) and `JellyfinCors` (`JellyfinCors.kt`) using transparent Ktor
  `RouteSelector`s instead of application-level plugins.
- Guard root CORS headers, root `OPTIONS /{...}`, and unanswered-route logging (`shouldLogUnanswered`) with
  `isServerPath(path)` in `JellyfinCors.kt` (`SERVER_PATHS`: `/`, `/health`, `/settings`, `/signin`, `/logs`,
  `/logs.txt`, `/stream`, plus `/stream/...`).
- Keep the `/jellyfin` unanswered fallback inside `signInRequired` so unauthenticated probes receive `401`.

## Consequences

- Clients work at the server root while `/jellyfin` stays backwards-compatible.
- Any new top-level route added in `nzbcast-server` must also be added to `SERVER_PATHS` in `JellyfinCors.kt`.

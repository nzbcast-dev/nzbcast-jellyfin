# 001: Direct Play streaming and /stream redirect

Status: Accepted
Date: 2026-12-18

## Context

NzbCast streams video releases straight from Usenet without downloading them to disk. Jellyfin clients request
`PlaybackInfo`, open the video stream, and reopen it with HTTP `Range` headers on every seek.

## Decision

- Direct Play only for now (`SupportsDirectPlay = true`, `SupportsDirectStream = true`, `SupportsTranscoding = false`).
  On-the-fly transcoding and remuxing are deferred to a future issue.
- Keep `GET /Videos/{id}/stream` (and container-suffixed or `original` aliases) as a `302` redirect to
  `/stream/{streamId}` rather than proxying bytes inside `nzbcast-jellyfin`, preserving the `NzbCore` boundary.
- Hold one picked release per title in `PickedStreams` (serialized with a fixed 32-stripe `List<Mutex>`) so
  `PlaybackInfo`, the initial stream open, and seeks all hit the same release. On probe failure, invalidate only a
  matching `failedStreamId`.

## Consequences

- `nzbcast-jellyfin` does not duplicate streaming or HTTP byte-range handling.
- Clients that require transcoding or HLS (such as `jellyfin-web` or Roku) wait until transcoding is built.
- Do not replace the `302` redirect with a byte proxy or remove per-title locking without a clear client requirement.

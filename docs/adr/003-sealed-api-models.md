# 003: Sealed hierarchies for multi-kind Jellyfin API models

Status: Accepted
Date: 2026-12-18

## Context

Jellyfin's OpenAPI schema flattens all item kinds (`BaseItemDto`) and stream kinds (`MediaStream`) into wide objects
with dozens of nullable fields.

## Decision

- Model multi-kind Jellyfin JSON payloads as sealed interfaces with `@JsonClassDiscriminator("Type")`:
  - `JellyfinItem`: `LibraryViewItem`, `MovieItem`, `SeriesItem`, `SeasonItem`, `EpisodeItem`.
  - `MediaStream`: `VideoStream`, `AudioStream`, `SubtitleStream`.
  - This matches `MediaTrack` in `nzbcast-server`.
- Keep each subtype and its mapping extensions in its own file in the same package. Domain models in `nzbcast.shared`
  and `nzbcast.api` do not know about Jellyfin mapping.
- Encode fixed protocol values (`BaseItemKind`, `JellyfinMediaType`, `CollectionType`, `LocationType`, `ImageType`,
  `ItemFilter`, `ItemSortBy`, `SortOrder`, `SubtitleDeliveryMethod`, `SubtitlePlaybackMode`, `MediaProtocol`,
  `MediaSourceType`, `JellyfinQuery`, `JellyfinHeader`) as enums or constants instead of raw strings.

## Consequences

- The Kotlin type system prevents invalid field combinations while serializing Jellyfin's exact JSON format.
- Add new item or stream kinds as subtypes in separate files rather than collapsing back into flat DTOs.

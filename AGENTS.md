# NzbCast for Jellyfin

The NzbCast server with Jellyfin's API, so Jellyfin apps can browse and play NzbCast. The goal is Jellyfin apps in
general; today Swiftfin and Findroid work, and others are added as they are asked for. The README's support
list says what works; keep it current. This is the app that gets
installed: it has the server, it is not loaded by it.

## How it uses the server

- `Main.kt`: `runNzbcast { core -> jellyfinApiRoutes(core) }`. The server (`nzbcast:server`, from the nzbcast-server
  repo) starts its web server on port 8700 with its own routes (`/stream`, `/settings`, `/logs`, `/health`), and
  this repo adds Jellyfin's at both `/` and `/jellyfin`.
- The Jellyfin routes reach the server only through `NzbCore` (search, playback, progress, My List) and the
  `nzbcast.shared` models.
- The server installs JSON content negotiation and WebSockets for the whole app; do not install them again here.
- The app is named `server` (`applicationName`), so it installs where the server always has and starts as
  `bin/server`: `~/nzbcast/server` and user unit `nzbcast-server` on the box, `/opt/nzbcast/server` and system
  unit `nzbcast` with `install.sh`.

### deploy

- `deploy/nzbcast-server.service`: user unit, as on the TV box, where `deploy.sh` installs it.
- `deploy/nzbcast-port80.service`: an nftables redirect from port 80 to 8700, so the browser address needs no port.
- `install.sh` (attached to each release): installs or updates the app from the latest release's archives, as root:
  system user `nzbcast`, `/opt/nzbcast`, `deploy/nzbcast.service`, settings in `/etc/nzbcast`, the library in
  `/var/lib/nzbcast`, and the `nzbcast` host name with Avahi, so it is at http://nzbcast.local. It refuses a TV box
  (user `kiosk`).
- `uninstall.sh` (attached to each release): undoes `install.sh`, keeping settings and the library unless given
  `--purge`.
- `.github/workflows/release.yml`: on a `v` tag, clones nzbcast-server's main branch beside this repo (usenet-kotlin
  resolves from Maven Central), builds, publishes multi-arch Docker images, and attaches the archives and scripts to
  a release.

## Code (`src/main/kotlin/nzbcast/jellyfin`)

Packages are grouped by feature. Each feature package holds its routes together with their paths (such as
`BrowsePath`) and the Jellyfin models only it uses.

- Root: `Main.kt`, `JellyfinApiRoutes.kt` (mounts every route group at both `/` and `/jellyfin`, fenced from server
  paths with `JellyfinCors` and `SignInRequired`; a request no route answers is logged as
  `Jellyfin API not answered: ...`, which is how the next piece to build is chosen), `JellyfinServer`,
  `JellyfinTicks.kt` (Jellyfin's unit of time), `ItemRef` (the item id scheme, below), and `TitleKey` (the show or
  movie an item, play target or summary belongs to, and its lookup, `NzbCore.title`).
- `http`: request plumbing shared by every route: headers, query constants, what paths share (`JellyfinPath`),
  case-insensitive routing, CORS, sign-in, and Jellyfin's JSON.
- `system`: `SystemRoutes` (server info and sign-in: any username signs in as the one user with the server's
  password, refused until a password is set) and `SocketRoutes` (Jellyfin's live connection, answering keep-alives
  only). `system/auth` holds the sign-in request and result; `system/user` holds `UserDto` and its configuration
  and policy.
- `client`: `ClientRoutes`, the fixed or empty endpoints clients ask for (branding, display preferences, counts).
- `items`: the sealed `JellyfinItem` and its kinds, and paging. `items/types` holds the enums items carry;
  `items/images` holds TMDB image URLs per item. `items` never imports `browse`, and of `playback` only
  `playback/source`, which does not import `items` back.
- `browse`: `BrowseRoutes` mounts the browsing routes: `LibraryRoutes` (trending shows, movies and anime as three
  libraries, item filters, latest, one item and its ancestors), `GenreRoutes` (genres, and the filters a library
  offers), `ShowRoutes` (seasons and episodes), `SimilarRoutes`, `ImageRoutes`, and the search routes. `BrowseCatalog`
  holds the titles, seasons and episodes they list, as Jellyfin items, and looks up one item (`ItemLookup`: found,
  missing, or TMDB unavailable). `GenreFiltering` and `ItemFiltering` apply what a list request asks for;
  `ItemImageUrl` finds an item's picture. `ContinueRoutes` (Resume and Next Up from the viewer's progress) and
  `SuggestionsRoutes` are mounted on their own. `browse/query` holds `ItemsQuery` (an `/Items` request, parsed once)
  and its filter and sort vocabulary; `browse/search` holds `SearchRoutes` and search hints.
- `userdata`: `UserDataRoutes`, and `UserMarks`, which reads and changes the marks: favorites as My List, and played.
- `playback`: `PlaybackRoutes` and `PickedStreams`: PlaybackInfo asks for a `PlayableRelease` (picked, probed, and with
  the tracks wanted), and playback is redirected to its stream. One release is held per title, so the probe, playback
  and seeks all hit the same one.
  `playback/source` holds `MediaSourceInfo`; `playback/stream` holds the sealed `MediaStream` and its tracks.

The sealed API models (`JellyfinItem`, `MediaStream`, `UserDto`, ...) mirror Jellyfin's JSON format without
flattening unrelated kinds. A sealed type and its subtypes always share a package.

## Item ids

Ids are 32 hex digits, like Jellyfin's GUIDs, and encode the item itself, so nothing is stored: kind (2 digits),
TMDB id (8), season (4), episode (4), then zeros. Kinds: `10` shows library, `11` movies library, `12` genre,
`13` anime library, `31` movie, `21` series, `22` season, `23` episode. Clients may send an id with a GUID's dashes; `itemRef`
accepts both.
The server and user ids are fixed (`JellyfinServer`), since there is one server and one user.

## Commands

```bash
./gradlew check                         # tests and detekt
./gradlew detekt                        # only the style and package rules in detekt.yml
./gradlew run                           # run locally; set the variables from the server's Settings.kt first
./gradlew deploy -Phost=user@host       # build, then deploy.sh: copy the app to the box
./deploy.sh user@host                   # the same without Gradle in front; restarts nzbcast-server
git tag vX.Y.Z && git push origin vX.Y.Z  # GitHub release: archives, install.sh and uninstall.sh
```

The build needs the server checked out beside this repo as `../nzbcast-server`: `settings.gradle.kts` includes it
as a composite build and takes `nzbcast:server` from its `:server` project. A `usenet-kotlin` checkout beside
them is used too, when present.

### lint

After changing Kotlin, and before calling the work done or committing it:

1. Lint every changed file with the IDE's inspections: `lint_files` (`jetbrains` MCP server). Sync first with
   `ide_sync_files`. After a wide change, also run `ide_project_diagnostics` on `src` (`intellij-index`), never
   instead: it leaves out weak warnings, such as "Use destructuring declaration". Trust an empty result only when every
   file was analyzed: no `timedOut` or `notAnalyzedReason`, `complete` true.
2. Fix every `ERROR` and `WARNING`, except "never used" ones, which are fine to leave: enums list every value Jellyfin
   defines. Never add `@Suppress`.
3. Read each `WEAK WARNING` as a suggestion: take it when the code reads better, and otherwise leave it.
4. When the IDE is not connected, say the lint did not run.

The build fails on compiler warnings (`allWarningsAsErrors`), and `./gradlew check` on detekt findings, so those are
caught without the IDE too. `detekt.yml` lists the only detekt rules that run. A style or package rule goes there, never
in a unit test; one detekt does not have is written in `lint-rules`.

## Architecture decisions

Design reasoning lives in `docs/adr/`; read relevant ADRs before changing a design.

## Gotchas

- Swiftfin will not start playback without the user's `Configuration` (`UserConfiguration` in `UserDto`).
- Swiftfin asks for PlaybackInfo, then opens the stream, then reopens it on every seek. `PickedStreams` keeps
  them on one release; a fresh pick for each would race releases every time.
- A release ffprobe cannot read is marked failed and the next one tried, a few times at most.
- Secrets (TMDB, indexer and Usenet credentials) live in `server.env` on the box. This repo needs none.

## Conventions

- Commit messages are one plain sentence describing the user-visible effect. One topic per commit.
- One top-level type per file.
- A `when` branch with several conditions keeps its arrow on the line of the last one (detekt checks).
- Separate the code in a body into logical chunks with blank lines: guards, setup, the work, the result.
- No magic strings: encode fixed protocol values, route paths, query/path parameter names, and container tokens as
  constants or enums.
- Never allude to piracy in code, comments, docs, or tests, and avoid proper titles of copyrighted works or real
  release group names (use generic placeholders like `Sample Show`, `Sample Movie`, `GroupA`).
- Kotlin 2.5, JVM toolchain 17, like the server. Versions live in `gradle/libs.versions.toml` and match the
  server's catalog.

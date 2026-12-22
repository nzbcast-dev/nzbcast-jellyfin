# NzbCast for Jellyfin

Stream movies and TV straight from Usenet in a Jellyfin app, with nothing downloaded to disk.

When you hit play, NzbCast searches your Newznab indexers, ranks the results, checks the tracks with `ffprobe`, and
streams the video from your Usenet provider. If a release is dead or missing the audio or subtitle language you want,
it moves on to the next one.

This repo puts Jellyfin's API in front of [nzbcast-server](https://github.com/nzbcast-dev/nzbcast-server) (Usenet
streaming lives in [usenet-kotlin](https://github.com/carterhudson/usenet-kotlin)). It isn't a real Jellyfin server.
Everything comes from TMDB, and item IDs encode the TMDB ID, so there's no local media database to maintain.

What's wired up right now:

- Trending shows, movies, and anime as three libraries, plus genre browsing and filtering, search, and similar titles
- Genres and search load more as you scroll. TMDB can't sort everything, so by default you get the most popular first;
  sorts it lacks (like name or runtime) cover the 100 to 200 most popular matches
- Filtering a library by first letter, played, unplayed, or Favorites, and sorting it by any option Swiftfin offers
  (music and live TV ones go by name)
- Anime shows get their own library, drawn from Crunchyroll, Netflix, Hulu, and Prime Video in your region
- Home suggestions from your watch history and Favorites, filled in with trending titles
- Continue Watching (Resume), Next Up, and removing titles from Resume
- Favorites as My List (favoriting a season or episode favorites its show)
- Played marks for an episode, season, or whole show
- Audio and subtitle language preferences, checked against each release's actual tracks
- Configurable max video quality, per-series release group clamping, and next-episode search pre-warming

## Supported apps

| App | Status |
|---|---|
| Swiftfin (Apple TV) | Works (what I test on) |
| Swiftfin (iPhone, iPad) | Should work, untested |
| Findroid (Android) | Works (tested on phone) |
| Streamyfin, Jellyfin Media Player | Untested; both direct-play most formats, so they likely just need missing endpoints |
| Infuse | Broken: fails to add the server and open series |
| Jellyfin Web, official Android / Android TV, Roku, smart TV apps | Broken: they need server-side transcoding (and the web app needs its frontend files served) |

If you want another app supported, open an issue and include any `Jellyfin API not answered: ...` lines from
`/logs.txt`.

### Limitations

- No transcoding yet. Releases stream as-is (usually MKV with HEVC and surround audio), so the player has to decode
  them natively. Swiftfin and Findroid do; browsers don't.
- One shared profile. Any username works with the server password, and everyone shares one watch history and Favorites
  list.
- No local media, music, photos, or live TV. Real Jellyfin already handles those, and this probably won't.

## Install

You'll need a Usenet provider, a Newznab indexer (API URL and key), and a TMDB API read access token. Extra indexers,
Usenet block accounts (for missing articles), and an OMDb key (for Rotten Tomatoes scores) are optional.

### Ubuntu

Run the installer on an Ubuntu machine (or another apt-based Linux box with systemd):

```bash
curl -fsSL https://github.com/nzbcast-dev/nzbcast-jellyfin/releases/latest/download/install.sh | sudo bash
```

This installs Java 21, `ffmpeg`, Avahi, and `nftables`, sets up the `nzbcast` systemd service, names the machine
`nzbcast` on your local network (override with `sudo NZBCAST_HOSTNAME=myname bash`), and forwards port 80 to 8700.
If `ufw` is active, it opens `8700/tcp` and `5353/udp`.

Open `http://nzbcast.local/settings` in a browser on your network, set a password, then fill in your TMDB, indexer,
and Usenet settings. Saving reloads the server in place. Then connect Swiftfin or Findroid to `http://nzbcast.local`
(`http://nzbcast.local/jellyfin` works too) and sign in with any username and that password.

Run the same `install.sh` command to update (pin a release with `sudo NZBCAST_VERSION=vX.Y.Z bash`). Settings, watch
progress, and Favorites are kept.

To uninstall:

```bash
curl -fsSL https://github.com/nzbcast-dev/nzbcast-jellyfin/releases/latest/download/uninstall.sh | sudo bash
```

Add `-s -- --purge` after `bash` to also delete `/etc/nzbcast`, `/var/lib/nzbcast`, and the `nzbcast` user.

### Docker

Releases publish a multi-arch image (`linux/amd64` and `linux/arm64`) to
`ghcr.io/nzbcast-dev/nzbcast-jellyfin:latest`. It bundles Java 21 and `ffmpeg`, runs as UID/GID `1000`, exposes port
`8700`, and includes a `/health` check.

Using the included [docker-compose.yml](docker-compose.yml):

```bash
docker compose up -d
```

Open `http://localhost:8700/settings` (or the host's IP) to finish setup, then connect your Jellyfin app to
`http://<host>:8700` (`/jellyfin` works too). If you reach the container through a custom hostname instead of an IP
or `localhost`, add it to `NZBCAST_HOSTNAMES`.

### Manual install (macOS, Windows, other Linux)

Download `nzbcast-server.zip` or `nzbcast-server.tar.gz` from the latest release. You'll need Java 17+ and `ffprobe`
(`ffmpeg`) on `PATH`. Extract it and run `bin/server` (or `bin\server.bat` on Windows). It listens on port `8700`.

## Keep it on your home network

Until you set a password at `/settings`, every other route refuses requests. After that, `/settings`, `/logs`, and
Jellyfin apps all ask for it (with any username). If you forget the password, delete `NZBCAST_PASSWORD` from
`server.env` and restart the server.

Don't port-forward this to the internet. NzbCast speaks plain HTTP, so your password crosses the network unencrypted.
For access away from home, use a VPN like Tailscale or WireGuard; `tailscale serve` or a reverse proxy like Caddy also
gives you HTTPS.

To block DNS rebinding, the server returns `403` for any `Host` header other than an IP address, `localhost`, or the
machine's hostname (with or without `.local`). Add any extra names you use (such as a Tailscale or reverse proxy
hostname) to `NZBCAST_HOSTNAMES`.

## Configuration and data

| Install method | Config (`server.env`) | Data (`library.db`, `server.log`, `secret.key`) |
|---|---|---|
| Ubuntu installer | `/etc/nzbcast/server.env` | `/var/lib/nzbcast/` |
| Docker | `/config/server.env` | `/data/` |
| Linux / macOS | `~/.config/nzbcast/server.env` (or `$XDG_CONFIG_HOME/nzbcast/`) | `~/.local/share/nzbcast/` (or `$XDG_DATA_HOME/nzbcast/`) |
| Windows | `%APPDATA%\nzbcast\server.env` | `%LOCALAPPDATA%\nzbcast\` |

Set `NZBCAST_CONFIG_DIR` or `NZBCAST_DATA_DIR` in the process environment to override those directories.

The settings page writes `server.env`, or you can edit it by hand: one `KEY=value` per line, no quotes. Environment
variables win over the file.

```bash
TMDB_READ_TOKEN=...
NEWZNAB_URL=https://indexer.example/api
NEWZNAB_API_KEY=...
NEWZNAB_NAME=Main             # optional label (also _ENABLED [default true], _TIMEOUT [default 15s])
NEWZNAB_2_URL=...             # optional extra indexer (also _API_KEY, _NAME, _ENABLED, _TIMEOUT; add _3, _4, ...)
USENET_HOST=news.example.com
USENET_PORT=563               # optional, default 563
USENET_TLS=true               # optional, defaults to true on every port except 119
USENET_USER=...
USENET_PASS=...
USENET_CONNECTIONS=20         # optional, default 20
USENET_BLOCK_1_HOST=...       # optional block account for missing articles (also _PORT, _TLS, _USER, _PASS,
                              # _CONNECTIONS [default 10], _ENABLED [default true]; add _2, _3, ... for more)
OMDB_API_KEY=...              # optional, Rotten Tomatoes scores
NZBCAST_PASSWORD=...          # set on first run via /settings
NZBCAST_LANGUAGE=en           # optional, audio language (omit for each title's original language)
NZBCAST_SUBTITLE_LANGUAGE=en  # optional, subtitle language (defaults to NZBCAST_LANGUAGE, or en)
NZBCAST_SUBTITLES=always      # optional, show subtitles even when audio matches your language
NZBCAST_MAX_QUALITY=1080p     # optional, max resolution to prefer: 2160p, 1080p (default), or 720p
NZBCAST_REGION=US             # optional, country whose streaming services decide what is trending (default US)
NZBCAST_TRENDING_SOURCES=netflix,hulu # optional, services trending draws from: netflix, hulu, hbo, prime, disney,
                              # paramount, apple, peacock, and rent (movies to rent or buy); default all
NZBCAST_PREWARM_NEXT_EPISODE=true # optional, pre-warm next episode search near end of playback (default true)
NZBCAST_HOSTNAMES=...         # optional, extra allowed Host headers (comma- or space-separated)
```

`library.db` stores watch progress, Favorites, and failed releases. `secret.key` signs client auth tokens; delete it
to sign every app out.

## Building from source

Requires JDK 17+, `ffprobe` (`ffmpeg`) on `PATH`, and
[nzbcast-server](https://github.com/nzbcast-dev/nzbcast-server) checked out beside this repo as `../nzbcast-server`
(a `../usenet-kotlin` checkout is used automatically when present).

```bash
./gradlew test installDist          # output in build/install/server (bin/server, port 8700)
./gradlew run                       # runs on http://localhost:8700
./gradlew deploy -Phost=user@host   # builds, copies over SSH, restarts user unit nzbcast-server (or ./deploy.sh)
```

## Disclaimer

NzbCast doesn't host, index, or provide any content. It searches the indexers you configure and streams from the Usenet
provider you pay for. Follow the laws where you live.

## AI disclosure

AI coding assistants were used on parts of this project, including code, tests, and documentation. All changes were
directed and reviewed by me.

## License

Apache License 2.0. See [LICENSE](LICENSE).

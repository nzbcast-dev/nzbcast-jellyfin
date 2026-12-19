#!/bin/bash
# Installs the NzbCast server, with Jellyfin's API for Swiftfin, on an Ubuntu machine, or updates it to the latest release. Run as root:
#   curl -fsSL https://github.com/nzbcast-dev/nzbcast-jellyfin/releases/latest/download/install.sh | sudo bash
# The server runs as a system service, set up at http://nzbcast.local/settings. --server-only, from when this script
# could also set up a TV box, is still accepted and changes nothing. Settings, watch progress and My List are kept.
# Environment:
#   NZBCAST_VERSION    a release tag such as v0.2.0; the latest release when unset
#   NZBCAST_HOSTNAME   renames the machine on the home network; a first install names it nzbcast
#   NZBCAST_DOWNLOAD   where the release archives are; overrides NZBCAST_VERSION (for testing a build)
set -euo pipefail

REPO=https://github.com/nzbcast-dev/nzbcast-jellyfin
SERVER_HOME=/opt/nzbcast

# Everything runs from main, after bash has read the whole script: under `curl | bash`, commands that read standard
# input (apt-get) would otherwise swallow the rest of it.
main() {
    [ "$(id -u)" -eq 0 ] || fail "Run as root: curl ... | sudo bash"
    command -v apt-get >/dev/null && command -v systemctl >/dev/null || fail "This installer needs Ubuntu or another apt-based Linux with systemd."
    export DEBIAN_FRONTEND=noninteractive

    case "${1:-}" in
        --server-only | "") ;;
        *) fail "Unknown option $1." ;;
    esac
    # A TV box runs its own server as user kiosk; a second one here would fight it for port 8700.
    [ ! -d /home/kiosk/nzbcast/server ] || fail "This machine is a TV box, which is not updated by this script."
    local installed=""
    [ ! -d "$SERVER_HOME/server" ] || installed=yes

    local download=$REPO/releases/latest/download
    [ -z "${NZBCAST_VERSION:-}" ] || download=$REPO/releases/download/$NZBCAST_VERSION
    download=${NZBCAST_DOWNLOAD:-$download}
    WORK=$(mktemp -d)
    trap 'rm -rf "$WORK"' EXIT

    step "Installing packages"
    apt-get update -q
    # ffmpeg brings ffprobe, which reads the tracks of a release before it plays.
    apt-get install -y -q curl ffmpeg avahi-daemon nftables openjdk-21-jre-headless

    step "Downloading NzbCast from $download"
    for part in server deploy; do
        curl -fsSL "$download/nzbcast-$part.tar.gz" | tar xz --no-same-owner -C "$WORK"
    done

    install_server

    step "Making the server reachable at http://nzbcast.local"
    if [ -z "$installed" ] || [ -n "${NZBCAST_HOSTNAME:-}" ]; then
        local name=${NZBCAST_HOSTNAME:-nzbcast}
        # Not fatal: the server works by address too, and some containers fix the host name.
        if hostnamectl set-hostname "$name"; then
            if grep -q '^127\.0\.1\.1' /etc/hosts; then
                sed -i "s/^127\.0\.1\.1.*/127.0.1.1 $name/" /etc/hosts
            else
                echo "127.0.1.1 $name" >> /etc/hosts
            fi
        else
            echo "Could not rename this machine; it keeps the name $(hostname)."
        fi
    fi
    systemctl enable avahi-daemon
    systemctl restart avahi-daemon
    install -m 644 "$WORK/deploy/nzbcast-port80.service" /etc/systemd/system/
    systemctl daemon-reload
    systemctl enable nzbcast-port80
    systemctl restart nzbcast-port80
    if command -v ufw >/dev/null && ufw status | grep -q "Status: active"; then
        ufw allow 8700/tcp
        ufw allow 5353/udp
    fi

    step "Done"
    echo "Open http://$(hostname).local/settings from a phone or computer on your network to finish setting up."
}

# The server, as a system service under its own user.
install_server() {
    step "Setting up user nzbcast"
    id nzbcast >/dev/null 2>&1 ||
        useradd --system --home-dir /var/lib/nzbcast --shell /usr/sbin/nologin nzbcast
    install -d -o nzbcast -g nzbcast -m 700 /etc/nzbcast /var/lib/nzbcast

    step "Installing the server"
    mkdir -p "$SERVER_HOME"
    rm -rf "$SERVER_HOME/server"
    mv "$WORK/server" "$SERVER_HOME/server"
    install -m 644 "$WORK/deploy/nzbcast.service" /etc/systemd/system/
    systemctl daemon-reload

    step "Starting NzbCast"
    systemctl enable nzbcast
    systemctl restart nzbcast
}

step() { printf '\n== %s\n' "$1"; }

fail() { echo "$1" >&2; exit 1; }

main "$@"

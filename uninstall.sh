#!/bin/bash
# Removes what install.sh set up, as root:
#   curl -fsSL https://github.com/nzbcast-dev/nzbcast-jellyfin/releases/latest/download/uninstall.sh | sudo bash
# Settings (with the keys and passwords), watch progress and My List stay unless --purge is given:
#   curl -fsSL .../uninstall.sh | sudo bash -s -- --purge
# Packages and the host name stay: other software may use them.
set -euo pipefail

# Runs after bash has read the whole script, as install.sh does.
main() {
    [ "$(id -u)" -eq 0 ] || { echo "Run as root: curl ... | sudo bash" >&2; exit 1; }
    command -v systemctl >/dev/null || { echo "Nothing to remove: install.sh runs only on Linux with systemd." >&2; exit 1; }
    local purge=false
    [ "${1:-}" != "--purge" ] || purge=true

    step "Removing the server"
    systemctl disable --now nzbcast.service 2>/dev/null || true
    rm -f /etc/systemd/system/nzbcast.service
    rm -rf /opt/nzbcast
    if $purge; then
        rm -rf /etc/nzbcast /var/lib/nzbcast
        userdel nzbcast 2>/dev/null || true
        echo "Removed settings, watch progress and My List."
    else
        echo "Kept settings in /etc/nzbcast, and the library in /var/lib/nzbcast"
        echo "(and their owner, user nzbcast)."
    fi

    step "Removing the browser address"
    systemctl disable --now nzbcast-port80.service 2>/dev/null || true
    rm -f /etc/systemd/system/nzbcast-port80.service
    systemctl daemon-reload
    if command -v ufw >/dev/null && ufw status | grep -q "Status: active"; then
        ufw delete allow 8700/tcp || true
        ufw delete allow 5353/udp || true
    fi

    step "Done"
    echo "Left in place: the packages install.sh added and the host name $(hostname)."
}

step() { printf '\n== %s\n' "$1"; }

main "$@"

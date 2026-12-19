#!/bin/bash
# Build the app and copy it to the box, where it runs as user unit nzbcast-server. Usage: ./deploy.sh user@host
set -euo pipefail
HOST=${1:?Usage: ./deploy.sh user@host}
cd "$(dirname "$0")"
# `./gradlew deploy` builds first and sets SKIP_BUILD, so Gradle is not started again from inside itself.
[ -n "${SKIP_BUILD:-}" ] || ./gradlew -q installDist
# The wrappers folder is from when the server loaded Jellyfin as a jar; a jar left there would do nothing.
ssh "$HOST" 'mkdir -p nzbcast && rm -rf .local/share/nzbcast/wrappers'
rsync -a --delete build/install/server/ "$HOST:nzbcast/server/"
rsync -a deploy/nzbcast-server.service "$HOST:.config/systemd/user/"
ssh "$HOST" 'systemctl --user daemon-reload && systemctl --user enable -q nzbcast-server && systemctl --user restart nzbcast-server'

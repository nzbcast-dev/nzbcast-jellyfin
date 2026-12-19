# Expects the built app distribution at build/install/server (`./gradlew installDist`).
FROM eclipse-temurin:21-jre-alpine

# ffmpeg provides ffprobe, which reads track info from a stream before playback.
RUN apk add --no-cache ffmpeg \
    && adduser -D -u 1000 -h /data nzbcast \
    && mkdir -p /config /data /opt/nzbcast \
    && chown -R nzbcast:nzbcast /config /data

COPY build/install/server /opt/nzbcast/server

ENV NZBCAST_CONFIG_DIR=/config \
    NZBCAST_DATA_DIR=/data

EXPOSE 8700
VOLUME ["/config", "/data"]
USER nzbcast

HEALTHCHECK --interval=30s --timeout=5s --start-period=15s \
    CMD wget -qO- http://127.0.0.1:8700/health >/dev/null || exit 1

ENTRYPOINT ["/opt/nzbcast/server/bin/server"]

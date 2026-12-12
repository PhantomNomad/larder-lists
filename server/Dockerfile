FROM alpine:3

# PocketBase moved off GitHub in October 2026; releases from 0.41 onward are only on the new host.
# Release list: https://ganigeorgiev.com/pocketbase/pocketbase/releases
ARG PB_VERSION=0.42.3
ARG PB_BASE=https://ganigeorgiev.com/meta/pocketbase/pocketbase/download
# Set automatically by Docker: amd64 on a PC/server, arm64 on a 64-bit Raspberry Pi.
ARG TARGETARCH

RUN apk add --no-cache unzip ca-certificates curl

# Download, verify against the published checksums, unpack.
RUN set -eux; \
    file="pocketbase_${PB_VERSION}_linux_${TARGETARCH}.zip"; \
    cd /tmp; \
    curl -fsSL -o "$file" "${PB_BASE}/v${PB_VERSION}/${file}"; \
    curl -fsSL -o checksums.txt "${PB_BASE}/v${PB_VERSION}/checksums.txt"; \
    grep " ${file}\$" checksums.txt | sha256sum -c -; \
    unzip "$file" -d /pb/; \
    rm "$file" checksums.txt

COPY ./pb_migrations /pb/pb_migrations
COPY ./pb_hooks /pb/pb_hooks

EXPOSE 8090

CMD ["/pb/pocketbase", "serve", "--http=0.0.0.0:8090", "--dir=/pb/pb_data", "--migrationsDir=/pb/pb_migrations", "--hooksDir=/pb/pb_hooks"]

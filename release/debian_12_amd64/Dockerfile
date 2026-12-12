# Debian 12 (Bookworm) amd64 builder. Bookworm has no OpenJDK 21 package,
# so this image bundles a pinned Eclipse Temurin 21 JRE.
FROM --platform=linux/amd64 debian:bookworm-slim@sha256:e67eeead736ff7bbe258ef088bff683635c561b1fcfefad0806c1df4ab49ce0e

ENV DEBIAN_FRONTEND=noninteractive
ARG TEMURIN_URL=https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jre_x64_linux_hotspot_21.0.13.1_2.tar.gz
ARG TEMURIN_SHA256=18f44fab9065217f3ba61d0eef8a7b5f3c3713aa7293001b0d4ac10ede3850f0

RUN apt-get update \
    && apt-get install -y --no-install-recommends \
        dpkg-dev=1.21.23 \
        fakeroot=1.31-1.2 \
        ca-certificates=20250419~deb12u2 \
        curl=7.88.1-10+deb12u15 \
    && rm -rf /var/lib/apt/lists/*

RUN curl -fsSL "$TEMURIN_URL" -o /tmp/temurin-jre21.tar.gz \
    && echo "$TEMURIN_SHA256  /tmp/temurin-jre21.tar.gz" | sha256sum -c - \
    && mkdir -p /opt/temurin-jre21 \
    && tar -xzf /tmp/temurin-jre21.tar.gz -C /opt/temurin-jre21 --strip-components=1 \
    && rm -f /tmp/temurin-jre21.tar.gz \
    && /opt/temurin-jre21/bin/java -version

WORKDIR /work

#!/usr/bin/env bash
# Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

# Build radar-runner .deb inside Debian amd64.
set -euo pipefail

VERSION="${RADAR_DEB_VERSION:-0.0.1}"
ARTIFACT_VERSION="${VERSION//./_}"
JAR="/input/radar-runner.jar"
OUT="/artifacts/radar-runner-${ARTIFACT_VERSION}_debian_12_amd64.deb"
PKG="/tmp/radar-runner-deb"
JRE="/opt/temurin-jre21"
LIBC_MIN="2.36"

if [ "$(dpkg --print-architecture)" != "amd64" ]; then
  echo "ERROR: expected amd64, got $(dpkg --print-architecture)" >&2
  exit 1
fi

if [ ! -f "$JAR" ]; then
  echo "ERROR: fat jar not mounted at $JAR" >&2
  exit 1
fi

if [ ! -x "$JRE/bin/java" ]; then
  echo "ERROR: bundled JRE not found at $JRE" >&2
  exit 1
fi
"$JRE/bin/java" -version >/dev/null 2>&1

rm -rf "$PKG"
install -d "$PKG/DEBIAN" \
  "$PKG/opt/radar-runner/jre" \
  "$PKG/etc/radar-runner" \
  "$PKG/usr/bin"

cp -a "$JRE/." "$PKG/opt/radar-runner/jre/"
install -m 0644 "$JAR" "$PKG/opt/radar-runner/radar-runner.jar"

cat > "$PKG/usr/bin/radar-runner" <<'LAUNCHER'
#!/bin/sh
set -eu
# config.yaml is primary; values in radar-runner.env are optional overrides.
if [ -f /etc/radar-runner/radar-runner.env ]; then
  set -a
  . /etc/radar-runner/radar-runner.env
  set +a
fi
exec /opt/radar-runner/jre/bin/java ${JAVA_OPTS:-} \
  -jar /opt/radar-runner/radar-runner.jar "$@"
LAUNCHER
chmod 0755 "$PKG/usr/bin/radar-runner"

cat > "$PKG/etc/radar-runner/radar-runner.env" <<'ENV'
# Radar standalone runner configuration.
# The primary source of settings is ~/.radar/runner/config.yaml.
# Any variable below, when set, overrides the matching config value.
# Get the runner id from Projects -> <project> -> CI/CD.
# RADAR_RUNNER_ID=
# RADAR_CENTRAL_URL=http://localhost:8090
# RADAR_HUB_URL=http://localhost:8098
# RADAR_RUNNER_NAME=local-runner
# RADAR_RUNNER_TYPE=docker-mac
# RUNNER_PORT=8091
# The package defaults grounds to /var/lib/radar-runner/ground.
# GROUND_DIRECTORY=/var/lib/radar-runner/ground
# RADAR_RUNNER_CACHE=$HOME/.radar/runner/cache
# RADAR_RUNNER_TEMP=$HOME/.radar/runner/tmp
# RADAR_PROJECTS_DIRECTORY=$HOME/.radar/runner/projects
ENV
chmod 0644 "$PKG/etc/radar-runner/radar-runner.env"

cat > "$PKG/DEBIAN/control" <<CONTROL
Package: radar-runner
Version: ${VERSION}
Section: java
Priority: optional
Architecture: amd64
Maintainer: Rikard Berg <rikardbergemail@gmail.com>
Depends: libc6 (>= ${LIBC_MIN}), libgcc-s1, libstdc++6, zlib1g, ca-certificates
Description: Radar standalone test runner (Debian 12 amd64)
 Runs radar features and grounds against a radar-central instance.
 This package bundles a Java 21 runtime and the radar-runner fat jar.
CONTROL

cat > "$PKG/DEBIAN/postinst" <<'POSTINST'
#!/bin/sh
set -e
mkdir -p /var/lib/radar-runner/ground
chmod 0755 /var/lib/radar-runner /var/lib/radar-runner/ground
exit 0
POSTINST
chmod 0755 "$PKG/DEBIAN/postinst"
chmod 0644 "$PKG/DEBIAN/control"

dpkg-deb --build --root-owner-group "$PKG" "$OUT"
echo
echo "Built: $OUT"
ls -lh "$OUT"
dpkg-deb --info "$OUT" | sed -n '1,16p'

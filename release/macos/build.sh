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

# Build self-contained macOS runner archives with a bundled Temurin 21 JRE.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO="${RADAR_REPO:-$(cd "$ROOT/../.." && pwd)}"
VERSION="${RADAR_VERSION:?set RADAR_VERSION}"
JAR="${RADAR_JAR:-$REPO/radar-runner/build/libs/radar-runner-0.0.1-SNAPSHOT.jar}"
OUT="${RADAR_ARTIFACTS_DIR:-$REPO/release/artifacts}"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

if [[ ! "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  echo "ERROR: invalid version: $VERSION" >&2
  exit 1
fi
if [ ! -f "$JAR" ]; then
  echo "ERROR: runner jar not found: $JAR" >&2
  exit 1
fi
mkdir -p "$OUT"

# Temurin 21.0.13.1+2, macOS JRE archives.
JRE_ARM_URL="https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jre_aarch64_mac_hotspot_21.0.13.1_2.tar.gz"
JRE_ARM_SHA="848feb1906c7de79de4f8391636042193fbd46eff86e26299506c4656f62c260"
JRE_X64_URL="https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jre_x64_mac_hotspot_21.0.13.1_2.tar.gz"
JRE_X64_SHA="10cee6ba4cd83fd4613a3f0bb3ef9dddd68c68d5f3ccfcc7e456707c9e1eafe0"

verify_sha() {
  local file="$1" expected="$2"
  if command -v sha256sum >/dev/null 2>&1; then
    printf '%s  %s\n' "$expected" "$file" | sha256sum -c -
  else
    printf '%s  %s\n' "$expected" "$file" | shasum -a 256 -c -
  fi
}

package_arch() {
  local arch="$1" url="$2" sha="$3"
  local archive="$TMP/jre-$arch.tar.gz"
  local stage="$TMP/radar-runner-$VERSION-macos-$arch"
  echo "==> macOS $arch"
  curl -fL "$url" -o "$archive"
  verify_sha "$archive" "$sha"
  mkdir -p "$stage/jre"
  tar -xzf "$archive" -C "$stage/jre" --strip-components=1
  install -m 0644 "$JAR" "$stage/radar-runner.jar"
  install -m 0755 "$ROOT/radar-runner" "$stage/radar-runner"
  install -m 0644 "$ROOT/radar-runner.env" "$stage/radar-runner.env"
  tar -czf "$OUT/radar-runner-$VERSION-macos-$arch.tar.gz" -C "$TMP" "$(basename "$stage")"
  echo "Built: $OUT/radar-runner-$VERSION-macos-$arch.tar.gz"
}

package_arch arm64 "$JRE_ARM_URL" "$JRE_ARM_SHA"
package_arch x86_64 "$JRE_X64_URL" "$JRE_X64_SHA"

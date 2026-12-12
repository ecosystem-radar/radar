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

# Build radar-runner fat jar and package it as a Rocky Linux 9 x86_64 RPM.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO="${RADAR_REPO:-$(cd "$ROOT/../.." && pwd)}"
VERSION="${RADAR_VERSION:-0.0.1}"
ARTIFACT_VERSION="${VERSION//./_}"
JAR="$REPO/radar-runner/build/libs/radar-runner-0.0.1-SNAPSHOT.jar"
ARTIFACT="$ROOT/../artifacts/radar-runner-${ARTIFACT_VERSION}_rocky_9_amd64.rpm"
TIME_FILE="$ROOT/../artifacts/build-time-rocky_9.txt"

if [ ! -f "$REPO/settings.gradle.kts" ]; then
  echo "ERROR: radar repository not found at $REPO" >&2
  echo "Set RADAR_REPO=/absolute/path/to/ecosystem-radar" >&2
  exit 1
fi
if ! command -v docker >/dev/null 2>&1; then
  echo "ERROR: docker is required" >&2
  exit 1
fi
if ! docker compose version >/dev/null 2>&1; then
  echo "ERROR: docker compose v2 is required" >&2
  exit 1
fi

mkdir -p "$ROOT/../artifacts"
TOTAL_START=$(date +%s)
echo "==> building fat jar"
JAR_START=$(date +%s)
"$REPO/gradlew" -p "$REPO" :radar-runner:bootJar
JAR_END=$(date +%s)
if [ ! -f "$JAR" ]; then
  echo "ERROR: fat jar not found at $JAR" >&2
  exit 1
fi
echo "==> fat jar ready: $JAR ($(du -h "$JAR" | cut -f1))"

echo "==> building Rocky Linux 9 x86_64 RPM"
export RADAR_JAR_PATH="$JAR"
export RADAR_RPM_VERSION="$VERSION"
docker compose -f "$ROOT/docker-compose.yml" build rpm-builder
docker compose -f "$ROOT/docker-compose.yml" run --rm rpm-builder
TOTAL_END=$(date +%s)
JAR_SECONDS=$((JAR_END - JAR_START))
TOTAL_SECONDS=$((TOTAL_END - TOTAL_START))
if [ ! -f "$ARTIFACT" ]; then
  echo "ERROR: artifact not found at $ARTIFACT" >&2
  exit 1
fi
{
  echo "radar-runner Rocky Linux 9 amd64 RPM release build"
  echo "artifact: $ARTIFACT"
  echo "artifact_size: $(ls -lh "$ARTIFACT" | awk '{print $5}')"
  echo "jar_build_seconds: $JAR_SECONDS"
  echo "total_seconds: $TOTAL_SECONDS"
  echo "completed_at_utc: $(date -u +%Y-%m-%dT%H:%M:%SZ)"
  echo "host: $(uname -srm)"
} | tee "$TIME_FILE"
echo "==> done in ${TOTAL_SECONDS}s"

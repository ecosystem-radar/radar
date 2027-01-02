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

# Switch the Mac between the installed release and the source development stack.
set -euo pipefail

if [ "$(uname -s)" != "Darwin" ]; then
  echo "radar-mode.sh is macOS-only" >&2
  exit 1
fi

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
RELEASE_ROOT="${RADAR_RELEASE_ROOT:-$HOME/radar}"
RELEASE_COMPOSE="$RELEASE_ROOT/central/docker-compose.yml"
RELEASE_RUNNER="$RELEASE_ROOT/runner/radar-runner"
DEV_COMPOSE="$ROOT/docker/docker-compose.yml"
RUN_DIR="$ROOT/.run"
DEV_PID="$RUN_DIR/dev-runner.pid"
DEV_LOG="$RUN_DIR/dev-runner.log"
RELEASE_LOG="$HOME/.radar/runner/runner.log"
AGENT_LABEL="com.radar.runner"
AGENT_PLIST="$HOME/Library/LaunchAgents/$AGENT_LABEL.plist"
RUNNER_ID_FILE="$HOME/.radar/runner/config.yaml"
CLEAN=1
WITH_CLI=0

mkdir -p "$RUN_DIR"

usage() {
  cat <<'USAGE'
Usage: scripts/radar-mode.sh <dev|release|status|clean> [--clean|--keep-data] [--with-cli]

  dev          stop the installed release, build and start the local source stack
  release      stop the local source stack, start the installed release
  status       show which stack and runner are currently active
  clean        remove Radar stacks, images, volumes, ~/radar, ~/.radar and the launch agent

  --clean      delete radar_dbdata, radar_projects and radar_extensions (default)
  --keep-data  preserve the existing Docker volumes and runner id
  --with-cli   also uninstall radar-cli with pipx (clean only)

--clean is the default for mode switches. clean is a full uninstall and never
keeps volumes. It does not remove the repository or unrelated Docker images.
USAGE
}

port_open() {
  lsof -nP -iTCP:"$1" -sTCP:LISTEN >/dev/null 2>&1
}

wait_central() {
  local i
  for i in $(seq 1 90); do
    if curl -fsS --max-time 2 "http://localhost:8090/api/auth/status" >/dev/null 2>&1; then
      return 0
    fi
    sleep 2
  done
  return 1
}

runner_id() {
  if [ -f "$RUNNER_ID_FILE" ]; then
    awk '/^[[:space:]]*id:/ {print $2; exit}' "$RUNNER_ID_FILE" | tr -d '"'
  fi
}

stop_release_runner() {
  # LaunchAgent is optional; the release runner may have been started manually.
  if [ -f "$AGENT_PLIST" ] && command -v launchctl >/dev/null 2>&1; then
    launchctl bootout "gui/$(id -u)/$AGENT_LABEL" >/dev/null 2>&1 || true
  fi
  if [ -x "$RELEASE_RUNNER" ]; then
    pkill -f "$RELEASE_ROOT/runner/radar-runner.jar" >/dev/null 2>&1 || true
  fi
}

stop_dev_runner() {
  if [ -f "$DEV_PID" ]; then
    kill "$(cat "$DEV_PID")" >/dev/null 2>&1 || true
    rm -f "$DEV_PID"
  fi
  pkill -f "$ROOT/radar-runner/build/classes/java/main" >/dev/null 2>&1 || true
  pkill -f "$ROOT/.*:radar-runner:bootRun" >/dev/null 2>&1 || true
}

stop_release_stack() {
  if [ -f "$RELEASE_COMPOSE" ]; then
    if [ "$CLEAN" -eq 1 ]; then
      echo "Stopping release stack and deleting its volumes..."
      docker compose -f "$RELEASE_COMPOSE" down -v --remove-orphans
    else
      echo "Stopping release stack..."
      docker compose -f "$RELEASE_COMPOSE" down --remove-orphans
    fi
  else
    echo "Release compose not found at $RELEASE_COMPOSE; skipping stack stop."
  fi
}

stop_dev_stack() {
  if [ -f "$DEV_COMPOSE" ]; then
    if [ "$CLEAN" -eq 1 ]; then
      echo "Stopping development stack and deleting its volumes..."
      docker compose -f "$DEV_COMPOSE" down -v --remove-orphans
    else
      echo "Stopping development stack..."
      docker compose -f "$DEV_COMPOSE" down --remove-orphans
    fi
  fi
}

remove_volumes() {
  if [ "$CLEAN" -eq 1 ]; then
    echo "Removing radar volumes..."
    docker volume rm -f radar_dbdata radar_projects radar_extensions >/dev/null 2>&1 || true
  fi
}

remove_radar_containers() {
  local name
  while IFS= read -r name; do
    [ -n "$name" ] && docker rm -f "$name" >/dev/null 2>&1 || true
  done < <(docker ps -a --format '{{.Names}}' | grep -E '^radar($|_|-)' || true)
}

remove_radar_networks() {
  local name
  while IFS= read -r name; do
    [ -n "$name" ] && docker network rm "$name" >/dev/null 2>&1 || true
  done < <(docker network ls --format '{{.Name}}' | grep -E '^radar($|_|-)' || true)
}

remove_radar_volumes() {
  local name
  while IFS= read -r name; do
    [ -n "$name" ] && docker volume rm -f "$name" >/dev/null 2>&1 || true
  done < <(docker volume ls --format '{{.Name}}' | grep -E '^radar($|_|-)' || true)
}

remove_radar_images() {
  local image
  echo "Removing Radar images..."
  while IFS= read -r image; do
    [ -n "$image" ] && docker rmi -f "$image" >/dev/null 2>&1 || true
  done < <(docker image ls --format '{{.Repository}}:{{.Tag}}' | grep -E '^(ghcr\.io/(ecosystem-radar/radar/|ecosystem-radar/radar-)|ghcr\.io/rikard-berg/ecosystem-radar/|radar[_-])' || true)
}

clean_all() {
  if [ "$CLEAN" -eq 0 ]; then
    echo "clean always removes the volumes; do not combine it with --keep-data." >&2
    exit 2
  fi
  if [ "$WITH_CLI" -eq 1 ] && [ "$MODE" != "clean" ]; then
    echo "--with-cli is only valid with clean." >&2
    exit 2
  fi
  echo "Full Radar clean..."
  stop_release_runner
  pkill -f 'radar-runner.jar' >/dev/null 2>&1 || true
  stop_dev_runner
  stop_dev_stack
  stop_release_stack
  remove_radar_containers
  remove_radar_networks
  remove_volumes
  remove_radar_volumes
  remove_radar_images

  if [ -f "$AGENT_PLIST" ] && command -v launchctl >/dev/null 2>&1; then
    launchctl bootout "gui/$(id -u)/$AGENT_LABEL" >/dev/null 2>&1 || true
  fi
  rm -f "$AGENT_PLIST"

  if [ -n "$RELEASE_ROOT" ] && [ "$RELEASE_ROOT" != "/" ] && [ "$RELEASE_ROOT" != "$HOME" ]; then
    echo "Removing installed release at $RELEASE_ROOT..."
    rm -rf -- "$RELEASE_ROOT"
  else
    echo "Refusing to remove unsafe release root: $RELEASE_ROOT" >&2
    exit 1
  fi
  echo "Removing runner configuration and cache at $HOME/.radar..."
  rm -rf -- "$HOME/.radar"
  if [ -d "$ROOT/docker/ground" ]; then
    find "$ROOT/docker/ground" -mindepth 1 ! -name .gitkeep -exec rm -rf -- {} +
  fi
  rm -rf -- "$ROOT/.run"

  if [ "$WITH_CLI" -eq 1 ]; then
    if command -v pipx >/dev/null 2>&1; then
      echo "Uninstalling radar-cli with pipx..."
      pipx uninstall radar-cli >/dev/null 2>&1 || true
    else
      echo "pipx is not installed; skipping radar-cli removal." >&2
    fi
  fi
  echo "Radar clean complete. Docker, the repository and unrelated images were kept."
}

register_runner() {
  local response id
  echo "Registering a fresh local runner in radar-project..."
  response="$(curl -fsS --max-time 15 -X POST \
    http://localhost:8090/api/runners \
    -H 'Content-Type: application/json' \
    -d '{"name":"local-runner","type":"docker-mac"}')" || return 1
  id="$(printf '%s' "$response" | /usr/bin/python3 -c 'import json,sys; print(json.load(sys.stdin)["id"])' 2>/dev/null)" || return 1
  for project in 00000000-0000-0000-0000-000000000001 00000000-0000-0000-0000-000000000004; do
    curl -fsS --max-time 15 -X PUT "http://localhost:8090/api/projects/$project/runner" \
      -H 'Content-Type: application/json' -d "{\"runnerId\":\"$id\"}" >/dev/null || true
  done
  mkdir -p "$(dirname "$RUNNER_ID_FILE")"
  cat >"$RUNNER_ID_FILE" <<EOF
central:
  url: "http://localhost:8090"
hub:
  url: "http://localhost:8098"
runner:
  id: $id
  type: "docker-mac"
  name: "local-runner"
cache: "$HOME/.radar/runner/cache"
server:
  port: 8091
EOF
  echo "Runner id: $id"
}

start_release_runner() {
  if port_open 8091; then
    echo "Runner port 8091 is already in use; leaving the current runner alone."
    return
  fi
  if [ ! -x "$RELEASE_RUNNER" ]; then
    echo "Release runner not found at $RELEASE_RUNNER" >&2
    return
  fi
  if [ -f "$AGENT_PLIST" ] && command -v launchctl >/dev/null 2>&1; then
    launchctl bootstrap "gui/$(id -u)" "$AGENT_PLIST" >/dev/null 2>&1 || true
    launchctl kickstart -k "gui/$(id -u)/$AGENT_LABEL" >/dev/null 2>&1 || true
    echo "Release runner started through launchd."
    return
  fi
  nohup "$RELEASE_RUNNER" >"$RELEASE_LOG" 2>&1 &
  echo "Release runner started (log: $RELEASE_LOG)."
}

start_dev_runner() {
  local id
  id="$(runner_id || true)"
  if [ -z "$id" ]; then
    echo "Warning: no runner id in $RUNNER_ID_FILE; the dev runner will not attach." >&2
  fi
  echo "Starting development runner (log: $DEV_LOG)..."
  (
    cd "$ROOT"
    nohup ./start-runner.sh \
      --runner-id="$id" \
      --central-url="http://localhost:8090" \
      --hub-url="http://localhost:8098" \
      >>"$DEV_LOG" 2>&1 &
    echo $! >"$DEV_PID"
  )
}

start_release_stack() {
  if [ ! -f "$RELEASE_COMPOSE" ]; then
    echo "Release compose not found at $RELEASE_COMPOSE" >&2
    exit 1
  fi
  echo "Starting release stack..."
  docker compose -f "$RELEASE_COMPOSE" up -d
  if ! wait_central; then
    echo "Release central did not become ready on http://localhost:8090" >&2
    exit 1
  fi
  if [ "$CLEAN" -eq 1 ]; then
    register_runner || { echo "Could not register the runner." >&2; exit 1; }
  fi
  start_release_runner
  echo "Release mode ready: http://localhost:8092"
}

build_feature_executor_image() {
  if [ ! -f "$ROOT/radar-feature-executor/Dockerfile" ]; then
    return 0
  fi
  echo "Building Radar feature executor image (Gradle dependency cache is shared between runs)..."
  DOCKER_BUILDKIT=1 docker build --progress=plain -f "$ROOT/radar-feature-executor/Dockerfile" -t radar-feature-executor:local "$ROOT"
}

start_dev_stack() {
  echo "Starting development stack..."
  DOCKER_BUILDKIT=1 docker compose -f "$DEV_COMPOSE" up -d --build
  if ! wait_central; then
    echo "Development central did not become ready on http://localhost:8090" >&2
    exit 1
  fi
  if [ "$CLEAN" -eq 1 ]; then
    register_runner || { echo "Could not register the runner." >&2; exit 1; }
  fi
  echo "Core stack is up; building feature executor image..."
  build_feature_executor_image
  start_dev_runner
  echo "Development mode ready: http://localhost:8092"
}

status() {
  local mode="unknown"
  if docker ps --format '{{.Image}}' | grep -q 'radar_central:local'; then
    mode="development"
  elif docker ps --format '{{.Image}}' | grep -q 'radar-central:v'; then
    mode="release"
  fi
  echo "Mode:            $mode"
  echo "Central:         $(curl -fsS --max-time 2 http://localhost:8090/api/auth/status 2>/dev/null || echo 'not ready')"
  echo "Runner 8091:     $(port_open 8091 && echo running || echo stopped)"
  echo "Release compose: $RELEASE_COMPOSE"
  echo "Dev compose:     $DEV_COMPOSE"
  echo "Dev log:         $DEV_LOG"
}

MODE=""
while [ "$#" -gt 0 ]; do
  case "$1" in
    dev|release|status|clean) MODE="$1" ;;
    --clean) CLEAN=1 ;;
    --keep-data|--no-clean) CLEAN=0 ;;
    --with-cli) WITH_CLI=1 ;;
    -h|--help) usage; exit 0 ;;
    *) echo "unknown option: $1" >&2; usage >&2; exit 2 ;;
  esac
  shift
done
MODE="${MODE:-status}"

if [ "$WITH_CLI" -eq 1 ] && [ "$MODE" != "clean" ]; then
  echo "--with-cli is only valid with clean." >&2
  exit 2
fi

case "$MODE" in
  dev)
    stop_release_runner
    stop_release_stack
    stop_dev_runner
    stop_dev_stack
    remove_volumes
    start_dev_stack
    ;;
  release)
    stop_dev_runner
    stop_dev_stack
    stop_release_runner
    stop_release_stack
    remove_volumes
    start_release_stack
    ;;
  status)
    status
    ;;
  clean)
    clean_all
    ;;
esac

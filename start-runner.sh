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

set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT"

RUNNER_ID="${RADAR_RUNNER_ID:-}"
CENTRAL_URL="${RADAR_CENTRAL_URL:-http://localhost:8090}"
HUB_URL="${RADAR_HUB_URL:-http://localhost:8098}"
RUNNER_TYPE="${RADAR_RUNNER_TYPE:-docker-mac}"
RUNNER_NAME="${RADAR_RUNNER_NAME:-local-runner}"
CACHE_DIR="${RADAR_RUNNER_CACHE:-$HOME/.radar/runner/cache}"
TEMP_DIR="${RADAR_RUNNER_TEMP:-$HOME/.radar/runner/tmp}"
GROUNDS_DIR="${GROUND_DIRECTORY:-$HOME/.radar/runner/ground}"
PROJECTS_DIR="${RADAR_PROJECTS_DIRECTORY:-$HOME/.radar/runner/projects}"
SERVER_PORT="${RUNNER_PORT:-8091}"
SAVE_CONFIG=0

usage() {
  cat <<'USAGE'
Usage: start-runner.sh [options]

  --runner-id=UUID       runner id created on the project CI/CD page
  --central-url=URL      radar-central URL (default http://localhost:8090)
  --hub-url=URL          radar-hub URL (default http://localhost:8098)
  --runner-name=NAME     display name (default local-runner)
  --runner-type=TYPE     docker-mac, docker-windows or kubernetes
  --cache=DIR            runner cache directory
  --port=PORT            runner HTTP port (default 8091)

Settings not passed as options are read from ~/.radar/runner/config.yaml.
Environment variables override matching config.yaml values.
Options are saved to ~/.radar/runner/config.yaml before the runner starts.
USAGE
}

while [ "$#" -gt 0 ]; do
  case "$1" in
    --runner-id=*)    RUNNER_ID="${1#*=}"; SAVE_CONFIG=1; shift ;;
    --runner-id)      RUNNER_ID="${2:-}"; SAVE_CONFIG=1; shift 2 ;;
    --central-url=*)  CENTRAL_URL="${1#*=}"; SAVE_CONFIG=1; shift ;;
    --central-url)    CENTRAL_URL="${2:-}"; SAVE_CONFIG=1; shift 2 ;;
    --hub-url=*)      HUB_URL="${1#*=}"; SAVE_CONFIG=1; shift ;;
    --hub-url)        HUB_URL="${2:-}"; SAVE_CONFIG=1; shift 2 ;;
    --runner-name=*)  RUNNER_NAME="${1#*=}"; SAVE_CONFIG=1; shift ;;
    --runner-name)    RUNNER_NAME="${2:-}"; SAVE_CONFIG=1; shift 2 ;;
    --runner-type=*)  RUNNER_TYPE="${1#*=}"; SAVE_CONFIG=1; shift ;;
    --runner-type)    RUNNER_TYPE="${2:-}"; SAVE_CONFIG=1; shift 2 ;;
    --cache=*)        CACHE_DIR="${1#*=}"; SAVE_CONFIG=1; shift ;;
    --cache)          CACHE_DIR="${2:-}"; SAVE_CONFIG=1; shift 2 ;;
    --port=*)         SERVER_PORT="${1#*=}"; SAVE_CONFIG=1; shift ;;
    --port)           SERVER_PORT="${2:-}"; SAVE_CONFIG=1; shift 2 ;;
    --help|-h)        usage; exit 0 ;;
    *) echo "unknown option: $1" >&2; usage >&2; exit 2 ;;
  esac
done

if [ "$SAVE_CONFIG" -eq 1 ]; then
  CONFIG="$HOME/.radar/runner/config.yaml"
  mkdir -p "$(dirname "$CONFIG")"
  cat > "$CONFIG" <<CONFIG
central:
  url: "$CENTRAL_URL"
hub:
  url: "$HUB_URL"
runner:
  id: "$RUNNER_ID"
  type: "$RUNNER_TYPE"
  name: "$RUNNER_NAME"
cache: "$CACHE_DIR"
temp: "$TEMP_DIR"
grounds: "$GROUNDS_DIR"
projects: "$PROJECTS_DIR"
server:
  port: $SERVER_PORT
CONFIG
  echo "runner config saved to $CONFIG"
fi

# config.yaml is the primary source of settings. The variables above are only
# written to it when command-line options are passed; explicit environment
# overrides are left to the user and read by RunnerHome/RunnerPaths.
exec ./gradlew --no-daemon :radar-runner:bootRun

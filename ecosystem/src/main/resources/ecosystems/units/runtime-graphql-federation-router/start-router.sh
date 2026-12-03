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

# Facility entrypoint: wait for all mock subgraphs, compose them into a
# supergraph with Rover, then run Apollo Router on that supergraph.
#
# The launcher mounts the generated router directory at /config with:
#   supergraph.yaml  rover supergraph compose config
#   subgraphs.txt    one mock URL per line, used for the readiness wait

CONFIG_DIR="${CONFIG_DIR:-/config}"
SUBGRAPHS_FILE="${SUBGRAPHS_FILE:-${CONFIG_DIR}/subgraphs.txt}"
SUPERGRAPH_CONFIG="${SUPERGRAPH_CONFIG:-${CONFIG_DIR}/supergraph.yaml}"
SUPERGRAPH_FILE="/tmp/supergraph.graphql"
ROUTER_CONFIG="/etc/apollo-router/router.yaml"
WAIT_TIMEOUT="${WAIT_TIMEOUT:-60}"

echo "[router-facility] waiting for subgraphs (timeout ${WAIT_TIMEOUT}s)"
deadline=$(( $(date +%s) + WAIT_TIMEOUT ))
while IFS= read -r url; do
    [ -z "${url}" ] && continue
    until curl -fsS --max-time 3 -X POST "${url}" \
        -H 'Content-Type: application/json' \
        -d '{"query":"{ _service { sdl } }"}' >/dev/null 2>&1; do
        if [ "$(date +%s)" -ge "${deadline}" ]; then
            echo "[router-facility] timed out waiting for ${url}" >&2
            exit 1
        fi
        sleep 2
    done
    echo "[router-facility] reachable: ${url}"
done < "${SUBGRAPHS_FILE}"

echo "[router-facility] composing supergraph with Rover"
rover supergraph compose --config "${SUPERGRAPH_CONFIG}" > "${SUPERGRAPH_FILE}"

if [ ! -s "${SUPERGRAPH_FILE}" ]; then
    echo "[router-facility] Rover produced an empty supergraph" >&2
    exit 1
fi

echo "[router-facility] starting Apollo Router"
exec router --supergraph "${SUPERGRAPH_FILE}" --config "${ROUTER_CONFIG}"

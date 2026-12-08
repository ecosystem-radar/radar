#!/bin/sh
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

set -eu

PORT="${REDIS_PORT:-6379}"

redis-server --port "$PORT" --save "" --appendonly no &
PID=$!

cleanup() {
    redis-cli -p "$PORT" shutdown nosave >/dev/null 2>&1 || true
    wait "$PID" 2>/dev/null || true
}
trap cleanup TERM INT

for _ in $(seq 1 60); do
    if redis-cli -p "$PORT" ping >/dev/null 2>&1; then
        break
    fi
    sleep 1
done

if [ -n "${PREFILL_FILE:-}" ] && [ -f "$PREFILL_FILE" ]; then
    python3 /usr/local/bin/prefill.py "$PREFILL_FILE" "$PORT"
fi
touch /tmp/prefill.done

wait "$PID"
